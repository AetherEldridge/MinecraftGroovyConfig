# Minecraft Groovy Configs

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-green)
![Loader](https://img.shields.io/badge/Forge-47.4.20-orange)
![License](https://img.shields.io/badge/License-GPLv3+-yellow)
![Groovy](https://img.shields.io/badge/Groovy-6.0.0+-purple)

[以中文阅读](usage-zh_cn.md)

---

> The document only briefly explains one of the many ways to modify configuration values and create configurations. For more details, please read the source code.

## Modify configuration values

### Data types

| Syntax in configuration     | Type after reading back       | Description                                                                  |
|-----------------------------|-------------------------------|------------------------------------------------------------------------------|
| `42`                        | `Integer`                     |                                                                              |
| `42L`                       | `Long`                        |                                                                              |
| `42G`                       | `BigInteger`                  |                                                                              |
| `0.75`                      | `BigDecimal`                  | The default for Groovy's small-digit faces is 'BigDecimal'                   |
| `0.75d` / `0.75f`           | `Double` / `Float`            |                                                                              |
| `true` / `null`             | `Boolean` / `null`            |                                                                              |
| `"text"`, `'text'`          | `String`                      | Supports escape and Unicode; GString will convert to a regular string        |
| `[1, 2, 3]`                 | `List`                        | Can be nested or empty                                                       |
| `[env: "dev", tier: "web"]` | `Map`                         | Nestable, with keys that can be identifiers, strings, or expressions         |
| `server { ... } `           | `ConfigDocument`              | Nested blocks maintain the writing order                                     |
| `java.time.LocalDate`       | `Class`                       | Class literal                                                                |
| `new ServerSettings(...) `  | Corresponding class instances | JavaBean, Java record, Groovy class                                          |
| `LogLevel.INFO`             | Enumeration constant          |                                                                              |
| `action { ... } `           | `Action`                      | It can be placed in lists, dictionaries, or assigned as an independent value |

`null` entries and 'key not present' are two different things: `config.nothing` returns `null` indicating the key
exists; missing keys follow the normal attribute missing process.

Note that when classes or methods appear, you need to use 'import' to import content; otherwise, it may cause parsing
errors.

Currently, writing helper functions at the top level is not supported; helper functions at the top level are not saved
and will be ignored when written back. If there is a relationship between configuration values, the expression should be
written inside the closure curly braces that define the action.

## Add-on Module Development

### Gradle Setup

In `build.gradle`,

1. Add the Groovy plugin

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

2. Add Groovy Maven repository and dependencies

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

3. Enable Jar-in-Jar

```groovy
jarJar {
    enable( )
}
```

4. Write the 4 build tasks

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

If you do not need to write Groovy codes or build a JiJ structure, you can just modify as the following:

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

### Configuration Writing

Configurations are written using `GroovyConfigSpec`.

1. Create an instance of `GroovyConfigSpec.Builder`.

```java
private static final GroovyConfigSpec.Builder BUILDER = new GroovyConfigSpec.Builder( );
```

2. Use the following methods to build configuration items.

<details>
<summary>Expand the list</summary>

#### `Builder addImport( String importStatement )`

Add an import statement that will appear at the top of the generated file, e.g., `"import java.time.LocalDate"`

#### `Builder importClass( Class type )`

Add an import statement for a class, automatically completing the statement from the `Class` instance.

#### `Builder push( String key )`

Enter or re-enter a code block named `key`

#### `Builder pop( )`

Exit the current code block

#### `Builder define( String key, Object defaultValue )`

Declare a default value that will be written into the generated file.

#### `Builder defineRaw( String key, String source )`

Declare a default value to be written using a piece of Groovy source code. If you need to import classes, you should use `addImport` and `importClass` together

#### `Builder defineRaw( String key, Object defaultValue, String source )`

Same as above, but declares a default value if the key is missing, while still writing it as source code when outputting.

#### `Builder defineRawAction( String key, String source )`

Directly define an action using closure source code

#### `Builder defineOmitted( String key, Object defaultValue )`

Declare a default value that won’t be written into the generated file. If the key is present in the file, use that; otherwise, provide this default<br/>Note: If a backup of the config file is retrieved and rewritten, this value will be written out too

#### `GroovyConfigSpec build( )`

Finish construction and generate. At this point, there should be no unclosed code blocks.

</details>

<details>
<summary>An example</summary>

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

Can build the following config:

```groovy
import net.minecraft.network.chat.Component

sendMessageWhenLoggingIn = true
loginMessage = { event -> Component.translatable( "massage.minecraftgroovyconfig.warn.experimental" ) }
```

</details>

3. Declare a `GroovyConfigSpec` field to store the already built configuration

```java
private static final GroovyConfigSpec SPEC = BUILDER.build( );
```

4. Use `ensureFile` to create the configuration file at the specified location

```java
static
{
    SPEC.ensureFile( PATH );
}
```

5. Then declare a `GroovyConfigDocument` field to store the actual configuration

```java
private static GroovyConfigDocument config = SPEC.load( PATH );
```

Now, can you finally access the configuration content.

6. Access configuration values

Use `GroovyConfigDocument#getProperty` to access the values. Note that the return value doesn't carry type information,
so you need to handle wrapping and type conversion yourself.

```java
public Object getProperty( String property );
```

<details>
<summary>Complete code example</summary>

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

> Notes:
> - Under `src/main/`, there are usually two source directories: `groovy` and `java`. When compiling, their packages will be merged.
> - If a `ClassNotFoundException` occurs in code that uses Groovy sources, it's best to put the code files together with the Groovy sources, even if they are Java files.
> - Using Mixins on classes compiled from Groovy is not recommended.
> - Currently, comments written at the top level are not supported; they won’t be saved or retained when reloaded.