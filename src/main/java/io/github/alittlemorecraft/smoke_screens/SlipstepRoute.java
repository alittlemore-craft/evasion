package io.github.alittlemorecraft.smoke_screens;

import java.util.List;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

final class SlipstepRoute {
  static final double PROBE_DISTANCE = 0.25;
  private static final double MAX_HEIGHT = 1.0;
  private static final double EPSILON = 1.0E-5;

  private SlipstepRoute() {}

  record Step(double rise, Vec3 forward, double fall) {}

  static @Nullable Step next(ServerLevel level, Player player, Vec3 forward) {
    AABB start = player.getBoundingBox();
    AABB search = start.expandTowards(forward).inflate(0, MAX_HEIGHT + EPSILON, 0);
    var border = level.getWorldBorder();
    if (search.minX < border.getMinX()
        || search.maxX > border.getMaxX()
        || search.minZ < border.getMinZ()
        || search.maxZ > border.getMaxZ()
        || !isLoaded(level, search)) {
      return null;
    }

    List<VoxelShape> entities = level.getEntityCollisions(player, search);
    if (fits(level, player, start, forward, entities)) {
      return supported(level, player, start.move(forward), forward, 0, entities);
    }
    double rise = collision(level, player, start, new Vec3(0, MAX_HEIGHT, 0), entities).y;
    if (rise <= EPSILON || !fits(level, player, start.move(0, rise, 0), forward, entities)) {
      return null;
    }
    return supported(level, player, start.move(forward).move(0, rise, 0), forward, rise, entities);
  }

  private static boolean isLoaded(ServerLevel level, AABB bounds) {
    for (int x = SectionPos.blockToSectionCoord(Mth.floor(bounds.minX));
        x <= SectionPos.blockToSectionCoord(Mth.floor(bounds.maxX));
        x++) {
      for (int z = SectionPos.blockToSectionCoord(Mth.floor(bounds.minZ));
          z <= SectionPos.blockToSectionCoord(Mth.floor(bounds.maxZ));
          z++) {
        if (level.getChunkSource().getChunkNow(x, z) == null) {
          return false;
        }
      }
    }
    return true;
  }

  private static @Nullable Step supported(
      ServerLevel level,
      Player player,
      AABB across,
      Vec3 forward,
      double rise,
      List<VoxelShape> entities) {
    double depth = MAX_HEIGHT + rise + EPSILON;
    double fall = collision(level, player, across, new Vec3(0, -depth, 0), entities).y;
    if (fall <= -depth || Math.abs(rise + fall) > MAX_HEIGHT + EPSILON) {
      return null;
    }
    // A mob can obstruct a fall but cannot serve as a step.
    if (level.noBlockCollision(player, across.move(0, fall - EPSILON, 0))) {
      return null;
    }
    return new Step(rise, forward, fall);
  }

  private static boolean fits(
      ServerLevel level, Player player, AABB start, Vec3 travel, List<VoxelShape> entities) {
    return collision(level, player, start, travel, entities).distanceToSqr(travel)
        < EPSILON * EPSILON;
  }

  private static Vec3 collision(
      ServerLevel level, Player player, AABB start, Vec3 travel, List<VoxelShape> entities) {
    return Entity.collideBoundingBox(player, travel, start, level, entities);
  }
}
