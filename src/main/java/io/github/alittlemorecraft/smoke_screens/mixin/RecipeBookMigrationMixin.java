package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.LegacyIds;
import net.minecraft.stats.ServerRecipeBook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ServerRecipeBook.class)
abstract class RecipeBookMigrationMixin {
  @ModifyArg(
      method = "loadRecipes",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/resources/ResourceLocation;parse(Ljava/lang/String;)Lnet/minecraft/resources/ResourceLocation;"))
  private String evasion$recipeId(String id) {
    return LegacyIds.recipe(id);
  }
}
