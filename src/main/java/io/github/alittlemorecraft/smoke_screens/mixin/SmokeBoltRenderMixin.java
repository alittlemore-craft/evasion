package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.SmokeCrossbowAmmo;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.Arrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TippableArrowRenderer.class)
abstract class SmokeBoltRenderMixin {
  @Unique
  private static final ResourceLocation smokeScreens$BOLT =
      ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "textures/entity/smoke_bolt.png");

  @Inject(
      method =
          "getTextureLocation(Lnet/minecraft/world/entity/projectile/Arrow;)Lnet/minecraft/resources/ResourceLocation;",
      at = @At("HEAD"),
      cancellable = true)
  private void smokeScreens$smokeBolt(
      Arrow arrow, CallbackInfoReturnable<ResourceLocation> result) {
    if (SmokeCrossbowAmmo.isSmokeBolt(arrow)) result.setReturnValue(smokeScreens$BOLT);
  }
}
