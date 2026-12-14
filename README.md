# ProjectMach-1.21.1-NeoForge
ProjectMach 1.21.1移植

- Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21
- Original author: YppahnU982 (release vendor: Kiriha982)
- — Port: bilibili：Mortis_Mutsumi

## Build the jar

Needs JDK 21 and internet access (downloads NeoForge, Curios, ModDevGradle).

```
gradle wrapper --gradle-version 8.10.2    # once, if there is no gradlew yet
./gradlew build                            # Windows: gradlew.bat build
```

Output: `build/libs/ProjecT-MACH-1.0.9.jar` → put it into `mods/`.
Dev test client: `./gradlew runClient`.

## Notes

- Mixin configs (`projectmach.mixins.json`, `projectmach.ysm.mixins.json`) were rebuilt from the original 1.20.1 jar's lists (no refmap: NeoForge 1.21.1 uses Mojang names). `LegacyPilotDataMixin` (old save migration) was added to the common list.
- Original jar contains four mixin classes that its config did not list: `GameRendererRollMixin`, `HandBobTermMixin`, `HandProbeMixin`, `ItemInHandRollMixin`. They are kept in source but NOT enabled, same as the original. Add them to the "client" list to enable.
- Recipes / advancements / Curios tags were converted to the 1.21 data layout (`recipe/`, `advancement/`, `tags/item/`, `id` instead of `item`); `pack_format` = 34.
- Payload registration does not call `.optional()`; if you want clients with this mod to join NeoForge servers without it, change `event.registrar(VERSION)` to `event.registrar(VERSION).optional()` in `ContrailNetwork` and `SurvivalNetwork`.
- Reports from the decompile/adaptation step are in `docs/`.

