package io.github.alittlemorecraft.smoke_screens.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.alittlemorecraft.smoke_screens.client.SlipstepHandPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class SlipstepHandMixin {
  @Inject(
      method = "renderArmWithItem",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
              shift = At.Shift.AFTER))
  private void smokeScreens$drawPhial(
      AbstractClientPlayer player,
      float partialTick,
      float pitch,
      InteractionHand hand,
      float swing,
      ItemStack stack,
      float equip,
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      CallbackInfo callback) {
    var motion = SlipstepHandPose.transform(player, hand, partialTick);
    if (motion != null) pose.mulPose(motion);
  }
}
