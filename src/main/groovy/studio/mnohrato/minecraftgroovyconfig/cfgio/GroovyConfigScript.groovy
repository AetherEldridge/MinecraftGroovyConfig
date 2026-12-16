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

package studio.mnohrato.minecraftgroovyconfig.cfgio

import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigDocument
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigException

/**
 * 配置脚本的基类。GroovyShell 编译出来的脚本类会继承它。
 * <br/>
 * 顶层赋值 {@code name = 'demo'} 会被 {@link #setProperty} 截获，
 * 写入当前文档；顶层的 {@code server { ... }} 则进入 {@link #methodMissing}。
 * 文档本身放在 Binding 里，避免配置键和脚本基类的属性重名。
 */
abstract class GroovyConfigScript extends Script
{
	private static final String DOCUMENT_KEY = '__configDslDocument__'
	
	GroovyConfigScript()
	{
		super( )
	}
	
	GroovyConfigScript( Binding binding )
	{
		super( binding )
	}
	
	/**
	 * 由读取器在脚本运行前调用。 
	 */
	void attachDocument( GroovyConfigDocument document )
	{
		getBinding( ).setVariable( DOCUMENT_KEY, document )
	}
	
	private GroovyConfigDocument document()
	{
		if( !getBinding( ).hasVariable( DOCUMENT_KEY ) ) throw new GroovyConfigException( "The configuration script hasn't been linked to a ConfigDocument yet" )
		return ( GroovyConfigDocument )getBinding( ).getVariable( DOCUMENT_KEY )
	}
	
	@Override
	void setProperty( String property, Object newValue )
	{
		if( property == 'binding' || property == 'metaClass' )
		{
			super.setProperty( property, newValue )
			return
		}
		document( ).put( property, newValue )
	}
	
	@Override
	Object getProperty( String property )
	{
		if( property == 'binding' || property == 'metaClass' ) return super.getProperty( property )
		GroovyConfigDocument current = document( )
		if( current.containsKey( property ) ) return current.get( property )
		return super.getProperty( property )
	}
	
	Action action( Closure body, String source )
	{
		Action.of( body, source )
	}
	
	Action action( Closure body )
	{
		Action.from( body )
	}
	
	/**
	 * 顶层的 {@code server { ... }} 在这里变成一个顶层条目。 
	 */
	def methodMissing( String name, Object args )
	{
		Object[] values = args instanceof Object[] ? ( Object[] )args : [ args ] as Object[]
		if( values.length == 1 && values[ 0 ] instanceof Closure )
		{
			GroovyConfigDocument child = new GroovyConfigDocument( )
			document( ).put( name, child )
			GroovyConfigBlock.runBlock( name, child, ( Closure )values[ 0 ] )
			return child
		}
		throw new MissingMethodException( name, getClass( ), values )
	}
}
