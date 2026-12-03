# ObbyAddons

## Development

Use JDK 25 and the checked-in Gradle wrapper. Run `./gradlew build` to compile, run the JUnit suite, and package the mod in `build/libs`. Run `./gradlew test` for tests alone or `./gradlew runClient` for a Fabric development client. The installed mod requires Fabric Language Kotlin in addition to its existing Fabric dependencies.

## Source layout

- `src/client/java` contains Minecraft and Fabric integration, mixins, features, commands, configuration, and HUD rendering.
- `src/main/java` and `src/main/kotlin` contain reusable code and independently testable logic. The Lootshare package contains parsing, inventory diffs, correlation, statistics, history, and HUD calculations.
- `src/test/java` and `src/test/kotlin` share the JUnit suite. Put gameplay fixtures in `src/test/resources/lootshare`. Keep the ordered structured events and the ticks needed to emit their decisions, remove player identifiers, and assert evidence and confidence as well as reward quantities. The repository ignores `*.log` by default.

Register client features through `FeatureManager` in `ObbyAddonsClient` and keep packet collection in the client source set. For a configurable HUD, follow `LootshareHud` and `HudEditorScreen` for render registration, settings, and an editor preview. Keep layout calculations independent of Minecraft so boundary and scale behavior can be tested without launching the game.

Both languages target JVM 25. Keep mapping-sensitive mixins and Fabric entrypoints in Java. Use `@JvmStatic` when moving a Java static API to a Kotlin object, `@JvmRecord` when Java callers rely on record accessors, and `@Throws` when Java callers handle a checked exception. Preserve Gson field names and legacy defaults in persisted records. Verify history compatibility and compare full ordered replay decisions when changing the Lootshare pipeline.

## Lootshare attribution modes

Conservative is the default. With experimental tracking enabled, select Balanced from the Lootshare Advanced settings or run `/oa lootshare mode balanced`. Balanced can infer an identified one-item inventory gain when a player slot packet follows the only nearby Lootshare notice in the same tick and there is no competing recorded evidence. This includes eligible gains from complete inventory updates. Timing and isolation provide circumstantial evidence of ownership. New rewards and profit totals use direct player inventory and hotbar gains in both modes. Lifetime totals preserve historical sack rewards. With debug logging enabled, `/oa lootshare sacks enable` records sack diagnostics for research. Historical replay remains available for comparison.

## License

This template is available under the CC0 license. Feel free to learn from it and incorporate it in your own projects.
