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


import studio.mnohrato.minecraftgroovyconfig.cfgio.Action
import studio.mnohrato.minecraftgroovyconfig.cfgio.RawValue

import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier
import java.lang.reflect.RecordComponent
import java.lang.reflect.UndeclaredThrowableException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * 写入器：把 ConfigDocument 渲染成配置文件文本。
 * <br/>
 * 输出是规范化的 Groovy 脚本：缩进固定为四个空格、保留条目顺序和 import、
 * 写回后可以再次读取。注释和脚本文本中的临时变量不会保留，因为它们不属于文档。
 */
class GroovyConfigWriter
{
	private static final String INDENT = '    '
	
	private static final Set<String> RESERVED_WORDS = [
		'as', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class',
		'binding', 'const', 'continue', 'def', 'default', 'do', 'double', 'else', 'enum', 'extends',
		'false', 'finally', 'float', 'for', 'goto', 'if', 'implements', 'import', 'in',
		'instanceof', 'int', 'interface', 'long', 'native', 'new', 'null', 'package',
		'metaClass', 'private', 'protected', 'public', 'return', 'short', 'static', 'strictfp', 'super',
		'switch', 'synchronized', 'this', 'throw', 'throws', 'transient', 'true', 'try',
		'void', 'volatile', 'while'
	] as Set<String>
	
	/**
	 * 把文档渲染成文本；空文档得到空字符串，非空文档以换行结尾。 
	 */
	static String toText( GroovyConfigDocument document )
	{
		Objects.requireNonNull( document, 'document' )
		StringBuilder out = new StringBuilder( )
		
		document.imports.each { String statement -> out.append( statement ).append( '\n' ) }
		if( !document.imports.isEmpty( ) && !document.isEmpty( ) ) out.append( '\n' )
		appendEntries( out, document, 0 )
		return out.toString( )
	}
	
	/**
	 * 以 UTF-8 写文件，必要时创建父目录。 
	 */
	static void write( GroovyConfigDocument document, Path path )
	{
		Objects.requireNonNull( path, 'path' )
		Path parent = path.toAbsolutePath( ).parent
		if( parent != null ) Files.createDirectories( parent )
		Files.writeString( path, toText( document ), StandardCharsets.UTF_8 )
	}
	
	static void write( GroovyConfigDocument document, File file )
	{
		write( document, Objects.requireNonNull( file, 'file' ).toPath( ) )
	}
	
	static void write( GroovyConfigDocument document, Writer writer )
	{
		Objects.requireNonNull( writer, 'writer' )
		writer.write( toText( document ) )
		writer.flush( )
	}
	
	private static void appendEntries( StringBuilder out, GroovyConfigDocument document, int level )
	{
		String padding = INDENT * level
		document.asMap( ).each { String key, Object value ->
			requireBareKey( key, "Config key '$key'" )
			if( value instanceof GroovyConfigDocument child )
			{
				out.append( padding ).append( key ).append( " {\n" )
				appendEntries( out, child, level + 1 )
				out.append( padding ).append( "}\n" )
			}
			else
			{
				out.append( padding ).append( key ).append( " = " )
				out.append( renderValue( value, "Value of key '$key'" ) )
				out.append( '\n' )
			}
		}
	}
	
	private static String renderValue( Object value, String where )
	{
		if( value == null ) return 'null'
		if( value instanceof RawValue ) return value.getSource( )
		if( value instanceof Boolean || value instanceof Integer ) return value.toString( )
		if( value instanceof String ) return quote( ( String )value )
		if( value instanceof GString ) return quote( value.toString( ) )
		if( value instanceof Character ) return "${ quote( value.toString( ) ) } as char"
		if( value instanceof Byte || value instanceof Short ) return "$value as ${ value instanceof Byte ? 'byte' : 'short' }"
		if( value instanceof Long ) return value.toString( ) + 'L'
		if( value instanceof BigInteger ) return value.toString( ) + 'G'
		if( value instanceof BigDecimal decimal )
		{
			// Groovy 中带小数点的字面量默认是 BigDecimal。整数形式的 BigDecimal
			// （例如 new BigDecimal("2")）要补成 2.0，否则 2G 会被读成 BigInteger；
			// 科学计数法加 G 后缀，避免被读成 Double。
			String digits = decimal.toString( )
			if( !digits.contains( '.' ) ) return decimal.toPlainString( ) + '.0'
			if( !digits.toUpperCase( Locale.ROOT ).contains( 'E' ) ) return digits
			return digits + 'G'
		}
		if( value instanceof Double ) return floatingText( ( Double )value, 'Double', 'd' )
		if( value instanceof Float ) return floatingText( ( Float )value, 'Float', 'f' )
		if( value instanceof Class ) return className( ( Class<?> )value, where )
		if( value instanceof Enum )
		{
			Enum<?> constant = ( Enum<?> )value
			return className( constant.declaringClass, where ) + '.' + constant.name( )
		}
		if( value instanceof Action )
		{
			if( !value
				.hasSource( ) ) throw new GroovyConfigException( "$where is an action without source code, so it can't be written back; please read the action from the configuration file, or use Action.of('{ ... }')" )
			return 'action ' + value.source
		}
		if( value instanceof Closure ) throw new GroovyConfigException( "$where is a regular closure and cannot be written back; please use 'action { ... }' to create an Action." )
		if( value instanceof List )
		{
			List<String> items = [ ]
			( ( List<?> )value ).eachWithIndex { Object item, int index -> items << renderValue( item, "The $index-th list element of $where" ) }
			return "[${ items.join( ', ' ) }]"
		}
		if( value instanceof Map ) return renderMap( ( Map<?, ?> )value, where )
		if( value instanceof GroovyConfigDocument ) throw new GroovyConfigException( "$where is a nested ConfigDocument; configuration blocks can only be used as document entries and cannot be put into lists or Maps" )
		if( value.getClass( ).isRecord( ) ) return renderRecord( value, where )
		if( value.getClass( ).isArray( ) ) throw new GroovyConfigException( "$where is an array, currently write-back is not supported; please use a List instead" )
		return renderBean( value, where )
	}
	
	private static String renderMap( Map<?, ?> map, String where )
	{
		if( map.isEmpty( ) ) return '[:]'
		List<String> parts = [ ]
		map.each { Object key, Object value ->
			String keyText
			// 非标识符键要加括号，否则 [a-b: 1] 会被当成表达式。
			if( key instanceof String && isBareMapKey( ( String )key ) ) keyText = ( String )key else keyText = "(${ renderValue( key, "Key of ${ where }" ) })"
			parts << ( "$keyText: ${ renderValue( value, "$where(Key '$key')" ) }" as String )
		}
		return "[${ parts.join( ', ' ) }]"
	}
	
	private static String renderRecord( Object value, String where )
	{
		Class<?> type = value.getClass( )
		List<String> arguments = [ ]
		for( RecordComponent component : type.recordComponents )
		{
			Object fieldValue
			try
			{
				fieldValue = component.accessor.invoke( value )
			}
			catch( ReflectiveOperationException e )
			{
				throw new GroovyConfigException( "Unable to read the component '$component.name' of record $type.name", unwrap( e ) )
			}
			arguments << renderValue( fieldValue, "$where (record component $component.name)" )
		}
		return "new ${ className( type, where ) }(${ arguments.join( ', ' ) })"
	}
	
	private static String renderBean( Object value, String where )
	{
		Class<?> type = value.getClass( )
		List<MetaBeanProperty> properties = [ ]
		type.metaClass.properties.each { MetaProperty property ->
			// metaClass.properties 里也可能有字段（CachedField），它们不是可写属性。
			if( !( property instanceof MetaBeanProperty ) ) return
			MetaBeanProperty beanProperty = ( MetaBeanProperty )property
			if( Modifier.isStatic( beanProperty.modifiers ) ) return
			if( beanProperty.getter != null && beanProperty.setter != null ) properties << beanProperty
		}
		properties.sort { MetaBeanProperty left, MetaBeanProperty right -> left.name <=> right.name }
		
		if( properties.isEmpty( ) && !hasNoArgConstructor( type ) )
		{
			throw new GroovyConfigException( "The type $type.name of $where has no writable properties and no no-argument constructor, so it can't be rebuilt; please use a List, Map, or your own JavaBean instead." )
		}
		
		List<String> arguments = [ ]
		properties.each { MetaBeanProperty property ->
			Object propertyValue
			try
			{
				propertyValue = property.getter.invoke( value )
			}
			catch( ReflectiveOperationException e )
			{
				throw new GroovyConfigException( "Cannot read $type.name.$property.name", unwrap( e ) )
			}
			arguments << ( "$property.name: ${ renderValue( propertyValue, "$where（property $property.name）" ) }" as String )
		}
		return "new ${ className( type, where ) }(${ arguments.join( ', ' ) })"
	}
	
	private static boolean hasNoArgConstructor( Class<?> type )
	{
		try
		{
			type.getDeclaredConstructor( )
			return true
		}
		catch( NoSuchMethodException ignored )
		{
			return false
		}
	}
	
	/**
	 * 将 Class 渲染为 Groovy 能识别的类表达式。基本类型写作包装类的 TYPE，
	 * 嵌套类使用 canonicalName（点分隔），而不是 JVM 的 $ 分隔名。
	 */
	private static String className( Class<?> type, String where )
	{
		if( type.isPrimitive( ) ) return "${ wrapperName( type ) }.TYPE"
		if( type.isArray( ) ) throw new GroovyConfigException( "$where is an array type $type.canonicalName, currently not supported for writeback" )
		String canonical = type.canonicalName
		if( canonical == null ) throw new GroovyConfigException( "The class $type.name of $where is a local or anonymous class and cannot be written back" )
		return canonical
	}
	
	private static String wrapperName( Class<?> primitive )
	{
		return switch( primitive )
		{
			case boolean -> 'Boolean'
			case byte -> 'Byte'
			case short -> 'Short'
			case int -> 'Integer'
			case long -> 'Long'
			case float -> 'Float'
			case double -> 'Double'
			case char -> 'Character'
			case void -> 'Void'
			default -> throw new GroovyConfigException( "Unknown primitive type: $primitive.name" )
		}
	}
	
	private static String floatingText( Number value, String boxedType, String suffix )
	{
		double number = value.doubleValue( )
		if( Double.isNaN( number ) ) return boxedType + '.NaN'
		if( number == Double.POSITIVE_INFINITY ) return boxedType + '.POSITIVE_INFINITY'
		if( number == Double.NEGATIVE_INFINITY ) return boxedType + '.NEGATIVE_INFINITY'
		return value.toString( ) + suffix
	}
	
	private static String quote( String text )
	{
		StringBuilder out = new StringBuilder( '"' )
		for( int i = 0; i < text.length( ); i++ )
		{
			char c = text.charAt( i )
			out.append(
				switch( c )
				{
					case '\\' as char -> '\\\\'
					case '"' as char -> '\\"'
					case '$' as char -> '\\$'
					case '\n' as char -> '\\n'
					case '\r' as char -> '\\r'
					case '\t' as char -> '\\t'
					case '\b' as char -> '\\b'
					case '\f' as char -> '\\f'
					default -> {
						if( c as int < 20 || c == ( '\u007f' as char ) || c == ( '\u2028' as char ) || c == ( '\u2029' as char ) ) yield '\\u%04x'.formatted( ( int )c )
						else yield c
					}
				}
			)
		}
		return out.append( '"' ).toString( )
	}
	
	private static void requireBareKey( String key, String what )
	{
		if( !isBareIdentifier( key ) ) throw new GroovyConfigException( "'$what' is not a valid Groovy identifier, so it can't be written as a configuration entry; please use a key made of letters, numbers, and underscores, or put the data into a Map." )
	}
	
	private static boolean isBareMapKey( String key )
	{
		isBareIdentifier( key )
	}
	
	/**
	 * 判断一个字符串能否作为不加引号的配置键名（合法且不是保留字）。 
	 */
	static boolean isBareIdentifier( String text )
	{
		if( text == null || text.isEmpty( ) || RESERVED_WORDS.contains( text ) ) return false
		if( !Character.isJavaIdentifierStart( text.charAt( 0 ) ) ) return false
		for( int i = 1; i < text.length( ); i++ ) if( !Character.isJavaIdentifierPart( text.charAt( i ) ) ) return false
		return true
	}
	
	private static Throwable unwrap( Throwable error )
	{
		if( error instanceof UndeclaredThrowableException && error.undeclaredThrowable != null ) return error.undeclaredThrowable
		if( error instanceof InvocationTargetException && error.targetException != null ) return error.targetException
		return error
	}
}
