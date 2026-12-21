package io.github.alittlemorecraft.smoke_screens;

import io.github.alittlemorecraft.smoke_screens.client.SlipstepPresentation;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class SlipstepMotion {
  private static final int[] PROBES_PER_TICK = {2, 4, 5, 7, 7, 6, 4, 3, 2};
  private static final Map<ServerPlayer, Dash> ACTIVE = new WeakHashMap<>();
  private static final int FINISH_GRACE_TICKS = 30;
  public static final int DURATION = PROBES_PER_TICK.length;

  private SlipstepMotion() {}

  static void register(IEventBus modBus) {
    modBus.addListener(SlipstepMotion::registerPayloads);
    NeoForge.EVENT_BUS.addListener(SlipstepMotion::tick);
    NeoForge.EVENT_BUS.addListener(SlipstepMotion::track);
    NeoForge.EVENT_BUS.addListener(SlipstepMotion::logout);
  }

  private static void registerPayloads(RegisterPayloadHandlersEvent event) {
    event
        .registrar("2")
        .optional()
        .playToClient(
            Frame.TYPE,
            Frame.CODEC,
            (frame, context) -> SlipstepPresentation.receive(context.player(), frame))
        .playToServer(
            Finished.TYPE,
            Finished.CODEC,
            (finished, context) -> {
              if (context.player() instanceof ServerPlayer player) {
                Dash dash = ACTIVE.get(player);
                if (dash != null && dash.finished && dash.start == finished.start())
                  ACTIVE.remove(player);
              }
            });
  }

  static boolean canMove(Player player) {
    return player.isAlive()
        && !player.isPassenger()
        && !player.isSpectator()
        && !player.isSleeping()
        && !player.getAbilities().flying
        && !player.isFallFlying()
        && !player.isInWaterOrBubble()
        && !player.isInLava()
        && !player.onClimbable();
  }

  static boolean begin(ServerPlayer player, InteractionHand hand, ItemStack stack) {
    return begin(player, hand, stack, 0);
  }

  /** Item-free movement. The caller validates talents and cooldown. Side -1 is left, +1 right. */
  public static boolean dash(ServerPlayer player, int side) {
    return side >= -1
        && side <= 1
        && player.onGround()
        && canMove(player)
        && begin(player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, side);
  }

  private static boolean begin(
      ServerPlayer player, InteractionHand hand, ItemStack stack, int side) {
    if (ACTIVE.containsKey(player) || !player.connection.hasChannel(Frame.TYPE)) return false;
    var level = player.serverLevel();
    boolean backward = side == 0 && player.isShiftKeyDown();
    Vec3 forward =
        Vec3.directionFromRotation(0, player.getYRot() + side * 90)
            .scale(backward ? -SlipstepRoute.PROBE_DISTANCE : SlipstepRoute.PROBE_DISTANCE);
    if (SlipstepRoute.next(level, player, forward) == null
        || (!stack.isEmpty() && !SlipstepPhial.separateLegacyStack(player, stack))) return false;
    var dash = new Dash(player, level, hand, stack, forward, backward, side != 0);
    ACTIVE.put(player, dash);
    Frame start = dash.frame(player, 0);
    send(player, start);
    notifyTrackers(player, start);
    return true;
  }

  public static boolean controlsPosition(ServerPlayer player) {
    return player.serverLevel().getServer().isSameThread() && ACTIVE.containsKey(player);
  }

  private static void tick(PlayerTickEvent.Post event) {
    if (!(event.getEntity() instanceof ServerPlayer player)) return;
    Dash dash = ACTIVE.get(player);
    if (dash == null) return;
    if (dash.finished) {
      if (player.serverLevel() != dash.level || player.tickCount >= dash.finishedAt)
        ACTIVE.remove(player);
      return;
    }
    if (dash.level != player.serverLevel()
        || !canMove(player)
        || player.hurtTime > dash.hurtTime
        || player.position().distanceToSqr(dash.last) > 0.09
        || (dash.tick == 0 && dash.usesPhial && player.getItemInHand(dash.hand) != dash.stack)) {
      finish(player, dash);
      return;
    }

    Vec3 before = player.position();
    boolean blocked = false;
    int probes = PROBES_PER_TICK[dash.tick];
    if (dash.sideways) probes = (dash.tick % 2 == 0 ? probes + 1 : probes) / 2;
    for (int i = 0; i < probes; i++) {
      SlipstepRoute.Step step = SlipstepRoute.next(dash.level, player, dash.forward);
      if (step == null || !move(player, step)) {
        blocked = true;
        break;
      }
    }

    if (player.position().distanceToSqr(before) > 1.0E-8) {
      if (dash.tick == 0) {
        SmokeArrows.createCloud(dash.level, SmokeCoordinates.world(dash.level, before));
        if (dash.usesPhial) SlipstepPhial.useCharge(player, dash.hand, dash.stack);
      }
      player.setDeltaMovement(Vec3.ZERO);
      player.connection.resetPosition();
    }
    dash.last = player.position();
    dash.hurtTime = player.hurtTime;
    dash.tick++;
    if (blocked || dash.tick == DURATION) finish(player, dash);
    else send(player, dash.frame(player, dash.tick));
  }

  private static boolean move(ServerPlayer player, SlipstepRoute.Step step) {
    // The route already checks the landing under each probe. Vanilla sneak backing
    // would otherwise stop a backwards dash before an allowed one-block descent.
    if (!moveLeg(player, new Vec3(0, step.rise(), 0))
        || !moveLeg(player, step.forward())
        || !moveLeg(player, new Vec3(0, step.fall(), 0))) return false;
    player.setOnGroundWithMovement(true, step.forward());
    return true;
  }

  private static boolean moveLeg(ServerPlayer player, Vec3 movement) {
    if (movement.lengthSqr() < 1.0E-10) return true;
    Vec3 target = player.position().add(movement);
    player.move(MoverType.SHULKER, movement);
    return target.distanceToSqr(player.position()) < 1.0E-8;
  }

  private static void finish(ServerPlayer player, Dash dash) {
    dash.finished = true;
    dash.finishedAt = player.tickCount + FINISH_GRACE_TICKS;
    Frame end = dash.frame(player, -1);
    send(player, end);
    notifyTrackers(player, end);
  }

  static void interrupt(ServerPlayer player) {
    Dash dash = ACTIVE.remove(player);
    if (dash != null) {
      Frame cancel = dash.frame(player, -2);
      send(player, cancel);
      notifyTrackers(player, cancel);
    }
  }

  private static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) ACTIVE.remove(player);
  }

  private static void track(PlayerEvent.StartTracking event) {
    if (!(event.getEntity() instanceof ServerPlayer observer)
        || !(event.getTarget() instanceof ServerPlayer target)) return;
    Dash dash = ACTIVE.get(target);
    if (dash != null && !dash.finished) send(observer, dash.frame(target, dash.tick));
  }

  private static void notifyTrackers(ServerPlayer player, Frame frame) {
    for (ServerPlayer observer :
        player.serverLevel().getChunkSource().chunkMap.getPlayersWatching(player)) {
      if (observer != player) send(observer, frame);
    }
  }

  private static void send(ServerPlayer player, Frame frame) {
    if (player.connection.hasChannel(Frame.TYPE)) PacketDistributor.sendToPlayer(player, frame);
  }

  private static final class Dash {
    private final ServerLevel level;
    private final InteractionHand hand;
    private final ItemStack stack;
    private final Vec3 forward;
    private final boolean backward;
    private final boolean sideways;
    private final boolean usesPhial;
    private final long start;
    private Vec3 last;
    private int hurtTime;
    private int tick;
    private boolean finished;
    private int finishedAt;

    private Dash(
        ServerPlayer player,
        ServerLevel level,
        InteractionHand hand,
        ItemStack stack,
        Vec3 forward,
        boolean backward,
        boolean sideways) {
      this.sideways = sideways;
      this.usesPhial = !stack.isEmpty();
      this.level = level;
      this.hand = hand;
      this.stack = stack;
      this.forward = forward;
      this.backward = backward;
      start = level.getGameTime();
      last = player.position();
      hurtTime = player.hurtTime;
    }

    private Frame frame(ServerPlayer player, int phase) {
      return new Frame(
          player.getId(),
          start,
          phase,
          player.position(),
          backward,
          hand == InteractionHand.MAIN_HAND,
          player.onGround());
    }
  }

  public record Frame(
      int subject,
      long start,
      int phase,
      Vec3 position,
      boolean backward,
      boolean mainHand,
      boolean grounded)
      implements CustomPacketPayload {
    static final Type<Frame> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "slipstep_frame"));
    static final StreamCodec<RegistryFriendlyByteBuf, Frame> CODEC =
        StreamCodec.of(
            (buf, frame) -> {
              buf.writeVarInt(frame.subject());
              buf.writeVarLong(frame.start());
              buf.writeByte(frame.phase());
              buf.writeDouble(frame.position().x);
              buf.writeDouble(frame.position().y);
              buf.writeDouble(frame.position().z);
              buf.writeBoolean(frame.backward());
              buf.writeBoolean(frame.mainHand());
              buf.writeBoolean(frame.grounded());
            },
            buf ->
                new Frame(
                    buf.readVarInt(),
                    buf.readVarLong(),
                    buf.readByte(),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean()));

    @Override
    public Type<Frame> type() {
      return TYPE;
    }
  }

  public record Finished(long start) implements CustomPacketPayload {
    static final Type<Finished> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "slipstep_finished"));
    static final StreamCodec<RegistryFriendlyByteBuf, Finished> CODEC =
        ByteBufCodecs.VAR_LONG.map(Finished::new, Finished::start).cast();

    @Override
    public Type<Finished> type() {
      return TYPE;
    }
  }
}
