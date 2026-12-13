package io.github.alittlemorecraft.smoke_screens;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.CompositeModel;

final class KineticSmokeGeneratorClient {
  private static final ResourceLocation BASIC =
      ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "smoke_generator");
  private static final ResourceLocation ADVANCED =
      ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "advanced_smoke_generator");
  private static final PartialModel BASIC_COUPLING =
      PartialModel.of(BASIC.withPath("block/smoke_generator_coupling"));
  private static final PartialModel ADVANCED_COUPLING =
      PartialModel.of(ADVANCED.withPath("block/advanced_smoke_generator_coupling"));

  private KineticSmokeGeneratorClient() {}

  @SuppressWarnings("unchecked")
  private static BlockEntityType<KineticBlockEntity> chamberType() {
    // This client bridge is loaded with Create, when the shared type only constructs kinetic
    // chambers.
    return (BlockEntityType<KineticBlockEntity>) SmokeGenerator.chamberType();
  }

  static void registerVisual() {
    SimpleBlockEntityVisualizer.builder(chamberType())
        .factory(
            (context, kinetic, partialTick) -> {
              var state = kinetic.getBlockState();
              return new OrientedRotatingVisual<>(
                  context,
                  kinetic,
                  partialTick,
                  Direction.SOUTH,
                  driveFace(state),
                  Models.partial(coupling(state)));
            })
        .apply();
  }

  static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
    event.registerBlockEntityRenderer(chamberType(), CouplingRenderer::new);
  }

  static void bakeCasings(ModelEvent.ModifyBakingResult event) {
    var models = event.getModels();
    // Only the world models lose their baked coupling when a kinetic renderer is present.
    for (var id : new ResourceLocation[] {BASIC, ADVANCED}) {
      for (Direction direction : Direction.values()) {
        var key = new ModelResourceLocation(id, "facing=" + direction.getSerializedName());
        if (models.get(key) instanceof CompositeModel.Baked generator) {
          var casing = generator.getPart("casing");
          if (casing != null) models.put(key, casing);
        }
      }
    }
  }

  private static PartialModel coupling(BlockState state) {
    return SmokeGenerator.isAdvanced(state) ? ADVANCED_COUPLING : BASIC_COUPLING;
  }

  private static Direction driveFace(BlockState state) {
    return state.getValue(SmokeGenerator.FACING).getOpposite();
  }

  private static final class CouplingRenderer
      extends KineticBlockEntityRenderer<KineticBlockEntity> {
    private CouplingRenderer(BlockEntityRendererProvider.Context context) {
      super(context);
    }

    @Override
    protected SuperByteBuffer getRotatedModel(KineticBlockEntity blockEntity, BlockState state) {
      return CachedBuffers.partialFacing(coupling(state), state, driveFace(state));
    }
  }
}
