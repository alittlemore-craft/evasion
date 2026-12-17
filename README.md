# A Little More: Evasion

Break line of sight and cover a retreat with smoke.

![Diagram of a cloud interrupting a hostile mob’s line of sight to the player.](docs/media/sight-line.svg)

## Features

- Craft a **Smoke Charge** with paper and gunpowder. More gunpowder gives a
  wider cloud, while charcoal makes it last longer. Combine the charge with
  an arrow or a clay ball. The original smoke arrow recipe still works.
- Shoot a smoke arrow from a bow or vanilla crossbow. With Multishot, the
  center arrow carries the smoke charge. Crouch and use a loaded smoke
  crossbow to unload it. Throw a **Smoke Bomb** at your feet
  or launch it from a dispenser. A **Smoke Cartridge** deploys at the outlet.
- A **Smoke Bomb** of any variant takes one or more dyes in the crafting grid.
  Dye blends with the previous color. A water cauldron washes one item per
  water level and keeps its other properties.
- Find a **Slipstep Phial** in stronghold, ancient city or trial chamber chests.
  Use it on the ground to dodge up to ten blocks, or crouch to dodge backward.
  The dodge follows one-block rises and drops. A successful dodge leaves smoke
  at your starting point and starts a five-second
  cooldown. The phial has 24 uses and accepts Mending and Unbreaking.
- Use **Throwing Knives** at short range.
- Launch a **Smoke Signal Rocket** from a block or dispenser. Add dye at a
  crafting grid to choose a color. Its thin smoke marks a position.
- With **Create**, drive a smoke generator through its rear shaft and feed it
  **Smoke Medium** from a bottle or from a tank and pump connected to a side port.
  Leave 2.5 blocks of clearance in front of the outlet. The nozzle puffs toward
  a continuous trail, and each section lasts 30 seconds where it was released.
  The advanced generator holds eight buckets and spends twice as much medium
  on a larger screen that lasts 60 seconds per section. With Create
  Big Cannons 5.11.7, craft the smoke shell with two smoke charges to deploy the
  same tactical smoke.
- With Create Big Cannons 5.11.7, the **Small Smoke Round** creates a neutral
  cloud on first contact with a block or entity. It lasts four seconds and
  has a 2.5-block radius. The effect deals no damage, causes no explosion
  and leaves blocks intact. The crafting grid recipe yields four.
- Throw a **Smoke Disperser** into a cloud or burst a Wind Charge nearby to
  make the smoke briefly translucent. A fresh cloud can cover the area again.
- Dense smoke interrupts sight. Hostile mobs can keep following their last
  known path. Jade target information is hidden when smoke obstructs the view.

## Play

**Minecraft 1.21.1 · NeoForge 21.1.248 · Java 21.** Install the same JAR on the
client and server for multiplayer. Find the items in the **Evasion**
Creative tab. In Aeroscapes Reimagine, using the arrow or bomb in Survival
requires the **Smoke Arrow** talent.

The mod was previously named Smoke Screens. The loader ID and registered
equipment IDs carry over to Evasion. Replace the old JAR when updating.

[Player guide](https://alittlemore-craft.github.io/docs/en/mods/smoke-screens/) · [Руководство](https://alittlemore-craft.github.io/docs/ru/mods/smoke-screens/) · [Integration](https://alittlemore-craft.github.io/docs/en/mods/smoke-screens/integrations/)

[Changelog](CHANGELOG.md)

## Small clouds for integrations

Call `io.github.alittlemorecraft.smoke_screens.SmokeArrows.createSmallCloud(ServerLevel level, Vec3 center)`
on the server thread with a position in world coordinates. The method creates
a neutral cloud with a 2.5-block radius. It lasts 80 game ticks, syncs to
nearby players and disperses like ordinary smoke.

Clouds from Small Smoke Rounds and direct API calls share the same limit.
If any small cloud within 2.5 blocks in the same dimension was created or
renewed less than 20 ticks ago, the call returns `false`. The boundary counts. Otherwise the
call renews the nearest small cloud in range or creates one and returns
`true`. Renewal resets the remaining time to 80 ticks, keeping the same ID,
position, density and dispersal state. An unloaded level returns `false`.

## Credits

Extracted from Aeroscapes Reimagine. Released under [GPL-3.0-or-later](LICENSE).
See [the notices](src/main/resources/META-INF/NOTICE.txt).
