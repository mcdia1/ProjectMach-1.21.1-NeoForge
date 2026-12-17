<p align="center">
  <img src="file_00000000d5b08211a9984085f7cf716c.png" alt="ProjecT MACH" width="560">
</p>

<h1 align="center">ProjecT MACH</h1>

<h3 align="center">Minecraft 1.21.1 · NeoForge Port</h3>

<p align="center">
  Flight systems · Visual effects · NeoForge adaptation
</p>

<p align="center"><em>Any sufficiently advanced technology is indistinguishable from magic. — Arthur C. Clarke</em></p>

<p align="center">
  <a href="dist/"><img alt="Mod version 1.0.9" src="https://img.shields.io/badge/Version-1.0.9-2563eb?style=flat-square"></a>
  <img alt="Minecraft 1.21.1" src="https://img.shields.io/badge/Minecraft-1.21.1-4C9A2A?style=flat-square">
  <img alt="NeoForge 21.1.172+" src="https://img.shields.io/badge/NeoForge-21.1.172%2B-E67E22?style=flat-square">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-007396?style=flat-square">
  <a href="LICENSE"><img alt="GPL-3.0-only" src="https://img.shields.io/badge/License-GPL--3.0--only-10B981?style=flat-square"></a>
  <a href="https://github.com/mcdia1/ProjectMach-1.21.1-NeoForge/stargazers"><img alt="GitHub stars" src="https://img.shields.io/github/stars/mcdia1/ProjectMach-1.21.1-NeoForge?style=flat-square&amp;logo=github&amp;color=8B5CF6"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> · <strong>English</strong>
  · <a href="dist/">JAR Builds</a>
  · <a href="https://github.com/mcdia1/ProjectMach-1.21.1-NeoForge/issues">Issues</a>
  · <a href="https://b23.tv/tEX3aS9">Bilibili</a>
  · <a href="https://github.com/YppahnU982desuwa/project-mach">Upstream</a>
</p>

---

## Project Information / 项目信息

- Minecraft: 1.21.1
- NeoForge: 21.1.172
- Java: 21
- Original Author: [YppahnU982](https://github.com/YppahnU982desuwa/project-mach)
- Port Maintainer: **Mortis_Mutsumi**
  - GitHub: [mcdia1](https://github.com/mcdia1)
  - Bilibili: [Mortis_Mutsumi](https://b23.tv/tEX3aS9)

## Build & Run / 编译与运行

Requires JDK 21, a complete Gradle project, and internet access to download NeoForge, Curios, and ModDevGradle.

```bash
gradle wrapper --gradle-version 8.10.2
./gradlew build
```

Skip the first command if the Gradle Wrapper is already available. On Windows, use `gradlew.bat build`.

Expected output: `build/libs/ProjecT-MACH-1.0.9.jar`. Place it in the `mods/` directory.

Development test client: `./gradlew runClient`.

> These commands are retained from the original README. The current repository root does not contain the complete Gradle build files; the build project must be restored before a successful build from a fresh clone can be expected.

## Porting Notes / 移植说明

- Mixin configurations (`projectmach.mixins.json`, `projectmach.ysm.mixins.json`) were rebuilt from the original 1.20.1 JAR's lists (no refmap: NeoForge 1.21.1 uses Mojang names). `LegacyPilotDataMixin` (old save migration) was added to the common list.
- The original JAR contains four mixin classes that its configuration did not list: `GameRendererRollMixin`, `HandBobTermMixin`, `HandProbeMixin`, and `ItemInHandRollMixin`. They are retained in the source but are not enabled, as in the original. Add them to the `client` list to enable them.
- Recipes, advancements, and Curios tags were converted to the 1.21 data layout (`recipe/`, `advancement/`, `tags/item/`, `id` instead of `item` where applicable); `pack_format` = 34.
- Payload registration does not call `.optional()`. To allow clients with this mod to join NeoForge servers without it, change `event.registrar(VERSION)` to `event.registrar(VERSION).optional()` in `ContrailNetwork` and `SurvivalNetwork`, and test actual compatibility.
- The original README refers to decompilation and adaptation reports in `docs/`; this directory is not present in the current repository root.

## License / 许可证

The copyrightable contributions controlled by the Minecraft 1.21.1 NeoForge port maintainer are licensed under the [GNU General Public License, version 3 only (GPL-3.0-only)](LICENSE). The port software as a combined work is distributed under GPL-3.0-only to the extent that the relevant rights permit. Commercial and non-commercial use, modification and redistribution are permitted under the GPL. When distributing covered binaries or modified covered works, comply with the applicable GPL requirements, including providing corresponding source as required and retaining copyright and license notices. No additional non-commercial restriction is imposed.

The original upstream MIT license remains intact. Existing valid license grants and separate third-party licenses are unaffected. See [LICENSE-NOTICE.md](LICENSE-NOTICE.md) for attribution and license scope. Sounds and textures with unverified authorization must not be publicly redistributed without the necessary permission.
