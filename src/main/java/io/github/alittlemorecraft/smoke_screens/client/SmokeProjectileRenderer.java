package io.github.alittlemorecraft.smoke_screens.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.alittlemorecraft.smoke_screens.EvasionTools;
import io.github.alittlemorecraft.smoke_screens.SmokeItems;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import io.github.alittlemorecraft.smoke_screens.ThrownKnife;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class SmokeProjectileRenderer {
  private static final FlightModel POWDER = new FlightModel("revealing_powder", 0.54F);
  private static final FlightModel BOMB = new FlightModel("smoke_bomb", 0.75F);
  private static final FlightModel DISPERSER = new FlightModel("smoke_disperser", 0.54F);
  private static final FlightModel KNIFE = new FlightModel("throwing_knife", 0.56F);
  private static final FlightModel SIGNAL = new FlightModel("signal_rocket", 0.56F);

  private SmokeProjectileRenderer() {}

  @SubscribeEvent
  public static void register(EntityRenderersEvent.RegisterRenderers event) {
    event.registerEntityRenderer(
        SmokeItems.PROJECTILE.get(),
        context ->
            new FlightRenderer<>(
                context,
                projectile ->
                    projectile.getItem().is(EvasionTools.POWDER.get())
                        ? POWDER
                        : SmokeItems.isDisperser(projectile.getItem()) ? DISPERSER : BOMB));
    event.registerEntityRenderer(
        EvasionTools.THROWN_KNIFE.get(), context -> new FlightRenderer<>(context, knife -> KNIFE));
  }

  @SubscribeEvent
  public static void itemColors(RegisterColorHandlersEvent.Item event) {
    event.register(
        (stack, layer) -> layer == 1 ? EvasionTools.signalColor(stack) : -1,
        EvasionTools.SIGNAL.get());
  }

  public static boolean renderSignal(
      FireworkRocketEntity rocket,
      ItemRenderer items,
      PoseStack pose,
      MultiBufferSource buffers,
      int light) {
    ItemStack stack = rocket.getItem();
    if (!stack.is(EvasionTools.SIGNAL.get())) return false;
    var model = SIGNAL.bakedModel();
    if (model == null) return false;
    SIGNAL.render(model, items, stack, rocket.getDeltaMovement(), pose, buffers, light);
    return true;
  }

  private record FlightModel(ModelResourceLocation location, float scale) {
    private FlightModel(String item, float scale) {
      this(
          ModelResourceLocation.standalone(
              ResourceLocation.fromNamespaceAndPath("held_models", "item/evasion/" + item)),
          scale);
    }

    private @Nullable BakedModel bakedModel() {
      // Held Models only registers this model during reload if the item has 3D enabled.
      var manager = Minecraft.getInstance().getModelManager();
      var model = manager.getModel(location);
      return model == manager.getMissingModel() ? null : model;
    }

    private void render(
        BakedModel model,
        ItemRenderer items,
        ItemStack stack,
        Vec3 velocity,
        PoseStack pose,
        MultiBufferSource buffers,
        int light) {
      Vec3 direction = velocity.normalize();
      pose.pushPose();
      try {
        // The working end of each mesh points along its positive Y axis.
        if (direction.lengthSqr() > 0) {
          pose.mulPose(
              new Quaternionf()
                  .rotationTo(
                      0, 1, 0, (float) direction.x, (float) direction.y, (float) direction.z));
        }
        pose.scale(scale, scale, scale);
        items.render(
            stack,
            ItemDisplayContext.NONE,
            false,
            pose,
            buffers,
            light,
            OverlayTexture.NO_OVERLAY,
            model);
      } finally {
        pose.popPose();
      }
    }
  }

  private static final class FlightRenderer<T extends ThrowableItemProjectile>
      extends EntityRenderer<T> {
    private final ItemRenderer items;
    private final ThrownItemRenderer<T> fallback;
    private final Function<T, FlightModel> flightModel;

    private FlightRenderer(EntityRendererProvider.Context context, Function<T, FlightModel> model) {
      super(context);
      items = context.getItemRenderer();
      fallback = new ThrownItemRenderer<>(context);
      flightModel = model;
    }

    @Override
    public void render(
        T projectile,
        float yaw,
        float partialTick,
        PoseStack pose,
        MultiBufferSource buffers,
        int light) {
      FlightModel flight = flightModel.apply(projectile);
      var model = flight.bakedModel();
      if (model == null && projectile instanceof ThrownKnife knife && knife.embedded()) {
        var direction = knife.direction().normalize();
        pose.pushPose();
        try {
          pose.mulPose(
              new Quaternionf()
                  .rotationTo(
                      1, 1, 0, (float) direction.x, (float) direction.y, (float) direction.z));
          pose.scale(.56F, .56F, .56F);
          items.renderStatic(
              knife.getItem(),
              ItemDisplayContext.NONE,
              light,
              OverlayTexture.NO_OVERLAY,
              pose,
              buffers,
              knife.level(),
              knife.getId());
        } finally {
          pose.popPose();
        }
        super.render(projectile, yaw, partialTick, pose, buffers, light);
        return;
      }
      if (model == null) {
        fallback.render(projectile, yaw, partialTick, pose, buffers, light);
        return;
      }
      if (projectile.tickCount < 2
          && entityRenderDispatcher.camera.getEntity().distanceToSqr(projectile) < 12.25) {
        return;
      }

      flight.render(
          model,
          items,
          projectile.getItem(),
          projectile instanceof ThrownKnife knife
              ? knife.direction()
              : projectile.getDeltaMovement(),
          pose,
          buffers,
          light);
      super.render(projectile, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T projectile) {
      return fallback.getTextureLocation(projectile);
    }
  }
}
