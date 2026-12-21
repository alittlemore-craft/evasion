package io.github.alittlemorecraft.smoke_screens;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.joml.Intersectiond;
import org.joml.Vector3d;

public final class AimedBlink {
  private AimedBlink() {}

  /** The feet clear the surface. The marker stays on it. A zero normal denotes open air. */
  public record Target(
      Vec3 point, @Nullable Pose pose, boolean supported, Vec3 marker, Vec3 normal) {
    public boolean valid() {
      return pose != null;
    }
  }

  static int range(int rank) {
    return 12 + 4 * rank;
  }

  static int recovery(int rank) {
    return 18 - 2 * rank;
  }

  /** Check player state on either side before opening or confirming a preview. */
  public static boolean canAim(Player player) {
    return player.isAlive()
        && !player.isPassenger()
        && !player.isSpectator()
        && !player.isSleeping()
        && !player.getAbilities().flying
        && !player.isFallFlying()
        && !player.isInWaterOrBubble()
        && !player.isInLava()
        && !player.isAutoSpinAttack()
        && player.getForcedPose() == null
        && !BlinkIntegrations.gliding(player)
        && !BlinkIntegrations.hanging(player);
  }

  /**
   * Resolve the destination from the current server aim. The caller starts the cooldown on success.
   */
  public static boolean blink(ServerPlayer player, int rank) {
    return perform(player, aim(player, rank, 1));
  }

  /** Reject a stale preview. Never use client coordinates as a destination. */
  public static boolean blink(ServerPlayer player, int rank, Vec3 expected, boolean supported) {
    if (!Double.isFinite(expected.x)
        || !Double.isFinite(expected.y)
        || !Double.isFinite(expected.z)) return false;
    var target = aim(player, rank, 1);
    if (target.supported() != supported || target.point().distanceToSqr(expected) > .75 * .75)
      return false;
    return perform(player, target);
  }

  private static boolean perform(ServerPlayer player, Target target) {
    if (!target.valid()) return false;
    SlipstepMotion.interrupt(player);
    var pos = target.point();
    float fallDistance = player.fallDistance;
    var level = player.serverLevel();
    flash(level, player.position());
    player.setPose(target.pose());
    player.setDeltaMovement(Vec3.ZERO);
    player.connection.teleport(pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
    player.setOnGround(target.supported());
    if (target.supported()) player.resetFallDistance();
    else player.fallDistance = fallDistance;
    flash(level, pos);
    return true;
  }

  private static void flash(ServerLevel level, Vec3 at) {
    level.sendParticles(
        ParticleTypes.REVERSE_PORTAL, at.x, at.y + .65, at.z, 46, .26, .44, .26, .055);
    level.playSound(
        null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, .65F, 1.5F);
  }

  public static Target aim(Player player, int rank, float partial) {
    Vec3 eye = player.getEyePosition(partial);
    if (rank < 1 || rank > 3 || !canAim(player))
      return new Target(eye, null, false, eye, Vec3.ZERO);
    // The last movement packet updates yaw before the next head animation tick.
    Vec3 direction =
        player instanceof ServerPlayer
            ? Vec3.directionFromRotation(player.getXRot(), player.getYRot())
            : player.getViewVector(partial);
    return new Aim(player, player.getPosition(partial), eye, range(rank))
        .resolve(direction.normalize());
  }

  private record Surface(Vec3 point, Vec3 normal) {
    static Surface block(Level level, BlockPos block, Vec3 local, Direction face) {
      var point = SmokeCoordinates.atBlock(level, block, local);
      var outside = SmokeCoordinates.atBlock(level, block, local.relative(face, .1));
      return new Surface(point, outside.subtract(point).normalize());
    }

    Target blocked() {
      return new Target(point, null, false, point, normal);
    }

    Vec3 feet(double width, double height) {
      // Project half the upright body onto the surface normal, including tilted decks.
      double half = height * .5;
      double edge = (Math.abs(normal.x) + Math.abs(normal.z)) * width * .5;
      double gap = edge + Math.abs(normal.y) * half;
      return normal.y > .6
          ? point.add(0, edge / normal.y, 0)
          : point.add(normal.scale(gap)).add(0, -half, 0);
    }
  }

  private record Aim(Player player, Vec3 origin, Vec3 eye, int range) {
    private BlockHitResult clip(Vec3 from, Vec3 to) {
      return player
          .level()
          .clip(
              new ClipContext(
                  from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }

    Target resolve(Vec3 direction) {
      var travel = direction.scale(range);
      var hit = clip(eye, eye.add(travel));
      boolean missed = hit.getType() == HitResult.Type.MISS;
      var surface =
          missed
              ? new Surface(eye.add(travel), Vec3.ZERO)
              : Surface.block(
                  player.level(), hit.getBlockPos(), hit.getLocation(), hit.getDirection());
      var whale = BlinkIntegrations.whaleHit(player, eye, surface.point);
      if (whale != null) {
        var hull = new Surface(whale.position(), whale.normal());
        return whale.landing() == null
            ? hull.blocked()
            : fit(hull, whale.landing().add(0, .0001, 0));
      }
      // Translate the feet by the same vector as the eyes, even for scaled players.
      if (missed) return fit(surface, origin.add(travel));
      if (hit.getDirection().getAxis().isHorizontal() && surface.point.y >= eye.y - .001) {
        var top = ledge(hit);
        if (top != null) return top;
      }
      return fit(surface, null);
    }

    private @Nullable Target ledge(BlockHitResult hit) {
      var level = player.level();
      var block = hit.getBlockPos();
      var face = hit.getDirection();
      var shape =
          level.getBlockState(block).getCollisionShape(level, block, CollisionContext.of(player));
      // Only step over the visible lip of the struck shape. A detached roof or
      // another block behind a slit cannot serve as the top of this wall.
      for (var part : shape.toAabbs()) {
        var bounds = part.move(block);
        var contact = hit.getLocation();
        if (!bounds.inflate(1e-5).contains(contact) || bounds.maxY - contact.y > .65) continue;
        var lip = contact.with(Direction.Axis.Y, bounds.maxY);
        var outside =
            SmokeCoordinates.atBlock(level, block, lip.relative(face, .01).add(0, .01, 0));
        if (clip(eye, outside).getType() != HitResult.Type.MISS
            || BlinkIntegrations.whaleBlocks(level, eye, outside)) continue;
        var axis = face.getAxis();
        double depth = bounds.max(axis) - bounds.min(axis);
        double inset = Math.min(depth * .5, player.getBbWidth() * .5 + .05);
        var top = Surface.block(level, block, lip.relative(face, -inset), Direction.UP);
        if (top.normal.y <= .6) continue;
        var result = fit(top, null);
        if (result.supported()) return result;
      }
      return null;
    }

    private Target fit(Surface surface, @Nullable Vec3 fixedFeet) {
      var level = player.level();
      double limit = range * range + .001;
      if (eye.distanceToSqr(surface.point) > limit) return surface.blocked();
      for (var pose : player.getDismountPoses()) {
        var size = player.getDimensions(pose);
        var feet = fixedFeet == null ? surface.feet(size.width(), size.height()) : fixedFeet;
        double travel = origin.distanceToSqr(feet);
        if (travel < .01 || travel > limit) continue;
        var box = size.makeBoundingBox(feet).deflate(1.0E-7);
        if (!inBounds(level, box) || !level.noCollision(player, box) || intersects(player, box))
          continue;
        AABB below = box.move(0, -.002, 0);
        // Sky Fauna has already resolved a landing against the animated footprint.
        boolean onWhale = fixedFeet != null && surface.normal.y > .6;
        boolean supported =
            onWhale || !level.noBlockCollision(player, below) || intersects(player, below);
        var marker = supported && surface.normal.y <= .6 ? floor(feet) : surface;
        return new Target(feet, pose, supported, marker.point, marker.normal);
      }
      return surface.blocked();
    }

    private Surface floor(Vec3 feet) {
      var from = feet.add(0, .01, 0);
      var to = feet.add(0, -.01, 0);
      var hit = clip(from, to);
      if (hit.getType() != HitResult.Type.MISS)
        return Surface.block(
            player.level(), hit.getBlockPos(), hit.getLocation(), hit.getDirection());
      var whale = BlinkIntegrations.whaleHit(player, from, to);
      return whale != null
          ? new Surface(whale.position(), whale.normal())
          : new Surface(feet, new Vec3(0, 1, 0));
    }
  }

  private static boolean inBounds(Level level, AABB box) {
    if (box.minY < level.getMinBuildHeight()
        || box.maxY > level.getMaxBuildHeight()
        || !level.getWorldBorder().isWithinBounds(box)) return false;
    for (double x : new double[] {box.minX, box.maxX}) {
      for (double z : new double[] {box.minZ, box.maxZ}) {
        if (!level.isLoaded(BlockPos.containing(x, box.minY, z))) return false;
      }
    }
    return true;
  }

  private static boolean intersects(Player player, AABB box) {
    return (ModList.get().isLoaded("sable") && Deck.intersects(player.level(), box))
        || BlinkIntegrations.whaleIntersects(player, box);
  }

  private static final class Deck {
    private static final Vector3d X = new Vector3d(1, 0, 0);
    private static final Vector3d Y = new Vector3d(0, 1, 0);
    private static final Vector3d Z = new Vector3d(0, 0, 1);

    static boolean intersects(Level level, AABB box) {
      // Sable's fall probe uses lastPose and a narrower body. Test the full
      // landing box against the same pose that projected the target.
      for (var ship : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(box.inflate(1)))) {
        var pose = ship.logicalPose();
        var local = new BoundingBox3d(box).transformInverse(pose);
        var min = BlockPos.containing(local.minX, local.minY - 1, local.minZ);
        var max = BlockPos.containing(local.maxX, local.maxY, local.maxZ);
        var rotation = pose.orientation();
        var x = rotation.transformPositiveX(new Vector3d());
        var y = rotation.transformPositiveY(new Vector3d());
        var z = rotation.transformPositiveZ(new Vector3d());
        var body = center(box);
        var dimensions = halfSize(box);
        for (var pos : BlockPos.betweenClosed(min, max)) {
          var shape = level.getBlockState(pos).getCollisionShape(level, pos);
          for (var part : shape.toAabbs()) {
            var block = pose.transformPosition(center(part.move(pos)));
            if (Intersectiond.testObOb(body, X, Y, Z, dimensions, block, x, y, z, halfSize(part)))
              return true;
          }
        }
      }
      return false;
    }

    private static Vector3d center(AABB box) {
      Vec3 v = box.getCenter();
      return new Vector3d(v.x, v.y, v.z);
    }

    private static Vector3d halfSize(AABB box) {
      return new Vector3d(box.getXsize(), box.getYsize(), box.getZsize()).mul(.5);
    }
  }
}
