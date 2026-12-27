package io.github.alittlemorecraft.smoke_screens;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(SmokeScreensMod.ID)
public final class SmokeScreensMod {
  public static final String ID = "evasion";

  public SmokeScreensMod(IEventBus modBus) {
    modBus.addListener(LegacyIds::resolveRename);
    SmokeItems.register(modBus);
    RevealingDevice.register(modBus);
    EvasionTools.register(modBus);
    SlipstepMotion.register(modBus);
    SmokeGenerator.register(modBus);
    SmokeArrows.registerContent(modBus);
    SmokeBowAmmo.register(modBus);
    SmokeCrossbowAmmo.register(modBus);
  }
}
