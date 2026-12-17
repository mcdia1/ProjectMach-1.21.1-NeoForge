<p align="center">
  <img src="file_00000000d5b08211a9984085f7cf716c.png" alt="ProjecT MACH" width="560">
</p>

<h1 align="center">ProjecT MACH</h1>

<h3 align="center">Minecraft 1.21.1 · NeoForge 高版本移植</h3>

<p align="center">
  飞行系统 · 视觉特效 · NeoForge 适配
</p>

<p align="center"><em>「任何足够先进的科技，都与魔法无异。」——亚瑟·克拉克</em></p>

<p align="center">
  <a href="dist/"><img alt="Mod version 1.0.9" src="https://img.shields.io/badge/Version-1.0.9-2563eb?style=flat-square"></a>
  <img alt="Minecraft 1.21.1" src="https://img.shields.io/badge/Minecraft-1.21.1-4C9A2A?style=flat-square">
  <img alt="NeoForge 21.1.172+" src="https://img.shields.io/badge/NeoForge-21.1.172%2B-E67E22?style=flat-square">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-007396?style=flat-square">
  <a href="LICENSE"><img alt="GPL-3.0-only" src="https://img.shields.io/badge/License-GPL--3.0--only-10B981?style=flat-square"></a>
  <a href="https://github.com/mcdia1/ProjectMach-1.21.1-NeoForge/stargazers"><img alt="GitHub stars" src="https://img.shields.io/github/stars/mcdia1/ProjectMach-1.21.1-NeoForge?style=flat-square&amp;logo=github&amp;color=8B5CF6"></a>
</p>

<p align="center">
  <strong>简体中文</strong> · <a href="README.en.md">English</a>
  · <a href="dist/">模组构建产物</a>
  · <a href="https://github.com/mcdia1/ProjectMach-1.21.1-NeoForge/issues">问题反馈</a>
  · <a href="https://b23.tv/tEX3aS9">Bilibili</a>
  · <a href="https://github.com/YppahnU982desuwa/project-mach">原版项目</a>
</p>

---

## 项目信息 / Project Information

- Minecraft：1.21.1
- NeoForge：21.1.172
- Java：21
- 原作者（Original Author）：[YppahnU982](https://github.com/YppahnU982desuwa/project-mach)
- 移植维护者（Port Maintainer）：**Mortis_Mutsumi**
  - GitHub：[mcdia1](https://github.com/mcdia1)
  - Bilibili：[Mortis_Mutsumi](https://b23.tv/tEX3aS9)

## 编译与运行 / Build & Run

需要 JDK 21、完整的 Gradle 工程及网络连接，以下载 NeoForge、Curios 和 ModDevGradle 等依赖。

```bash
gradle wrapper --gradle-version 8.10.2
./gradlew build
```

如果已有 Gradle Wrapper，无需执行第一条命令。Windows 下使用 `gradlew.bat build`。

预期构建产物：`build/libs/ProjecT-MACH-1.0.9.jar`，将其放入 `mods/` 目录。

开发环境测试客户端：`./gradlew runClient`。

> 上述命令沿用原 README 的构建说明。当前仓库根目录未发现完整的 Gradle 构建文件，因此需要先补齐构建工程，不能保证仅克隆当前仓库即可完成编译。

## 移植说明 / Porting Notes

- Mixin 配置（`projectmach.mixins.json`、`projectmach.ysm.mixins.json`）根据原版 1.20.1 JAR 的配置列表重建。NeoForge 1.21.1 使用 Mojang 命名，因此未使用 refmap。公共配置列表新增了用于旧存档迁移的 `LegacyPilotDataMixin`。
- 原版 JAR 包含四个未列入配置的 Mixin 类：`GameRendererRollMixin`、`HandBobTermMixin`、`HandProbeMixin`、`ItemInHandRollMixin`。移植版保留其源码，但与原版一样不启用；如需启用，可将其加入配置的 `client` 列表。
- 配方、进度及 Curios 标签已转换为 1.21 数据目录结构（`recipe/`、`advancement/`、`tags/item/`，相关字段由 `item` 改为 `id`）；`pack_format` 为 34。
- 网络 Payload 注册未调用 `.optional()`。若希望安装本模组的客户端连接未安装本模组的 NeoForge 服务端，可在 `ContrailNetwork` 和 `SurvivalNetwork` 中将 `event.registrar(VERSION)` 改为 `event.registrar(VERSION).optional()`，并验证实际兼容性。
- 原 README 将反编译与适配阶段的报告记录在 `docs/`；当前仓库根目录未发现该目录。

## 许可证 / License

本项目中由移植维护者拥有授权权利的新增及修改代码采用 [GPL-3.0-only（GNU 通用公共许可证第 3 版）](LICENSE)。在相关权利允许的范围内，移植软件整体按 GPL-3.0-only 分发。允许商业及非商业使用、修改与分发；分发受 GPL 约束的作品时须履行相应的源码提供、许可及版权声明义务。不附加禁止商用条款。

原版 MIT 授权、既有合法授权及第三方独立许可不受影响。有关署名与许可范围，请参阅 [LICENSE-NOTICE.md](LICENSE-NOTICE.md)。音效、纹理等未确认授权的资源须取得相应许可后方可公开分发。
