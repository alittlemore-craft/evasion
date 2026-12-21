package io.github.alittlemorecraft.smoke_screens.mixin;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.alittlemorecraft.smoke_screens.LegacyIds;
import java.util.List;
import net.minecraft.server.PlayerAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerAdvancements.class)
abstract class RecipeAdvancementMigrationMixin {
  @ModifyExpressionValue(
      method = "load",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/google/gson/internal/Streams;parse(Lcom/google/gson/stream/JsonReader;)Lcom/google/gson/JsonElement;"))
  private JsonElement evasion$recipeProgress(JsonElement saved) {
    if (!saved.isJsonObject()) return saved;
    var progress = saved.getAsJsonObject();
    for (String id : List.copyOf(progress.keySet())) {
      if (!id.startsWith("smoke_screens:recipes/")) continue;
      var previous = progress.remove(id);
      String current = LegacyIds.recipe(id);
      if (!progress.has(current)) progress.add(current, previous);
    }
    return saved;
  }
}
