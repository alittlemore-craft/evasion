package io.github.alittlemorecraft.smoke_screens;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

final class RevealingDevice extends BaseEntityBlock {
  private static final String NAME = "revealing_device";
  private static final String TEXT = "block.evasion.revealing_device.";
  private static final int RADIUS = 6;
  private static final int WINDOW = 200;
  private static final int CAPACITY = 16;
  private static final VoxelShape SHAPE = box(1, 0, 1, 15, 16, 15);
  private static final MapCodec<RevealingDevice> CODEC = simpleCodec(RevealingDevice::new);
  private static final DeferredRegister.Blocks BLOCKS =
      DeferredRegister.createBlocks(SmokeScreensMod.ID);
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems(SmokeScreensMod.ID);
  private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SmokeScreensMod.ID);
  private static final DeferredBlock<RevealingDevice> BLOCK =
      BLOCKS.registerBlock(
          NAME, RevealingDevice::new, Properties.of().strength(2.5F).noOcclusion());
  static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
  private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Detector>> TYPE =
      ENTITIES.register(
          NAME, () -> BlockEntityType.Builder.of(Detector::new, BLOCK.get()).build(null));

  static void register(IEventBus bus) {
    BLOCKS.register(bus);
    ITEMS.register(bus);
    ENTITIES.register(bus);
  }

  private RevealingDevice(Properties properties) {
    super(properties);
  }

  @Override
  protected MapCodec<RevealingDevice> codec() {
    return CODEC;
  }

  @Override
  protected RenderShape getRenderShape(BlockState state) {
    return RenderShape.MODEL;
  }

  @Override
  protected VoxelShape getShape(
      BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    return SHAPE;
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
    return new Detector(pos, state);
  }

  @Override
  public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
      Level level, BlockState state, BlockEntityType<T> type) {
    return level.isClientSide ? null : createTickerHelper(type, TYPE.get(), Detector::tick);
  }

  @Override
  public void appendHoverText(
      ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
    lines.add(Component.translatable(TEXT + "supply", WINDOW / 20));
    lines.add(Component.translatable(TEXT + "range", RADIUS));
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
    if (!stack.is(EvasionTools.POWDER.get())) {
      return player.getOffhandItem().is(EvasionTools.POWDER.get())
          ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
          : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    if (!level.isClientSide && level.getBlockEntity(pos) instanceof Detector detector) {
      if (detector.powder < CAPACITY) {
        detector.powder++;
        stack.consume(1, player);
        detector.setChanged();
      }
      detector.inspect(player);
    }
    return ItemInteractionResult.sidedSuccess(level.isClientSide);
  }

  @Override
  protected InteractionResult useWithoutItem(
      BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    if (!level.isClientSide && level.getBlockEntity(pos) instanceof Detector detector)
      detector.inspect(player);
    return InteractionResult.sidedSuccess(level.isClientSide);
  }

  @Override
  protected void onRemove(
      BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
    if (!newState.is(this)
        && !level.isClientSide
        && level.getBlockEntity(pos) instanceof Detector detector
        && detector.powder > 0) {
      popResource(level, pos, EvasionTools.POWDER.toStack(detector.powder));
    }
    super.onRemove(state, level, pos, newState, moved);
  }

  private static final class Detector extends BlockEntity implements Clearable {
    private int powder;
    private long activeUntil;

    private Detector(BlockPos pos, BlockState state) {
      super(TYPE.get(), pos, state);
    }

    // Sable saves the contents before clearing the source block during ship assembly.
    @Override
    public void clearContent() {
      powder = 0;
    }

    private void inspect(Player player) {
      long remaining = activeUntil - player.level().getGameTime();
      String state = remaining > 0 ? "active" : powder > 0 ? "ready" : "empty";
      player.displayClientMessage(
          Component.translatable(TEXT + state, powder, CAPACITY, RADIUS, (remaining + 19) / 20),
          true);
    }

    private static void tick(Level level, BlockPos pos, BlockState state, Detector detector) {
      if (!(level instanceof ServerLevel server)) return;
      long now = server.getGameTime();
      if (detector.powder == 0 && now >= detector.activeUntil) return;
      Vec3 center = SmokeCoordinates.atBlock(level, pos, Vec3.atCenterOf(pos));
      for (var player : server.players()) {
        if (player.isSpectator()
            || !player.isAlive()
            || player.getBoundingBox().distanceToSqr(center) > RADIUS * RADIUS) continue;
        if (!RevealingPowder.dispel(player) || now < detector.activeUntil) continue;
        detector.powder--;
        detector.activeUntil = now + WINDOW;
        detector.setChanged();
        server.playSound(
            null,
            center.x,
            center.y,
            center.z,
            SoundEvents.AMETHYST_BLOCK_BREAK,
            SoundSource.BLOCKS,
            1,
            1.3F);
      }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.saveAdditional(tag, registries);
      tag.putInt("Powder", powder);
      tag.putLong("ActiveUntil", activeUntil);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.loadAdditional(tag, registries);
      powder = Mth.clamp(tag.getInt("Powder"), 0, CAPACITY);
      activeUntil = tag.getLong("ActiveUntil");
    }
  }
}
