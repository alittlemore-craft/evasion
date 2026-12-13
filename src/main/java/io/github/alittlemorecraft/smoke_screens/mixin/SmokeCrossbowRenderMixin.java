package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.SmokeCrossbowAmmo;
import io.github.alittlemorecraft.smoke_screens.client.SmokeCrossbowRendering;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemRenderer.class)
abstract class SmokeCrossbowRenderMixin {
  @Inject(method = "getModel", at = @At("RETURN"), cancellable = true)
  private void smokeScreens$loadedCrossbow(
      ItemStack stack,
      Level level,
      LivingEntity shooter,
      int seed,
      CallbackInfoReturnable<BakedModel> callback) {
    if (SmokeCrossbowAmmo.isLoaded(stack))
      callback.setReturnValue(SmokeCrossbowRendering.flat(callback.getReturnValue()));
  }
}
