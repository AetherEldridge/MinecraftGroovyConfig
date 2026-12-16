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

package studio.mnohrato.minecraftgroovyconfig;

import groovy.lang.Closure;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigDocument;
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigSpec;

import java.nio.file.Path;

public class MCGCConfig
{
	private static final Path PATH = FMLPaths.CONFIGDIR.get( ).resolve( MinecraftGroovyConfig.MOD_ID ).resolve( "common.cfg.groovy" );
	
	private static final GroovyConfigSpec.Builder BUILDER;
	private static final GroovyConfigSpec SPEC;
	private static final GroovyConfigDocument config;
	
	static
	{
		BUILDER = new GroovyConfigSpec.Builder( );
		BUILDER.importClass( Component.class );
		BUILDER.define( "sendMessageWhenLoggingIn" , true );
		BUILDER.defineRawAction(
			"loginMessage",
			"{ event -> Component.translatable( \"massage.minecraftgroovyconfig.warn.experimental\" ) }\n"
		);
		SPEC = BUILDER.build( );
		SPEC.ensureFile( PATH );
		config = SPEC.load( PATH );
	}
	
	public static Object getProperty( String property )
	{
		return config.getProperty( property );
	}
	
	@Nullable
	public static < T > T getPropertyAs( String property, @NotNull Class< T > clazz )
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
	
	@Nullable
	public static Object getPropertyAsClosureAndCall( String property, Object... args )
	{
		try
		{
			return getPropertyAs( property, Closure.class ).call( args );
		}
		catch( NullPointerException ignored )
		{
			return null;
		}
	}
}
