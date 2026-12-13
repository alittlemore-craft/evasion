package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import io.github.alittlemorecraft.smoke_screens.SmokeCoordinates;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
    targets = "rbasamoyai.createbigcannons.munitions.big_cannon.smoke_shell.SmokeEmitterEntity",
    remap = false)
abstract class SmokeCannonEmitterMixin {
  @Shadow protected int duration;
  @Shadow protected int age;

  @Shadow
  public abstract float getSizeX();

  @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
  private void evasion$restoreRemainingTime(CompoundTag data, CallbackInfo callback) {
    // CBC writes Age but does not restore it in 5.11.7.
    age = Math.max(0, data.getInt("Age"));
  }

  @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
  private void evasion$replaceEmitter(CallbackInfo callback) {
    Entity emitter = (Entity) (Object) this;
    if (emitter.level() instanceof ServerLevel level) {
      float width = getSizeX();
      if (duration > age && Float.isFinite(width) && width > 0) {
        SmokeArrows.createCloud(
            level,
            SmokeCoordinates.world(level, emitter.position()),
            Math.min(width * 0.5F, 32.0F),
            duration - age);
      }
      emitter.discard();
    }
    callback.cancel();
  }
}
