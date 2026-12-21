package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.BlinkPhial;
import io.github.alittlemorecraft.smoke_screens.client.BlinkPreview;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
abstract class BlinkReleaseMixin {
  // Vanilla synchronizes a hotbar change before sending RELEASE_USE_ITEM.
  @Inject(
      method = "releaseUsingItem",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;ensureHasSentCarriedItem()V",
              shift = At.Shift.AFTER))
  private void smokeScreens$confirmPreview(Player player, CallbackInfo callback) {
    var stack = player.getUseItem();
    if (!(stack.getItem() instanceof BlinkPhial phial)
        || player.getItemInHand(player.getUsedItemHand()) != stack) return;
    var target = BlinkPreview.phialTarget(phial.rank());
    if (target != null)
      PacketDistributor.sendToServer(new BlinkPhial.Release(target.point(), target.supported()));
  }
}
