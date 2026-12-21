package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.client.BlinkGesture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "punchy.config.PunchyConfig", remap = false)
abstract class BlinkPunchyMixin {
  @Inject(method = "isHandBlacklisted", at = @At("RETURN"), cancellable = true, require = 0)
  private static void smokeScreens$cast(
      Player player, InteractionHand hand, CallbackInfoReturnable<Boolean> callback) {
    if (BlinkGesture.owns(player, hand == null ? InteractionHand.MAIN_HAND : hand))
      callback.setReturnValue(true);
  }
}
