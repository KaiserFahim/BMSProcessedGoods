# BMSProcessedGoods

Source-built integration between PixelProfiler's regular shop and SellGUI. `/sellall` and `/sellgui` quote the regular shop's live sell price, preserving exact Mythic/custom item identities, per-item quantities, and vanilla-item rejection. Named `minecraft:item_model` items must not be mistaken for their plain base material.

## Build

Requires Java 21+ and Maven: `mvn verify`. The build uses the public Paper API only. PixelProfiler, MythicMobs and SellGUI are runtime dependencies; their private source/JARs are not copied into this repository or shaded into the artifact.

Output: `target/BMSProcessedGoods-1.0.1-rc.1.jar`. Replace the old BMSProcessedGoods JAR, keep the existing product config, and restart. Back up the existing JAR/config first. PixelProfiler's API is resolved through its plugin classloader at runtime.

## Administration

- `/bmsgoodsadmin sync`: register exact current Mythic product templates, then reload the shop.
- `/bmsgoodsadmin audit`: check configured product identities, native shop prices, SellGUI prices and stacked quantities without modifying player inventory or balances.
- `/bmsgoodsadmin verifyprices`: compare effective buy/sell quotes with all configured prices, regular shop sell quotes with SellGUI/sellall quotes, and premium/key stock bounds. Current BMS deployment expects premium counters of 100 and key counters of 1000.

The build workflow tests and uploads review artifacts. It never publishes releases automatically. Candidate release assets remain in a draft until reviewed.

## Archive provenance

The original 5 December archive, manifest, source history and recovery scripts remain available for provenance. The historical installed JAR and recovered source were not previously build-equivalent; this update introduces a reproducible source build and checked-in regression/runtime verification.
