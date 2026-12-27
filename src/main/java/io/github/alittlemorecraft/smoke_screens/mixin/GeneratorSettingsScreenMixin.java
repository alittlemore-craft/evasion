package io.github.alittlemorecraft.smoke_screens.mixin;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(
    targets = "com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen",
    remap = false)
public interface GeneratorSettingsScreenMixin {
  @Accessor("board")
  ValueSettingsBoard evasion$getBoard();
}
