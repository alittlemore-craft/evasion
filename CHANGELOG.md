# Evasion changelog

[Русский](CHANGELOG.ru.md)

## 0.1.0.alpha.8

- Smoke fades where it meets blocks, removing sharp lines across generator casings and the ground.
- Searching recipes during a resource reload no longer draws the Ponder key prompt in the background.
- The Revealing Device has a light brass casing with four turquoise lenses. Its lid seam and the trim on both smoke generators no longer flicker.
- Ponder shows how to detect invisible players with Revealing Powder and the Revealing Device. With Create, it also shows how to run both smoke generators.
- The Revealing Device spends one dose of Revealing Powder when it detects an invisible player. For 10 seconds it dispels Invisibility and True Invisibility on all players within six blocks, even through walls and decks.
- Smoke generators now save distance, radius and mode together. Cancel discards all edits.
- With an empty main hand, a bottle of smoke medium in the off hand now refills the generator.
- Emergency mode releases a large cloud every 10 seconds while the shaft turns and the outlet is clear. Each burst costs 500 mB of smoke medium or 4,000 mB for an advanced generator.

## 0.1.0.alpha.7

- The mod ID and command namespace changed from `smoke_screens` to `evasion`. Items, generators, projectiles and unlocked recipes carry over.
- A world backup is required before updating. Rollback requires that backup and the previous mod version.
- Added the Blink Phial to strongholds, ancient cities and trial chambers.
- The Blink reticle shows the landing spot, warns of a fall and marks unreachable targets.
- Aiming at a ledge lets players land on top. Blinking into open air uses the full range and preserves fall distance.
- Two smithing upgrades increase Blink range from 16 to 20 and 24 blocks and reduce the cooldown from 16 to 14 and 12 seconds.
- Blink is unavailable while hanging from an Endurance grappling hook. An attempt leaves the hook attached and starts no cooldown.
- Revealing Powder dispels Invisibility and True Invisibility within 2.5 blocks, including on allies and the thrower.
- Knives thrown straight up now fall back down. In Survival, knives stuck in blocks can be recovered for one minute. A hit on a creature consumes the knife.

## 0.1.0.alpha.6

- The Mods screen now shows the Evasion icon.

## 0.1.0.alpha.5

- Smoke Bombs now take one or more dyes in the crafting grid. New dyes blend with the existing cloud color.
- A water cauldron removes the color from one item per water level. Undyed items use no water.
- With Create Big Cannons, a new crafting grid recipe yields four Small Smoke Rounds. First contact with a block or entity creates four seconds of smoke without damage, explosions or block changes.
- Integrations can call `SmokeArrows.createSmallCloud` on the server for a neutral cloud with a 2.5-block radius. Calls in range can renew it to 80 ticks once every 20 ticks, preserving its position, density and dispersal.

## 0.1.0.alpha.4

- Renamed Smoke Screens to Evasion and retained its existing game IDs.
- Added the Slipstep Phial. The dash covers up to ten blocks forward or backward, clears one-block steps and leaves smoke at the starting point.
- Added the Throwing Knife. A hit deals six points of base damage, shown in the tooltip.
- Added dyeable Smoke Signal Rockets that launch from blocks and dispensers. Bombs, dispersers, knives and signal rockets follow the Held Models setting in flight.
- Added inventory art for the phial, knife, cartridge and rocket.
- Existing Scout's Compasses become ordinary compasses.
- Vanilla crossbows now fire smoke arrows. Dispensers now launch smoke bombs and cartridges.
- Added two smoke generators, fluid supply through Create, and shared tactical smoke for Create Big Cannons smoke shells. The advanced generator holds eight buckets.
- Generator smoke now covers more of the gaps between billows. The renderer reuses the order of emissions and skips sections outside the camera view.
- Generator couplings rotate with the drive shaft. Soft puffs spread from the nozzle into a continuous trail.
- Added controls for smoke generators. Holding right-click on the top square opens settings for the trail’s starting distance (one to five blocks) and smoke radius (at least one block). The advanced generator supports a larger radius.
- Widened the smoke generator’s setting tracks. The inactive row shows its saved value while the other setting is being adjusted.
- Each stretch of generator smoke stays where it was released and fades independently. It lasts 30 seconds from the basic generator or 60 seconds from the advanced one.
- Nearby players receive smoke state in batches when it changes.
- Create Big Cannons' smoke shell takes two smoke charges in its existing crafting pattern.

## 0.1.0.alpha.3

- Redrew the inventory icons for the smoke arrow, bomb, charge, and disperser. The smoke arrow has a straight diagonal silhouette in the inventory and on the Creative tab.
- Smoke arrows now appear on the bowstring as the bow is drawn, including for nearby players. The duplicate arrow in the other hand is hidden.

## 0.1.0.alpha.2

- The Smoke Screens Creative tab now lists one stack of each of the four items, including in Aeroscapes Reimagine. The same items can be crafted with different smoke radii and durations.
- Smoke gradually loses and recovers density when affected by a disperser or Wind Charge. The weakened cloud keeps more detail obscured.
- Combined smoke billows and cover in one renderer to eliminate artifacts from the extra particle layer.
- Moved the artwork to the Smoke Screens namespace. Existing smoke arrows keep their saved item ID.

## 0.1.0.alpha.1

This label identifies the first 1.4.4 development build. Its original JAR reported `0.1.0`.

- Added hand-thrown smoke bombs and smoke arrows for bows. Smoke charge recipes offer six combinations of radius and duration.
- Thrown Smoke Dispersers and Wind Charge bursts thin existing smoke for both sides. Fresh clouds can restore cover. Hostile mobs regain normal sight through weakened smoke.
- Nearby figures remain visible in dense smoke, while names and targeting overlays stay hidden. Smoke deployment and dispersal have distinct sounds.
- Smoke arrows deploy at the impact point on moving ships and airborne whale remains. The cloud stays in place when the ship moves away.
