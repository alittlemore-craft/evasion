package io.github.alittlemorecraft.smoke_screens;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class EvasionTools {
  private static final String ID = SmokeScreensMod.ID;
  private static final int DEFAULT_SIGNAL_COLOR = 0xffef8843;
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
  private static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, ID);

  private static final DeferredItem<Item> SLIPSTEP =
      ITEMS.registerItem(
          "slipstep_phial", SlipstepPhial::new, new Item.Properties().durability(24));
  static final DeferredItem<Item> KNIFE =
      ITEMS.registerItem("throwing_knife", Knife::new, new Item.Properties().stacksTo(16));
  public static final DeferredItem<Item> SIGNAL =
      ITEMS.registerItem(
          "signal_rocket",
          SignalRocket::new,
          new Item.Properties().component(DataComponents.FIREWORKS, new Fireworks(2, List.of())));
  public static final DeferredHolder<EntityType<?>, EntityType<ThrownKnife>> THROWN_KNIFE =
      ENTITIES.register(
          "thrown_knife",
          () ->
              EntityType.Builder.<ThrownKnife>of(ThrownKnife::new, MobCategory.MISC)
                  .sized(0.2F, 0.2F)
                  .clientTrackingRange(6)
                  .updateInterval(2)
                  .build(ID + ":thrown_knife"));

  private EvasionTools() {}

  static void register(IEventBus bus) {
    // The base compass from the old recipe is recovered when a saved stack loads.
    ITEMS.addAlias(
        ResourceLocation.fromNamespaceAndPath(ID, "scouts_compass"),
        ResourceLocation.withDefaultNamespace("compass"));
    ITEMS.register(bus);
    ENTITIES.register(bus);
    bus.addListener(EvasionTools::setup);
  }

  private static void setup(FMLCommonSetupEvent event) {
    event.enqueueWork(() -> DispenserBlock.registerProjectileBehavior(SIGNAL.get()));
  }

  static void creativeItems(Consumer<ItemStack> output) {
    output.accept(SLIPSTEP.toStack());
    output.accept(KNIFE.toStack());
    output.accept(SIGNAL.toStack());
  }

  public static int signalColor(ItemStack stack) {
    return DyedItemColor.getOrDefault(stack, DEFAULT_SIGNAL_COLOR);
  }

  public static void onRocketBurst(FireworkRocketEntity rocket) {
    if (!rocket.isRemoved()
        && rocket.level() instanceof ServerLevel level
        && rocket.getItem().is(SIGNAL.get())) {
      SmokeArrows.createSignal(
          level, SmokeCoordinates.world(level, rocket.position()), signalColor(rocket.getItem()));
    }
  }

  private static final class SignalRocket extends FireworkRocketItem {
    private SignalRocket(Properties properties) {
      super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
        Level level, Player player, InteractionHand hand) {
      return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(Component.translatable("item.smoke_screens.signal_rocket.tooltip"));
    }
  }

  private static final class Knife extends Item {
    private Knife(Properties properties) {
      super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
        Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (!level.isClientSide) {
        ThrownKnife projectile = new ThrownKnife(level, player, stack);
        projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.25F, 0.5F);
        if (!level.addFreshEntity(projectile)) return InteractionResultHolder.fail(stack);
        player.getCooldowns().addCooldown(this, 15);
        stack.consume(1, player);
      }
      return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(Component.translatable("item.smoke_screens.throwing_knife.tooltip"));
      tooltip.add(
          Component.translatable("item.smoke_screens.throwing_knife.damage", ThrownKnife.DAMAGE));
    }
  }
}
