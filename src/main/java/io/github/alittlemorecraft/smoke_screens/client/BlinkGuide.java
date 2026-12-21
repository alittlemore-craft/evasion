package io.github.alittlemorecraft.smoke_screens.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.alittlemorecraft.smoke_screens.AimedBlink;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class BlinkGuide {
  private static final int INK = 0xbe291c4b;
  private static final int LIGHT = 0xfff6ffff;
  private static final int VIOLET = 0xffb293ff;
  private static @Nullable Vector4f hand;
  private static @Nullable Ring ring;
  private static float intensity;
  private static float seconds;
  private static boolean valid;
  private static boolean supported;
  private final VertexConsumer vertices;
  private final Matrix4f pose;
  private final float unit;

  private BlinkGuide(RenderGuiEvent.Pre event) {
    var graphics = event.getGuiGraphics();
    vertices = graphics.bufferSource().getBuffer(RenderType.gui());
    pose = graphics.pose().last().pose();
    unit = graphics.guiHeight() / 900f;
  }

  static void clear() {
    hand = null;
    ring = null;
  }

  // The hand and level use different projection matrices. Read both in the same frame,
  // before the HUD, so camera bob, FOV and the mirrored grip all move the light together.
  static void source(PoseStack stack, float effort) {
    var clip =
        new Matrix4f(RenderSystem.getProjectionMatrix())
            .mul(RenderSystem.getModelViewMatrix())
            .mul(stack.last().pose())
            .transform(new Vector4f(0, 0, 0, 1));
    if (clip.w > .001f && clip.isFinite()) {
      hand = clip.div(clip.w);
      intensity = effort;
    }
  }

  private record Ring(Vector4f center, Vector4f u, Vector4f v) {
    static @Nullable Ring project(RenderLevelStageEvent event, AimedBlink.Target target) {
      var point = target.marker().subtract(event.getCamera().getPosition());
      var matrix = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
      var center = matrix.transform(new Vector4f(point.toVector3f(), 1));
      if (!center.isFinite() || center.w <= .05f) return null;
      var normal = target.normal();
      if (normal.lengthSqr() < .001) return new Ring(center, new Vector4f(0), new Vector4f(0));
      var axis = Math.abs(normal.y) < .9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
      var u = normal.cross(axis).normalize();
      var v = normal.cross(u).normalize();
      // Keep the ring legible at both ends of the range. Scale both world axes
      // together so even a grazing view retains the plane's foreshortening.
      float focal = Math.abs(event.getProjectionMatrix().m11()) * 450;
      float radius = Mth.clamp(.36f, 18 * center.w / focal, 52 * center.w / focal);
      radius = Math.min(radius, center.w * .25f);
      return new Ring(
          center,
          matrix.transform(new Vector4f(u.scale(radius).toVector3f(), 0)),
          matrix.transform(new Vector4f(v.scale(radius).toVector3f(), 0)));
    }
  }

  static void target(RenderLevelStageEvent event, AimedBlink.Target target, float age) {
    ring = Ring.project(event, target);
    valid = target.valid();
    supported = target.supported();
    seconds = age / 20;
  }

  @SubscribeEvent
  public static void draw(RenderGuiEvent.Pre event) {
    if (ring == null) return;
    var graphics = event.getGuiGraphics();
    float x = graphics.guiWidth() * .5f;
    float y = graphics.guiHeight() * .5f;
    int color = !valid ? 0xffff5368 : supported ? 0xff42f4f7 : 0xffffb544;
    var guide = new BlinkGuide(event);
    var end = ring.center();
    float tx = x * (1 + end.x / end.w);
    float ty = y * (1 - end.y / end.w);
    if (hand != null && intensity > .01f) {
      float sx = x * (1 + hand.x);
      float sy = y * (1 - hand.y);
      guide.arc(sx, sy, tx, ty, color);
      guide.halo(sx, sy, color);
    }
    guide.marker(tx, ty, x, y, color);
    graphics.flush();
  }

  private void arc(float sx, float sy, float tx, float ty, int color) {
    float lift = (float) Math.min(96 * unit, Math.hypot(sx - tx, sy - ty) * .38);
    for (int pass = 0; pass < 3; pass++) {
      float x = sx, y = sy;
      for (int i = 1; i <= 48; i++) {
        float t = i / 48f;
        float nx = sx + t * (tx - sx);
        float ny = sy + t * (ty - sy) - 4 * t * (1 - t) * lift;
        line(
            x,
            y,
            nx,
            ny,
            (pass == 0 ? 8 : pass == 1 ? 4 : 1.25f) * intensity,
            pass == 0 ? INK : pass == 1 ? color : LIGHT);
        x = nx;
        y = ny;
      }
    }
    for (int k = 0; k < 3; k++) {
      float t = (seconds * .71f + k / 3f) % 1;
      float tail = Math.max(0, t - .045f);
      float x = sx + t * (tx - sx);
      float y = sy + t * (ty - sy) - 4 * t * (1 - t) * lift;
      line(
          x,
          y,
          sx + tail * (tx - sx),
          sy + tail * (ty - sy) - 4 * tail * (1 - tail) * lift,
          4 * intensity,
          LIGHT);
      star(x, y, (8 - 4 * t) * intensity, LIGHT);
    }
  }

  private void halo(float x, float y, int color) {
    float r = unit * intensity;
    for (int i = 0; i < 8; i++) {
      double angle = i * Math.PI / 4 + seconds * 1.24;
      float px = x + 34 * r * (float) Math.cos(angle);
      float py = y + 18 * r * (float) Math.sin(angle) - 6 * r * (float) Math.cos(angle);
      for (int j = 1; j <= 7; j++) {
        double a = angle + .064 * j;
        float nx = x + 34 * r * (float) Math.cos(a);
        float ny = y + 18 * r * (float) Math.sin(a) - 6 * r * (float) Math.cos(a);
        line(px, py, nx, ny, 4 * intensity, i % 2 == 0 ? VIOLET : color);
        px = nx;
        py = ny;
      }
      float t = (seconds * .82f + i * .618f) % 1;
      star(
          x + (float) Math.cos(i * 16 + seconds) * (12 + 32 * t) * r,
          y - 68 * t * r + (float) Math.sin(9 * i) * 8 * r,
          (1 + 3 * (float) Math.sin(t * Math.PI)) * intensity,
          i % 2 == 0 ? VIOLET : color);
    }
    star(x, y, 16 * intensity, color);
    star(x, y, 9 * intensity, LIGHT);
  }

  private void marker(float x, float y, float halfWidth, float halfHeight, int color) {
    var center = ring.center();
    var u = ring.u();
    var v = ring.v();
    boolean free = u.lengthSquared() == 0;
    float top = y, bottom = y;
    for (int pass = 0; pass < 2; pass++) {
      float width = pass == 0 ? 8 : 4;
      int ink = pass == 0 ? INK : color;
      float px = 0, py = 0;
      for (int i = 0; i <= 48; i++) {
        float c = (float) Math.cos(i * Math.PI / 24);
        float s = (float) Math.sin(i * Math.PI / 24);
        float w = center.w + c * u.w + s * v.w;
        float nx = free ? x + 23 * unit * c : halfWidth * (1 + (center.x + c * u.x + s * v.x) / w);
        float ny = free ? y + 10 * unit * s : halfHeight * (1 - (center.y + c * u.y + s * v.y) / w);
        if (i > 0) line(px, py, nx, ny, width, ink);
        top = Math.min(top, ny);
        bottom = Math.max(bottom, ny);
        px = nx;
        py = ny;
      }
      if (!valid) {
        line(x - 37 * unit, top - 30 * unit, x - 16 * unit, top - 9 * unit, width, ink);
        line(x - 37 * unit, top - 9 * unit, x - 16 * unit, top - 30 * unit, width, ink);
      } else if (supported) {
        line(x - 41 * unit, top - 18 * unit, x - 32 * unit, top - 9 * unit, width, ink);
        line(x - 32 * unit, top - 9 * unit, x - 13 * unit, top - 29 * unit, width, ink);
      } else
        for (int i = 0; i < 2; i++) {
          float row = bottom + (11 + 15 * i) * unit;
          line(x - 11 * unit, row, x, row + 8 * unit, width, ink);
          line(x, row + 8 * unit, x + 11 * unit, row, width, ink);
        }
    }
  }

  private void star(float x, float y, float size, int color) {
    float radius = size * unit;
    line(x - radius, y, x + radius, y, size * .52f, color);
    line(x, y - radius, x, y + radius, size * .52f, color);
  }

  private void line(float ax, float ay, float bx, float by, float width, int color) {
    float dx = bx - ax, dy = by - ay;
    float length = (float) Math.hypot(dx, dy);
    if (length < .0001f) return;
    float nx = -dy * width * .5f * unit / length;
    float ny = dx * width * .5f * unit / length;
    vertices.addVertex(pose, ax + nx, ay + ny, 0).setColor(color);
    vertices.addVertex(pose, bx + nx, by + ny, 0).setColor(color);
    vertices.addVertex(pose, bx - nx, by - ny, 0).setColor(color);
    vertices.addVertex(pose, ax - nx, ay - ny, 0).setColor(color);
  }
}
