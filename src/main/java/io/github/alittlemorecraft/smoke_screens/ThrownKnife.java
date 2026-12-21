package io.github.alittlemorecraft.smoke_screens;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class ThrownKnife extends ThrowableItemProjectile {
  static final int DAMAGE = 6;
  private static final int FLIGHT_LIMIT = 20 * 30;
  private static final EntityDataAccessor<Optional<BlockPos>> SUPPORT =
      SynchedEntityData.defineId(ThrownKnife.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
  private static final EntityDataAccessor<Vector3f> IMPACT =
      SynchedEntityData.defineId(ThrownKnife.class, EntityDataSerializers.VECTOR3);
  private static final EntityDataAccessor<Direction> FACE =
      SynchedEntityData.defineId(ThrownKnife.class, EntityDataSerializers.DIRECTION);

  private long flightDeadline;
  private long expires;
  private boolean creative;

  ThrownKnife(EntityType<? extends ThrownKnife> type, Level level) {
    super(type, level);
  }

  ThrownKnife(Level level, LivingEntity thrower, ItemStack stack) {
    super(EvasionTools.THROWN_KNIFE.get(), thrower, level);
    setItem(stack);
    creative = thrower instanceof Player player && player.hasInfiniteMaterials();
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder builder) {
    super.defineSynchedData(builder);
    builder.define(SUPPORT, Optional.empty());
    builder.define(IMPACT, new Vector3f());
    builder.define(FACE, Direction.UP);
  }

  @Override
  protected Item getDefaultItem() {
    return EvasionTools.KNIFE.get();
  }

  public boolean embedded() {
    return entityData.get(SUPPORT).isPresent();
  }

  private Vec3 localHit(BlockPos block) {
    return Vec3.atLowerCornerOf(block).add(new Vec3(entityData.get(IMPACT)));
  }

  public Vec3 direction() {
    var support = entityData.get(SUPPORT);
    if (support.isEmpty()) return getDeltaMovement();
    var hit = localHit(support.get());
    return SmokeCoordinates.atBlock(level(), support.get(), hit)
        .subtract(
            SmokeCoordinates.atBlock(
                level(), support.get(), hit.relative(entityData.get(FACE), .2)));
  }

  @Override
  public void tick() {
    if (!level().isClientSide) {
      long now = level().getGameTime();
      // A vertical throw takes about 76 ticks to return. Keep the flight limit
      // across chunk unloads, separate from the pickup window after first impact.
      if (flightDeadline == 0) flightDeadline = now + FLIGHT_LIMIT;
      if (now >= (expires == 0 ? flightDeadline : expires)) {
        discard();
        return;
      }
    }
    var support = entityData.get(SUPPORT);
    if (support.isEmpty()) {
      super.tick();
      return;
    }

    baseTick();
    BlockPos block = support.get();
    if (!level().isLoaded(block)) return;
    Vec3 hit = localHit(block);
    Direction face = entityData.get(FACE);
    if (!level().isClientSide) {
      var shape = level().getBlockState(block).getCollisionShape(level(), block);
      Vec3 tip = hit.relative(face, -.002).subtract(Vec3.atLowerCornerOf(block));
      if (shape.toAabbs().stream().noneMatch(box -> box.inflate(.001).contains(tip))) {
        entityData.set(SUPPORT, Optional.empty());
        setNoGravity(false);
        setDeltaMovement(Vec3.ZERO);
        return;
      }
    }
    setDeltaMovement(Vec3.ZERO);
    setPos(SmokeCoordinates.atBlock(level(), block, hit.relative(face, .19)));
  }

  @Override
  protected void onHitBlock(BlockHitResult hit) {
    super.onHitBlock(hit);
    if (level().isClientSide || isRemoved()) return;
    if (expires == 0) expires = level().getGameTime() + 20 * 60;
    // Keep the attachment in block space so the blade moves with a rotating deck.
    BlockPos block = hit.getBlockPos();
    entityData.set(IMPACT, hit.getLocation().subtract(Vec3.atLowerCornerOf(block)).toVector3f());
    entityData.set(FACE, hit.getDirection());
    entityData.set(SUPPORT, Optional.of(block));
    setDeltaMovement(Vec3.ZERO);
    setNoGravity(true);
    setPos(
        SmokeCoordinates.atBlock(
            level(), block, hit.getLocation().relative(hit.getDirection(), .19)));
  }

  @Override
  public void playerTouch(Player player) {
    if (level().isClientSide
        || isRemoved()
        || !embedded()
        || !player.isAlive()
        || player.isSpectator()
        || level().getGameTime() >= expires) return;
    if (creative) {
      if (!player.hasInfiniteMaterials()) return;
    } else {
      var inventory = player.getInventory();
      var item = getItem().copyWithCount(1);
      if ((inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(item) < 0)
          || !inventory.add(item)) return;
    }
    player.take(this, 1);
    discard();
  }

  @Override
  protected boolean canHitEntity(Entity entity) {
    return expires == 0 && super.canHitEntity(entity);
  }

  @Override
  protected void onHitEntity(EntityHitResult hit) {
    super.onHitEntity(hit);
    if (!level().isClientSide) {
      hit.getEntity().hurt(damageSources().thrown(this, getOwner()), DAMAGE);
      discard();
    }
  }

  @Override
  public void addAdditionalSaveData(CompoundTag tag) {
    super.addAdditionalSaveData(tag);
    tag.putLong("KnifeFlightDeadline", flightDeadline);
    tag.putLong("KnifeExpiry", expires);
    tag.putBoolean("CreativeThrow", creative);
    entityData
        .get(SUPPORT)
        .ifPresent(
            block -> {
              tag.putLong("KnifeBlock", block.asLong());
              tag.putInt("KnifeFace", entityData.get(FACE).get3DDataValue());
              Vector3f offset = entityData.get(IMPACT);
              tag.putFloat("HitX", offset.x);
              tag.putFloat("HitY", offset.y);
              tag.putFloat("HitZ", offset.z);
            });
  }

  @Override
  public void readAdditionalSaveData(CompoundTag tag) {
    super.readAdditionalSaveData(tag);
    flightDeadline = tag.getLong("KnifeFlightDeadline");
    expires = tag.getLong("KnifeExpiry");
    creative = tag.getBoolean("CreativeThrow");
    if (tag.contains("KnifeBlock")) {
      entityData.set(
          IMPACT, new Vector3f(tag.getFloat("HitX"), tag.getFloat("HitY"), tag.getFloat("HitZ")));
      entityData.set(FACE, Direction.from3DDataValue(tag.getInt("KnifeFace")));
      entityData.set(SUPPORT, Optional.of(BlockPos.of(tag.getLong("KnifeBlock"))));
    }
  }
}
