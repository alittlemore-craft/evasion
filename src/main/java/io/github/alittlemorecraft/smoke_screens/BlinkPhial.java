package io.github.alittlemorecraft.smoke_screens;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class BlinkPhial extends Item {
  private final int rank;

  BlinkPhial(Properties properties, int rank) {
    super(properties);
    this.rank = rank;
  }

  public int rank() {
    return rank;
  }

  private boolean ready(Player player, ItemStack stack) {
    return (!stack.is(EvasionTools.DISABLED_PHIALS) || player.isCreative())
        && !player.getCooldowns().isOnCooldown(this)
        && AimedBlink.canAim(player);
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    var stack = player.getItemInHand(hand);
    // A failed main-hand use lets Minecraft try the offhand hook, which would release it.
    if (level.isClientSide()
        && hand == InteractionHand.MAIN_HAND
        && BlinkIntegrations.hanging(player)) return InteractionResultHolder.consume(stack);
    if (!ready(player, stack)) return InteractionResultHolder.fail(stack);
    player.startUsingItem(hand);
    return InteractionResultHolder.consume(stack);
  }

  @Override
  public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
    if (entity instanceof Player player && BlinkIntegrations.hanging(player))
      player.stopUsingItem();
  }

  @Override
  public int getUseDuration(ItemStack stack, LivingEntity entity) {
    return 72000;
  }

  private void release(ServerPlayer player, ItemStack stack, Release release) {
    if (player.getItemInHand(player.getUsedItemHand()) == stack
        && ready(player, stack)
        && AimedBlink.blink(player, rank, release.point(), release.supported())) {
      for (var item : EvasionTools.BLINK)
        player.getCooldowns().addCooldown(item.get(), 20 * AimedBlink.recovery(rank));
    }
  }

  @Override
  public void appendHoverText(
      ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
    if (stack.is(EvasionTools.DISABLED_PHIALS)) return;
    tooltip.add(Component.translatable("item.evasion.blink_phial.tooltip"));
    tooltip.add(
        Component.translatable(
            "item.evasion.blink_phial.reach", AimedBlink.range(rank), AimedBlink.recovery(rank)));
    tooltip.add(Component.translatable("item.evasion.blink_phial.aim"));
    tooltip.add(Component.translatable("item.evasion.blink_phial.fall"));
    if (ModList.get().isLoaded("endurance"))
      tooltip.add(Component.translatable("item.evasion.blink_phial.hook"));
    if (rank < 3) tooltip.add(Component.translatable("item.evasion.blink_phial.upgrade_" + rank));
  }

  public record Release(Vec3 point, boolean supported) implements CustomPacketPayload {
    static final Type<Release> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "release_blink"));
    static final StreamCodec<RegistryFriendlyByteBuf, Release> CODEC =
        StreamCodec.of(
            (buf, packet) -> {
              buf.writeVec3(packet.point());
              buf.writeBoolean(packet.supported());
            },
            buf -> new Release(buf.readVec3(), buf.readBoolean()));

    @Override
    public Type<Release> type() {
      return TYPE;
    }
  }

  public record Cancel() implements CustomPacketPayload {
    static final Type<Cancel> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "cancel_blink"));

    @Override
    public Type<Cancel> type() {
      return TYPE;
    }
  }

  static void registerPayloads(RegisterPayloadHandlersEvent event) {
    event
        .registrar("1")
        .playToServer(
            Release.TYPE,
            Release.CODEC,
            (release, context) -> {
              if (context.player() instanceof ServerPlayer player
                  && player.getUseItem().getItem() instanceof BlinkPhial phial) {
                phial.release(player, player.getUseItem(), release);
                player.stopUsingItem();
              }
            })
        .playToServer(
            Cancel.TYPE,
            StreamCodec.unit(new Cancel()),
            (cancel, context) -> {
              if (context.player().getUseItem().getItem() instanceof BlinkPhial)
                context.player().stopUsingItem();
            });
  }
}
