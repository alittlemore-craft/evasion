package io.github.alittlemorecraft.smoke_screens;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class RevealingPowder extends Item {
  private static final double RADIUS = 2.5;
  private static final ResourceLocation TRUE_INVISIBILITY =
      ResourceLocation.parse("irons_spellbooks:true_invisibility");

  RevealingPowder(Properties properties) {
    super(properties);
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    ItemStack stack = player.getItemInHand(hand);
    if (!level.isClientSide) {
      var dose = new SmokeProjectile(level, player, stack);
      dose.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.05F, 0);
      if (!level.addFreshEntity(dose)) return InteractionResultHolder.fail(stack);
      stack.consume(1, player);
    }
    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
  }

  static boolean dispel(LivingEntity target) {
    boolean removed =
        target.hasEffect(MobEffects.INVISIBILITY) && target.removeEffect(MobEffects.INVISIBILITY);
    var trueInvisibility = BuiltInRegistries.MOB_EFFECT.getHolder(TRUE_INVISIBILITY);
    return (trueInvisibility.isPresent()
            && target.hasEffect(trueInvisibility.get())
            && target.removeEffect(trueInvisibility.get()))
        || removed;
  }

  static void burst(ServerLevel level, Vec3 point) {
    for (var target :
        level.getEntitiesOfClass(LivingEntity.class, new AABB(point, point).inflate(RADIUS))) {
      if (target.isSpectator() || target.getBoundingBox().distanceToSqr(point) > RADIUS * RADIUS)
        continue;
      dispel(target);
    }
    level.sendParticles(ParticleTypes.GLOW, point.x, point.y, point.z, 100, .95, .85, .95, .04);
    level.playSound(
        null,
        point.x,
        point.y,
        point.z,
        SoundEvents.AMETHYST_BLOCK_BREAK,
        SoundSource.PLAYERS,
        1,
        1.3F);
  }

  @Override
  public void appendHoverText(
      ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
    tooltip.add(Component.translatable("item.evasion.revealing_powder.tooltip", RADIUS));
  }
}
