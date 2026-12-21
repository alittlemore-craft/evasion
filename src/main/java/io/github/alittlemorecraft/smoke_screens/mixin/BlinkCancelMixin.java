package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.BlinkPhial;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class BlinkCancelMixin {
  @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
  private void smokeScreens$cancelAim(
      long window, int key, int scanCode, int action, int modifiers, CallbackInfo callback) {
    if (key != GLFW.GLFW_KEY_ESCAPE || action != GLFW.GLFW_PRESS) return;
    var game = Minecraft.getInstance();
    var player = game.player;
    if (window != game.getWindow().getWindow()
        || game.screen != null
        || player == null
        || !(player.getUseItem().getItem() instanceof BlinkPhial)) return;
    PacketDistributor.sendToServer(new BlinkPhial.Cancel());
    game.options.keyUse.setDown(false);
    player.stopUsingItem();
    callback.cancel();
  }
}
