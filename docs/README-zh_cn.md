# Minecraft Groovy 配置

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-green)
![Loader](https://img.shields.io/badge/Forge-47.4.20-orange)
![License](https://img.shields.io/badge/License-GPLv3+-yellow)
![Groovy](https://img.shields.io/badge/Groovy-6.0.0+-purple)

[Read in English](README-en_us.md)

## 简介

此模组为 Minecraft 添加了基于 Groovy 语言的配置语法格式，同时添加了 Groovy 运行时支持。

## [文档](document-zh_cn.md)

> 未完成，此链接当前无效。

## 兼容性

- 此模组使用 Forge 47.4.20 与 Minecraft 1.20.1 编写
- 同时携带 Groovy 6.0.0 罐中罐依赖
- 版本相近的相关依赖项虽然理应能够正常运行，但不保证能避免一切严重问题。
- 暂时没有发现不兼容模组（因为压根没有经过测试）。

## 构建

1. 使用 Git 克隆此仓库或下载源代码解压
2. 使用 IntelliJ IDEA（或其他同时支持 Java 和 Groovy 的编辑器）打开
3. 导入完成后，运行

```bash
gradlew build
```

4. 项目生成的 `build` 目录下，可以找到生成的 JAR
    - 其中带有 `all` 后缀的是内部带有 Groovy 运行时的模组 JAR，体积较大，约 7~8 MB
    - 另一个不带有后缀的只包含了其他的代码部分，在其他模组已经添加了 Groovy 运行环境时，使用此 JAR 可以避免类路径冲突，体积较小，一般小于 512 KB。

## 版权

- 本项目使用 GNU 通用公共许可证第三版及更高版本开源，详情请阅读 [LICENSE](LICENSE) 文件。
- 对于整合包作者，您可以自由地将此模组放入您的整合包中，亦可以用于辅助整合包或模组的设计，除许可证规定的行为外，无需将整合包以相同许可证开源。

<details>
<summary style="color: rgba(255,255,255,0.05)">开发缘由</summary>

## 开发缘由

> 这一段内容没有经过整理，想到什么就写什么了，差不多可以当成作者的内心想法

Groovy 是一门 JVM 友好的语言，然而，由于各种原因，它在 Minecraft 中并不受欢迎。
但它又很适合作为 DSL 宿主语言，因此我突发奇想，把 Groovy 编译器直接作为解释器，同时利用 Groovy 自身的语法特性，写成声明式语法，并应用在配置文件上。
这样，我们可以使用熟悉的形式定义常见的字面量值，同时也可以方便地把函数逻辑写进配置里面，便于在其他位置调用。

当然，当今 Groovy 并不通用其实也有其原因，而且这样的想法肯定不止我一个人想到过。这个项目只是一时兴起，同时也为了简单了解
Groovy DSL 而编写的
AI-powered project，我也很可能不会对此有特别高的维护热情，毕竟有这个想法的时候，更何况我还只是一个刚上大二的普通的计算机学生，专业水平有限。

不过既然你都在读这段文字了，先感谢你对此项目表现出的兴趣，如果有任何正经或不正经的想法，都可以来讨论，如果能看到什么更有意思的应用场景，
也可以随意说说，万一这玩意发展壮大了呢。

</details>