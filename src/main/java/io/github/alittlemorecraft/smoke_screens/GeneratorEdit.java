package io.github.alittlemorecraft.smoke_screens;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record GeneratorEdit(
    BlockPos pos, UUID revision, GeneratorSettings.Changes changes, boolean confirmBurst)
    implements CustomPacketPayload {
  private static final Type<GeneratorEdit> TYPE =
      new Type<>(ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "generator_edit"));
  private static final StreamCodec<RegistryFriendlyByteBuf, GeneratorEdit> CODEC =
      StreamCodec.of(
          (buf, edit) -> {
            buf.writeBlockPos(edit.pos);
            buf.writeUUID(edit.revision);
            buf.writeByte(edit.changes.distance());
            buf.writeByte(edit.changes.radius());
            buf.writeByte(edit.changes.mode());
            buf.writeBoolean(edit.confirmBurst);
          },
          buf ->
              new GeneratorEdit(
                  buf.readBlockPos(),
                  buf.readUUID(),
                  new GeneratorSettings.Changes(buf.readByte(), buf.readByte(), buf.readByte()),
                  buf.readBoolean()));

  @Override
  public Type<GeneratorEdit> type() {
    return TYPE;
  }

  static void register(RegisterPayloadHandlersEvent event) {
    event
        .registrar("1")
        .playToServer(
            TYPE,
            CODEC,
            (edit, context) -> {
              if (context.player() instanceof ServerPlayer player && !edit.apply(player)) {
                player.displayClientMessage(
                    Component.translatable("block.evasion.generator.settings.changed"), true);
              }
            });
  }

  private boolean apply(ServerPlayer player) {
    var level = player.serverLevel();
    if (!changes.valid()
        || !player.isAlive()
        || player.isSpectator()
        || !player.mayBuild()
        || !level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
        || !level.mayInteract(player, pos)
        || !(level.getBlockEntity(pos) instanceof SmokeGenerator.FluidChamber chamber)
        || !revision.equals(chamber.data().revision())) return false;
    // A moving deck's block position is in a remote plot, while reach is in world coordinates.
    Vec3 center = SmokeCoordinates.atBlock(level, pos, Vec3.atCenterOf(pos));
    double reach = player.blockInteractionRange() + Math.sqrt(3) / 2;
    if (center.distanceToSqr(player.getEyePosition()) > reach * reach) return false;
    return chamber.applySettings(changes.apply(chamber.data().settings()), confirmBurst);
  }
}
