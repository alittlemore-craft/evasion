package io.github.alittlemorecraft.smoke_screens;

import static io.github.alittlemorecraft.smoke_screens.SmokeGenerator.CONTENTS;
import static io.github.alittlemorecraft.smoke_screens.SmokeGenerator.FACING;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.alittlemorecraft.smoke_screens.SmokeGenerator.ChamberData;
import io.github.alittlemorecraft.smoke_screens.SmokeGenerator.FluidChamber;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import org.jetbrains.annotations.Nullable;

final class KineticSmokeGenerator extends KineticBlock implements EntityBlock {
  private static final MapCodec<KineticSmokeGenerator> CODEC =
      simpleCodec(KineticSmokeGenerator::new);

  private KineticSmokeGenerator(Properties properties) {
    super(properties);
    registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
  }

  @Override
  protected MapCodec<KineticSmokeGenerator> codec() {
    return CODEC;
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
    builder.add(FACING);
  }

  @Override
  public BlockState getStateForPlacement(BlockPlaceContext context) {
    return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
  }

  @Override
  protected BlockState rotate(BlockState state, Rotation rotation) {
    return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
  }

  @Override
  public void onPlace(
      BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
    super.onPlace(state, level, pos, oldState, moved);
    SmokeGenerator.invalidateRotatedPorts(level, pos, state, oldState);
  }

  @Override
  protected BlockState mirror(BlockState state, Mirror mirror) {
    return rotate(state, mirror.getRotation(state.getValue(FACING)));
  }

  @Override
  public boolean hasShaftTowards(
      LevelReader level, BlockPos pos, BlockState state, Direction face) {
    return face == state.getValue(FACING).getOpposite();
  }

  @Override
  public Direction.Axis getRotationAxis(BlockState state) {
    return state.getValue(FACING).getAxis();
  }

  @Override
  protected boolean areStatesKineticallyEquivalent(BlockState oldState, BlockState newState) {
    return super.areStatesKineticallyEquivalent(oldState, newState)
        && oldState.getValue(FACING) == newState.getValue(FACING);
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
    return new Chamber(pos, state);
  }

  @Override
  public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
      Level level, BlockState state, BlockEntityType<T> type) {
    return type == SmokeGenerator.chamberType() ? new SmartBlockEntityTicker<>() : null;
  }

  @Override
  protected ItemInteractionResult useItemOn(
      ItemStack stack,
      BlockState state,
      Level level,
      BlockPos pos,
      Player player,
      InteractionHand hand,
      BlockHitResult hit) {
    return SmokeGenerator.fillFromBottle(stack, level, pos, player, hand);
  }

  @Override
  protected InteractionResult useWithoutItem(
      BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    return SmokeGenerator.inspect(level, pos, player);
  }

  static final class Factory {
    static Block createBlock(Properties properties) {
      return new KineticSmokeGenerator(properties);
    }

    static BlockEntity createChamber(BlockPos pos, BlockState state) {
      return new Chamber(pos, state);
    }
  }

  private static final class Chamber extends KineticBlockEntity implements FluidChamber {
    private static final float BASIC_STRESS = 2.0F;
    private static final float ADVANCED_STRESS = 4.0F;

    private final ChamberData data;
    private boolean reportedSupply;

    private Chamber(BlockPos pos, BlockState state) {
      super(SmokeGenerator.chamberType(), pos, state);
      data = new ChamberData(state, this::setChanged);
    }

    @Override
    public ChamberData data() {
      return data;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
      super.addBehaviours(behaviours);
      behaviours.add(new GeneratorSmokeSettings(this));
    }

    @Override
    public float calculateStressApplied() {
      lastStressApplied =
          SmokeGenerator.isAdvanced(getBlockState()) ? ADVANCED_STRESS : BASIC_STRESS;
      return lastStressApplied;
    }

    @Override
    public void tick() {
      super.tick();
      if (level instanceof ServerLevel server) {
        if (getSpeed() != 0) {
          long before = data.cooldown(server.getGameTime());
          data.emitWhenReady(server, getBlockPos(), getBlockState());
          if (before == 0 && data.cooldown(server.getGameTime()) > 0) sendData();
        }
        // Only crossing the half-tank threshold changes the confirmation prompt.
        if (reportedSupply != data.supplied()) {
          reportedSupply = data.supplied();
          sendData();
        }
      }
    }

    @Override
    public boolean applySettings(GeneratorSettings settings, boolean confirmBurst) {
      if (!(level instanceof ServerLevel server)) return false;
      boolean fire =
          settings.emergency()
              && getSpeed() != 0
              && data.supplied()
              && data.cooldown(server.getGameTime()) == 0
              && SmokeCoordinates.generatorExhaust(
                      server,
                      getBlockPos(),
                      getBlockState().getValue(FACING),
                      settings.distanceTenths() / 10.0)
                  != null;
      if (fire != confirmBurst || !data.setSettings(settings)) return false;
      if (fire) data.emitWhenReady(server, getBlockPos(), getBlockState());
      notifyUpdate();
      return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
      super.write(tag, registries, clientPacket);
      data.save(tag, registries);
      if (clientPacket) tag.putUUID("SettingsRevision", data.revision());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
      super.read(tag, registries, clientPacket);
      data.load(tag, registries);
      if (clientPacket) data.readRevision(tag);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
      super.collectImplicitComponents(components);
      data.collectContents(components);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
      super.applyImplicitComponents(input);
      data.restoreContents(input.getOrDefault(CONTENTS.get(), SimpleFluidContent.EMPTY));
    }
  }
}
