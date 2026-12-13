package io.github.alittlemorecraft.smoke_screens.mixin;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import io.github.alittlemorecraft.smoke_screens.GeneratorSettingsFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
    targets = "com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen",
    remap = false)
abstract class GeneratorSettingsScreenMixin {
  @Shadow private ValueSettingsBoard board;
  @Shadow private ValueSettings lastHovered;
  @Shadow private int milestoneSize;

  @Shadow
  public abstract Vec2 getCoordinateOfValue(int row, int value);

  @Inject(method = "init", at = @At("HEAD"))
  private void smokeScreens$spaceOutGeneratorValues(CallbackInfo callback) {
    if (!(board.formatter() instanceof GeneratorSettingsFormatter)) return;

    var font = Minecraft.getInstance().font;
    int labelWidth = board.rows().stream().mapToInt(font::width).max().orElse(0);
    int screenWidth = ((Screen) (Object) this).width;
    // Create adds this width to each milestone in both the track layout and hit testing.
    int milestones = board.maxValue() / board.milestoneInterval() + 1;
    int width = (screenWidth - labelWidth - 64) / milestones;
    milestoneSize = Mth.clamp(width - width % 2, 4, 60);
  }

  @Inject(method = "renderWindow", at = @At("TAIL"))
  private void smokeScreens$showSavedSetting(
      GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo callback) {
    if (!(board.formatter() instanceof GeneratorSettingsFormatter formatter)) return;

    ValueSettings saved = formatter.savedSetting(1 - lastHovered.row());
    Vec2 point = getCoordinateOfValue(saved.row(), saved.value());
    var font = Minecraft.getInstance().font;
    var label = formatter.format(saved);
    int textWidth = font.width(label);
    int textX = (int) point.x - textWidth / 2;
    int rowY = (int) point.y;
    // Fit within the row so the badges stay distinct even when their values line up.
    graphics.fill(textX - 3, rowY - 4, textX + textWidth + 3, rowY + 4, 0xFF816346);
    graphics.drawString(font, label, textX, rowY - 4, 0xFFF7E2C5, false);
  }
}
