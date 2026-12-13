package io.github.alittlemorecraft.smoke_screens.client;

import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

public final class SlipstepHandPose {
  private SlipstepHandPose() {}

  public static @Nullable Matrix4f transform(
      Player player, InteractionHand hand, float partialTick) {
    if (!SlipstepPresentation.usedHand(player, hand)) return null;
    float effort = SlipstepPresentation.effort(player, partialTick);
    if (effort <= 0) return null;
    return new Matrix4f()
        .translation(0, -0.14F * effort, 0.19F * effort)
        .rotateX(19 * Mth.DEG_TO_RAD * effort);
  }
}
