package io.github.alittlemorecraft.smoke_screens;

import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class SmokeCrossbowAmmo {
  private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
      DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, SmokeScreensMod.ID);
  private static final Supplier<AttachmentType<Boolean>> SMOKE_BOLT =
      ATTACHMENTS.register(
          "smoke_bolt",
          () ->
              AttachmentType.builder(() -> false)
                  .serialize(Codec.BOOL)
                  .sync(ByteBufCodecs.BOOL)
                  .build());

  private SmokeCrossbowAmmo() {}

  static void register(IEventBus modBus) {
    LegacyIds.register(modBus, ATTACHMENTS);
  }

  static void markBolt(AbstractArrow arrow) {
    arrow.setData(SMOKE_BOLT, true);
  }

  public static boolean isSmokeBolt(AbstractArrow arrow) {
    return arrow.getExistingData(SMOKE_BOLT).orElse(false);
  }

  public static boolean isLoaded(ItemStack weapon) {
    return weapon.is(Items.CROSSBOW)
        && weapon
            .getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY)
            .getItems()
            .stream()
            .anyMatch(SmokeArrows::isSmoke);
  }
}
