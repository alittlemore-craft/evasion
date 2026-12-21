package io.github.alittlemorecraft.smoke_screens;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Server-owned sight obstruction. A mob can finish its last known path through smoke. */
public final class SmokeArrows {
  private static final String ARROW = "smoke_arrow";
  private static final String SMOKE = SmokeScreensMod.ID + ":" + ARROW;
  private static final String ARROW_LOAD = "evasion:load";
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems(SmokeScreensMod.ID);
  private static final DeferredItem<Ammo> ITEM = ITEMS.registerItem(ARROW, Ammo::new);
  private static final DeferredRegister<CreativeModeTab> TABS =
      DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SmokeScreensMod.ID);
  private static Component tooltip = Component.translatable("item.evasion.smoke_arrow.tooltip");

  static {
    TABS.register(
        "equipment",
        () ->
            CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.evasion"))
                .icon(() -> new ItemStack(arrowItem()))
                .displayItems((parameters, output) -> SmokeItems.creativeItems(output::accept))
                .build());
  }

  private static final int THIN_TICKS = 50;
  private static final int THIN_FADE_IN = 8;
  private static final int THIN_FADE_OUT = 12;
  private static final double DISPERSER_REACH = 1.5;
  private static final int TACTICAL_SMOKE = -1;
  public static final double RADIUS = 2.5;
  private static final int SMALL_DURATION = 80;
  private static final int SMALL_COOLDOWN = 20;
  private static final Map<ServerLevel, List<Cloud>> CLOUDS = new WeakHashMap<>();
  // Ordinary clouds may have the same radius and duration. Only API clouds can be renewed.
  private static final Map<ServerLevel, LongSet> SMALL_IDS = new WeakHashMap<>();
  private static long nextCloudId;
  private static long nextTrailId;

  public record Cloud(
      ResourceLocation dimension,
      long id,
      Vec3 center,
      Vec3 exhaust,
      float radius,
      long start,
      long end,
      long thinnedAt,
      long thinnedUntil,
      float thinningFrom,
      int signalColor,
      long trailId,
      int tint) {

    public Cloud(
        ResourceLocation dimension,
        long id,
        Vec3 center,
        Vec3 exhaust,
        float radius,
        long start,
        long end,
        long thinnedAt,
        long thinnedUntil,
        float thinningFrom,
        int signalColor,
        long trailId) {
      this(
          dimension,
          id,
          center,
          exhaust,
          radius,
          start,
          end,
          thinnedAt,
          thinnedUntil,
          thinningFrom,
          signalColor,
          trailId,
          SmokeDye.NONE);
    }

    public boolean isThinned(long now) {
      return thinnedUntil > now;
    }

    public boolean isSignal() {
      return signalColor != TACTICAL_SMOKE;
    }

    public boolean directed() {
      return !Vec3.ZERO.equals(exhaust);
    }

    public boolean inFront(Vec3 position) {
      return position.subtract(center).dot(exhaust) >= 0.0;
    }

    public boolean covers(Vec3 eye, Vec3 target) {
      return intersectsBounds(eye, target)
          && (directed()
              ? Double.isFinite(entry(eye, target))
              : coversSightLine(center, radius, eye, target));
    }

    private boolean intersectsBounds(Vec3 from, Vec3 to) {
      return Math.min(from.x, to.x) <= center.x + radius
          && Math.max(from.x, to.x) >= center.x - radius
          && Math.min(from.y, to.y) <= center.y + radius
          && Math.max(from.y, to.y) >= center.y - radius
          && Math.min(from.z, to.z) <= center.z + radius
          && Math.max(from.z, to.z) >= center.z - radius;
    }

    private double entry(Vec3 from, Vec3 to) {
      Vec3 offset = from.subtract(center);
      Vec3 movement = to.subtract(from);
      double length = movement.lengthSqr();
      if (length < 1.0E-12) return Double.POSITIVE_INFINITY;
      double nearest = -offset.dot(movement) / length;
      double across = radius * radius - offset.add(movement.scale(nearest)).lengthSqr();
      if (across < 0) return Double.POSITIVE_INFINITY;
      double half = Math.sqrt(across / length);
      double begin = Math.max(0.0, nearest - half);
      double finish = Math.min(1.0, nearest + half);
      if (directed()) {
        double front = offset.dot(exhaust);
        double back = to.subtract(center).dot(exhaust);
        if (front < 0 && back < 0) return Double.POSITIVE_INFINITY;
        if (front < 0) begin = Math.max(begin, front / (front - back));
        if (back < 0) finish = Math.min(finish, front / (front - back));
      }
      return begin <= finish ? begin : Double.POSITIVE_INFINITY;
    }

    public float thinning(double time) {
      if (thinnedUntil == 0 || time < thinnedAt) return 0.0F;
      double fade = Math.clamp((time - thinnedAt) / THIN_FADE_IN, 0.0, 1.0);
      double progress = fade * fade * (3.0 - 2.0 * fade);
      double recovery = Math.clamp((time - thinnedUntil) / THIN_FADE_OUT, 0.0, 1.0);
      double remaining = 1.0 - recovery * recovery * (3.0 - 2.0 * recovery);
      return (float) ((thinningFrom + (1.0 - thinningFrom) * progress) * remaining);
    }

    private Cloud withThinning(long now, long until) {
      boolean refresh = isThinned(now);
      return new Cloud(
          dimension,
          id,
          center,
          exhaust,
          radius,
          start,
          end,
          refresh ? thinnedAt : now,
          until,
          refresh ? thinningFrom : thinning(now),
          signalColor,
          trailId,
          tint);
    }

    private Cloud withEnd(long nextEnd) {
      return new Cloud(
          dimension,
          id,
          center,
          exhaust,
          radius,
          start,
          nextEnd,
          thinnedAt,
          thinnedUntil,
          thinningFrom,
          signalColor,
          trailId,
          tint);
    }
  }

  private SmokeArrows() {}

  static void registerContent(IEventBus modBus) {
    ITEMS.addAlias(ResourceLocation.parse(LegacyIds.ARROW), ITEM.getId());
    ITEMS.register(modBus);
    LegacyIds.register(modBus, TABS);
    SmokeCloudSync.register(modBus);
    NeoForge.EVENT_BUS.addListener(SmokeArrows::restoreArrow);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SmokeArrows::impact);
    NeoForge.EVENT_BUS.addListener(SmokeArrows::windBurst);
    NeoForge.EVENT_BUS.addListener(SmokeArrows::tick);
    NeoForge.EVENT_BUS.addListener(SmokeArrows::unload);
  }

  /** Supplies the pack-specific usage tooltip during mod construction. */
  public static void useExternalArrowHint(Component usageTooltip) {
    tooltip = Objects.requireNonNull(usageTooltip);
  }

  public static Item arrowItem() {
    return ITEM.get();
  }

  public static boolean isCraftedSmoke(ItemStack ammo) {
    return ammo.is(ITEM.get());
  }

  public static boolean isSmoke(ItemStack ammo) {
    if (!ammo.is(Items.ARROW)) return isCraftedSmoke(ammo);
    var data = ammo.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
    return data.contains(SMOKE) || data.contains(LegacyIds.ARROW);
  }

  private static void restoreArrow(EntityJoinLevelEvent event) {
    if (!event.loadedFromDisk() || event.getEntity().getType() != EntityType.ARROW) return;
    var data = event.getEntity().getPersistentData();
    if (!data.getBoolean(LegacyIds.ARROW)) return;
    data.putBoolean(SMOKE, true);
    data.remove(LegacyIds.ARROW);
    if (data.contains(LegacyIds.LOAD)) {
      data.putString(ARROW_LOAD, data.getString(LegacyIds.LOAD));
      data.remove(LegacyIds.LOAD);
    }
  }

  public static void afterSpawn(Entity projectile, ItemStack weapon, ItemStack ammo) {
    if (!(projectile instanceof AbstractArrow arrow)
        || arrow.getType() != EntityType.ARROW
        || !(arrow.getOwner() instanceof ServerPlayer player)
        || !(weapon.is(Items.BOW) || weapon.is(Items.CROSSBOW))
        || !isSmoke(ammo)) return;
    if (isCraftedSmoke(ammo) && player.hasInfiniteMaterials()
        || arrow.pickup == AbstractArrow.Pickup.ALLOWED
            && !ammo.has(DataComponents.INTANGIBLE_PROJECTILE)) {
      arrow.getPersistentData().putBoolean(SMOKE, true);
      arrow.getPersistentData().putString(ARROW_LOAD, SmokeItems.load(ammo).getSerializedName());
      arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
      if (weapon.is(Items.CROSSBOW)) SmokeCrossbowAmmo.markBolt(arrow);
    }
  }

  private static void impact(ProjectileImpactEvent event) {
    if (!(event.getProjectile() instanceof AbstractArrow arrow)
        || !(arrow.level() instanceof ServerLevel level)
        || !(event.getRayTraceResult() instanceof BlockHitResult hit)
        || !arrow.getPersistentData().getBoolean(SMOKE)) return;
    SmokeLoad load = SmokeLoad.saved(arrow.getPersistentData().getString(ARROW_LOAD));
    arrow.getPersistentData().remove(SMOKE);
    arrow.getPersistentData().remove(ARROW_LOAD);
    createCloud(level, SmokeCoordinates.impact(level, hit), load);
  }

  /**
   * Requests an 80-tick cloud at a world-space position on the server thread. Within 2.5 blocks
   * (inclusive), renews the nearest small cloud in place and preserves any thinning.
   *
   * @return true on creation or renewal, false if a small cloud in range was created or renewed
   *     less than 20 ticks ago or the level is no longer active
   * @throws IllegalStateException if called off the server thread
   * @throws IllegalArgumentException if the position contains a non-finite coordinate
   */
  public static boolean createSmallCloud(ServerLevel level, Vec3 center) {
    var server = level.getServer();
    if (!server.isSameThread()) throw new IllegalStateException("Expected the server thread");
    if (server.getLevel(level.dimension()) != level) return false;
    if (!Double.isFinite(center.x) || !Double.isFinite(center.y) || !Double.isFinite(center.z)) {
      throw new IllegalArgumentException("Expected a finite cloud position");
    }
    var small = SMALL_IDS.computeIfAbsent(level, ignored -> new LongOpenHashSet());
    if (!small.isEmpty()) {
      var clouds = CLOUDS.get(level);
      long now = level.getGameTime();
      int nearest = -1;
      double best = Double.POSITIVE_INFINITY;
      for (int i = 0; i < clouds.size(); i++) {
        var cloud = clouds.get(i);
        if (!small.contains(cloud.id()) || cloud.end() <= now) continue;
        double distance = center.distanceToSqr(cloud.center());
        if (distance > RADIUS * RADIUS) continue;
        long lastRequest = cloud.end() - SMALL_DURATION;
        if (now - lastRequest < SMALL_COOLDOWN) return false;
        if (distance < best) {
          nearest = i;
          best = distance;
        }
      }
      if (nearest >= 0) {
        var renewed = clouds.get(nearest).withEnd(now + SMALL_DURATION);
        clouds.set(nearest, renewed);
        SmokeCloudSync.announce(level, List.of(renewed));
        return true;
      }
    }
    small.add(
        spawnCloud(
            level,
            center,
            Vec3.ZERO,
            (float) RADIUS,
            SMALL_DURATION,
            TACTICAL_SMOKE,
            0,
            SmokeDye.NONE));
    return true;
  }

  /** Creates the base cloud at a world-space position on the server thread. */
  public static void createCloud(ServerLevel level, Vec3 center) {
    createCloud(level, center, SmokeLoad.SMALL_SHORT);
  }

  static void createCloud(ServerLevel level, Vec3 center, SmokeLoad load) {
    createCloud(level, center, load, SmokeDye.NONE);
  }

  static void createCloud(ServerLevel level, Vec3 center, SmokeLoad load, int tint) {
    createCloud(level, center, load.radius(), load.seconds() * 20, true, tint);
  }

  /** Creates tactical smoke at a world-space position without retaining the chunk. */
  public static void createCloud(ServerLevel level, Vec3 center, float radius, int ticks) {
    createCloud(level, center, radius, ticks, true);
  }

  public static void createCloud(
      ServerLevel level, Vec3 center, float radius, int ticks, boolean playSound) {
    createCloud(level, center, radius, ticks, playSound, SmokeDye.NONE);
  }

  private static void createCloud(
      ServerLevel level, Vec3 center, float radius, int ticks, boolean playSound, int tint) {
    spawnCloud(level, center, Vec3.ZERO, radius, ticks, TACTICAL_SMOKE, 0, tint);
    if (playSound) {
      level.playSound(
          null,
          center.x,
          center.y,
          center.z,
          SmokeItems.DEPLOY.get(),
          SoundSource.PLAYERS,
          0.8F,
          0.95F);
    }
  }

  static void createSignal(ServerLevel level, Vec3 center, int rgb) {
    spawnCloud(level, center, Vec3.ZERO, 3.5F, 160, rgb & 0xffffff, 0, SmokeDye.NONE);
  }

  static long startTrail() {
    return ++nextTrailId;
  }

  static long emitExhaust(
      ServerLevel level,
      SmokeCoordinates.Exhaust outlet,
      float radius,
      int ticks,
      long trailId,
      long previous) {
    var clouds = CLOUDS.get(level);
    long now = level.getGameTime();
    if (previous != 0 && clouds != null) {
      for (var samples = clouds.listIterator(clouds.size()); samples.hasPrevious(); ) {
        var cloud = samples.previous();
        if (cloud.id() != previous) continue;
        if (cloud.trailId() == trailId
            && cloud.end() > now
            && cloud.center().distanceToSqr(outlet.center()) <= 0.25
            && cloud.exhaust().dot(outlet.direction()) > 0.99) {
          var refreshed = cloud.withEnd(now + ticks);
          samples.set(refreshed);
          return previous;
        }
        break;
      }
    }
    return spawnCloud(
        level,
        outlet.center(),
        outlet.direction(),
        radius,
        ticks,
        TACTICAL_SMOKE,
        trailId,
        SmokeDye.NONE);
  }

  private static long spawnCloud(
      ServerLevel level,
      Vec3 center,
      Vec3 exhaust,
      float radius,
      int ticks,
      int color,
      long trailId,
      int tint) {
    long now = level.getGameTime();
    var cloud =
        new Cloud(
            level.dimension().location(),
            ++nextCloudId,
            center,
            exhaust,
            radius,
            now,
            now + ticks,
            0L,
            0L,
            0.0F,
            color,
            trailId,
            tint);
    CLOUDS.computeIfAbsent(level, ignored -> new ArrayList<>()).add(cloud);
    if (trailId == 0) SmokeCloudSync.announce(level, List.of(cloud));
    return cloud.id();
  }

  static boolean thinOnEntry(ServerLevel level, Vec3 from, Vec3 to) {
    var clouds = CLOUDS.get(level);
    if (clouds == null) return false;
    Vec3 ray = to.subtract(from);
    if (ray.lengthSqr() < 1.0E-12) return false;
    long now = level.getGameTime();
    double first = Double.POSITIVE_INFINITY;
    for (Cloud cloud : clouds) {
      if (cloud.isSignal() || cloud.end() <= now || !cloud.intersectsBounds(from, to)) continue;
      first = Math.min(first, cloud.entry(from, to));
      if (first == 0.0) break;
    }
    if (!Double.isFinite(first)) return false;
    thin(level, from.add(ray.scale(first)), DISPERSER_REACH);
    return true;
  }

  private static void windBurst(ExplosionEvent.Detonate event) {
    if (!(event.getLevel() instanceof ServerLevel level)
        || !(event.getExplosion().getDirectSourceEntity() instanceof WindCharge)) return;
    var explosion = event.getExplosion();
    thin(level, SmokeCoordinates.world(level, explosion.center()), explosion.radius() * 2.0);
  }

  private static void thin(ServerLevel level, Vec3 at, double reach) {
    var clouds = CLOUDS.get(level);
    if (clouds == null) return;
    long now = level.getGameTime();
    List<Cloud> changed = new ArrayList<>();
    for (var cloudsAt = clouds.listIterator(); cloudsAt.hasNext(); ) {
      Cloud cloud = cloudsAt.next();
      if (cloud.isSignal() || cloud.end() <= now) continue;
      double distance = cloud.radius() + reach;
      if (cloud.center().distanceToSqr(at) > distance * distance) continue;
      if (at.subtract(cloud.center()).dot(cloud.exhaust()) < -reach) continue;
      long until = Math.min(now + THIN_TICKS, cloud.end());
      if (until <= cloud.thinnedUntil()) continue;
      Cloud thinned = cloud.withThinning(now, until);
      cloudsAt.set(thinned);
      changed.add(thinned);
    }
    if (!changed.isEmpty()) {
      SmokeCloudSync.announce(level, changed);
      level.playSound(
          null, at.x, at.y, at.z, SmokeItems.THIN.get(), SoundSource.PLAYERS, 0.8F, 1.15F);
    }
  }

  public static boolean obscures(Mob viewer, Entity target) {
    if (!(viewer instanceof Enemy)
        || !(target instanceof ServerPlayer)
        || !(viewer.level() instanceof ServerLevel level)
        || target.level() != level) return false;
    Vec3 eye = SmokeCoordinates.world(level, viewer.getEyePosition());
    Vec3 destination = SmokeCoordinates.world(level, target.getEyePosition());
    var clouds = CLOUDS.get(level);
    if (clouds == null) return false;
    long now = level.getGameTime();
    for (Cloud cloud : clouds) {
      if (!cloud.isSignal()
          && cloud.end() > now
          && !cloud.isThinned(now)
          && cloud.covers(eye, destination)) return true;
    }
    return false;
  }

  public static boolean coversSightLine(Vec3 center, Vec3 eye, Vec3 target) {
    return coversSightLine(center, RADIUS, eye, target);
  }

  public static boolean coversSightLine(Vec3 center, double radius, Vec3 eye, Vec3 target) {
    Vec3 ray = target.subtract(eye);
    Vec3 offset = center.subtract(eye);
    double length = ray.lengthSqr();
    if (length < 1.0E-6) return false;
    double nearest = Math.clamp(offset.dot(ray) / length, 0.0, 1.0);
    return ray.scale(nearest).distanceToSqr(offset) < radius * radius;
  }

  private static void tick(LevelTickEvent.Post event) {
    if (!(event.getLevel() instanceof ServerLevel level)) return;
    var clouds = CLOUDS.get(level);
    long now = level.getGameTime();
    if (clouds != null) {
      var small = SMALL_IDS.get(level);
      clouds.removeIf(
          cloud -> {
            if (cloud.end() > now) return false;
            if (small != null) small.remove(cloud.id());
            return true;
          });
      if (small != null && small.isEmpty()) SMALL_IDS.remove(level);
      if (clouds.isEmpty()) CLOUDS.remove(level);
    }
    if (now % 4 == 0) {
      SmokeCloudSync.sync(level, clouds == null ? List.of() : clouds, now);
    }
  }

  private static void unload(LevelEvent.Unload event) {
    if (event.getLevel() instanceof ServerLevel level) {
      SMALL_IDS.remove(level);
      CLOUDS.remove(level);
    }
  }

  private static final class Ammo extends ArrowItem {
    private Ammo(Item.Properties properties) {
      super(properties);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(SmokeArrows.tooltip);
      SmokeItems.appendStats(stack, tooltip);
    }
  }
}
