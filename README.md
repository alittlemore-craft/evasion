# A Little More: Evasion

Evasion adds smoke screens, signal rockets, throwing knives and a short dodge.
Dense smoke blocks sight. Hostile mobs can still follow their last known path.

![Magenta and cyan smoke bombs obscure the shore](media/bombs.png)

## Features

- 💨 **Smoke Charges.** Craft with paper and gunpowder. Extra gunpowder
  increases the radius. Charcoal extends the duration.
- 🏹 **Smoke Arrows.** Combine a charge with an arrow and fire it from a bow
  or crossbow. Multishot puts smoke on the center arrow. Crouch and use
  the loaded crossbow to unload it.
- 💣 **Smoke Bombs and Cartridges.** Combine a charge with a clay ball for a
  throwable bomb. A dispenser launches a bomb or releases a cartridge at its outlet.
- 🎨 **Dyes.** Craft a bomb with one or more dyes to mix colors. A water
  cauldron washes one bomb per water level and preserves its other properties.
- 🧪 **Slipstep Phial.** Found in strongholds, ancient cities and trial chambers.
  Use on the ground to dodge up to ten blocks and leave smoke behind. Crouch
  to dodge backward. The path can cross one-block steps. The phial has 24 uses,
  a five-second cooldown and accepts Mending and Unbreaking.
- 🗡️ **Throwing Knives.** Throw at a nearby target for a short-range attack.
- 🚀 **Smoke Signal Rockets.** Launch from a block or dispenser to mark
  a position with thin smoke. Add dye in the crafting grid to set its color.
- 🌬️ **Smoke Dispersers.** A thrown disperser or a nearby Wind Charge
  briefly thins the smoke. A new cloud can cover the area again.

| Smoke trail | Generator outlet |
| --- | --- |
| ![A moving airship leaves a smoke screen behind it](media/airship.png) | ![A smoke generator releases smoke from a ship](media/outlet.png) |

## Play

**Minecraft 1.21.1 · NeoForge 21.1.248 · Java 21.** Install the same version on the client and server.
Equipment is in the **Evasion** Creative tab. When upgrading from Smoke
Screens, replace its JAR. Existing item IDs stay the same.

[Player guide](https://alittlemore-craft.github.io/docs/en/mods/smoke-screens/) · [Руководство](https://alittlemore-craft.github.io/docs/ru/mods/smoke-screens/) · [Gallery](https://alittlemore-craft.github.io/docs/en/mods/smoke-screens/gallery/) · [Integrations](https://alittlemore-craft.github.io/docs/en/mods/smoke-screens/integrations/) · [Changelog](CHANGELOG.md)

## Integrations

| Mod | Install on | What it adds | How to use it |
| --- | --- | --- | --- |
| Create | Both | A powered generator produces a continuous screen lasting 30 seconds per section | Drive the rear shaft. Supply Smoke Medium by bottle or pump through a side port. Leave 2.5 blocks clear in front. |
| Create | Both | The advanced generator holds eight buckets and produces a larger screen lasting 60 seconds per section | Connect it like the basic generator. It uses twice as much medium. |
| Create Big Cannons 5.11.7 + Create | Both | Smoke shells and non-damaging Small Smoke Rounds | Use two Smoke Charges for a shell. Craft rounds in batches of four. The first impact creates a cloud with a 2.5-block radius for four seconds. |
| Sable + Create | Both | Smoke stays at the release point as the ship moves | Run a generator on a moving ship to lay a trail. |
| Jade | Client | Dense smoke conceals target information | Aim through the cloud to check visibility. |
| Punchy | Client | Slipstep Phial hand animation | Use the phial on the ground. |
| [Held Models](https://github.com/alittlemore-craft/held-models#play) | Client | 3D equipment and nocked Smoke Arrows | Install Modefite and Puzzle and enable the items in Held Models. |
| Refined Tools | Client | Alternative bow and crossbow models | Use with Modefite and disable Held Models. |
| Sound Physics Remastered | Client | Environmental effects on smoke sounds | Enable sound processing for cloud formation and dispersal. |
| Aeroscapes Reimagine | Modpack | Survival progression for smoke weapons | Unlock the Smoke Arrow talent to use smoke arrows and bombs. |

## Credits

Extracted from Aeroscapes Reimagine. Released under [GPL-3.0-or-later](LICENSE).
See [the notices](src/main/resources/META-INF/NOTICE.txt).
