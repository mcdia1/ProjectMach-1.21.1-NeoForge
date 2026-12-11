# 原始反编译基线

输入为 7z 格式的 dev.zip，SHA-256 为 `264e394a2d01325629d265b175751ad6c136f98c3b8a14084174830b702608ee`。Vineflower 1.11.1 读取 253 个 Java 17 类文件，生成 191 个 Java 编译单元。每个输入类的 SourceFile 属性都能在基线中找到对应文件，详见 CLASS_SOURCE.tsv。基线保留原 Forge 接口、SRG 名称和反编译器生成的源码，包含内部类和匿名类。局部变量及源码布局只能恢复到字节码和调试信息支持的程度。

Vineflower 对 AfterburnerFx、ContrailRenderer、RemoteFxRenderer 和 SelfModelWire 的 Lambda 产生了 6 条重复处理警告。四类也使用 CFR 0.152 解读过，保留 Vineflower 输出作为统一基线。基线中仍可能有反编译器引入的局部变量重名。适配树中已修复编译器检出的冲突。原始附件保留。
