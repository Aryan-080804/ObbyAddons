# Lootshare inventory-only replay

Compared historical replay with inventory-only replay using canonical item IDs, both attribution modes, and windows of 3–6 client ticks. The eight inputs were the four regression logs, the latest and fifth full captures, and two identical fourth-capture downloads. All inventory decisions matched, and inventory-only replay emitted zero sack decisions. The fourth capture had no inventory decisions in any copy.

Evidence lists are event sequence IDs. Tick offsets are relative to the inventory gain. Inference is the engine’s classification. The post-Kotlin Box of Junk has unknown ownership. The third-capture Titanoboa Box of Junk was manually confirmed.

| Capture | Tick / sequence | Reward | Mode and window | Decision | Evidence (tick offsets) | Reason |
|---|---|---|---|---|---|---|
| Bayou regression | 4862 / 10049 | Box of Junk ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Inferred | 10044 (-3) | single isolated post-notice inventory gain |
| Fifth capture regression | 2860 / 1865 | Box of Junk ×1 | ±3 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture regression | 2860 / 1865 | Box of Junk ×1 | ±4 both, ±5 both, ±6 both | Unattributed | 1860 (-4) | no rare drop or isolated inventory gain corroborates notice |
| Third capture regression | 18189 / 16625 | Ink Splat ×1 | ±4 both, ±5 both, ±6 both | Ambiguous | 16618 (-3), 16649 (+7) | competing activity: local ground pickup |
| Third capture regression | 18189 / 16625 | Ink Splat ×1 | ±3 both | Unattributed | None | no matching Lootshare notice |
| Third capture regression | 18715 / 17240 | Box of Junk ×3 | ±3 both, ±4 both, ±5 both, ±6 both | Inferred | 17234 (-2) | post-notice inventory gain matches named mob drop table |
| Post-Kotlin capture | 6505 / 2165 | Box of Junk ×1 | ±4 both, ±5 both, ±6 both | Ambiguous | 2157 (-4), 2161 (+0) | overlapping Lootshare notices |
| Post-Kotlin capture | 6505 / 2165 | Box of Junk ×1 | ±3 Balanced | Inferred | 2161 (+0) | balanced: single identified same-tick inventory gain with post-notice packet |
| Post-Kotlin capture | 6505 / 2165 | Box of Junk ×1 | ±3 Conservative | Unattributed | 2161 (+0) | no rare drop or isolated inventory gain corroborates notice |
| Post-Kotlin capture | 10386 / 3259 | Ink Splat ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Inferred | 3252 (-2), 3251 (-2) | rare drop corroborates generic notice |
| Post-Kotlin capture | 10462 / 3273 | Ink Splat ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 2860 / 1865 | Box of Junk ×1 | ±3 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 2860 / 1865 | Box of Junk ×1 | ±4 both, ±5 both, ±6 both | Unattributed | 1860 (-4) | no rare drop or isolated inventory gain corroborates notice |
| Fifth capture (full) | 3256 / 1969 | Festive Tiki Mask ✦ ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 3305 / 2025 | Renowned Clover Helmet ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 3388 / 2148 | Renowned Magma Lord Helmet ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 3682 / 2221 | Renowned Clover Helmet ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 5394 / 2667 | Enchanted Book ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | 2664 (+0) | no rare drop or isolated inventory gain corroborates notice |
| Fifth capture (full) | 6782 / 2998 | Overflowing Trash Can ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 8037 / 3294 | Ink Splat ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 8732 / 3471 | Ink Splat ×1 | ±3 both, ±4 both, ±5 both, ±6 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 9013 / 3554 | Poison Sample ×1 | ±6 both | Ambiguous | 3546 (-6), 3547 (-6), 3548 (-6) | overlapping Lootshare notices |
| Fifth capture (full) | 9013 / 3554 | Poison Sample ×1 | ±3 both, ±4 both, ±5 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 9070 / 3575 | Enchanted Book ×2 | ±3 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 9070 / 3575 | Enchanted Book ×2 | ±4 both, ±5 both, ±6 both | Unattributed | 3571 (-3), 3573 (+0) | no rare drop or isolated inventory gain corroborates notice |
| Fifth capture (full) | 9554 / 3697 | Calcified Heart ×1 | ±6 both | Ambiguous | 3689 (-5) | competing activity: local ground pickup |
| Fifth capture (full) | 9554 / 3697 | Calcified Heart ×1 | ±3 both, ±4 both, ±5 both | Unattributed | None | no matching Lootshare notice |
| Fifth capture (full) | 12853 / 4361 | Squid Boots ×1 | ±5 both, ±6 both | Ambiguous | 4354 (-5) | competing activity: local ground pickup |
| Fifth capture (full) | 12853 / 4361 | Squid Boots ×1 | ±4 both | Inferred | 4364 (+3), 4357 (-1) | rare drop corroborates generic notice |
| Fifth capture (full) | 12853 / 4361 | Squid Boots ×1 | ±3 both | Unattributed | 4364 (+3) | no rare drop or isolated inventory gain corroborates notice |
