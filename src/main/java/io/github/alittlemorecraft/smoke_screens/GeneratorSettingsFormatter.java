package io.github.alittlemorecraft.smoke_screens;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import java.util.function.Function;
import net.minecraft.network.chat.MutableComponent;

public final class GeneratorSettingsFormatter extends ValueSettingsFormatter {
  private final int distanceStep;
  private final int radiusStep;

  GeneratorSettingsFormatter(
      int distanceStep, int radiusStep, Function<ValueSettings, MutableComponent> formatter) {
    super(formatter);
    this.distanceStep = distanceStep;
    this.radiusStep = radiusStep;
  }

  public ValueSettings savedSetting(int row) {
    return new ValueSettings(
        row, row == GeneratorSmokeSettings.RADIUS_ROW ? radiusStep : distanceStep);
  }
}
