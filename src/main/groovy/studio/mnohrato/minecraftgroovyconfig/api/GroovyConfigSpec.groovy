/*
 * Copyright (C) 2026 Aether Eldridge <https://github.com/AetherEldridge>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package studio.mnohrato.minecraftgroovyconfig.api

import groovy.transform.PackageScope
import studio.mnohrato.minecraftgroovyconfig.cfgio.Action
import studio.mnohrato.minecraftgroovyconfig.cfgio.RawValue

import java.lang.reflect.Array
import java.nio.charset.StandardCharsets
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * 配置说明（config spec）：用代码声明默认配置结构和默认值。<br/>
 * 用 {@link Builder} 按声明顺序定义条目，{@link #build()} 之后得到不可变的说明。 首次安装模组时用 {@link #ensureFile(Path)} 或 {@link #load(Path)} 在配置目录生成默认文件； 之后每次读取时用 {@link #load(Path)}，玩家写出的值优先，缺失的条目回退到默认值。
 * 示例（Groovy）：
 * <pre>
 * ConfigSpec spec = new ConfigSpec.Builder()
 *     .define("name", "demo")
 *     .push("server")
 *     .define("host", "localhost")
 *     .define("port", 8080)
 *     .pop()
 *     .build();
 * ConfigDocument config = spec.load(configDir.resolve("demo.cfg.groovy"));
 * </pre>
 * 默认值能由 {@link GroovyConfigWriter} 写回的条目用 {@link Builder#define} 声明。 无法写回的类型（例如没有合适构造函数的对象）有两种处理方式：
 * <ul>
 * <li>{@link Builder#defineRaw}：直接声明一段 Groovy 源码，写文件时原样输出；</li>
 * <li>{@link Builder#defineOmitted}：默认值只保留在内存中，不写进生成的文件。</li>
 * </ul>
 * 两种情况下，只要玩家在文件里写出了键，读取时都以文件中的值为准； 键缺失或文件尚不存在时使用默认值。
 */
final class GroovyConfigSpec
{
	private final List<String> imports
	private final GroovyConfigDocument rawTemplate
	private final String templateText
	private final GroovyConfigDocument templateDocument
	private final GroovyConfigDocument defaultsDocument
	
	@PackageScope
	GroovyConfigSpec( List<String> imports, GroovyConfigDocument rawTemplate, String templateText, GroovyConfigDocument templateDocument, GroovyConfigDocument defaultsDocument )
	{
		this.imports = Collections.unmodifiableList( new ArrayList<String>( imports ) )
		this.rawTemplate = rawTemplate
		this.templateText = templateText
		this.templateDocument = templateDocument
		this.defaultsDocument = defaultsDocument
	}
	
	/**
	 * 构造与首次安装时生成的配置文件一致的文档。
	 * <br/>
	 * 由 {@code defineRaw} 声明的条目保留为 {@link studio.mnohrato.minecraftgroovyconfig.cfgio.RawValue} 占位符，因此可以直接交给
	 * {@link GroovyConfigWriter} 写出；由 {@code defineOmitted} 声明的条目不包含在内。
	 * 每次调用都返回独立副本。
	 */
	GroovyConfigDocument createTemplateDocument()
	{
		return ( GroovyConfigDocument )deepCopy( rawTemplate )
	}
	
	/**
	 * 构造已经求值的默认文档，包含会生成到文件中的全部条目（raw 源码此时已经求值），
	 * 不包含由 {@code defineOmitted} 声明的条目。每次调用都返回独立副本。
	 * <br/>
	 * 如果文档中含有无法由 {@link GroovyConfigWriter} 写回的类型，请用 {@link #ensureFile(Path)}
	 * 或 {@link #load(Path)} 来写出文件，它们会保留 raw 源码。
	 */
	GroovyConfigDocument createDefaultDocument()
	{
		return ( GroovyConfigDocument )deepCopy( templateDocument )
	}
	
	/**
	 * 把声明中的默认值补进已有文档：已有条目保持不变，缺失的条目（包括
	 * {@code defineOmitted} 声明的条目）按默认值补全；配置块会递归处理。
	 * 同时补充声明过的 import。返回传入的同一个文档。
	 *
	 * @throws studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigException 文件中某个键的块/值结构与声明不一致时抛出
	 */
	GroovyConfigDocument applyDefaults( GroovyConfigDocument document )
	{
		Objects.requireNonNull( document, 'document' )
		merge( document, defaultsDocument, '' )
		imports.each { String statement -> document.addImport( statement ) }
		return document
	}
	
	/**
	 * 文件不存在时写出默认配置文件，已存在时不改动文件。
	 *
	 * @return 本次是否新建了文件
	 */
	boolean ensureFile( Path path )
	{
		Objects.requireNonNull( path, 'path' )
		try
		{
			Path parent = path.toAbsolutePath( ).parent
			if( parent != null ) Files.createDirectories( parent )
			Files.writeString( path, templateText, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE )
			return true
		}
		catch( FileAlreadyExistsException ignored )
		{
			return false
		}
		catch( IOException e )
		{
			throw new GroovyConfigException( "Can't create the config file $path", e )
		}
	}
	
	boolean ensureFile( File file )
	{
		return ensureFile( Objects.requireNonNull( file, 'file' ).toPath( ) )
	}
	
	/**
	 * 确保文件存在后读取它，并用默认值补全缺失的条目。
	 * 已经存在的文件不会被改写，补全只发生在返回的文档中。
	 */
	GroovyConfigDocument load( Path path )
	{
		Objects.requireNonNull( path, 'path' )
		ensureFile( path )
		return applyDefaults( GroovyConfigReader.read( path ) )
	}
	
	GroovyConfigDocument load( File file )
	{
		return load( Objects.requireNonNull( file, 'file' ).toPath( ) )
	}
	
	/**
	 * 生成文件时使用的文档：省略未生成条目，raw 条目替换为源码占位符。 
	 */
	@PackageScope
	static GroovyConfigDocument templateFrom( Node node )
	{
		GroovyConfigDocument document = new GroovyConfigDocument( )
		node.entries.each { String key, Declaration declaration ->
			if( declaration.block )
			{
				GroovyConfigDocument child = templateFrom( declaration.child )
				if( !child.isEmpty( ) ) document.put( key, child )
			}
			else if( !declaration.omitted )
			{
				if( declaration.rawSource != null ) document.put( key, RawValue.of( declaration.rawSource ) )
				else document.put( key, deepCopy( declaration.defaultValue ) )
			}
		}
		return document
	}
	
	/**
	 * 构造运行时默认值文档。已生成的普通条目和没有显式默认值的 raw 条目
	 * 使用回读模板后得到的值，这样类型和生成文件保持一致。
	 */
	@PackageScope
	static GroovyConfigDocument defaultsFrom( Node node, GroovyConfigDocument templateBlock, String path )
	{
		GroovyConfigDocument document = new GroovyConfigDocument( )
		node.entries.each { String key, Declaration declaration ->
			String childPath = path.isEmpty( ) ? key : "$path.$key"
			if( declaration.block )
			{
				GroovyConfigDocument childTemplate = null
				if( templateBlock != null && templateBlock.get( key ) instanceof GroovyConfigDocument ) childTemplate = ( GroovyConfigDocument )templateBlock.get( key )
				GroovyConfigDocument child = defaultsFrom( declaration.child, childTemplate, childPath )
				if( !child.isEmpty( ) ) document.put( key, child )
			}
			else if( declaration.omitted )
			{
				document.put( key, deepCopy( declaration.defaultValue ) )
			}
			else if( declaration.rawSource != null && declaration.hasExplicitDefault )
			{
				document.put( key, deepCopy( declaration.defaultValue ) )
			}
			else
			{
				if( templateBlock == null || !templateBlock.containsKey( key ) )
					throw new GroovyConfigException( "Can't resolve the default value of '$childPath' from the generated configuration" )
				document.put( key, deepCopy( templateBlock.get( key ) ) )
			}
		}
		return document
	}
	
	/**
	 * 递归补齐缺失条目，并把结构不一致（块与值写反）报告出来。 
	 */
	@PackageScope
	static void merge( GroovyConfigDocument target, GroovyConfigDocument defaults, String path )
	{
		defaults.asMap( ).each { String key, Object defaultValue ->
			String childPath = path.isEmpty( ) ? key : "$path.$key"
			if( !target.containsKey( key ) )
			{
				target.put( key, deepCopy( defaultValue ) )
				return
			}
			
			Object current = target.get( key )
			if( defaultValue instanceof GroovyConfigDocument )
			{
				if( !( current instanceof GroovyConfigDocument ) )
				{
					String actual = current == null ? 'null' : current.getClass( ).name
					throw new GroovyConfigException( "The config key '$childPath' is expected to be a configuration block, but the config file contains $actual" )
				}
				merge( ( GroovyConfigDocument )current, ( GroovyConfigDocument )defaultValue, childPath )
			}
			else if( current instanceof GroovyConfigDocument )
			{
				throw new GroovyConfigException( "The config key '$childPath' is expected to be a value, but the config file contains a configuration block" )
			}
		}
	}
	
	/**
	 * 复制文档树和容器，避免调用方修改默认值后影响配置说明本身。 
	 */
	@PackageScope
	static Object deepCopy( Object value )
	{
		if( value == null ) return null
		if( value instanceof GroovyConfigDocument )
		{
			GroovyConfigDocument document = ( GroovyConfigDocument )value
			GroovyConfigDocument copy = new GroovyConfigDocument( )
			document.asMap( ).each { String key, Object entry -> copy.put( key, deepCopy( entry ) ) }
			document.imports.each { String statement -> copy.addImport( statement ) }
			return copy
		}
		if( value instanceof List )
		{
			List copy = new ArrayList( ( ( List )value ).size( ) )
			( ( List )value ).each { Object item -> copy.add( deepCopy( item ) ) }
			return copy
		}
		if( value instanceof Map )
		{
			Map copy = new LinkedHashMap( )
			( ( Map )value ).each { Object key, Object entry -> copy.put( key, deepCopy( entry ) ) }
			return copy
		}
		if( value.getClass( ).isArray( ) )
		{
			int length = Array.getLength( value )
			Object copy = Array.newInstance( value.getClass( ).getComponentType( ), length )
			for( int i = 0; i < length; i++ ) Array.set( copy, i, deepCopy( Array.get( value, i ) ) )
			return copy
		}
		return value
	}
	
	/**
	 * 声明树中的一个节点；条目顺序就是生成文件中的书写顺序。 
	 */
	@PackageScope
	static final class Node
	{
		final LinkedHashMap<String, Declaration> entries = new LinkedHashMap<>( )
	}
	
	/**
	 * 一个条目的声明：普通值、raw 源码值、省略值，或一个配置块。 
	 */
	@PackageScope
	static final class Declaration
	{
		boolean block
		Node child
		boolean omitted
		boolean hasExplicitDefault
		Object defaultValue
		String rawSource
	}
	
	/**
	 * 配置说明的构建器，用法类似 ForgeConfigSpec.Builder。
	 * <br/>
	 * {@code push} / {@code pop} 进入和离开配置块；{@code define} 声明会被写出的默认值；
	 * {@code defineRaw} 声明要原样写入文件的 Groovy 源码；{@code defineOmitted} 声明
	 * 不写入生成文件、只在读取时补全的默认值。同一个声明位置里键名不能重复，
	 * 同一个键也不能既是配置块又是值。
	 */
	static final class Builder
	{
		private final Node root = new Node( )
		private final Deque<Node> stack = new ArrayDeque<>( )
		private final List<String> imports = new ArrayList<>( )
		
		Builder()
		{
			stack.addLast( root )
		}
		
		/**
		 * 添加一条会写在生成文件最前面的 import 语句，例如
		 * {@code "import java.time.LocalDate"}。
		 */
		Builder addImport( String importStatement )
		{
			Objects.requireNonNull( importStatement, 'importStatement' )
			String statement = importStatement.strip( )
			if( !statement.startsWith( 'import ' ) )
			{
				throw new GroovyConfigException( "The import statement must start with 'import ': $statement" )
			}
			if( !imports.contains( statement ) ) imports.add( statement )
			return this
		}
		
		/**
		 * 添加一个类的 import 语句；raw 源码里可以直接使用它的简单类名。 
		 */
		Builder importClass( Class type )
		{
			Objects.requireNonNull( type, 'type' )
			if( type.isPrimitive( ) || type.isArray( ) )
			{
				throw new GroovyConfigException( "The type ${ type.name } can't be imported" )
			}
			String canonical = type.canonicalName
			if( canonical == null )
			{
				throw new GroovyConfigException( "The type ${ type.name } is a local or anonymous class and can't be imported" )
			}
			return addImport( "import $canonical" )
		}
		
		/**
		 * 进入（或再次进入）名为 {@code key} 的配置块。 
		 */
		Builder push( String key )
		{
			requireKey( key )
			Declaration existing = current( ).entries.get( key )
			if( existing != null )
			{
				if( !existing.block )
				{
					throw new GroovyConfigException( "The config key '$key' is already declared as a value" )
				}
			}
			else
			{
				existing = new Declaration( )
				existing.block = true
				existing.child = new Node( )
				current( ).entries.put( key, existing )
			}
			stack.addLast( existing.child )
			return this
		}
		
		/**
		 * 离开当前配置块。 
		 */
		Builder pop()
		{
			if( stack.size( ) <= 1 ) throw new GroovyConfigException( "Can't pop the root config block" )
			stack.removeLast( )
			return this
		}
		
		/**
		 * 声明一个会被写入生成文件的默认值。值必须能由 {@link GroovyConfigWriter} 写回；
		 * 否则会在 {@link #build()} 时报错，此时改用 {@link #defineRaw} 或
		 * {@link #defineOmitted}。
		 */
		Builder define( String key, Object defaultValue )
		{
			requireRuntimeValue( key, defaultValue )
			Declaration declaration = declare( key )
			declaration.defaultValue = defaultValue
			return this
		}
		
		/**
		 * 用一段 Groovy 源码声明会写入生成文件的默认值。源码会原样写入文件
		 * （例如 {@code Pattern.compile("a*b")}），既用于生成文件，也用于在没有显式
		 * 默认值时求值得到运行时默认值。
		 * <br/>
		 * 源码会在 {@link #build()} 时求值一次，并在每次读取包含它的文件时再次求值。
		 * 如果源码依赖 import，请同时调用 {@link #addImport} 或 {@link #importClass}。
		 */
		Builder defineRaw( String key, String source )
		{
			return defineRawValue( key, source, false, null )
		}
		
		/**
		 * 声明一个 raw 源码值，并显式提供键缺失时使用的运行时默认值。
		 * 生成文件中写出的仍然是源码，而不是这个默认值。
		 */
		Builder defineRaw( String key, Object defaultValue, String source )
		{
			requireRuntimeValue( key, defaultValue )
			return defineRawValue( key, source, true, defaultValue )
		}
		
		Builder defineRawAction( String key, String source )
		{
			return defineRaw( key, Action.of( source ), source )
		}
		
		/**
		 * 声明一个不写入生成文件的默认值。玩家在文件里写了这个键时使用文件中的值，
		 * 否则由 {@link #load} / {@link #applyDefaults} 提供这个默认值。
		 * <br/>
		 * 注意：{@link #load} 会把这个默认值补进返回的文档，因此如果把返回的文档整份
		 * 用 {@link GroovyConfigWriter} 写回文件，这个条目也会被写出。
		 */
		Builder defineOmitted( String key, Object defaultValue )
		{
			requireRuntimeValue( key, defaultValue )
			Declaration declaration = declare( key )
			declaration.omitted = true
			declaration.defaultValue = defaultValue
			return this
		}
		
		/**
		 * 完成声明并构造配置说明。调用时不能还有未闭合的配置块。
		 */
		GroovyConfigSpec build()
		{
			if( stack.size( ) != 1 )
			{
				throw new GroovyConfigException( "The config spec has unclosed configuration blocks; call pop() before build()" )
			}
			
			GroovyConfigDocument rawTemplate = GroovyConfigSpec.templateFrom( root )
			imports.each { String statement -> rawTemplate.addImport( statement ) }
			
			String templateText
			try
			{
				templateText = GroovyConfigWriter.toText( rawTemplate )
			}
			catch( GroovyConfigException e )
			{
				throw new GroovyConfigException(
					"A default value in the config spec can't be written to the configuration file. Please use defineRaw(key, source) to declare source code, or defineOmitted(key, value) to keep the value out of the generated file.\n${ e.message }",
					e
				)
			}
			
			GroovyConfigDocument templateDocument
			try
			{
				templateDocument = GroovyConfigReader.parse( templateText, '<generated config defaults>' )
			}
			catch( GroovyConfigException e )
			{
				throw new GroovyConfigException( "The default configuration generated by the config spec can't be read back:\n${ e.message }", e )
			}
			
			GroovyConfigDocument defaultsDocument = GroovyConfigSpec.defaultsFrom( root, templateDocument, '' )
			return new GroovyConfigSpec( imports, rawTemplate, templateText, templateDocument, defaultsDocument )
		}
		
		private Node current()
		{
			return stack.getLast( )
		}
		
		private Declaration declare( String key )
		{
			requireKey( key )
			Declaration existing = current( ).entries.get( key )
			if( existing != null )
			{
				if( existing.block )
				{
					throw new GroovyConfigException( "The config key '$key' is already declared as a block" )
				}
				throw new GroovyConfigException( "The config key '$key' is already declared" )
			}
			Declaration declaration = new Declaration( )
			current( ).entries.put( key, declaration )
			return declaration
		}
		
		private Builder defineRawValue( String key, String source, boolean hasExplicitDefault, Object defaultValue )
		{
			RawValue raw = RawValue.of( source )
			Declaration declaration = declare( key )
			declaration.rawSource = raw.source
			declaration.hasExplicitDefault = hasExplicitDefault
			declaration.defaultValue = defaultValue
			return this
		}
		
		private static void requireKey( String key )
		{
			Objects.requireNonNull( key, 'key' )
			if( !GroovyConfigWriter.isBareIdentifier( key ) )
			{
				throw new GroovyConfigException( "The config key '$key' is not a valid Groovy identifier, so it can't be written as a configuration entry; please use letters, numbers, and underscores, or put the data into a Map" )
			}
		}
		
		private static void requireRuntimeValue( String key, Object value )
		{
			if( value instanceof GroovyConfigDocument )
			{
				throw new GroovyConfigException( "The default value of '$key' is a ConfigDocument; please declare a configuration block with push('$key') and pop() instead" )
			}
			if( containsRawValue( value ) )
			{
				throw new GroovyConfigException( "The default value of '$key' contains a RawValue; please use defineRaw('$key', source) to declare source code for the whole value" )
			}
		}
		
		private static boolean containsRawValue( Object value )
		{
			if( value instanceof RawValue ) return true
			if( value instanceof List )
			{
				return ( ( List )value ).any { Object item -> containsRawValue( item ) }
			}
			if( value instanceof Map )
			{
				return ( ( Map )value ).entrySet( ).any { Map.Entry entry ->
					containsRawValue( entry.key ) || containsRawValue( entry.value )
				}
			}
			return false
		}
	}
}
