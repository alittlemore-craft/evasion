package io.github.alittlemorecraft.smoke_screens;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import io.github.alittlemorecraft.smoke_screens.SmokeGenerator.ChamberData;
import io.github.alittlemorecraft.smoke_screens.SmokeGenerator.FluidChamber;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

final class GeneratorSmokeSettings extends ScrollValueBehaviour {
  private static final String TEXT = "block.smoke_screens.generator.settings.";
  private static final int DISTANCE_ROW = 0;
  static final int RADIUS_ROW = 1;
  private final FluidChamber generator;

  <T extends SmartBlockEntity & FluidChamber> GeneratorSmokeSettings(T generator) {
    super(Component.translatable(TEXT + "label"), generator, new TopControl());
    this.generator = generator;
  }

  @Override
  public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
    ChamberData data = generator.data();
    return new ValueSettingsBoard(
        Component.translatable(
            TEXT + "current",
            blocks(data.blockTenths(false, data.distanceStep())),
            blocks(data.blockTenths(true, data.radiusStep()))),
        SmokeGenerator.SETTING_STEPS,
        2,
        List.of(Component.translatable(TEXT + "distance"), Component.translatable(TEXT + "radius")),
        new GeneratorSettingsFormatter(
            data.distanceStep(),
            data.radiusStep(),
            setting -> blocks(data.blockTenths(setting.row() == RADIUS_ROW, setting.value()))));
  }

  @Override
  public ValueSettings getValueSettings() {
    return new ValueSettings(DISTANCE_ROW, generator.data().distanceStep());
  }

  @Override
  public void setValueSettings(Player player, ValueSettings setting, boolean ctrlDown) {
    if ((setting.row() == DISTANCE_ROW || setting.row() == RADIUS_ROW)
        && generator.data().setSettings(setting.row() == RADIUS_ROW, setting.value())) {
      blockEntity.notifyUpdate();
      playFeedbackSound(this);
    }
  }

  @Override
  public String formatValue() {
    ChamberData data = generator.data();
    return blocks(data.blockTenths(false, data.distanceStep())).getString();
  }

  @Override
  public boolean bypassesInput(ItemStack stack) {
    return SmokeGenerator.isMediumBottle(stack) || stack.is(Tags.Items.TOOLS_WRENCH);
  }

  @Override
  public boolean mayInteract(Player player) {
    return !SmokeGenerator.isMediumBottle(player.getOffhandItem());
  }

  @Override
  public void onShortInteract(
      Player player, InteractionHand hand, Direction side, BlockHitResult hit) {
    SmokeGenerator.inspect(getWorld(), getPos(), player);
  }

  private static MutableComponent blocks(int tenths) {
    return tenths % 10 == 0
        ? Component.translatable(TEXT + "whole_blocks", tenths / 10)
        : Component.translatable(TEXT + "fractional_blocks", tenths / 10, tenths % 10);
  }

  private static final class TopControl extends ValueBoxTransform.Sided {
    @Override
    protected Vec3 getSouthLocation() {
      // Sided places the control just above the center plate on the selected casing face.
      return new Vec3(0.5, 0.5, 15.8 / 16.0);
    }

    @Override
    protected boolean isSideActive(BlockState state, Direction side) {
      Direction plate =
          switch (state.getValue(SmokeGenerator.FACING)) {
            case UP -> Direction.SOUTH;
            case DOWN -> Direction.NORTH;
            default -> Direction.UP;
          };
      return side == plate;
    }
  }
}
