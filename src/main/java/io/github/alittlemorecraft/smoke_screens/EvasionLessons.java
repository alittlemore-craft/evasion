package io.github.alittlemorecraft.smoke_screens;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import java.util.List;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

final class EvasionLessons implements PonderPlugin {
  static void register() {
    PonderIndex.addPlugin(new EvasionLessons());
  }

  @Override
  public String getModId() {
    return SmokeScreensMod.ID;
  }

  @Override
  public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
    helper
        .forComponents(List.of(RevealingDevice.ITEM.getId(), EvasionTools.POWDER.getId()))
        .addStoryBoard("revealing_device", EvasionLessons::reveal);
    if (ModList.get().isLoaded("create")) {
      helper.addStoryBoard(
          SmokeGenerator.BASIC_ITEM.getId(),
          "smoke_generator",
          (scene, util) -> Generators.run(scene, util, false));
      helper.addStoryBoard(
          SmokeGenerator.ADVANCED_ITEM.getId(),
          "advanced_smoke_generator",
          (scene, util) -> Generators.run(scene, util, true));
    }
  }

  private static void begin(SceneBuilder scene) {
    scene.configureBasePlate(0, 0, 7);
    scene.scaleSceneView(.85f);
    scene.showBasePlate();
    scene.idle(8);
  }

  private static void explain(SceneBuilder scene, Vec3 at, String text) {
    scene.overlay().showText(82).text(text).pointAt(at).attachKeyFrame();
    scene.idle(90);
  }

  private static void reveal(SceneBuilder scene, SceneBuildingUtil util) {
    scene.title("revealing_device", "Detecting invisible players");
    begin(scene);
    BlockPos device = new BlockPos(5, 1, 3);
    Vec3 lid = Vec3.atCenterOf(device).relative(Direction.UP, .5);
    scene.world().showSection(util.select().position(device), Direction.DOWN);
    scene.idle(12);
    scene
        .overlay()
        .showControls(lid, Pointing.DOWN, 45)
        .rightClick()
        .withItem(EvasionTools.POWDER.toStack());
    explain(scene, lid, "Use Revealing Powder on the device to load up to 16 doses.");
    scene.effects().indicateSuccess(device);
    scene.overlay().showControls(lid, Pointing.DOWN, 40).rightClick();
    explain(scene, lid, "Use an empty hand to check the supply and time remaining.");
    scene.world().showSection(util.select().fromTo(3, 1, 2, 3, 2, 4), Direction.DOWN);
    scene.idle(16);
    Vec3 target = new Vec3(1.5, 2, 3.5);
    scene
        .overlay()
        .chaseBoundingBoxOutline(
            PonderPalette.RED, "invisible", new AABB(1.2, 1, 3.2, 1.8, 2.8, 3.8), 88);
    explain(
        scene,
        target,
        "An invisible player within six blocks triggers the device, even through walls.");
    scene.effects().indicateSuccess(device);
    scene
        .effects()
        .emitParticles(
            target,
            scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.END_ROD, Vec3.ZERO),
            2,
            10);
    scene
        .world()
        .createEntity(
            level -> {
              ArmorStand figure = new ArmorStand(level, target.x, 1, target.z);
              figure.setShowArms(true);
              figure.setNoBasePlate(true);
              figure.setNoGravity(true);
              figure.setYRot(145);
              figure.setItemSlot(EquipmentSlot.HEAD, Items.LEATHER_HELMET.getDefaultInstance());
              figure.setItemSlot(
                  EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE.getDefaultInstance());
              return figure;
            });
    explain(
        scene,
        target,
        "One dose dispels both kinds of invisibility on all players in range for 10 seconds.");
    scene.markAsFinished();
  }

  private static final class Generators {
    private static void run(SceneBuilder builder, SceneBuildingUtil util, boolean advanced) {
      var scene = new CreateSceneBuilder(builder);
      if (advanced) scene.title("advanced_smoke_generator", "Running an advanced smoke generator");
      else scene.title("smoke_generator", "Running a smoke generator");
      begin(scene);
      BlockPos generator = new BlockPos(4, 1, 3);
      BlockPos shaft = generator.east();
      Vec3 port = Vec3.atCenterOf(generator).relative(Direction.NORTH, .5);
      Vec3 plate = Vec3.atCenterOf(generator).relative(Direction.UP, .5);
      Vec3 nozzle = Vec3.atCenterOf(generator).relative(Direction.WEST, .5);
      scene.world().showSection(util.select().position(generator), Direction.DOWN);
      scene.idle(12);
      scene.world().showSection(util.select().fromTo(shaft, shaft.east()), Direction.WEST);
      scene.idle(14);
      scene.world().setKineticSpeed(util.select().layer(1), 16);
      scene.effects().rotationDirectionIndicator(shaft);
      explain(
          scene,
          Vec3.atCenterOf(shaft),
          "Connect a rotating shaft at the back. Keep the space in front of the outlet clear.");
      scene
          .overlay()
          .showControls(port, Pointing.RIGHT, 45)
          .rightClick()
          .withItem(SmokeGenerator.BOTTLE.toStack());
      explain(scene, port, "Fill with Bottled Smoke Medium or pump the fluid through a side port.");
      smoke(scene, nozzle, false);
      explain(
          scene,
          nozzle,
          advanced
              ? "In Normal mode the larger screen lasts 60 seconds per section and uses twice as much medium."
              : "In Normal mode the generator lays a continuous screen. Each section lasts 30 seconds.");
      scene.overlay().showControls(plate, Pointing.DOWN, 60).rightClick();
      explain(
          scene,
          plate,
          "Tap the top plate to check the tank. Hold Use to adjust distance, radius and mode.");
      scene
          .overlay()
          .showOutline(PonderPalette.RED, "burst", util.select().position(generator), 80);
      explain(
          scene,
          plate,
          advanced
              ? "In Emergency mode, turn the shaft and press ‘Apply and fire’ for a 4,000 mB burst."
              : "In Emergency mode, turn the shaft and press ‘Apply and fire’ for a 500 mB burst.");
      smoke(scene, nozzle, true);
      explain(
          scene,
          nozzle,
          "Bursts repeat every 10 seconds while powered and supplied. Stop the shaft to pause.");
      scene.world().setKineticSpeed(util.select().layer(1), 0);
      scene.markAsFinished();
    }

    private static void smoke(SceneBuilder scene, Vec3 nozzle, boolean emergency) {
      var effects = scene.effects();
      effects.emitParticles(
          nozzle,
          effects.simpleParticleEmitter(ParticleTypes.SMOKE, new Vec3(-.18, 0, 0)),
          1,
          emergency ? 10 : 90);
      var plume =
          effects.particleEmitterWithinBlockSpace(
              ParticleTypes.LARGE_SMOKE, new Vec3(-.025, .018, 0));
      scene.idle(8);
      Vec3 center = nozzle.add(-2, 0, 0);
      effects.emitParticles(center, plume, 1, emergency ? 12 : 88);
      if (emergency) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
          effects.emitParticles(center.relative(direction, .85), plume, 2, 12);
        }
      }
    }
  }
}
