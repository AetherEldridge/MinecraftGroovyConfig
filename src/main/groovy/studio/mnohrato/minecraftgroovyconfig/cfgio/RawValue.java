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

import org.jetbrains.annotations.NotNull;
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigSpec;import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigWriter;

/**
 * 直接写入配置文件的 Groovy 源码片段。
 * <p>
 * 当运行时值的类型无法由 {@link GroovyConfigWriter} 从对象重新构造时
 * （例如没有无参构造函数、也没有可写属性的类型），可以用 {@code RawValue}
 * 声明它的源码形式。写入器会原样输出源码，不加引号、不转义；
 * 文件读回后得到的是源码求值后的真实值，而不再是 {@code RawValue}。
 * <p>
 * 例如：{@code document.put("pattern", RawValue.of("java.util.regex.Pattern.compile(\"a*b\")"))}。
 * 通过 {@link GroovyConfigSpec.Builder#defineRaw} 声明配置时也会用到这种源码形式。
 */
public final class RawValue
{
	private final String source;
	
	private RawValue( String source )
	{
		this.source = source;
	}
	
	/**
	 * @param source 一段 Groovy 表达式源码，例如 {@code "1 << 20"} 或 {@code "new Foo(1, 2)"}
	 * @throws IllegalArgumentException 源码为 {@code null} 或空白时抛出
	 */
	@NotNull
	public static RawValue of( String source )
	{
		if( source == null || source.isBlank( ) ) throw new IllegalArgumentException( "source cannot be null or blank" );
		return new RawValue( source.strip( ) );
	}
	
	public String getSource( )
	{
		return source;
	}
	
	@Override
	public boolean equals( Object other )
	{
		if( this == other ) return true;
		if( !( other instanceof RawValue that ) ) return false;
		return source.equals( that.source );
	}
	
	@Override
	public int hashCode( )
	{
		return source.hashCode( );
	}
	
	@Override
	public String toString( )
	{
		return "raw " + source;
	}
}
