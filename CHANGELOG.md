# Evasion changelog

[Русский](CHANGELOG.ru.md)

## 0.1.0.alpha.4

- Renamed Smoke Screens to Evasion and retained its existing game IDs.
- Added the Slipstep Phial. Dash up to ten blocks forward or backward, cross one-block steps and leave smoke at the starting point.
- Added the Throwing Knife. A hit deals six points of base damage, shown in the tooltip.
- Added dyeable Smoke Signal Rockets that launch from blocks and dispensers. Bombs, dispersers, knives and signal rockets follow the Held Models setting in flight.
- Added inventory art for the phial, knife, cartridge and rocket.
- Existing Scout's Compasses become ordinary compasses.
- Added vanilla crossbow smoke arrows and dispenser bombs and cartridges.
- Added two smoke generators, fluid supply through Create, and shared tactical smoke for Create Big Cannons smoke shells. The advanced generator holds eight buckets.
- Generator smoke now covers more of the gaps between billows. The renderer reuses the order of emissions and skips sections outside the camera view.
- Generator couplings rotate with the drive shaft. Soft puffs spread from the nozzle into a continuous trail.
- Hold right-click on the square at the top of a generator to adjust the start of the trail from one to five blocks away and the smoke radius from one block up. The advanced generator supports a larger radius.
- Widened the smoke generator's setting tracks. The inactive row shows its saved value while you adjust the other setting.
- Each stretch of generator smoke stays where it was released and fades independently. It lasts 30 seconds from the basic generator or 60 seconds from the advanced one.
- Nearby players receive smoke state in batches when it changes.
- Create Big Cannons' smoke shell takes two smoke charges in its existing crafting pattern.

## 0.1.0.alpha.3

- Redraw the inventory icons for the smoke arrow, bomb, charge, and disperser. The smoke arrow has a straight diagonal silhouette in the inventory and on the Creative tab.
- Show the smoke arrow on the bowstring while drawing, including to nearby players. Hide the duplicate ammo in the other hand.

## 0.1.0.alpha.2

- Find one stack of each of the four items in the Smoke Screens Creative tab, including in Aeroscapes Reimagine. Craft different radii and durations using the same items.
- Smoke gradually loses and recovers density when affected by a disperser or Wind Charge. The weakened cloud keeps more detail obscured.
- Combine the billows and cover in one renderer to avoid artifacts from the extra particle layer.
- Move the artwork to the Smoke Screens namespace. Existing smoke arrows keep their saved item ID.

## 0.1.0.alpha.1

This label identifies the first 1.4.4 development build. Its original JAR reported `0.1.0`.

- Throw smoke bombs by hand or shoot smoke arrows from a bow. Craft charges with six combinations of radius and duration.
- Throw a Smoke Disperser or burst a Wind Charge to thin existing smoke for both sides. Fresh clouds can restore cover. Hostile mobs regain normal sight through weakened smoke.
- See nearby bodies inside dense smoke while names and targeting overlays stay hidden. Smoke deployment and dispersal have distinct sounds.
- Smoke arrows deploy at the impact point on moving ships and airborne whale remains. The cloud stays in place when the ship moves away.
