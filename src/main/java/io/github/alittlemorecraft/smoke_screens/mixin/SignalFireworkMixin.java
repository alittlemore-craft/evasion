package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.EvasionTools;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireworkRocketEntity.class)
abstract class SignalFireworkMixin {
  @Inject(method = "explode", at = @At("HEAD"))
  private void smokeScreens$sendSignal(CallbackInfo info) {
    EvasionTools.onRocketBurst((FireworkRocketEntity) (Object) this);
  }
}
