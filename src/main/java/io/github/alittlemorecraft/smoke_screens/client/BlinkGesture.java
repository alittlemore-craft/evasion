package io.github.alittlemorecraft.smoke_screens.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.alittlemorecraft.smoke_screens.AimedBlink;
import io.github.alittlemorecraft.smoke_screens.BlinkPhial;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class BlinkGesture {
  private static @Nullable Player owner;
  private static @Nullable InteractionHand casting;
  private static boolean phial;
  private static float transition;
  private static float previous;
  private static boolean lowering;

  private BlinkGesture() {}

  // Use the vanilla arm mesh with the player's own skin. Animation packs can replace the
  // shared PlayerRenderer arms, including their pivots, during the first-person pass.
  private static final class Arms {
    static final PlayerModel<AbstractClientPlayer> WIDE = bake(false);
    static final PlayerModel<AbstractClientPlayer> SLIM = bake(true);

    private static PlayerModel<AbstractClientPlayer> bake(boolean slim) {
      return new PlayerModel<>(
          PlayerModel.createMesh(CubeDeformation.NONE, slim).getRoot().bake(64, 64), slim);
    }
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void frame(RenderFrameEvent.Pre event) {
    BlinkGuide.clear();
    var game = Minecraft.getInstance();
    var player = game.player;
    if (player == null
        || player != owner
        || game.getCameraEntity() != player
        || game.screen != null) {
      casting = null;
      owner = player;
      if (player == null || game.getCameraEntity() != player || game.screen != null) return;
    }
    boolean using = player.getUseItem().getItem() instanceof BlinkPhial;
    boolean active = using || BlinkPreview.prepared();
    if ((active || casting != null) && !AimedBlink.canAim(player)) {
      casting = null;
      return;
    }
    float now = player.tickCount + game.getTimer().getGameTimeDeltaPartialTick(false);
    if (active) {
      var hand = using ? player.getUsedItemHand() : InteractionHand.OFF_HAND;
      if (casting != hand || phial != using) {
        phial = using;
        casting = hand;
        lowering = !phial && !player.getItemInHand(hand).isEmpty();
        transition = 0;
        previous = now;
      }
    } else if (casting == null) return;
    float step = Math.max(0, now - previous);
    previous = now;
    transition = Mth.clamp(transition + (active ? step : -step), 0, lowering ? 10 : 6);
    if (!active
        && (transition == 0
            || player.isUsingItem()
            || phial && !(player.getItemInHand(casting).getItem() instanceof BlinkPhial)))
      casting = null;
  }

  private static float progress() {
    float t = lowering ? Math.max(0, (transition - 4) / 6) : transition / 6;
    return t * t * (3 - 2 * t);
  }

  public static boolean owns(Player player, InteractionHand hand) {
    return casting != null && player == owner && hand == casting;
  }

  private static HumanoidArm side(Player player) {
    return casting == InteractionHand.MAIN_HAND
        ? player.getMainArm()
        : player.getMainArm().getOpposite();
  }

  @SubscribeEvent(priority = EventPriority.HIGH)
  public static void hand(RenderHandEvent event) {
    var game = Minecraft.getInstance();
    var player = game.player;
    if (player == null || !owns(player, event.getHand())) return;
    event.setCanceled(true);
    var matrices = event.getPoseStack();
    boolean right = side(player) == HumanoidArm.RIGHT;
    float sign = right ? 1 : -1;
    var stack = player.getItemInHand(event.getHand());
    boolean showItem = phial || lowering && transition < 4;
    float t = progress();
    float sway = (player.tickCount + event.getPartialTick()) * .2f;
    float low = lowering ? 1 - Math.min(transition / 4, 1) : 1;
    float x = sign * Mth.lerp(t, .44f, .33f) + .003f * Mth.sin(sway);
    float y =
        Mth.lerp(t, Mth.lerp(low, -.86f, lowering ? -.36f : -.255f), phial ? -.24f : -.19f)
            + .004f * Mth.cos(sway);
    float z = Mth.lerp(t, -.61f, -.75f);
    matrices.pushPose();
    try {
      matrices.translate(x, y, z);
      var skin = player.getSkin();
      if (!player.isInvisible()) {
        boolean slim = skin.model() == PlayerSkin.Model.SLIM;
        var model = slim ? Arms.SLIM : Arms.WIDE;
        var arm = right ? model.rightArm : model.leftArm;
        var sleeve = right ? model.rightSleeve : model.leftSleeve;
        arm.loadPose(PartPose.ZERO);
        sleeve.loadPose(PartPose.ZERO);
        var direction = new Vector3f(-sign * .51f, .72f - .17f * t, -.58f - .25f * t).normalize();
        matrices.pushPose();
        matrices.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), direction));
        matrices.scale(.62f, .62f, .62f);
        matrices.translate(sign * (slim ? .5f : 1) / 16, -8f / 16, 0);
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        arm.render(
            matrices,
            buffers.getBuffer(RenderType.entitySolid(skin.texture())),
            light,
            OverlayTexture.NO_OVERLAY);
        if (player.isModelPartShown(
            right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE))
          sleeve.render(
              matrices,
              buffers.getBuffer(RenderType.entityTranslucent(skin.texture())),
              light,
              OverlayTexture.NO_OVERLAY);
        matrices.popPose();
      }
      if (showItem && !stack.isEmpty()) {
        var context =
            right
                ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        var transform = itemTransform(player, stack, context, !right);
        // Align the bottle base with the fingers, including resource-pack display transforms.
        boolean flat = phial && transform.sprite();
        float scale = flat ? .39f : .78f;
        var base =
            transform
                .pose()
                .transformPosition(0, !phial ? 0 : flat ? -.44f : -.21f, 0, new Vector3f());
        if (flat) {
          // Vanilla's generated item faces away from the camera at the casting grip.
          matrices.mulPose(Axis.YP.rotationDegrees(sign * 68));
          matrices.mulPose(Axis.ZP.rotationDegrees(-sign * 14));
        }
        matrices.scale(scale, scale, scale);
        // Lower an occupied fist by the grip, keeping the top of the item clear of the knuckles.
        float grip = !phial ? .195f : flat ? .105f : .083f;
        matrices.translate(-base.x, grip - base.y, -base.z);
        game.gameRenderer.itemInHandRenderer.renderItem(
            player,
            stack,
            context,
            !right,
            matrices,
            event.getMultiBufferSource(),
            event.getPackedLight());
        matrices.mulPose(transform.pose());
        matrices.translate(0, transform.cork(), 0);
      } else matrices.translate(-sign * .032f, .091f, -.025f);
      BlinkGuide.source(matrices, t);
    } finally {
      matrices.popPose();
    }
  }

  private record Display(Matrix4f pose, boolean sprite) {
    float cork() {
      return sprite ? 7f / 16 : .28f;
    }
  }

  private static Display itemTransform(
      Player player, ItemStack item, ItemDisplayContext context, boolean left) {
    var transform = new PoseStack();
    var model =
        Minecraft.getInstance()
            .getItemRenderer()
            .getModel(item, player.level(), player, player.getId() + context.ordinal())
            .applyTransform(context, transform, left);
    var texture = model.getParticleIcon(ModelData.EMPTY).contents().name();
    boolean sprite =
        texture.getNamespace().equals(SmokeScreensMod.ID)
            && texture.getPath().startsWith("item/blink_phial")
            && !model.isGui3d();
    return new Display(transform.last().pose(), sprite);
  }

  public static boolean stowed(Player player, HumanoidArm arm) {
    return casting != null && owner == player && !phial && arm == side(player) && transition >= 4;
  }

  public static void pose(Player player, PlayerModel<?> model, float yaw, float pitch) {
    if (casting == null || player != owner) return;
    boolean right = side(player) == HumanoidArm.RIGHT;
    var arm = right ? model.rightArm : model.leftArm;
    float t = progress();
    arm.xRot = Mth.lerp(t, arm.xRot, (pitch - 84) * Mth.DEG_TO_RAD);
    arm.yRot = Mth.lerp(t, arm.yRot, (yaw + (right ? -9 : 9)) * Mth.DEG_TO_RAD);
    arm.zRot *= 1 - t;
    (right ? model.rightSleeve : model.leftSleeve).copyFrom(arm);
  }

  public static void capture(Player player, PlayerModel<?> model, PoseStack pose) {
    if (casting == null
        || player != owner
        || Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
    var arm = side(player);
    boolean left = arm == HumanoidArm.LEFT;
    pose.pushPose();
    try {
      model.translateToHand(arm, pose);
      pose.mulPose(Axis.XP.rotationDegrees(-90));
      pose.mulPose(Axis.YP.rotationDegrees(180));
      pose.translate((left ? -1 : 1) / 16f, .125f, -.625f);
      if (phial) {
        var context =
            left
                ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var display = itemTransform(player, player.getItemInHand(casting), context, left);
        pose.mulPose(display.pose());
        pose.translate(0, display.cork(), 0);
      }
      BlinkGuide.source(pose, progress());
    } finally {
      pose.popPose();
    }
  }
}
