package io.github.alittlemorecraft.smoke_screens.client;

import io.github.alittlemorecraft.smoke_screens.SlipstepMotion;
import io.github.alittlemorecraft.smoke_screens.SlipstepMotion.Frame;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class SlipstepPresentation {
  private static final Map<Player, Pose> POSES = new WeakHashMap<>();
  private static final ArrayDeque<Frame> QUEUED = new ArrayDeque<>();
  private static @Nullable LocalPlayer subject;
  private static int lastFrameTick;

  private SlipstepPresentation() {}

  private record Pose(int startTick, boolean backward, InteractionHand hand) {}

  public static void receive(Player recipient, Frame frame) {
    if (!(recipient.level().getEntity(frame.subject()) instanceof Player player)) return;
    if (recipient == player && player instanceof LocalPlayer local) {
      if (subject != local || frame.phase() == 0 || frame.phase() == -2) QUEUED.clear();
      subject = local;
      lastFrameTick = local.tickCount;
      QUEUED.addLast(frame);
    } else {
      updatePose(player, frame);
    }
  }

  private static void updatePose(Player player, Frame frame) {
    if (frame.phase() < 0) {
      POSES.remove(player);
    } else if (!POSES.containsKey(player)) {
      POSES.put(
          player,
          new Pose(
              player.tickCount - frame.phase(),
              frame.backward(),
              frame.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND));
    }
  }

  @SubscribeEvent
  public static void input(MovementInputUpdateEvent event) {
    if (event.getEntity() != subject) return;
    var input = event.getInput();
    input.forwardImpulse = 0;
    input.leftImpulse = 0;
    input.jumping = false;
    subject.setDeltaMovement(Vec3.ZERO);
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) {
    if (subject == null) return;
    if (Minecraft.getInstance().player != subject || subject.tickCount - lastFrameTick > 30) {
      subject = null;
      QUEUED.clear();
      return;
    }
    Frame frame = QUEUED.pollFirst();
    if (frame == null) return;
    updatePose(subject, frame);
    if (frame.phase() != -2) {
      subject.setPos(frame.position());
      subject.setOnGround(frame.grounded());
    }
    if (frame.phase() < 0) {
      PacketDistributor.sendToServer(new SlipstepMotion.Finished(frame.start()));
      subject = null;
      QUEUED.clear();
    } else {
      subject.setDeltaMovement(Vec3.ZERO);
    }
  }

  public static float effort(Player player, float partialTick) {
    Pose pose = POSES.get(player);
    if (pose == null) return 0;
    float fraction = (player.tickCount - pose.startTick() + partialTick) / SlipstepMotion.DURATION;
    return Mth.sin((float) Math.PI * Mth.clamp(fraction, 0, 1));
  }

  public static float direction(Player player) {
    Pose pose = POSES.get(player);
    return pose != null && pose.backward() ? -1 : 1;
  }

  public static boolean usedHand(Player player, InteractionHand hand) {
    Pose pose = POSES.get(player);
    return pose != null && pose.hand() == hand;
  }

  @SubscribeEvent
  public static void camera(ViewportEvent.ComputeCameraAngles event) {
    if (!Minecraft.getInstance().options.getCameraType().isFirstPerson()
        || !(event.getCamera().getEntity() instanceof Player player)) return;
    float effort = effort(player, (float) event.getPartialTick());
    event.setPitch(event.getPitch() + 2.5F * effort * direction(player));
  }
}
