package io.github.alittlemorecraft.smoke_screens;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

public final class SmokeCoordinates {
  static final double GENERATOR_NOZZLE_OFFSET = 0.56;

  private SmokeCoordinates() {}

  static Vec3 impact(Level level, BlockHitResult hit) {
    // Sable also stores the face direction in the plot's local coordinates.
    return atBlock(level, hit.getBlockPos(), hit.getLocation().relative(hit.getDirection(), 0.25));
  }

  public static Vec3 world(Level level, Vec3 position) {
    return ModList.get().isLoaded("sable") ? SableProjection.world(level, position) : position;
  }

  static Vec3 atBlock(Level level, BlockPos source, Vec3 point) {
    return ModList.get().isLoaded("sable")
        ? SableProjection.fromBlock(level, source, point)
        : point;
  }

  static @Nullable Vec3 clearOutlet(Level level, BlockPos source, Vec3 outlet) {
    Vec3 world = atBlock(level, source, outlet);
    BlockPos worldBlock = BlockPos.containing(world);
    if (level instanceof ServerLevel server && !server.isPositionEntityTicking(worldBlock)
        || !level.getBlockState(worldBlock).getCollisionShape(level, worldBlock).isEmpty())
      return null;
    BlockPos localBlock = BlockPos.containing(outlet);
    if (!localBlock.equals(worldBlock)
        && level
            .getChunkSource()
            .hasChunk(
                SectionPos.blockToSectionCoord(localBlock.getX()),
                SectionPos.blockToSectionCoord(localBlock.getZ()))
        && !level.getBlockState(localBlock).getCollisionShape(level, localBlock).isEmpty())
      return null;
    return world;
  }

  record Exhaust(Vec3 nozzle, Vec3 center, Vec3 direction) {}

  static @Nullable Exhaust generatorExhaust(
      Level level, BlockPos source, Direction face, double distance) {
    Vec3 origin = Vec3.atCenterOf(source);
    Vec3 nozzle = origin.relative(face, GENERATOR_NOZZLE_OFFSET);
    Vec3 outlet = origin.relative(face, distance);
    Vec3 center = clearOutlet(level, source, outlet);
    if (center == null) return null;
    Vec3 start = atBlock(level, source, nozzle);
    var passage =
        new ClipContext(
            start,
            center,
            ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,
            CollisionContext.empty());
    if (level.clip(passage).getType() != HitResult.Type.MISS) return null;
    return new Exhaust(start, center, center.subtract(start).normalize());
  }

  private static final class SableProjection {
    private static Vec3 world(Level level, Vec3 position) {
      return dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level, position);
    }

    private static Vec3 fromBlock(Level level, BlockPos source, Vec3 position) {
      // A point beyond a block face at a plot edge can fall outside the owning sub-level's
      // reservation.
      var ship = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, source);
      return ship == null ? position : ship.logicalPose().transformPosition(position);
    }
  }
}
