package io.github.alittlemorecraft.smoke_screens.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CrossbowItem.class)
abstract class SmokeCrossbowMixin {
  @Inject(method = "use", at = @At("HEAD"), cancellable = true)
  private void smokeScreens$unload(
      Level level,
      Player player,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResultHolder<ItemStack>> callback) {
    if (!player.isShiftKeyDown()) return;
    ItemStack weapon = player.getItemInHand(hand);
    if (!weapon.is(Items.CROSSBOW)) return;
    var loaded =
        weapon
            .getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY)
            .getItems();
    if (loaded.isEmpty() || !SmokeArrows.isSmoke(loaded.getFirst())) return;
    if (!level.isClientSide) {
      weapon.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
      ItemStack smoke = loaded.getFirst();
      if (!smoke.has(DataComponents.INTANGIBLE_PROJECTILE)) {
        player.getInventory().placeItemBackInInventory(smoke.copy());
      }
    }
    callback.setReturnValue(InteractionResultHolder.sidedSuccess(weapon, level.isClientSide));
  }

  @ModifyExpressionValue(
      method = "tryLoadProjectiles",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/CrossbowItem;draw(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;"))
  private static List<ItemStack> smokeScreens$oneSmokeLoad(
      List<ItemStack> loaded, @Local(argsOnly = true) ItemStack crossbow) {
    if (!crossbow.is(Items.CROSSBOW)
        || loaded.size() <= 1
        || !SmokeArrows.isSmoke(loaded.getFirst())) return loaded;
    var projectiles = new ArrayList<ItemStack>(loaded.size());
    projectiles.add(loaded.getFirst());
    // Multishot copies the extra arrows for free. Only the paid arrow carries the charge.
    for (int index = 1; index < loaded.size(); index++) {
      var arrow = Items.ARROW.getDefaultInstance();
      arrow.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
      projectiles.add(arrow);
    }
    return projectiles;
  }
}
