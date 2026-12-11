# ProjectMach 的 Minecraft 1.21.1 / NeoForge 21.1.172 源码适配

1.20.1 MCPConfig 的 joined.tsrg 与同版本 Mojang client mappings 按混淆声明类、成员名及方法描述符连接。源码引用的 596 个不同 SRG 成员符号都获得了唯一 Mojang 名称。匹配结果支持使用 1.20.1 作为原版映射基线，附件没有加载器元数据可独立证明原作者构建时的精确补丁版本。实际使用的成员列表在 USED_MEMBER_NAMES.tsv。

| 范围 | 已保存的源代码修改 | 代表文件 |
| --- | --- | --- |
| 初始化与注册 | 注入 IEventBus 和 ModContainer，使用 NeoForge.EVENT_BUS、DeferredRegister、DeferredHolder 和 ModConfigSpec | ElytraFlightFx、ClientSetup、ModItems、FxConfig |
| 生存机制 | 燃料、过热和离线状态通过 DataComponents.CUSTOM_DATA 和 CustomData.update 回写，同名键保留。盔甲材质注册保留防御、韧性和修理材料 | MachCoreData、MachDriveItem、ModItems |
| 网络 | 两个 SimpleChannel 的 14 + 4 种消息已转换为方向明确的 CustomPacketPayload，注册 StreamCodec.ofMember，使用 IPayloadContext 和 PacketDistributor，保留序列化方法 | ContrailNetwork、SurvivalNetwork |
| Tick 与 UI | 使用客户端、服务端及渲染帧事件的 Pre/Post，HUD 使用 RenderGuiLayerEvent 与 VanillaGuiLayers，准星使用目标版本的精灵 | CameraController、HudRenderer、RealisticFlight |
| 渲染 | 迁移 Tesselator.begin、BufferBuilder.buildOrThrow、VertexConsumer 的位置、纹理、颜色和光照写入，适配 DeltaTracker，调整视图矩阵读取 | AfterburnerFx、ContrailRenderer、SelfModelWire、各 Hud 类 |
| Mixin | 对照目标 jar 的成员和调用指令，修改滚转注入位置、护甲渲染和玩家旋转签名、手部视角 Redirect 等 | GameRendererRollMixin、HumanoidArmorLayerMixin、PlayerRendererElytraPoseMixin、HandBobTermMixin |
| 可选依赖 | Curios 9.6.1 的装备读取返回 Optional。核对 Xaero 的 update 签名，检查 Distant Horizons 和 Iris 的反射接口，定位 YSM 的混淆变更 | CuriosCompat、XaeroTrackedFeed、DhCompat、ContrailRenderer、mixin/ysm |

## 本轮续作与验证

已从上传的暂停包逐项复核 382 个源文件的 SHA-256，再合并两部分适配工作副本。基线保留 191 个编译单元。适配树含 192 个编译单元，新增文件仅为旧 Forge 玩家数据读取钩子。原包结构与 Mod ID `projectmach` 保留。FILE_STATUS.tsv 中按路径列出两套源码指纹和编译输出覆盖情况。

### 玩家数据与网络

Forge 1.20.1 将实体的持久数据放在 `ForgeData`，NeoForge 21.1.172 在 `Entity.load` 中从 `NeoForgeData` 读取，之后调用玩家的 `readAdditionalSaveData`。新加的 `LegacyPilotDataMixin` 在该方法尾部调用 `MachPlayerData.readLegacyPilotData`。已有目标数据优先，仅深拷贝模组的 `ProjectMachPilot` 子树。用真实 CompoundTag 验证了缺键、错误类型、拷贝隔离、其他模组键和重复读取。物品沿用原有 MachFuel 等键，使用 CUSTOM_DATA 读写；原版 ItemStackComponentizationFix 会把未单独转换的物品标签纳入 minecraft:custom_data。玩家死亡与重生仍由 SurvivalEvents.onClone 复制记录。

逐项检查了 18 个 payload 的收发方向、36 个 encode/decode 方法体和读写尾迹采样的两个共享方法。旧版方法经匹配版本映射转换后，其编解码逻辑与适配源码一致。对每种消息分别构造两组输入，通过真实 FriendlyByteBuf 编码、解码并再次编码。36 次均耗尽输入并得到逐字节相同的输出。检查全程在内存中进行。NeoForge 目标版本的 PayloadRegistrar 默认使用 MAIN 分派，旧版两个频道的独立协议版本 17 和 6 已保留。每条消息的标识与方向见 NETWORK_AUDIT.tsv。

### Mixin、可选依赖和物理端

38 个 Mixin Java 文件中共核对 52 个注解目标。字段与调用类注入同时检查目标方法的指令，区分字段读写。对 Inject 核对处理函数参数、静态性和返回回调类别，并核对 YSM 已标注 @Coerce 的模型参数。Camera、护甲层、玩家旋转和手部抖动等实际签名见 MIXIN_STATUS.tsv。

YSM 以 **2.6.5-neoforge+mc1.21.1** 为核验版本。从六个动画或变量注册键追踪 invokedynamic 的实现句柄，并核对方法体。模型绘制入口另以静态签名、PoseStack.Pose、两个浮点数组及其委托路径定位。七处新选择器已写入三个原有 YSM Mixin，均使用目标版本的混淆类名。elytra_rot_z 保持数值零，并按该版本实现返回 Double；头部角度返回 Float。模型锚点使用目标渲染路径中 ModelView 与模型矩阵的乘积。详见 YSM_BINDINGS.tsv。

Curios 9.6.1 的 Optional 装备栏、Xaero 小地图 26.6.0 与世界地图 1.47.0 的位置更新描述符已核对。Distant Horizons 3.4.1 的地形查询、软缓存和主要配置字段，以及 Iris 1.8.14-beta.1 的 getInstance/isShaderPackInUse 已对照各自的 1.21.1 发行包。SurfaceRescue 将集成客户端的位移确认与诊断交给仅在物理客户端分支调用的内部类，在 Minecraft 客户端线程执行。服务端的原有救援逻辑和日志保留。

### 渲染和飞行逻辑

1.21.1 的 LevelRenderer 将视图变换分别交给渲染系统和世界事件，实体 PoseStack 中的顶点处于相机相对的世界坐标。SelfModelWire 在计算溶解高度与噪声时使用该坐标，提交给原始线框着色器前才应用事件视图矩阵。输出给实体缓冲区的顶点仍保持原始坐标。Capture 在下一顶点、切换缓冲区及捕获结束时处理待提交的图元，同一次 getBuffer 调用使用同一底层消费者。SelfModelFallback 的诊断矩阵和 ModelShakeProbe 的质心计算也已按坐标空间调整。

CORE_LOGIC.tsv 列出的 30 个方法涵盖自动驾驶、鞘翅推进、悬停、燃料、过热与控制。将基线中的 SRG 名称转换为 Mojang 名称后，这些方法的源码文本与适配版相同。

### 编译边界

在新的空输出目录中，使用 ECJ 3.38.0，以 Java 21、UTF-8、关闭注解处理，对 192 个 Java 文件一起编译。类路径来自 NeoFormRuntime 生成的 1.21.1 / 21.1.172 接口和依赖。编译退出码为 0，生成 251 个 major version 65 的临时类文件。编译产生的辅助类数量会受枚举 switch 编译策略、匿名盔甲材质改为注册对象及新增的兼容钩子影响。最终包仅包含源码与报告。

[NeoForge 1.21.1 文档](https://docs.neoforged.net/docs/1.21.1/) · [NeoForge 21.1.172 源码](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.172/neoforge-21.1.172-sources.jar) · [Forge 1.20.1 持久化源码补丁](https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.4.0/forge-1.20.1-47.4.0-sources.jar) · [MCPConfig 1.20.1](https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp_config/1.20.1/mcp_config-1.20.1.zip) · [Mojang 版本清单](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json) · [经核验的 YSM 发行版本](https://modrinth.com/mod/yes-steve-model/version/HZWaR0LY)
