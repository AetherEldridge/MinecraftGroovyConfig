package studio.mnohrato.minecraftgroovyconfig;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import studio.mnohrato.minecraftgroovyconfig.cfgio.Action;
import studio.mnohrato.minecraftgroovyconfig.cfgio.GroovyConfigDocument;
import studio.mnohrato.minecraftgroovyconfig.cfgio.GroovyConfigSpec;

import java.nio.file.Path;

@Mod.EventBusSubscriber(
	modid = MinecraftGroovyConfig.MOD_ID,
	bus = Mod.EventBusSubscriber.Bus.MOD
)
public class MCGCConfig
{
	private static final Path PATH = FMLPaths.CONFIGDIR.get( ).resolve( MinecraftGroovyConfig.MOD_ID ).resolve( "common.cfg.groovy" );
	
	private static final GroovyConfigSpec.Builder BUILDER;
	private static final GroovyConfigSpec SPEC;
	private static GroovyConfigDocument config;
	
	static
	{
		BUILDER = new GroovyConfigSpec.Builder( );
		BUILDER.importClass( net.minecraft.network.chat.Component.class );
		String sendMessageSource = "{ event -> Component.translatable( \"massage.minecraftgroovyconfig.warn.experimental\" ) }";
		BUILDER.defineRaw( "sendMessage" , Action.of( sendMessageSource ) , sendMessageSource );
		SPEC = BUILDER.build( );
		SPEC.ensureFile( PATH );
	}
	
	@SubscribeEvent
	public static void onLoad( ModConfigEvent event )
	{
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
		catch( ClassCastException classCastException )
		{
			return null;
		}
	}
}
