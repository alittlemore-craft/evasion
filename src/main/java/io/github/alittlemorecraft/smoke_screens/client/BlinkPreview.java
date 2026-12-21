package io.github.alittlemorecraft.smoke_screens.client;

import io.github.alittlemorecraft.smoke_screens.AimedBlink;
import io.github.alittlemorecraft.smoke_screens.BlinkPhial;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class BlinkPreview {
  private static int abilityRank;
  private static @Nullable AimedBlink.Target latest;
  private static int previewRank;

  /** Read the currently marked destination before clearing ability aim. */
  public static @Nullable AimedBlink.Target target() {
    var player = Minecraft.getInstance().player;
    // Several ticks can pass between frames. The server rechecks the last visible marker.
    if (player == null
        || abilityRank == 0
        || previewRank != abilityRank
        || !AimedBlink.canAim(player)) return null;
    return latest;
  }

  public static @Nullable AimedBlink.Target phialTarget(int rank) {
    var player = Minecraft.getInstance().player;
    if (player == null || !AimedBlink.canAim(player)) return null;
    // A slow frame must not replace the last marked surface with unseen open air.
    if (previewRank == rank) return latest;
    var aim = AimedBlink.aim(player, rank, 1);
    return aim.valid() ? aim : null;
  }

  private BlinkPreview() {}

  /** Set a prepared ability's preview rank to 1, 2 or 3. Pass 0 to stop previewing. */
  public static void setRank(int rank) {
    if (rank != abilityRank || rank == 0) {
      latest = null;
      previewRank = 0;
    }
    abilityRank = rank >= 1 && rank <= 3 ? rank : 0;
  }

  @SubscribeEvent
  public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
    setRank(0);
  }

  @SubscribeEvent
  public static void render(RenderLevelStageEvent event) {
    if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
    var game = Minecraft.getInstance();
    var player = game.player;
    if (player == null || !player.isAlive() || event.getCamera().getEntity() != player) return;
    int rank = player.getUseItem().getItem() instanceof BlinkPhial item ? item.rank() : abilityRank;
    if (rank == 0 || !AimedBlink.canAim(player)) {
      latest = null;
      previewRank = 0;
      return;
    }
    float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
    var target = AimedBlink.aim(player, rank, partial);
    latest = target.valid() ? target : null;
    previewRank = rank;
    if (game.options.hideGui) return;
    BlinkGuide.target(event, target, player.tickCount + partial);
  }

  static boolean prepared() {
    return abilityRank != 0;
  }
}
