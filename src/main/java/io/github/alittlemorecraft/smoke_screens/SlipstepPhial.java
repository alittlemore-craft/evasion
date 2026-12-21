package io.github.alittlemorecraft.smoke_screens;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

final class SlipstepPhial extends Item {
  private static final int COOLDOWN_TICKS = 100;

  SlipstepPhial(Properties properties) {
    super(properties);
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    ItemStack stack = player.getItemInHand(hand);
    if ((stack.is(EvasionTools.DISABLED_PHIALS) && !player.isCreative())
        || !player.onGround()
        || !SlipstepMotion.canMove(player)
        || player.getCooldowns().isOnCooldown(this)) {
      return InteractionResultHolder.fail(stack);
    }
    if (player instanceof ServerPlayer serverPlayer
        && !SlipstepMotion.begin(serverPlayer, hand, stack)) {
      return InteractionResultHolder.fail(stack);
    }
    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
  }

  static void useCharge(ServerPlayer player, InteractionHand hand, ItemStack stack) {
    player.getCooldowns().addCooldown(stack.getItem(), COOLDOWN_TICKS);
    stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
  }

  static boolean separateLegacyStack(ServerPlayer player, ItemStack stack) {
    int extraPhials = stack.getCount() - 1;
    if (extraPhials <= 0) {
      return true;
    }

    // Draft phials could stack. Keep all the saved items if the inventory cannot hold them apart.
    Inventory inventory = player.getInventory();
    if (inventory.items.stream().filter(ItemStack::isEmpty).count() < extraPhials) {
      player.displayClientMessage(
          Component.translatable("item.evasion.slipstep_phial.legacy_inventory"), true);
      return false;
    }
    while (stack.getCount() > 1) {
      inventory.placeItemBackInInventory(stack.split(1));
    }
    return true;
  }

  @Override
  public void appendHoverText(
      ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
    if (!stack.is(EvasionTools.DISABLED_PHIALS))
      tooltip.add(Component.translatable("item.evasion.slipstep_phial.tooltip"));
  }
}
