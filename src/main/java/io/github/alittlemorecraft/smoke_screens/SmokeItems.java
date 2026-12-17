package io.github.alittlemorecraft.smoke_screens;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SmokeItems {
  private static final String ID = SmokeScreensMod.ID;
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
  private static final DeferredRegister.DataComponents COMPONENTS =
      DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
  private static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, ID);
  private static final DeferredRegister<SoundEvent> SOUNDS =
      DeferredRegister.create(Registries.SOUND_EVENT, ID);

  private static final DeferredHolder<DataComponentType<?>, DataComponentType<SmokeLoad>> LOAD =
      COMPONENTS.registerComponentType(
          "load",
          builder ->
              builder
                  .persistent(SmokeLoad.CODEC)
                  .networkSynchronized(ByteBufCodecs.fromCodec(SmokeLoad.CODEC)));
  static final DeferredItem<Item> CHARGE = ITEMS.registerItem("smoke_charge", Charge::new);
  static final DeferredItem<Item> BOMB =
      ITEMS.registerItem("smoke_bomb", properties -> new ThrowableSmoke(properties, false));
  static final DeferredItem<Item> CARTRIDGE =
      ITEMS.registerItem("smoke_cartridge", SmokeCartridge::new);
  static final DeferredItem<Item> DISPERSER =
      ITEMS.registerItem("smoke_disperser", properties -> new ThrowableSmoke(properties, true));
  public static final DeferredHolder<EntityType<?>, EntityType<SmokeProjectile>> PROJECTILE =
      ENTITIES.register(
          "thrown_smoke",
          () ->
              EntityType.Builder.<SmokeProjectile>of(SmokeProjectile::new, MobCategory.MISC)
                  .sized(0.25F, 0.25F)
                  .clientTrackingRange(6)
                  .updateInterval(2)
                  .build(ID + ":thrown_smoke"));
  static final DeferredHolder<SoundEvent, SoundEvent> DEPLOY = sound("deploy");
  static final DeferredHolder<SoundEvent, SoundEvent> THIN = sound("thin");
  private static Predicate<ServerPlayer> mayThrowBomb = player -> true;
  private static Component bombHint =
      Component.translatable("item.smoke_screens.smoke_bomb.tooltip");

  private SmokeItems() {}

  static void register(IEventBus modBus) {
    if (ModList.get().isLoaded("createbigcannons")) SmallSmokeRound.register(modBus);
    ITEMS.register(modBus);
    COMPONENTS.register(modBus);
    ENTITIES.register(modBus);
    SOUNDS.register(modBus);
    modBus.addListener(SmokeItems::setupDispenser);
    modBus.addListener(SmokeDye::registerWashing);
  }

  public static void useExternalBombPolicy(Predicate<ServerPlayer> authorization, Component hint) {
    mayThrowBomb = Objects.requireNonNull(authorization);
    bombHint = Objects.requireNonNull(hint);
  }

  public static boolean isDisperser(ItemStack stack) {
    return stack.is(DISPERSER.get());
  }

  static void creativeItems(Consumer<ItemStack> output) {
    output.accept(SmokeArrows.arrowItem().getDefaultInstance());
    output.accept(BOMB.get().getDefaultInstance());
    output.accept(CARTRIDGE.get().getDefaultInstance());
    ItemStack charge = CHARGE.get().getDefaultInstance();
    charge.set(LOAD.get(), SmokeLoad.SMALL_SHORT);
    output.accept(charge);
    output.accept(DISPERSER.get().getDefaultInstance());
    if (ModList.get().isLoaded("createbigcannons")) output.accept(SmallSmokeRound.stack());
    EvasionTools.creativeItems(output);
    SmokeGenerator.creativeItems(output);
  }

  static SmokeLoad load(ItemStack stack) {
    return stack.getOrDefault(LOAD.get(), SmokeLoad.SMALL_SHORT);
  }

  static void appendStats(ItemStack stack, List<Component> tooltip) {
    SmokeLoad load = load(stack);
    tooltip.add(
        Component.translatable("item.smoke_screens.load.tooltip", load.radius(), load.seconds()));
  }

  private static void setupDispenser(FMLCommonSetupEvent event) {
    event.enqueueWork(
        () -> {
          DispenserBlock.registerBehavior(BOMB.get(), new SmokeBombDispenseBehavior());
          DispenserBlock.registerBehavior(CARTRIDGE.get(), new SmokeCartridgeDispenseBehavior());
        });
  }

  private static final class SmokeBombDispenseBehavior extends OptionalDispenseItemBehavior {
    @Override
    protected ItemStack execute(BlockSource source, ItemStack stack) {
      Direction facing = source.state().getValue(DispenserBlock.FACING);
      var position = DispenserBlock.getDispensePosition(source);
      var bomb =
          new SmokeProjectile(
              source.level(), new Vec3(position.x(), position.y(), position.z()), stack);
      bomb.shoot(facing.getStepX(), facing.getStepY(), facing.getStepZ(), 0.85F, 0);
      setSuccess(source.level().addFreshEntity(bomb));
      if (isSuccess()) stack.shrink(1);
      return stack;
    }
  }

  private static final class SmokeCartridgeDispenseBehavior extends OptionalDispenseItemBehavior {
    @Override
    protected ItemStack execute(BlockSource source, ItemStack stack) {
      Direction facing = source.state().getValue(DispenserBlock.FACING);
      var level = source.level();
      Vec3 outlet = Vec3.atCenterOf(source.pos().relative(facing));
      Vec3 center = SmokeCoordinates.clearOutlet(level, source.pos(), outlet);
      setSuccess(center != null);
      if (center != null) {
        SmokeArrows.createCloud(level, center, load(stack));
        stack.shrink(1);
      }
      return stack;
    }
  }

  private static final class SmokeCartridge extends Item {
    private SmokeCartridge(Properties properties) {
      super(properties);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      appendStats(stack, tooltip);
      tooltip.add(Component.translatable("item.smoke_screens.smoke_cartridge.tooltip"));
    }
  }

  private static DeferredHolder<SoundEvent, SoundEvent> sound(String id) {
    return SOUNDS.register(
        id,
        () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ID, id)));
  }

  private static final class Charge extends Item {
    private Charge(Properties properties) {
      super(properties);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      appendStats(stack, tooltip);
      tooltip.add(Component.translatable("item.smoke_screens.smoke_charge.tooltip"));
    }
  }

  private static final class ThrowableSmoke extends Item {
    private final boolean disperses;

    private ThrowableSmoke(Properties properties, boolean disperses) {
      super(properties);
      this.disperses = disperses;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
        Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (player instanceof ServerPlayer serverPlayer) {
        if (!disperses && !mayThrowBomb.test(serverPlayer))
          return InteractionResultHolder.fail(stack);
        var projectile = new SmokeProjectile(level, player, stack);
        projectile.shootFromRotation(
            player, player.getXRot(), player.getYRot(), 0.0F, disperses ? 1.3F : 0.85F, 0.0F);
        if (!level.addFreshEntity(projectile)) return InteractionResultHolder.fail(stack);
        if (!player.hasInfiniteMaterials()) stack.shrink(1);
      }
      return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      if (disperses) {
        tooltip.add(Component.translatable("item.smoke_screens.smoke_disperser.tooltip"));
      } else {
        tooltip.add(bombHint);
        appendStats(stack, tooltip);
      }
    }
  }
}
