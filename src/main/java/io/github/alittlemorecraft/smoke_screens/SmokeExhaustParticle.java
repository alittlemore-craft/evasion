package io.github.alittlemorecraft.smoke_screens;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import io.github.alittlemorecraft.smoke_screens.client.SmokeCloudRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

final class SmokeExhaustParticle extends TextureSheetParticle {
  private static final int PUFF_COUNT = 4;
  private static final int PUFF_SPACING = 2;
  private static final int TEXTURE_COUNT = 3;
  private static final ResourceLocation PARTICLE_ATLAS =
      ResourceLocation.withDefaultNamespace("textures/atlas/particles.png");
  private static final ParticleRenderType MIST =
      new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tessellator, TextureManager textures) {
          RenderSystem.setShader(SmokeCloudRenderer::mistShader);
          RenderSystem.setShaderTexture(0, PARTICLE_ATLAS);
          RenderSystem.enableBlend();
          RenderSystem.defaultBlendFunc();
          RenderSystem.depthMask(false);
          return tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }
      };

  private final SpriteSet sprites;
  private final ExhaustPuff puffSource;
  private final Vec3 nozzle;
  private final Vec3 path;
  private final Vec3 side;
  private final AABB bounds;
  private final double distance;
  private final int travelTicks;
  private final int textureOffset;
  private final float initialRoll;
  private final int startLight;
  private final int endLight;
  private int puffLight;

  private record NozzlePose(Vec3 origin, Vec3 path) {}

  private SmokeExhaustParticle(
      ClientLevel level,
      double x,
      double y,
      double z,
      double dx,
      double dy,
      double dz,
      ExhaustPuff puffSource,
      SpriteSet sprites) {
    super(level, x, y, z);
    this.sprites = sprites;
    this.puffSource = puffSource;
    nozzle = new Vec3(x, y, z);
    path = new Vec3(dx, dy, dz).scale(SmokeGenerator.EXHAUST_VECTOR_SCALE);
    distance = path.length();
    Vec3 direction = path.normalize();
    Vec3 reference = Math.abs(direction.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
    side = direction.cross(reference).normalize();
    bounds = new AABB(nozzle, nozzle.add(path)).inflate(0.5);
    startLight = LevelRenderer.getLightColor(level, BlockPos.containing(nozzle));
    endLight =
        LevelRenderer.getLightColor(level, BlockPos.containing(nozzle.add(path).add(0, 0.6, 0)));
    travelTicks = Math.clamp(Mth.ceil(distance / 0.17), 8, 32);
    lifetime = travelTicks + PUFF_SPACING * (PUFF_COUNT - 1);
    textureOffset = random.nextInt(TEXTURE_COUNT);
    initialRoll = random.nextFloat() * Mth.TWO_PI;
    hasPhysics = false;
    setColor(0.7F, 0.68F, 0.65F);
    setSprite(sprites.get(0, TEXTURE_COUNT - 1));
  }

  static ParticleProvider<ExhaustPuff> provider(SpriteSet sprites) {
    return (puffSource, level, x, y, z, dx, dy, dz) ->
        new SmokeExhaustParticle(level, x, y, z, dx, dy, dz, puffSource, sprites);
  }

  @Override
  public ParticleRenderType getRenderType() {
    return MIST;
  }

  @Override
  public AABB getRenderBoundingBox(float partialTick) {
    var anchor = currentNozzle(partialTick);
    return anchor == null
        ? bounds
        : bounds.minmax(new AABB(anchor.origin(), anchor.origin().add(anchor.path())).inflate(0.5));
  }

  @Override
  protected int getLightColor(float partialTick) {
    return puffLight;
  }

  @Override
  public void render(VertexConsumer output, Camera camera, float partialTick) {
    var rotation = new Quaternionf();
    var eye = camera.getPosition();
    var forward = camera.getLookVector();
    var anchor = currentNozzle(partialTick);
    for (int puff = 0; puff < PUFF_COUNT; puff++) {
      float progress = (age + partialTick - puff * PUFF_SPACING) / travelTicks;
      if (progress <= 0 || progress >= 1) continue;
      double spread = (puff % 2 == 0 ? 0.09 : -0.09) * progress;
      Vec3 position = nozzle.add(path.scale(progress));
      // Young puffs follow the outlet, then drift into the world-space trail.
      if (anchor != null && progress < 0.68F) {
        position =
            position.lerp(
                anchor.origin().add(anchor.path().scale(progress)), 1 - fade(progress / 0.68F));
      }
      Vec3 offset = position.add(side.scale(spread)).subtract(eye);
      double depth = offset.x * forward.x() + offset.y * forward.y() + offset.z * forward.z();
      if (depth <= 0.05) continue;

      // Keep the billboard on the outlet side even when viewed directly into the nozzle.
      quadSize = Math.min(Mth.lerp(progress, 0.087F, 0.34F), (float) (0.64 * distance * progress));
      float nearFade = 1 - fade(((float) (quadSize / depth) - 0.14F) / 0.22F);
      float opacity = 0.64F * fade(progress / 0.075F) * fade((1 - progress) / 0.40F) * nearFade;
      if (opacity < 0.004F) continue;

      puffLight =
          LightTexture.pack(
              Math.round(
                  Mth.lerp(progress, LightTexture.block(startLight), LightTexture.block(endLight))),
              Math.round(
                  Mth.lerp(progress, LightTexture.sky(startLight), LightTexture.sky(endLight))));
      setAlpha(opacity);
      setSprite(sprites.get((textureOffset + puff) % TEXTURE_COUNT, TEXTURE_COUNT - 1));
      rotation.set(camera.rotation()).rotateZ(initialRoll + puff * 0.7F);
      renderRotatedQuad(
          output, rotation, (float) offset.x, (float) offset.y, (float) offset.z, partialTick);
    }
  }

  private @Nullable NozzlePose currentNozzle(float partialTick) {
    return ModList.get().isLoaded("sable")
        ? SableOutlet.pose(level, puffSource, distance, partialTick)
        : null;
  }

  private static final class SableOutlet {
    private static @Nullable NozzlePose pose(
        ClientLevel level, ExhaustPuff puff, double length, float partialTick) {
      if (!(Sable.HELPER.getContaining(level, puff.source()) instanceof ClientSubLevel ship)
          || !(level.getBlockEntity(puff.source()) instanceof SmokeGenerator.FluidChamber)
          || level.getBlockState(puff.source()).getValue(SmokeGenerator.FACING) != puff.facing()) {
        return null;
      }
      Vec3 local =
          Vec3.atCenterOf(puff.source())
              .relative(puff.facing(), SmokeCoordinates.GENERATOR_NOZZLE_OFFSET);
      var pose = ship.renderPose(partialTick);
      Vec3 world = pose.transformPosition(local);
      Vec3 downstream = pose.transformPosition(local.relative(puff.facing(), length));
      return new NozzlePose(world, downstream.subtract(world));
    }
  }

  private static float fade(float amount) {
    float clamped = Math.clamp(amount, 0.0F, 1.0F);
    return clamped * clamped * (3 - 2 * clamped);
  }
}
