package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.client.BlinkGesture;
import io.github.alittlemorecraft.smoke_screens.client.SlipstepPresentation;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class SlipstepPlayerModelMixin {
  @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
  private void smokeScreens$dashPose(
      LivingEntity entity,
      float limbSwing,
      float limbAmount,
      float age,
      float yaw,
      float pitch,
      CallbackInfo callback) {
    if (!(entity instanceof Player player)) return;
    BlinkGesture.pose(player, (PlayerModel<?>) (Object) this, yaw, pitch);
    float effort = SlipstepPresentation.effort(player, age - player.tickCount);
    if (effort <= 0) return;
    var model = (PlayerModel<?>) (Object) this;
    float lean = SlipstepPresentation.direction(player) * effort;
    model.body.xRot += 0.38F * lean;
    model.head.xRot -= 0.14F * lean;
    model.leftLeg.xRot = model.leftLeg.xRot * (1 - effort) - 0.42F * lean;
    model.rightLeg.xRot = model.rightLeg.xRot * (1 - effort) + 0.34F * lean;
    HumanoidArm usedSide =
        SlipstepPresentation.usedHand(player, InteractionHand.MAIN_HAND)
            ? player.getMainArm()
            : player.getMainArm().getOpposite();
    var arm = usedSide == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
    arm.xRot -= 0.52F * effort;
    model.jacket.copyFrom(model.body);
    model.hat.copyFrom(model.head);
    model.leftPants.copyFrom(model.leftLeg);
    model.rightPants.copyFrom(model.rightLeg);
    model.leftSleeve.copyFrom(model.leftArm);
    model.rightSleeve.copyFrom(model.rightArm);
  }
}
