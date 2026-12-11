# Smoke Screens changelog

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
