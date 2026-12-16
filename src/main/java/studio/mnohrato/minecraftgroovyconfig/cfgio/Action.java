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

package studio.mnohrato.minecraftgroovyconfig.cfgio;

import groovy.lang.Closure;
import groovy.lang.GroovyShell;
import org.codehaus.groovy.control.CompilationFailedException;
import org.jetbrains.annotations.NotNull;
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigException;

import java.util.Objects;

/**
 * 配置中的“动作”：一段以后可以调用的 Groovy 闭包，同时记住它的源码。
 * <p>
 * 源码是写回配置文件的关键。从文件读入的动作由 DSL 在编译期自动截取源码；
 * 在 Java/Groovy 代码里直接给配置赋值时，如果还希望它可写回，
 * 请用 {@link #of(String)} 从闭包字面量文本创建。
 */
public final class Action
{
	private final Closure< ? > closure;
	private final String source;
	private volatile Closure< ? > compiledClosure;
	
	private Action( Closure< ? > closure, String source )
	{
		this.closure = closure;
		this.source = source;
	}
	
	/**
	 * 同时提供运行时闭包和它的源码。主要由 DSL 读取器调用。
	 */
	@NotNull
	public static Action of( Closure< ? > closure, String source )
	{
		if( closure == null ) throw new IllegalArgumentException( "closure cannot be null" );
		if( source == null || source.isBlank( ) ) throw new IllegalArgumentException( "source cannot be null or blank" );
		return new Action( closure, source.strip( ) );
	}
	
	/**
	 * 只凭源码创建动作，适合在 Java/Groovy 代码里手工构造可写回的配置。
	 * <p>
	 * 参数既可以是以花括号包裹的闭包字面量，例如 {@code "{ event -> println event }"}，
	 * 也可以是闭包体，例如 {@code "println 'started'"}。
	 */
	@NotNull
	public static Action of( String closureSource )
	{
		if( closureSource == null || closureSource.isBlank( ) )
		{
			throw new IllegalArgumentException( "closureSource cannot be null or blank" );
		}
		String literal = closureSource.strip( );
		if( !literal.startsWith( "{" ) )
		{
			literal = "{ " + literal + " }";
		}
		return new Action( null, literal );
	}
	
	/**
	 * 包装一个没有源码信息的闭包。它可以正常调用，但写回配置时会报错。
	 */
	@NotNull
	public static Action from( Closure< ? > closure )
	{
		if( closure == null ) throw new IllegalArgumentException( "closure cannot be null" );
		return new Action( closure, null );
	}
	
	/** 闭包的源码；手工包装且没有源码时返回 {@code null}。 */
	public String getSource( )
	{
		return source;
	}
	
	public boolean hasSource( )
	{
		return source != null;
	}
	
	public Closure< ? > getClosure( )
	{
		if( closure != null ) return closure;
		Closure< ? > result = compiledClosure;
		if( result == null )
		{
			synchronized( this )
			{
				result = compiledClosure;
				if( result == null )
				{
					result = compile( );
					compiledClosure = result;
				}
			}
		}
		return result;
	}
	
	private Closure< ? > compile( )
	{
		try
		{
			GroovyShell shell = new GroovyShell( Action.class.getClassLoader( ) );
			Object result = shell.evaluate( "return " + source );
			if( result instanceof Closure< ? > parsed ) return parsed;
			throw new GroovyConfigException( "The action source code wasn't evaluated into a closure:" + source );
		}
		catch( CompilationFailedException e )
		{
			throw new GroovyConfigException( "Action source code cannot be compiled:" + source, e );
		}
	}
	
	/** 调用动作，参数原样传给底层闭包。 */
	public Object call( Object... args )
	{
		return getClosure( ).call( args );
	}
	
	/**
	 * 两个 Action 只要有相同的源码就视为相等，这使读回前后的文档可以直接比较。
	 * 没有源码的 Action 仍按底层闭包对象比较。
	 */
	@Override
	public boolean equals( Object other )
	{
		if( this == other ) return true;
		if( !( other instanceof Action that ) ) return false;
		if( source != null || that.source != null ) return Objects.equals( source, that.source );
		return closure == that.closure;
	}
	
	@Override
	public int hashCode( )
	{
		return source != null ? source.hashCode( ) : System.identityHashCode( closure );
	}
	
	@Override
	public String toString( )
	{
		return "action " + ( source != null ? source : closure );
	}
}
