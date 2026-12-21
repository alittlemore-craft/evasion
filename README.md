# A Little More: Evasion

Evasion adds smoke screens, dodging, short-range teleportation, revealing powder, signal rockets and throwing knives.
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
- 🌀 **Blink Phial.** Found in strongholds, ancient cities and trial chambers.
  Hold Use to aim and release to teleport. Press Esc or switch items to cancel.
  A cyan check marks solid footing, amber arrows warn of a fall and a red
  cross marks a blocked target. Aim near the top of a ledge to land on it
  or into open air for full range. Your character crouches or crawls to fit
  low openings. Gliding or hanging from an Endurance grappling hook prevents
  aiming. Trying to blink while hanging leaves the hook attached and starts
  no cooldown.
- ✨ **Revealing Powder.** Craft two doses from glowstone dust, sugar and paper.
  Throw a dose to strip invisibility from everyone within 2.5 blocks of
  impact, including allies and the thrower.
- 🗡️ **Throwing Knives.** A knife thrown straight up can hit the thrower
  on its way down. A hit on a creature consumes the knife. If a knife
  thrown in Survival sticks in a block, any player with inventory space
  can pick it up by touching it within 60 seconds.
- 🚀 **Smoke Signal Rockets.** Launch from a block or dispenser to mark
  a position with thin smoke. Add dye in the crafting grid to set its color.
- 🌬️ **Smoke Dispersers.** A thrown disperser or a nearby Wind Charge
  briefly thins the smoke. A new cloud can cover the area again.

### Blink upgrades

The phial has no durability cost. All ranks share a cooldown. The smithing
table consumes one item in each slot and returns the upgraded phial.

| Result | Template slot | Base | Addition | Range | Cooldown |
| --- | --- | --- | --- | --- | --- |
| Blink Phial | Found in chests | | | 16 blocks | 16 s |
| Blink Phial II | Ender Pearl | Blink Phial | Diamond | 20 blocks | 14 s |
| Blink Phial III | Popped Chorus Fruit | Blink Phial II | End Crystal | 24 blocks | 12 s |

## Smoke screens

| Smoke trail | Generator outlet |
| --- | --- |
| ![A moving airship leaves a smoke screen behind it](media/airship.png) | ![A smoke generator releases smoke from a ship](media/outlet.png) |

## Play

**Minecraft 1.21.1 · NeoForge 21.1.248 · Java 21.** Install the same version on the client and server.
Equipment is in the **Evasion** Creative tab. Commands use the `evasion`
namespace, for example `/give @s evasion:throwing_knife`.

Back up your world before replacing the old JAR. Evasion reads saved
`smoke_screens` IDs and the original `aeroscapes_reimagine:smoke_arrow`.
Update mod dependencies, data packs and resource packs to use `evasion`.
To roll back, restore the backup with the previous mod version.

[Player guide](https://alittlemore-craft.github.io/docs/en/mods/smoke-screens/) · [Руководство](https://alittlemore-craft.github.io/docs/ru/mods/smoke-screens/) · [Gallery](https://alittlemore-craft.github.io/docs/en/mods/smoke-screens/gallery/) · [Integrations](https://alittlemore-craft.github.io/docs/en/mods/smoke-screens/integrations/) · [Changelog](CHANGELOG.md)

## Integrations

| Mod | Install on | What it adds | How to use it |
| --- | --- | --- | --- |
| Create | Both | A powered generator produces a continuous screen lasting 30 seconds per section | Drive the rear shaft. Supply Smoke Medium by bottle or pump through a side port. Leave 2.5 blocks clear in front. |
| Create | Both | The advanced generator holds eight buckets and produces a larger screen lasting 60 seconds per section | Connect it like the basic generator. It uses twice as much medium. |
| Create Big Cannons 5.11.7 + Create | Both | Smoke shells and non-damaging Small Smoke Rounds | Use two Smoke Charges for a shell. Craft rounds in batches of four. The first impact creates a cloud with a 2.5-block radius for four seconds. |
| Sable + Create | Both | Smoke stays at the release point as the ship moves | Run a generator on a moving ship to lay a trail. |
| Iron's Spells 'n Spellbooks | Both | Revealing Powder dispels True Invisibility | Throw a dose at the invisible player. |
| Jade | Client | Dense smoke conceals target information | Aim through the cloud to check visibility. |
| Punchy | Client | Slipstep Phial hand animation | Use the phial on the ground. |
| [Held Models](https://github.com/alittlemore-craft/held-models#play) | Client | 3D equipment and nocked Smoke Arrows | Install Modefite and Puzzle and enable the items in Held Models. |
| Refined Tools | Client | Alternative bow and crossbow models | Use with Modefite and disable Held Models. |
| Sound Physics Remastered | Client | Environmental effects on smoke sounds | Enable sound processing for cloud formation and dispersal. |
| Aeroscapes Reimagine | Modpack | Survival progression for escapes and smoke weapons | Learn Slipstep and Aimed Blink in the Ranger tree. The Slipstep phial and all three Blink phials are inactive in Survival. Unlock Smoke Arrow to use smoke arrows and bombs. |

## Credits

Extracted from Aeroscapes Reimagine. Released under [GPL-3.0-or-later](LICENSE).
See [the notices](src/main/resources/META-INF/NOTICE.txt).
