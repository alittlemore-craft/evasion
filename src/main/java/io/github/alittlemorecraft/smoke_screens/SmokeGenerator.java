package io.github.alittlemorecraft.smoke_screens;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStackSimple;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

final class SmokeGenerator extends BaseEntityBlock {
  private static final String ID = SmokeScreensMod.ID;
  private static final int BOTTLE_VOLUME = 250;
  private static final int BASIC_CAPACITY = 1000;
  private static final int ADVANCED_CAPACITY = 8000;
  private static final int BASIC_COST = 5;
  private static final int ADVANCED_COST = 10;
  private static final int EMISSION_INTERVAL = 8;
  private static final int BASIC_SMOKE_TICKS = 30 * 20;
  private static final int ADVANCED_SMOKE_TICKS = 60 * 20;
  static final int EXHAUST_VECTOR_SCALE = 12;
  static final DirectionProperty FACING = BlockStateProperties.FACING;
  private static final MapCodec<SmokeGenerator> CODEC = simpleCodec(SmokeGenerator::new);

  private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
  private static final DeferredRegister.DataComponents COMPONENTS =
      DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
  private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
      DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
  private static final DeferredRegister<FluidType> FLUID_TYPES =
      DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ID);
  private static final DeferredRegister<Fluid> FLUIDS =
      DeferredRegister.create(Registries.FLUID, ID);
  private static final DeferredRegister<ParticleType<?>> PARTICLES =
      DeferredRegister.create(Registries.PARTICLE_TYPE, ID);
  static final DeferredHolder<ParticleType<?>, ParticleType<ExhaustPuff>> EXHAUST_PUFF =
      PARTICLES.register(
          "generator_exhaust",
          () ->
              new ParticleType<ExhaustPuff>(false) {
                @Override
                public MapCodec<ExhaustPuff> codec() {
                  return ExhaustPuff.CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, ExhaustPuff> streamCodec() {
                  return ExhaustPuff.STREAM_CODEC;
                }
              });

  private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
      DeferredRegister.create(Registries.RECIPE_SERIALIZER, ID);
  private static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapedRecipe>>
      UPGRADE_RECIPE =
          RECIPES.register(
              "smoke_generator_upgrade",
              () ->
                  new ShapedRecipe.Serializer() {
                    @Override
                    public MapCodec<ShapedRecipe> codec() {
                      return super.codec().xmap(UpgradeRecipe::new, Function.identity());
                    }

                    @Override
                    public StreamCodec<RegistryFriendlyByteBuf, ShapedRecipe> streamCodec() {
                      return super.streamCodec().map(UpgradeRecipe::new, Function.identity());
                    }
                  });

  static final DeferredHolder<FluidType, FluidType> MEDIUM_TYPE =
      FLUID_TYPES.register("smoke_medium", () -> new FluidType(FluidType.Properties.create()));
  private static final DeferredHolder<Fluid, Fluid> MEDIUM =
      FLUIDS.register("smoke_medium", () -> new BaseFlowingFluid.Source(fluidProperties()));
  private static final DeferredHolder<Fluid, Fluid> FLOWING_MEDIUM =
      FLUIDS.register(
          "flowing_smoke_medium", () -> new BaseFlowingFluid.Flowing(fluidProperties()));
  static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>>
      CONTENTS =
          COMPONENTS.registerComponentType(
              "smoke_medium",
              builder ->
                  builder
                      .persistent(SimpleFluidContent.CODEC)
                      .networkSynchronized(SimpleFluidContent.STREAM_CODEC));
  static final DeferredItem<Item> BOTTLE = ITEMS.registerItem("smoke_medium", MediumBottle::new);

  private static final DeferredHolder<Block, Block> BASIC =
      BLOCKS.registerBlock(
          "smoke_generator",
          SmokeGenerator::createBlock,
          Properties.of().strength(3.5F).noOcclusion());
  private static final DeferredHolder<Block, Block> ADVANCED =
      BLOCKS.registerBlock(
          "advanced_smoke_generator",
          SmokeGenerator::createBlock,
          Properties.of().strength(3.5F).noOcclusion());
  static final DeferredItem<BlockItem> BASIC_ITEM =
      ITEMS.registerItem(
          "smoke_generator", properties -> new GeneratorItem(BASIC.get(), properties));
  static final DeferredItem<BlockItem> ADVANCED_ITEM =
      ITEMS.registerItem(
          "advanced_smoke_generator", properties -> new GeneratorItem(ADVANCED.get(), properties));

  private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> CHAMBER =
      BLOCK_ENTITIES.register(
          "smoke_generator",
          () ->
              BlockEntityType.Builder.of(SmokeGenerator::createChamber, BASIC.get(), ADVANCED.get())
                  .build(null));

  private SmokeGenerator(Properties properties) {
    super(properties);
    registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
  }

  // Keep Create-dependent constructors behind a bridge with Minecraft-only signatures.
  private static Block createBlock(Properties properties) {
    return ModList.get().isLoaded("create")
        ? KineticSmokeGenerator.Factory.createBlock(properties)
        : new SmokeGenerator(properties);
  }

  private static BlockEntity createChamber(BlockPos pos, BlockState state) {
    return ModList.get().isLoaded("create")
        ? KineticSmokeGenerator.Factory.createChamber(pos, state)
        : new InertChamber(pos, state);
  }

  static BlockEntityType<?> chamberType() {
    return CHAMBER.get();
  }

  static boolean isAdvanced(BlockState state) {
    return state.is(ADVANCED.get());
  }

  private static int capacity(boolean advanced) {
    return advanced ? ADVANCED_CAPACITY : BASIC_CAPACITY;
  }

  static void register(IEventBus modBus) {
    LegacyIds.register(
        modBus, BLOCKS, ITEMS, COMPONENTS, BLOCK_ENTITIES, FLUID_TYPES, FLUIDS, PARTICLES, RECIPES);
    modBus.addListener(SmokeGenerator::registerCapabilities);
    modBus.addListener(GeneratorEdit::register);
  }

  static void creativeItems(Consumer<ItemStack> output) {
    output.accept(new ItemStack(BOTTLE.get()));
    output.accept(new ItemStack(BASIC_ITEM.get()));
    output.accept(new ItemStack(ADVANCED_ITEM.get()));
  }

  private static BaseFlowingFluid.Properties fluidProperties() {
    // There is no liquid block. The medium is stored and transported in containers.
    return new BaseFlowingFluid.Properties(MEDIUM_TYPE, MEDIUM, FLOWING_MEDIUM);
  }

  private static void registerCapabilities(RegisterCapabilitiesEvent event) {
    event.registerBlockEntity(
        Capabilities.FluidHandler.BLOCK,
        CHAMBER.get(),
        (blockEntity, side) -> {
          Direction exhaust = blockEntity.getBlockState().getValue(FACING);
          if (side == exhaust || side == exhaust.getOpposite()) return null;
          return blockEntity instanceof FluidChamber chamber ? chamber.data().tank : null;
        });
    event.registerItem(
        Capabilities.FluidHandler.ITEM,
        (stack, context) ->
            new FluidHandlerItemStackSimple(CONTENTS, stack, BOTTLE_VOLUME) {
              @Override
              public FluidStack getFluid() {
                return container.is(BOTTLE.get())
                    ? new FluidStack(MEDIUM.get(), BOTTLE_VOLUME)
                    : FluidStack.EMPTY;
              }

              @Override
              protected void setContainerToEmpty() {
                container = new ItemStack(Items.GLASS_BOTTLE);
              }

              @Override
              public boolean canFillFluidType(FluidStack fluid) {
                return false;
              }
            },
        BOTTLE.get());
  }

  @Override
  protected MapCodec<SmokeGenerator> codec() {
    return CODEC;
  }

  @Override
  protected RenderShape getRenderShape(BlockState state) {
    return RenderShape.MODEL;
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
  protected void onPlace(
      BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
    super.onPlace(state, level, pos, oldState, moved);
    invalidateRotatedPorts(level, pos, state, oldState);
  }

  static void invalidateRotatedPorts(
      Level level, BlockPos pos, BlockState state, BlockState oldState) {
    if (oldState.is(state.getBlock()) && oldState.getValue(FACING) != state.getValue(FACING)) {
      level.invalidateCapabilities(pos);
    }
  }

  @Override
  protected BlockState mirror(BlockState state, Mirror mirror) {
    return rotate(state, mirror.getRotation(state.getValue(FACING)));
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
    return new InertChamber(pos, state);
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
    return fillFromBottle(stack, level, pos, player, hand);
  }

  @Override
  protected InteractionResult useWithoutItem(
      BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    return inspect(level, pos, player);
  }

  static ItemInteractionResult fillFromBottle(
      ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand) {
    if (!isMediumBottle(stack) || !(level.getBlockEntity(pos) instanceof FluidChamber chamber)) {
      return stack.isEmpty() && !isMediumBottle(player.getOffhandItem())
          ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
          : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }
    if (!level.isClientSide
        && !FluidUtil.interactWithFluidHandler(player, hand, chamber.data().tank)) {
      showLevel(player, chamber.data());
    }
    return ItemInteractionResult.sidedSuccess(level.isClientSide);
  }

  static boolean isMediumBottle(ItemStack stack) {
    return stack.is(BOTTLE.get());
  }

  static InteractionResult inspect(Level level, BlockPos pos, Player player) {
    if (level.getBlockEntity(pos) instanceof FluidChamber chamber) {
      if (!level.isClientSide) showLevel(player, chamber.data());
      return InteractionResult.sidedSuccess(level.isClientSide);
    }
    return InteractionResult.PASS;
  }

  private static void showLevel(Player player, ChamberData chamber) {
    player.displayClientMessage(
        Component.translatable(
            "block.evasion.generator.level",
            chamber.tank.getFluidAmount(),
            chamber.tank.getCapacity()),
        true);
  }

  private static final class UpgradeRecipe extends ShapedRecipe {
    private UpgradeRecipe(ShapedRecipe recipe) {
      super(
          recipe.getGroup(),
          recipe.category(),
          recipe.pattern,
          recipe.getResultItem(RegistryAccess.EMPTY),
          recipe.showNotification());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
      return UPGRADE_RECIPE.get();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
      ItemStack result = super.assemble(input, registries);
      for (ItemStack ingredient : input.items()) {
        if (!ingredient.is(BASIC_ITEM.get())) continue;
        var fuel = ingredient.get(CONTENTS.get());
        if (fuel != null) result.set(CONTENTS.get(), fuel);
        break;
      }
      return result;
    }
  }

  private static final class MediumBottle extends Item {
    private MediumBottle(Item.Properties properties) {
      super(properties);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(Component.translatable("item.evasion.smoke_medium.tip", BOTTLE_VOLUME));
    }
  }

  private static final class GeneratorItem extends BlockItem {
    private GeneratorItem(Block block, Item.Properties properties) {
      super(block, properties);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      super.appendHoverText(stack, context, tooltip, flag);
      boolean advanced = getBlock() == ADVANCED.get();
      int cost = advanced ? ADVANCED_COST : BASIC_COST;
      tooltip.add(
          Component.translatable(
              "block.evasion.generator.tip", cost * (80 / EMISSION_INTERVAL), 4));
      tooltip.add(
          Component.translatable(
              "block.evasion.generator.mode_tip",
              capacity(advanced) / 2,
              GeneratorSettings.BURST_INTERVAL / 20));
      var fuel = stack.get(CONTENTS.get());
      if (fuel != null && !fuel.isEmpty()) {
        tooltip.add(
            Component.translatable(
                "block.evasion.generator.level", fuel.getAmount(), capacity(advanced)));
      }
    }
  }

  interface FluidChamber {
    ChamberData data();

    default boolean applySettings(GeneratorSettings settings, boolean confirmBurst) {
      return false;
    }
  }

  static final class ChamberData {
    private final FluidTank tank;
    private final boolean advanced;
    private GeneratorSettings settings = GeneratorSettings.DEFAULT;
    // Never persist this token. Replacing a block or changing its settings invalidates open drafts.
    private UUID revision = UUID.randomUUID();
    private long nextBurst;
    private long nextPuff;
    private long trailId;
    private long lastCloud;

    ChamberData(BlockState state, Runnable markChanged) {
      advanced = isAdvanced(state);
      tank =
          new FluidTank(capacity(advanced), stack -> stack.getFluid() == MEDIUM.get()) {
            @Override
            protected void onContentsChanged() {
              markChanged.run();
            }
          };
    }

    GeneratorSettings settings() {
      return settings;
    }

    UUID revision() {
      return revision;
    }

    boolean advanced() {
      return advanced;
    }

    int burstCost() {
      return tank.getCapacity() / 2;
    }

    boolean supplied() {
      return tank.getFluidAmount() >= burstCost();
    }

    long cooldown(long now) {
      return Math.max(0, nextBurst - now);
    }

    boolean setSettings(GeneratorSettings value) {
      if (settings.equals(value)) return false;
      settings = value;
      revision = UUID.randomUUID();
      lastCloud = 0;
      return true;
    }

    void emitWhenReady(ServerLevel server, BlockPos pos, BlockState state) {
      long now = server.getGameTime();
      boolean emergency = settings.emergency();
      if (now < (emergency ? nextBurst : nextPuff)) return;
      int cost = emergency ? burstCost() : advanced ? ADVANCED_COST : BASIC_COST;
      if (tank.getFluidAmount() < cost) return;
      var facing = state.getValue(FACING);
      var exhaust =
          SmokeCoordinates.generatorExhaust(server, pos, facing, settings.distanceTenths() / 10.0);
      if (exhaust == null) return;
      float radius = settings.radiusTenths(advanced) / 10F;
      if (emergency) {
        nextBurst = now + GeneratorSettings.BURST_INTERVAL;
        tank.drain(cost, FluidAction.EXECUTE);
        SmokeArrows.createCloud(
            server, exhaust.center(), radius, SmokeLoad.LARGE_SHORT.seconds() * 20);
        return;
      }
      if (trailId == 0 || now > nextPuff) {
        trailId = SmokeArrows.startTrail();
        lastCloud = 0;
      }
      nextPuff = now + EMISSION_INTERVAL;
      tank.drain(cost, FluidAction.EXECUTE);
      lastCloud =
          SmokeArrows.emitExhaust(
              server,
              exhaust,
              radius,
              advanced ? ADVANCED_SMOKE_TICKS : BASIC_SMOKE_TICKS,
              trailId,
              lastCloud);
      var nozzle = exhaust.nozzle();
      var movement = exhaust.center().subtract(nozzle);
      server.sendParticles(
          new ExhaustPuff(pos.immutable(), facing),
          nozzle.x,
          nozzle.y,
          nozzle.z,
          0,
          movement.x,
          movement.y,
          movement.z,
          1.0 / EXHAUST_VECTOR_SCALE);
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
      tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
      tag.putLong("NextPuff", nextPuff);
      tag.putLong("NextBurst", nextBurst);
      tag.putBoolean("Emergency", settings.emergency());
      tag.putInt("ExhaustDistanceStep", settings.distance());
      tag.putInt("SmokeRadiusStep", settings.radius());
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
      tank.readFromNBT(registries, tag.getCompound("Tank"));
      nextPuff = tag.getLong("NextPuff");
      nextBurst = tag.getLong("NextBurst");
      settings =
          new GeneratorSettings(
              savedStep(tag, "ExhaustDistanceStep", GeneratorSettings.DEFAULT.distance()),
              savedStep(tag, "SmokeRadiusStep", GeneratorSettings.DEFAULT.radius()),
              tag.getBoolean("Emergency"));
    }

    void readRevision(CompoundTag tag) {
      if (tag.hasUUID("SettingsRevision")) revision = tag.getUUID("SettingsRevision");
    }

    private static int savedStep(CompoundTag tag, String key, int defaultStep) {
      return tag.contains(key, Tag.TAG_INT)
          ? Mth.clamp(tag.getInt(key), 0, GeneratorSettings.STEPS)
          : defaultStep;
    }

    void collectContents(DataComponentMap.Builder components) {
      if (!tank.isEmpty()) {
        components.set(CONTENTS.get(), SimpleFluidContent.copyOf(tank.getFluid()));
      }
    }

    void restoreContents(SimpleFluidContent contents) {
      tank.setFluid(FluidStack.EMPTY);
      tank.fill(contents.copy(), FluidAction.EXECUTE);
    }
  }

  private static final class InertChamber extends BlockEntity implements FluidChamber {
    private final ChamberData data;

    private InertChamber(BlockPos pos, BlockState state) {
      super(chamberType(), pos, state);
      data = new ChamberData(state, this::setChanged);
    }

    @Override
    public ChamberData data() {
      return data;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.saveAdditional(tag, registries);
      data.save(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.loadAdditional(tag, registries);
      data.load(tag, registries);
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
