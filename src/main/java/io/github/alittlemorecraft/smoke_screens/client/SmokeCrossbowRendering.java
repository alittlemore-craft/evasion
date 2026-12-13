package io.github.alittlemorecraft.smoke_screens.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class SmokeCrossbowRendering implements SpriteSource {
  private static final SpriteSourceType TYPE =
      new SpriteSourceType(MapCodec.unit(SmokeCrossbowRendering::new));
  private static final ResourceLocation ORIGINAL =
      ResourceLocation.withDefaultNamespace("item/crossbow_arrow");
  private static final ResourceLocation LOADED =
      ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "item/loaded_smoke_crossbow");
  private static final ModelResourceLocation FLAT = ModelResourceLocation.standalone(LOADED);
  private static final ModelResourceLocation CANISTER =
      ModelResourceLocation.standalone(
          ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "item/nocked_smoke_canister"));
  private static final Map<BakedModel, BakedModel> REFINED = new IdentityHashMap<>();

  @SubscribeEvent
  public static void registerSprites(RegisterSpriteSourceTypesEvent event) {
    event.register(
        ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "loaded_smoke_crossbow"), TYPE);
  }

  @SubscribeEvent
  public static void registerModels(ModelEvent.RegisterAdditional event) {
    event.register(FLAT);
    event.register(CANISTER);
  }

  @SubscribeEvent
  public static void reloadModels(ModelEvent.BakingCompleted event) {
    REFINED.clear();
  }

  public static BakedModel flat(BakedModel original) {
    if (!original.getParticleIcon(ModelData.EMPTY).contents().name().equals(ORIGINAL))
      return original;
    var manager = Minecraft.getInstance().getModelManager();
    var flat = manager.getModel(FLAT);
    return flat == manager.getMissingModel() ? original : flat;
  }

  public static BakedModel refined(ResourceLocation id, BakedModel original) {
    if (!id.getNamespace().equals("minecraft")) return original;
    return switch (id.getPath()) {
      case "item/crossbow_arrow" -> flat(original);
      case "item/bows/held_crossbow_arrow",
          "item/bows/held_crossbow_multishot",
          "item/alternative/crossbow/held_crossbow_arrow",
          "item/alternative/crossbow/held_crossbow_multishot" ->
          REFINED.computeIfAbsent(original, SmokeCrossbowRendering::addCanister);
      default -> original;
    };
  }

  private static BakedModel addCanister(BakedModel original) {
    var manager = Minecraft.getInstance().getModelManager();
    var canister = manager.getModel(CANISTER);
    if (canister == manager.getMissingModel()) return original;
    var random = RandomSource.create(0);
    var quads = new ArrayList<>(original.getQuads(null, null, random, ModelData.EMPTY, null));
    quads.addAll(canister.getQuads(null, null, random, ModelData.EMPTY, null));
    return new LoadedCrossbow(original, List.copyOf(quads));
  }

  @Override
  public SpriteSourceType type() {
    return TYPE;
  }

  @Override
  public void run(ResourceManager manager, Output output) {
    var texture = ORIGINAL.withPath(path -> "textures/" + path + ".png");
    manager
        .getResource(texture)
        .ifPresent(resource -> output.add(LOADED, loader -> compose(loader, resource)));
  }

  private static @Nullable SpriteContents compose(SpriteResourceLoader loader, Resource resource) {
    return loader.loadSprite(
        LOADED,
        resource,
        (id, frame, image, metadata) -> {
          if (image.getWidth() == 16 && image.getHeight() == 16) {
            // The vanilla arrow runs from the upper-left tip along the center rail.
            image.setPixelRGBA(4, 3, 0xff806f54);
            image.setPixelRGBA(3, 4, 0xffa99475);
            image.setPixelRGBA(4, 4, 0xffc6b28b);
            image.setPixelRGBA(5, 4, 0xff577b99);
            image.setPixelRGBA(4, 5, 0xff8bb2c6);
            image.setPixelRGBA(5, 5, 0xff6c90aa);
            image.setPixelRGBA(6, 5, 0xff466379);
            image.setPixelRGBA(5, 6, 0xff6c90aa);
            image.setPixelRGBA(6, 6, 0xff655743);
            image.setPixelRGBA(6, 7, 0xffa99475);
            image.setPixelRGBA(7, 6, 0xff806f54);
          }
          return new SpriteContents(id, frame, image, metadata);
        });
  }

  private static final class LoadedCrossbow extends BakedModelWrapper<BakedModel> {
    private final List<BakedQuad> quads;

    private LoadedCrossbow(BakedModel original, List<BakedQuad> quads) {
      super(original);
      this.quads = quads;
    }

    @Override
    public List<BakedQuad> getQuads(
        @Nullable BlockState state, @Nullable Direction side, RandomSource random) {
      return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(
        @Nullable BlockState state,
        @Nullable Direction side,
        RandomSource random,
        ModelData data,
        @Nullable RenderType renderType) {
      return side == null ? quads : originalModel.getQuads(state, side, random, data, renderType);
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
      return List.of(this);
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
      originalModel.applyTransform(context, pose, leftHand);
      return this;
    }
  }
}
