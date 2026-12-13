package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.SlipstepMotion;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class SlipstepPlayerInputMixin {
  @Shadow public ServerPlayer player;

  @ModifyVariable(method = "handleMovePlayer", at = @At("HEAD"), argsOnly = true)
  private ServerboundMovePlayerPacket smokeScreens$keepLook(ServerboundMovePlayerPacket packet) {
    if (!SlipstepMotion.controlsPosition(player)) return packet;
    return new ServerboundMovePlayerPacket.Rot(
        packet.getYRot(player.getYRot()), packet.getXRot(player.getXRot()), player.onGround());
  }
}
