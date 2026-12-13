package io.github.alittlemorecraft.smoke_screens.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.alittlemorecraft.smoke_screens.client.SlipstepHandPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "punchy.client.render.PunchyArmRenderer", remap = false)
abstract class SmokePunchySlipstepMixin {
  @WrapOperation(
      method =
          "applyGeoArmToPlayer(Lnet/minecraft/client/model/geom/ModelPart;"
              + "Lnet/minecraft/client/model/geom/ModelPart;Lorg/joml/Matrix4f;"
              + "Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;F)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lpunchy/client/render/PunchyArmRenderer;cacheArmWorld("
                      + "Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;"
                      + "Lorg/joml/Matrix4f;)V"),
      require = 0)
  private static void smokeScreens$moveArmAndGrip(
      LocalPlayer player,
      HumanoidArm arm,
      Matrix4f armPose,
      Operation<Void> cache,
      ModelPart vanillaArm,
      ModelPart geoArm,
      Matrix4f root,
      LocalPlayer renderPlayer,
      HumanoidArm renderArm,
      float partialTick) {
    var hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    var motion = SlipstepHandPose.transform(player, hand, partialTick);
    if (motion != null) {
      // Punchy flips the render root before applying this shared arm and item-grip transform.
      motion.rotateLocalZ(-Mth.PI).rotateZ(Mth.PI);
      armPose.mulLocal(motion);
    }
    cache.call(player, arm, armPose);
  }
}
