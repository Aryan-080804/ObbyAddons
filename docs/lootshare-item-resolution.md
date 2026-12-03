# Lootshare item resolution replay

The previous resolver had 25 bundled entries and a bounded map of names observed in inventory. Sack-only items typically appeared in neither. The market cache supplies prices keyed by ID and does not index display names. The offline resolver now uses 5,692 item metadata rows and three Bazaar-confirmed shard listings. No new dependencies or runtime network requests were added. [Hypixel item metadata](https://api.hypixel.net/v2/resources/skyblock/items) · [Hypixel Bazaar listings](https://api.hypixel.net/v2/skyblock/bazaar)

## Sack row coverage

| Capture | Preexisting IDs | Resolved offline |
|---|---:|---:|
| Bayou regression | 2 | 18/18 |
| Third capture regression | 1 | 10/10 |
| Fourth capture, regression and both identical downloads | 0 | 33/33 |
| Fifth capture, compact regression | 0 | 0/0 |
| Fifth capture, full attachment | 2 | 198/198 |
| Post-Kotlin capture | 1 | 113/113 |

Both modes were replayed at windows of 3, 4, 5, and 6 ticks. Re-resolving the item IDs changed no confidence classifications, decision reasons, or evidence sequences. The 113 post-Kotlin sack rows remained unattributed. The historical capture format preserves the name but does not always record why an ID was empty, so offline replay cannot reconstruct an ambiguity in the player's observed inventory names. The live resolver leaves such conflicts unresolved and logs the candidates when available.

## Newly resolved in the post-Kotlin capture

| Display name | Canonical ID |
|---|---|
| Blue Ring | `BLUE_RING` |
| Broken Radar | `BROKEN_RADAR` |
| Bronze Bowl | `BRONZE_BOWL` |
| Can of Worms | `CAN_OF_WORMS` |
| Chum | `CHUM` |
| Clay Ball | `CLAY_BALL` |
| Enchanted Clay Ball | `ENCHANTED_CLAY_BALL` |
| Enchanted Lily Pad | `ENCHANTED_WATER_LILY` |
| Enchanted Raw Cod | `ENCHANTED_RAW_FISH` |
| Half-Eaten Mushroom | `HALF_EATEN_MUSHROOM` |
| Ink Sac | `INK_SACK` |
| Lily Pad | `WATER_LILY` |
| Raw Cod | `RAW_FISH` |
| Slimeball | `SLIME_BALL` |
| Torn Cloth | `TORN_CLOTH` |
| Whale Bait | `WHALE_BAIT` |

Alligator Skin was already resolved as `ALLIGATOR_SKIN`.

## Additional names newly resolved in earlier captures

| Display name | Canonical ID |
|---|---|
| Cicada Symphony Vinyl | `VINYL_CICADA_SYMPHONY` |
| Compost | `COMPOST` |
| Dung | `DUNG` |
| Earthworm Ensemble Vinyl | `VINYL_EARTHWORM_ENSEMBLE` |
| Enchanted Brown Mushroom | `ENCHANTED_BROWN_MUSHROOM` |
| Enchanted Cactus Green | `ENCHANTED_CACTUS_GREEN` |
| Enchanted Clay Block | `ENCHANTED_CLAY_BLOCK` |
| Enchanted Ice | `ENCHANTED_ICE` |
| Enchanted Ink Sac | `ENCHANTED_INK_SACK` |
| Enchanted Melon Slice | `ENCHANTED_MELON` |
| Enchanted Nether Wart | `ENCHANTED_NETHER_STALK` |
| Enchanted Packed Ice | `ENCHANTED_PACKED_ICE` |
| Enchanted Potato | `ENCHANTED_POTATO` |
| Enchanted Pumpkin | `ENCHANTED_PUMPKIN` |
| Enchanted Red Mushroom | `ENCHANTED_RED_MUSHROOM` |
| Enchanted Slimeball | `ENCHANTED_SLIME_BALL` |
| Enchanted Snow Block | `ENCHANTED_SNOW_BLOCK` |
| Enchanted Wheat | `ENCHANTED_WHEAT` |
| Enchanted Wild Rose | `ENCHANTED_WILD_ROSE` |
| Green Gift | `GREEN_GIFT` |
| Honey Jar | `HONEY_JAR` |
| Hunk of Ice | `ICE_HUNK` |
| Ice | `ICE` |
| Jelly | `JELLY` |
| Not Just a Pest Vinyl | `VINYL_BEETLE` |
| Plant Matter | `PLANT_MATTER` |
| Red Gift | `RED_GIFT` |
| Snow Block | `SNOW_BLOCK` |
| Tasty Cheese | `CHEESE_FUEL` |
| Walnut | `WALNUT` |
| White Gift | `WHITE_GIFT` |
