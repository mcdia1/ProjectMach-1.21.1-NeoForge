# ProjectMach-1.21.1-NeoForge
ProjectMach 1.21.1移植

- Minecraft 1.21.1 / NeoForge 21.1.172 / Java 21
- Original author: YppahnU982 (https://github.com/YppahnU982desuwa/project-mach)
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

## License / 许可证

The copyrightable contributions controlled by the Minecraft 1.21.1 NeoForge port maintainer are licensed under the [GNU General Public License, version 3 only (GPL-3.0-only)](LICENSE). The port software as a combined work is distributed under GPL-3.0-only to the extent that the relevant rights permit. Commercial and non-commercial use, modification and redistribution are permitted under the GPL. When distributing covered binaries or modified covered works, comply with the applicable GPL requirements, including providing corresponding source as required and retaining copyright and license notices. No additional non-commercial restriction is imposed.

The original upstream MIT license remains intact. Existing valid license grants and separate third-party licenses are unaffected. See [LICENSE-NOTICE.md](LICENSE-NOTICE.md) for attribution and license scope. Sounds and textures with unverified authorization must not be publicly redistributed without the necessary permission.

本项目中由移植维护者拥有授权权利的新增及修改代码采用 GPL-3.0-only（GNU 通用公共许可证第 3 版）。在相关权利允许的范围内，移植软件整体按 GPL-3.0-only 分发。允许商业及非商业使用、修改与分发；分发受 GPL 约束的作品时须履行相应的源码提供、许可及版权声明义务。不附加禁止商用条款。原版 MIT 授权、既有合法授权及第三方独立许可不受影响。音效、纹理等未确认授权的资源须取得相应许可后方可公开分发。
