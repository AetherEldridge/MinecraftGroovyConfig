# Minecraft Groovy Configs

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-green)
![Loader](https://img.shields.io/badge/Forge-47.4.20-orange)
![License](https://img.shields.io/badge/License-GPLv3+-yellow)
![Groovy](https://img.shields.io/badge/Groovy-6.0.0+-purple)

[以中文阅读](README-zh_cn.md)

## Introduction

This mod adds a configuration syntax based on the Groovy language to Minecraft, along with support for the Groovy
runtime.

## [Document](document-en_us.md)

> Not completed. The link is currently invalid.

## Compatibility

- This mod is made using Forge 47.4.20 and Minecraft 1.20.1;
- It also includes the Groovy 6.0.0 Jar-In-Jar dependency;
- Related dependencies with similar versions should generally work, but we can't guarantee that all serious issues will
  be avoided;
- No incompatible mods have been found so far (mainly because it hasn't been tested at all).

## Build

1. Clone this repository using Git or download the source code and unzip it.
2. Open it with IntelliJ IDEA
3. After importing, run

```bash
gradlew build
```

4. You can find the generated JAR in the `build` directory of the project.
    - The one with the `all` suffix are module JARs that include the Groovy runtime internally, so they're pretty big,
      around 7–8 MB.
    - The one without the suffix only contain the other code parts. If other modules already have the Groovy
      environment added, using this JAR can avoid classpath conflicts, and it's much smaller, usually under 512 KB.

## Copyright

- This project is open-source under the GNU General Public License version 3 or later.
  For details, please read the [LICENSE](LICENSE) file.
- For mod pack authors, you can freely include this mod in your pack and also use it to help design packs or mods, and
  aside from actions allowed by the license, there's no need to release the pack under the same license.

<details>
<summary style="color: rgba(255,255,255,0.05)">Development Motivation</summary>

## Development Motivation

> This section hasn't been organized; I just wrote whatever came to mind. You can almost take it as the author's inner
> thoughts.

Groovy is a JVM-friendly language, but for various reasons, it's not popular in Minecraft. However, it's very suitable
as a host language for DSLs, so I had a sudden idea: why not use the Groovy compiler directly as an interpreter, and at
the same time, leverage Groovy's own syntax features to write declarative syntax and apply it to configuration files?
This way, we can define common literal values in a familiar format and conveniently embed function logic into the
configuration for use elsewhere.

Of course, there are reasons why Groovy isn't widely used today, and I'm definitely not the only one who has thought of
this idea. This project was just a spontaneous venture, and also a way to simply get to know Groovy DSL. Since it's an
AI-powered project, I probably won't be very motivated to maintain it, especially considering I came up with this idea
just as a sophomore CS student with limited skills.

But since you're reading this, thanks for showing interest in the project first. Any serious or non-serious ideas are
welcome for discussion. And if you can think of any more interesting use cases, feel free to share — you never know,
maybe this
thing will grow into something bigger.

</details>
