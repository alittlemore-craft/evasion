package io.github.alittlemorecraft.smoke_screens.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.alittlemorecraft.smoke_screens.client.BlinkGesture;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class BlinkItemLayerMixin {
  @Inject(
      method =
          "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
      at = @At("HEAD"))
  private void smokeScreens$hand(
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      LivingEntity entity,
      float swing,
      float amount,
      float delta,
      float age,
      float yaw,
      float pitch,
      CallbackInfo callback) {
    if (entity instanceof Player player
        && ((ItemInHandLayer<?, ?>) (Object) this).getParentModel() instanceof PlayerModel<?> model)
      BlinkGesture.capture(player, model, pose);
  }

  @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
  private void smokeScreens$stow(
      LivingEntity entity,
      ItemStack item,
      ItemDisplayContext context,
      HumanoidArm arm,
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      CallbackInfo callback) {
    if (entity instanceof Player player && BlinkGesture.stowed(player, arm)) callback.cancel();
  }
}
