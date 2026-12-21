package io.github.alittlemorecraft.smoke_screens;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

final class BlinkIntegrations {
  private static final String SURFACES = "io.github.alittlemorecraft.sky_fauna.WhaleSurfaces";
  private static final Method HIT =
      find("sky_fauna", SURFACES, "blinkHit", Player.class, Vec3.class, Vec3.class);
  private static final Method RAY =
      find("sky_fauna", SURFACES, "clip", Level.class, Vec3.class, Vec3.class);
  private static final Method POSITION = find("sky_fauna", SURFACES + "$Hit", "position");
  private static final Method NORMAL = find("sky_fauna", SURFACES + "$Hit", "normal");
  private static final Method COLLISION =
      find("sky_fauna", SURFACES, "intersects", Player.class, AABB.class);
  private static final Method GLIDER =
      find(
          "endurance",
          "io.github.alittlemorecraft.endurance.movement.glider.GliderFlight",
          "isOpen",
          Player.class);
  private static final Method ANCHORED =
      find(
          "endurance",
          "io.github.alittlemorecraft.endurance.hook.Hooks",
          "anchored",
          ServerPlayer.class);

  // Resolve the client renderer only on the physical client. Older versions only report deployment.
  private static final class ClientHook {
    private static final String OWNER = "io.github.alittlemorecraft.endurance.hook.HookClient";
    private static final Method ANCHOR = find("endurance", OWNER, "anchored", Player.class);
    private static final Method STATE =
        ANCHOR != null ? ANCHOR : find("endurance", OWNER, "deployed", LivingEntity.class);
  }

  private BlinkIntegrations() {}

  private static @Nullable Method find(String mod, String owner, String name, Class<?>... args) {
    if (!ModList.get().isLoaded(mod)) return null;
    try {
      return Class.forName(owner).getMethod(name, args);
    } catch (ReflectiveOperationException unavailable) {
      LogUtils.getLogger().debug("Installed {} does not provide {}.{}", mod, owner, name);
      return null;
    }
  }

  record WhaleHit(Vec3 position, Vec3 normal, @Nullable Vec3 landing) {}

  static @Nullable WhaleHit whaleHit(Player player, Vec3 from, Vec3 to) {
    if (RAY == null) return null;
    var hit = invoke(RAY, player.level(), from, to);
    if (hit == null) return null;
    if (POSITION == null || NORMAL == null) return new WhaleHit(to, Vec3.ZERO, null);
    try {
      var position = (Vec3) POSITION.invoke(hit);
      var normal = (Vec3) NORMAL.invoke(hit);
      var landing = HIT == null || COLLISION == null ? null : (Vec3) invoke(HIT, player, from, to);
      return new WhaleHit(position, normal, landing);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Failed to read whale surface", failure);
    }
  }

  static boolean whaleBlocks(Level level, Vec3 from, Vec3 to) {
    return RAY != null && invoke(RAY, level, from, to) != null;
  }

  static boolean whaleIntersects(Player player, AABB box) {
    return COLLISION != null && (boolean) invoke(COLLISION, player, box);
  }

  static boolean gliding(Player player) {
    return GLIDER != null && (boolean) invoke(GLIDER, player);
  }

  static boolean hanging(Player player) {
    if (player.onGround()) return false;
    if (player instanceof ServerPlayer)
      return ANCHORED != null && (boolean) invoke(ANCHORED, player);
    return player.level().isClientSide()
        && ClientHook.STATE != null
        && (boolean) invoke(ClientHook.STATE, player);
  }

  private static @Nullable Object invoke(Method method, Object... args) {
    try {
      return method.invoke(null, args);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Failed to query " + method, failure);
    }
  }
}
