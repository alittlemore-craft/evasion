package io.github.alittlemorecraft.smoke_screens;

import io.github.alittlemorecraft.smoke_screens.SmokeArrows.Cloud;
import io.github.alittlemorecraft.smoke_screens.client.SmokeCloudRenderer;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class SmokeCloudSync {
  private static final int BATCH_SIZE = 128;
  private static final Map<ServerPlayer, Long2ObjectOpenHashMap<Cloud>> KNOWN = new WeakHashMap<>();

  private SmokeCloudSync() {}

  static void register(IEventBus modBus) {
    modBus.addListener(SmokeCloudSync::registerPayload);
    NeoForge.EVENT_BUS.addListener(
        (PlayerEvent.PlayerChangedDimensionEvent event) -> KNOWN.remove(event.getEntity()));
    NeoForge.EVENT_BUS.addListener(
        (PlayerEvent.PlayerRespawnEvent event) -> KNOWN.remove(event.getEntity()));
    NeoForge.EVENT_BUS.addListener(
        (PlayerEvent.PlayerLoggedOutEvent event) -> KNOWN.remove(event.getEntity()));
  }

  private static void registerPayload(RegisterPayloadHandlersEvent event) {
    event
        .registrar("8")
        .playToClient(
            Batch.TYPE,
            Batch.CODEC,
            (batch, context) -> batch.updates().forEach(SmokeCloudRenderer::accept));
  }

  private static double rangeSquared(ServerLevel level) {
    double distance =
        Math.max(64.0, 16.0 * (level.getServer().getPlayerList().getViewDistance() + 1));
    return distance * distance;
  }

  static void announce(ServerLevel level, List<Cloud> changed) {
    double rangeSquared = rangeSquared(level);
    var dimension = level.dimension().location();
    for (ServerPlayer player : level.players()) {
      var updates =
          changed.stream()
              .filter(cloud -> player.distanceToSqr(cloud.center()) < rangeSquared)
              .toList();
      if (updates.isEmpty()) continue;
      var known = KNOWN.computeIfAbsent(player, ignored -> new Long2ObjectOpenHashMap<>());
      updates.forEach(cloud -> known.put(cloud.id(), cloud));
      send(player, dimension, updates);
    }
  }

  static void sync(ServerLevel level, List<Cloud> clouds, long now) {
    double rangeSquared = rangeSquared(level);
    var dimension = level.dimension().location();
    for (ServerPlayer player : level.players()) {
      var known = KNOWN.get(player);
      if (known == null) {
        if (clouds.isEmpty()) continue;
        known = new Long2ObjectOpenHashMap<>();
        KNOWN.put(player, known);
      }
      List<Cloud> updates = new ArrayList<>();
      for (Cloud cloud : clouds) {
        if (player.distanceToSqr(cloud.center()) >= rangeSquared) continue;
        // The server replaces an immutable cloud only when its state changes.
        if (known.put(cloud.id(), cloud) != cloud) updates.add(cloud);
      }
      known.values().removeIf(cloud -> cloud.end() <= now);
      if (known.isEmpty()) KNOWN.remove(player);
      send(player, dimension, updates);
    }
  }

  private static void send(ServerPlayer player, ResourceLocation dimension, List<Cloud> updates) {
    for (int offset = 0; offset < updates.size(); offset += BATCH_SIZE) {
      PacketDistributor.sendToPlayer(
          player,
          new Batch(
              dimension, updates.subList(offset, Math.min(updates.size(), offset + BATCH_SIZE))));
    }
  }

  public record Batch(ResourceLocation dimension, List<Cloud> updates)
      implements CustomPacketPayload {
    private static final Type<Batch> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "smoke_cloud"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Batch> CODEC =
        StreamCodec.of(Batch::write, Batch::read);

    @Override
    public Type<Batch> type() {
      return TYPE;
    }

    private static void write(RegistryFriendlyByteBuf buffer, Batch batch) {
      buffer.writeResourceLocation(batch.dimension);
      buffer.writeCollection(batch.updates, Batch::writeCloud);
    }

    private static Batch read(RegistryFriendlyByteBuf buffer) {
      var dimension = buffer.readResourceLocation();
      return new Batch(
          dimension,
          buffer.readCollection(
              FriendlyByteBuf.limitValue(ArrayList::new, BATCH_SIZE),
              input -> readCloud(input, dimension)));
    }

    private static void writeCloud(FriendlyByteBuf buffer, Cloud cloud) {
      buffer.writeVarLong(cloud.id());
      buffer.writeDouble(cloud.center().x);
      buffer.writeDouble(cloud.center().y);
      buffer.writeDouble(cloud.center().z);
      buffer.writeVarLong(cloud.trailId());
      if (cloud.trailId() != 0) {
        buffer.writeFloat((float) cloud.exhaust().x);
        buffer.writeFloat((float) cloud.exhaust().y);
        buffer.writeFloat((float) cloud.exhaust().z);
      }
      buffer.writeFloat(cloud.radius());
      buffer.writeVarLong(cloud.start());
      buffer.writeVarLong(cloud.end());
      buffer.writeVarLong(cloud.thinnedAt());
      buffer.writeVarLong(cloud.thinnedUntil());
      buffer.writeFloat(cloud.thinningFrom());
      buffer.writeInt(cloud.signalColor());
      // The uncolored default (-1) fits in one byte, including for long generator trails.
      buffer.writeVarInt(cloud.tint() + 1);
    }

    private static Cloud readCloud(FriendlyByteBuf buffer, ResourceLocation dimension) {
      long id = buffer.readVarLong();
      var center = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
      long trailId = buffer.readVarLong();
      var exhaust =
          trailId == 0
              ? Vec3.ZERO
              : new Vec3(buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
      return new Cloud(
          dimension,
          id,
          center,
          exhaust,
          buffer.readFloat(),
          buffer.readVarLong(),
          buffer.readVarLong(),
          buffer.readVarLong(),
          buffer.readVarLong(),
          buffer.readFloat(),
          buffer.readInt(),
          trailId,
          buffer.readVarInt() - 1);
    }
  }
}
