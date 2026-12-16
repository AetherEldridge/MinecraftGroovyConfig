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

package studio.mnohrato.minecraftgroovyconfig.api;

import groovy.lang.GroovyObjectSupport;
import groovy.lang.MissingPropertyException;

import java.util.*;

/**
 * 一份配置文档：有序的键值集合，外加需要保留的 import 语句。
 * <p>
 * 嵌套的配置块也表示为 {@code ConfigDocument}，因此
 * {@code config.server.port} 这样的 Groovy 属性访问可以一路走到底。
 * 选择 Java 实现是为了让配置模型保持简单、稳定；Groovy 负责把脚本文本
 * 变成这些值，并把这些值再写回脚本文本。
 */
public class GroovyConfigDocument extends GroovyObjectSupport
{
	private final LinkedHashMap< String, Object > entries = new LinkedHashMap<>( );
	private final List< String > imports = new ArrayList<>( );
	
	public GroovyConfigDocument( )
	{
	}
	
	public GroovyConfigDocument( Map< String, ? > initialEntries )
	{
		Objects.requireNonNull( initialEntries, "initialEntries" );
		initialEntries.forEach( this::put );
	}
	
	/** 写入或覆盖一个条目，顺序遵循第一次插入的位置。 */
	public void put( String key, Object value )
	{
		Objects.requireNonNull( key, "key" );
		entries.put( key, value );
	}
	
	public Object get( String key )
	{
		return entries.get( key );
	}
	
	/** 支持 Groovy 的 {@code document['key']}。 */
	public Object getAt( String key )
	{
		return get( key );
	}
	
	/** 支持 Groovy 的 {@code document['key'] = value}。 */
	public void putAt( String key, Object value )
	{
		put( key, value );
	}
	
	public Object remove( String key )
	{
		return entries.remove( key );
	}
	
	public boolean containsKey( String key )
	{
		return entries.containsKey( key );
	}
	
	public Set< String > keySet( )
	{
		return Collections.unmodifiableSet( entries.keySet( ) );
	}
	
	/** 只读视图；遍历顺序就是配置文件中的书写顺序。 */
	public Map< String, Object > asMap( )
	{
		return Collections.unmodifiableMap( entries );
	}
	
	public int size( )
	{
		return entries.size( );
	}
	
	public boolean isEmpty( )
	{
		return entries.isEmpty( );
	}
	
	/** 写回文件时需要放在最前面的 import 语句。 */
	public List< String > getImports( )
	{
		return Collections.unmodifiableList( imports );
	}
	
	public void addImport( String importStatement )
	{
		Objects.requireNonNull( importStatement, "importStatement" );
		if( !imports.contains( importStatement ) ) imports.add( importStatement );
	}
	
	/**
	 * 按点分路径取值，例如 {@code path("server.port")} 或 {@code path("labels.env")}。
	 * 路径中的每一段可以是配置块（ConfigDocument）的条目，也可以是 Map 的键。
	 */
	public Object path( String dottedPath )
	{
		Objects.requireNonNull( dottedPath, "dottedPath" );
		if( dottedPath.isEmpty( ) ) throw new GroovyConfigException( "Path cannot be empty" );
		
		Object current = this;
		for( String segment : dottedPath.split( "\\.", -1 ) )
		{
			if( current instanceof GroovyConfigDocument document )
			{
				if( !document.containsKey( segment ) ) throw new GroovyConfigException( "Path '%s' does not exist: key '%s' not found".formatted( dottedPath, segment ) );
				current = document.get( segment );
			}
			else if( current instanceof Map< ?, ? > map )
			{
				if( !map.containsKey( segment ) ) throw new GroovyConfigException( "Path '%s' does not exist: key '%s' not found".formatted( dottedPath, segment ) );
				current = map.get( segment );
			}
			else
			{
				throw new GroovyConfigException( "Cannot continue down the path '%s': the parent of '%s' is neither a config block nor a Map".formatted( dottedPath, segment ) );
			}
		}
		return current;
	}
	
	/** 按路径取值并检查类型，免去调用方手写强制转换和判空。 */
	public < T > T require( String dottedPath, Class< T > type )
	{
		Objects.requireNonNull( type, "type" );
		Object value = path( dottedPath );
		if( !type.isInstance( value ) )
		{
			String actual = value == null ? "null" : value.getClass( ).getName( );
			throw new GroovyConfigException( "The path '%s' was expected to be of type %s, but it is actually %s".formatted( dottedPath, type.getSimpleName( ), actual ) );
		}
		return type.cast( value );
	}
	
	/**
	 * Groovy 属性读取：先查配置条目，再交给 Groovy 自己处理
	 * （这样 {@code document.class} 这类普通属性仍然可用）。
	 */
	@Override
	public Object getProperty( String property )
	{
		if( "class".equals( property ) || "metaClass".equals( property ) ) return super.getProperty( property );
		if( entries.containsKey( property ) ) return entries.get( property );
		
		try
		{
			return super.getProperty( property );
		}
		catch( MissingPropertyException ignored )
		{
			throw new MissingPropertyException( property, getClass( ) );
		}
	}
	
	/** Groovy 属性写入直接落到配置条目上。 */
	@Override
	public void setProperty( String property, Object newValue )
	{
		if( "metaClass".equals( property ) )
		{
			super.setProperty( property, newValue );
			return;
		}
		put( property, newValue );
	}
	
	@Override
	public boolean equals( Object other )
	{
		if( this == other ) return true;
		if( !( other instanceof GroovyConfigDocument that ) ) return false;
		return entries.equals( that.entries ) && imports.equals( that.imports );
	}
	
	@Override
	public int hashCode( )
	{
		return Objects.hash( entries, imports );
	}
	
	@Override
	public String toString( )
	{
		return "ConfigDocument" + entries;
	}
}
