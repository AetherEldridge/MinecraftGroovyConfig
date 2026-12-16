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
