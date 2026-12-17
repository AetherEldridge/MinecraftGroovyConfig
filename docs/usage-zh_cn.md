# Minecraft Groovy 配置

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-green)
![Loader](https://img.shields.io/badge/Forge-47.4.20-orange)
![License](https://img.shields.io/badge/License-GPLv3+-yellow)
![Groovy](https://img.shields.io/badge/Groovy-6.0.0+-purple)

[Read in English](usage-en_us.md)

---

> 此说明只简单讲述修改配置值和创建配置的众多方法之一，更多内容请阅读源代码。

## 修改配置值

### 数据类型

| 配置里的写法                      | 读回后的类型             | 说明                               |
|-----------------------------|--------------------|----------------------------------|
| `42`                        | `Integer`          |                                  |
| `42L`                       | `Long`             |                                  |
| `42G`                       | `BigInteger`       |                                  |
| `0.75`                      | `BigDecimal`       | Groovy 的小数字面量默认是 `BigDecimal`    |
| `0.75d` / `0.75f`           | `Double` / `Float` |                                  |
| `true` / `null`             | `Boolean` / `null` |                                  |
| `"text"`、`'text'`           | `String`           | 支持转义、Unicode；GString 写回时会变成普通字符串 |
| `[1, 2, 3]`                 | `List`             | 可嵌套、可为空                          |
| `[env: "dev", tier: "web"]` | `Map`              | 可嵌套，键可以是标识符、字符串或表达式              |
| `server { ... }`            | `ConfigDocument`   | 嵌套块，保持书写顺序                       |
| `java.time.LocalDate`       | `Class`            | 类字面量                             |
| `new ServerSettings(...)`   | 对应类实例              | JavaBean、Java record、Groovy 类    |
| `LogLevel.INFO`             | 枚举常量               |                                  |
| `action { ... }`            | `Action`           | 可以放进列表、字典，也可以作为独立赋值              |

`null` 条目和“键不存在”是两回事：`config.nothing` 返回 `null` 说明键存在；缺少的键会走正常属性缺失流程。

需要注意，出现类或方法的时候，需要使用 `import` 导入内容，否则可能导致解析错误。

目前暂不支持在顶层书写辅助函数，顶层的辅助函数不会保存，写回时也会忽略。
如果配置值之间存在关联性，则应该在定义动作的闭包花括号内书写表达式。

## 附属模组开发

### Gradle 准备

在 `build.gradle` 中，

1. 添加 Groovy 插件

```groovy
plugins {
    id 'eclipse'
    id 'idea'
    //==========================================================
    id 'groovy'
    //==========================================================
    id 'net.minecraftforge.gradle' version '[6.0.16,6.2)'
}
```

2. 添加 Groovy 的 Maven 仓库和依赖项

```groovy
repositories {
    //==========================================================
    mavenCentral( )
    //==========================================================
}

dependencies {
    minecraft "net.minecraftforge:forge:1.20.1-47.4.20"
    annotationProcessor 'org.spongepowered:mixin:0.8.5:processor'
    //==========================================================
    minecraftLibrary "org.apache.groovy:groovy:6.0.0"
    jarJar( "org.apache.groovy:groovy:6.0.0" ) {
        jarJar.ranged it, "[6.0.0,)"
    }
    //==========================================================
}
```

3. 启用 Jar-in-Jar

```groovy
jarJar {
    enable( )
}
```

4. 编写四个构建任务

```groovy
tasks.named( 'jarJar' ) {
    finalizedBy 'reobfJarJar'
}

tasks.named( 'build' ) {
    dependsOn 'jarJar'
}

tasks.withType( JavaCompile ).configureEach {
    options.encoding = 'UTF-8'
}

tasks.withType( GroovyCompile ).configureEach {
    options.encoding = 'UTF-8'
    groovyOptions.encoding = 'UTF-8'
}
```

如果你并不需要编写 Groovy 代码或者不需要 JiJ 架构，只需要按照以下内容添加即可。

```groovy
repositories {
    //==========================================================
    mavenCentral( )
    //==========================================================
}

dependencies {
    minecraft "net.minecraftforge:forge:1.20.1-47.4.20"
    annotationProcessor 'org.spongepowered:mixin:0.8.5:processor'
    //==========================================================
	implementation "org.apache.groovy:groovy:6.0.0"
    //==========================================================
}
```

### 配置写法

配置使用 `GroovyConfigSpec` 编写。

1. 创建一个 `GroovyConfigSpec.Builder` 实例。

```java
private static final GroovyConfigSpec.Builder BUILDER = new GroovyConfigSpec.Builder( );
```

2. 使用以下的方法构建配置项。


<details>
<summary>展开列表</summary>

#### `Builder addImport( String importStatement )`

添加一条会写在生成文件最前面的 import 语句，例如 `"import java.time.LocalDate"`

#### `Builder importClass( Class type )`

添加一个类的 import 语句，传入 `Class` 实例自动补全语句

#### `Builder push( String key )`

进入或再次进入名为 `key` 的代码块

#### `Builder pop( )`

离开当前代码块

#### `Builder define( String key, Object defaultValue )`

声明一个会被写入生成文件的默认值。

#### `Builder defineRaw( String key, String source )`

用一段 Groovy 源码声明会写入生成文件的默认值。如果需要导入类，则应该配合 `addImport` 和 `importClass` 使用

#### `Builder defineRaw( String key, Object defaultValue, String source )`

同上，但声明此键缺失时提供的默认值，写入时仍然按源码声明写入

#### `Builder defineRawAction( String key, String source )`

直接以闭包源码声明定义一个动作。

#### `Builder defineOmitted( String key, Object defaultValue )`

声明一个不写入生成文件的默认值。在文件里声明了这个键时使用文件中的值，否则按这个默认值提供<br/>注意：如果获取了配置文档的备份，并且重新写入，那么这个值也会被写出

#### `GroovyConfigSpec build( )`

完成构造并生成，此时不能有未闭合的代码块

</details>

<details>
<summary>示例</summary>

```java
static
{
    BUILDER.importClass( Component.class )
        .define( "sendMessageWhenLoggingIn", true )
        .defineRawAction(
            "loginMessage",
            "{ event -> Component.translatable( \"massage.minecraftgroovyconfig.warn.experimental\" ) }\n"
        ).build( );
}
```

可以得到

```groovy
import net.minecraft.network.chat.Component

sendMessageWhenLoggingIn = true
loginMessage = { event -> Component.translatable( "massage.minecraftgroovyconfig.warn.experimental" ) }
```

</details>

3. 声明一个 `GroovyConfigSpec` 字段存储已经构建好的配置项

```java
private static final GroovyConfigSpec SPEC = BUILDER.build( );
```

4. 使用 `ensureFile` 在指定位置创建配置文件

```java
static
{
    SPEC.ensureFile( PATH );
}
```

5. 再声明一个 `GroovyConfigDocument` 字段存储已经具体的配置项

```java
private static GroovyConfigDocument config = SPEC.load( PATH );
```

直到此时才可以真正地访问配置内容。

6. 访问配置值

使用 `GroovyConfigDocument#getProperty` 访问配置值，需要注意，返回值不带类型信息，因此需要自行包装并处理类型转换。

```java
public Object getProperty( String property );
```

<details>
<summary>完整代码示例</summary>

```java
public class Config
{
    private static final Path PATH = FMLPaths.CONFIGDIR
        .get( )
        .resolve( MinecraftGroovyConfig.MOD_ID )
        .resolve( "common.cfg.groovy" );
    
    private static final GroovyConfigSpec.Builder BUILDER = new GroovyConfigSpec.Builder( );
    private static final GroovyConfigSpec SPEC = BUILDER
        .importClass( Component.class )
        .define( "sendMessageWhenLoggingIn", true )
        .defineRawAction(
            "loginMessage",
            "{ event -> Component.translatable( \"massage.minecraftgroovyconfig.warn.experimental\" ) }\n"
        )
        .build( );
    
    static
    {
        SPEC.ensureFile( PATH );
        config = SPEC.load( PATH );
    }
    
    private static final GroovyConfigDocument config;
    
    @Nullable
    public static < T > T getPropertyAs(
        String property,
        @NotNull Class< T > clazz
    )
    {
        try
        {
            return clazz.cast( config.getProperty( property ) );
        }
        catch( ClassCastException ignored )
        {
            return null;
        }
    }
}
```

</details>

> 注意事项：
> - `src/main/` 下往往有 `groovy` 和 `java` 两个源目录，编译时二者软件包会合并。
> - 如果出现 `ClassNotFoundException`，且出现在使用了 Groovy 源内容的代码中，最好将代码文件与其一起放入 Groovy 源内，即便它是
    Java 文件。
> - 不推荐对 Groovy 编译得到的类使用 Mixin。
> - 目前暂不支持在顶层位置书写注释，不会保存，写回时也不会保留。






