package io.github.alittlemorecraft.smoke_screens;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public final class ThrownKnife extends ThrowableItemProjectile {
  static final int DAMAGE = 6;

  ThrownKnife(EntityType<? extends ThrownKnife> type, Level level) {
    super(type, level);
  }

  ThrownKnife(Level level, LivingEntity thrower, ItemStack stack) {
    super(EvasionTools.THROWN_KNIFE.get(), thrower, level);
    setItem(stack);
  }

  @Override
  protected Item getDefaultItem() {
    return EvasionTools.KNIFE.get();
  }

  @Override
  public void tick() {
    if (!level().isClientSide && tickCount >= 60) {
      discard();
      return;
    }
    super.tick();
  }

  @Override
  protected void onHit(HitResult hit) {
    super.onHit(hit);
    if (!level().isClientSide) discard();
  }

  @Override
  protected void onHitEntity(EntityHitResult hit) {
    super.onHitEntity(hit);
    if (!level().isClientSide) {
      hit.getEntity().hurt(damageSources().thrown(this, getOwner()), DAMAGE);
    }
  }
}
