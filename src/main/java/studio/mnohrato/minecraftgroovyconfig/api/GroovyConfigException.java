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

/**
 * 配置读写过程中抛出的统一异常。
 * <p>
 * 读取阶段的语法错误、求值错误，以及写入阶段遇到不支持的值，
 * 都会被包装成这个异常，方便调用方只处理一种异常类型。
 */
public class GroovyConfigException extends RuntimeException
{
	public GroovyConfigException( String message )
	{
		super( message );
	}
	
	public GroovyConfigException( String message, Throwable cause )
	{
		super( message , cause );
	}
}
