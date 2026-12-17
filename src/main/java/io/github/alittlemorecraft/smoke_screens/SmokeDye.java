package io.github.alittlemorecraft.smoke_screens;

import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

final class SmokeDye {
  static final int NONE = -1;

  private SmokeDye() {}

  static int tint(ItemStack stack) {
    var dye = stack.get(DataComponents.DYED_COLOR);
    return dye == null || !stack.is(SmokeItems.BOMB.get()) ? NONE : dye.rgb() & 0xffffff;
  }

  static void registerWashing(FMLCommonSetupEvent event) {
    event.enqueueWork(
        () -> {
          CauldronInteraction.WATER
              .map()
              .put(
                  SmokeItems.BOMB.get(),
                  (state, level, pos, player, hand, stack) -> {
                    if (!stack.has(DataComponents.DYED_COLOR)) return ItemInteractionResult.FAIL;
                    if (!level.isClientSide()) {
                      if (stack.getCount() == 1) {
                        stack.remove(DataComponents.DYED_COLOR);
                      } else {
                        ItemStack clean = stack.split(1);
                        clean.remove(DataComponents.DYED_COLOR);
                        if (!player.getInventory().add(clean)) player.drop(clean, false);
                      }
                      LayeredCauldronBlock.lowerFillLevel(state, level, pos);
                    }
                    return ItemInteractionResult.sidedSuccess(level.isClientSide());
                  });
        });
  }
}
