package io.github.alittlemorecraft.smoke_screens;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import java.util.function.Function;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class GeneratorSettingsFormatter extends ValueSettingsFormatter {
  private final BlockEntity target;

  GeneratorSettingsFormatter(
      BlockEntity target, Function<ValueSettings, MutableComponent> formatter) {
    super(formatter);
    this.target = target;
  }

  public BlockEntity target() {
    return target;
  }
}
