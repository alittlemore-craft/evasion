package io.github.alittlemorecraft.smoke_screens;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
final class SmokeGeneratorClient {
  private SmokeGeneratorClient() {}

  @SubscribeEvent
  public static void openGenerator(ScreenEvent.Opening event) {
    if (ModList.get().isLoaded("create")) GeneratorScreen.open(event);
  }

  @SubscribeEvent
  public static void hideOverlappingText(RenderGuiLayerEvent.Pre event) {
    var layer = event.getName();
    if ((layer.equals(VanillaGuiLayers.OVERLAY_MESSAGE)
            || layer.equals(VanillaGuiLayers.TITLE)
            || layer.equals(VanillaGuiLayers.CHAT))
        && ModList.get().isLoaded("create")
        && Minecraft.getInstance().screen instanceof GeneratorScreen) {
      event.setCanceled(true);
    }
  }

  @SubscribeEvent
  public static void registerExhaust(RegisterParticleProvidersEvent event) {
    event.registerSpriteSet(SmokeGenerator.EXHAUST_PUFF.get(), SmokeExhaustParticle::provider);
  }

  @SubscribeEvent
  public static void setupClient(FMLClientSetupEvent event) {
    event.enqueueWork(EvasionLessons::register);
    if (ModList.get().isLoaded("create")) {
      event.enqueueWork(KineticSmokeGeneratorClient::registerVisual);
    }
  }

  @SubscribeEvent
  public static void registerCouplingRenderer(EntityRenderersEvent.RegisterRenderers event) {
    if (ModList.get().isLoaded("create")) KineticSmokeGeneratorClient.registerRenderer(event);
  }

  @SubscribeEvent
  public static void bakeGeneratorCasings(ModelEvent.ModifyBakingResult event) {
    if (ModList.get().isLoaded("create")) KineticSmokeGeneratorClient.bakeCasings(event);
  }

  @SubscribeEvent
  public static void registerFluidAppearance(RegisterClientExtensionsEvent event) {
    event.registerFluidType(
        new IClientFluidTypeExtensions() {
          @Override
          public ResourceLocation getStillTexture() {
            return ResourceLocation.withDefaultNamespace("block/water_still");
          }

          @Override
          public ResourceLocation getFlowingTexture() {
            return ResourceLocation.withDefaultNamespace("block/water_flow");
          }

          @Override
          public int getTintColor() {
            return 0xFF655B49;
          }
        },
        SmokeGenerator.MEDIUM_TYPE.get());
  }
}
