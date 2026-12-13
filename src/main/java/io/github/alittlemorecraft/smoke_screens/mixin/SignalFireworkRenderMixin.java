package io.github.alittlemorecraft.smoke_screens.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.alittlemorecraft.smoke_screens.client.SmokeProjectileRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.FireworkEntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireworkEntityRenderer.class)
abstract class SignalFireworkRenderMixin extends EntityRenderer<FireworkRocketEntity> {
  @Shadow @Final private ItemRenderer itemRenderer;

  protected SignalFireworkRenderMixin(EntityRendererProvider.Context context) {
    super(context);
  }

  @Inject(
      method =
          "render(Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
      at = @At("HEAD"),
      cancellable = true)
  private void smokeScreens$renderSignal(
      FireworkRocketEntity rocket,
      float yaw,
      float partialTick,
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      CallbackInfo info) {
    if (SmokeProjectileRenderer.renderSignal(rocket, itemRenderer, pose, buffers, light)) {
      super.render(rocket, yaw, partialTick, pose, buffers, light);
      info.cancel();
    }
  }
}
