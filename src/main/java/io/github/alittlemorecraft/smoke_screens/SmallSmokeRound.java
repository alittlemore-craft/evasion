package io.github.alittlemorecraft.smoke_screens;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import rbasamoyai.createbigcannons.index.CBCMunitionPropertiesHandlers;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile;
import rbasamoyai.createbigcannons.munitions.autocannon.AutocannonProjectileRenderer;
import rbasamoyai.createbigcannons.munitions.autocannon.ap_round.APAutocannonRoundItem;
import rbasamoyai.createbigcannons.munitions.autocannon.config.AutocannonProjectilePropertiesComponent;
import rbasamoyai.createbigcannons.munitions.autocannon.config.InertAutocannonProjectileProperties;
import rbasamoyai.createbigcannons.munitions.config.components.BallisticPropertiesComponent;
import rbasamoyai.createbigcannons.munitions.config.components.EntityDamagePropertiesComponent;

final class SmallSmokeRound {
  private static final String NAME = "small_smoke_round";
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems(SmokeScreensMod.ID);
  private static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, SmokeScreensMod.ID);
  private static final DeferredItem<Round> ITEM = ITEMS.registerItem(NAME, Round::new);
  private static final DeferredHolder<EntityType<?>, EntityType<Effect>> EFFECT =
      ENTITIES.register(
          NAME,
          () -> {
            var builder = EntityType.Builder.<Effect>of(Effect::new, MobCategory.MISC);
            AbstractCannonProjectile.build(builder);
            return builder.build(SmokeScreensMod.ID + ":" + NAME);
          });

  private SmallSmokeRound() {}

  static void register(IEventBus bus) {
    ITEMS.register(bus);
    ENTITIES.register(bus);
    if (FMLEnvironment.dist == Dist.CLIENT) Client.register(bus);
  }

  static ItemStack stack() {
    return ITEM.toStack();
  }

  private static final class Client {
    static void register(IEventBus bus) {
      bus.addListener(
          (EntityRenderersEvent.RegisterRenderers event) ->
              event.registerEntityRenderer(EFFECT.get(), AutocannonProjectileRenderer::new));
    }
  }

  private static final class Round extends APAutocannonRoundItem {
    Round(Properties properties) {
      super(properties);
    }

    private InertAutocannonProjectileProperties defaults() {
      return CBCMunitionPropertiesHandlers.INERT_AUTOCANNON_PROJECTILE.getPropertiesOf(
          super.getEntityType(ItemStack.EMPTY));
    }

    @Override
    public EntityType<?> getEntityType(ItemStack stack) {
      return EFFECT.get();
    }

    @Override
    public AutocannonProjectilePropertiesComponent getAutocannonProperties(ItemStack stack) {
      return defaults().autocannonProperties();
    }

    @Override
    public AbstractAutocannonProjectile getAutocannonProjectile(ItemStack stack, Level level) {
      return new Effect(EFFECT.get(), level);
    }

    @Override
    public void appendHoverText(
        ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      super.appendHoverText(stack, context, tooltip, flag);
      tooltip.add(Component.translatable("item.smoke_screens.small_smoke_round.tooltip"));
    }
  }

  private static final class Effect extends AbstractAutocannonProjectile {
    Effect(EntityType<? extends Effect> type, Level level) {
      super(type, level);
    }

    @Override
    public EntityDamagePropertiesComponent getDamageProperties() {
      return EntityDamagePropertiesComponent.DEFAULT;
    }

    @Override
    protected BallisticPropertiesComponent getBallisticProperties() {
      return ITEM.get().defaults().ballistics();
    }

    @Override
    protected void clipAndDamage() {
      // Only observe the actual movement after CBC's tick. Never run its impact callbacks.
    }

    @Override
    public void tick() {
      var from = position();
      super.tick();
      if (!(level() instanceof ServerLevel level) || from.equals(position())) return;
      var block =
          level.clip(
              new ClipContext(
                  from, position(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
      var end = block.getLocation();
      var entity =
          ProjectileUtil.getEntityHitResult(
              this,
              from,
              end,
              new AABB(from, end).inflate(1),
              this::canHitEntity,
              Double.MAX_VALUE);
      if (entity == null && block.getType() == HitResult.Type.MISS) return;
      var contact = entity == null ? end : entity.getLocation();
      SmokeArrows.createSmallCloud(level, SmokeCoordinates.world(level, contact));
      discard();
    }
  }
}
