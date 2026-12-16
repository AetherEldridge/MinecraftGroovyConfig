package studio.mnohrato.minecraftgroovyconfig;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

@Mod.EventBusSubscriber(
	modid = MinecraftGroovyConfig.MOD_ID,
	bus = Mod.EventBusSubscriber.Bus.MOD
)
public class MCGCConfig
{
	private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder( );
	
	private static final ForgeConfigSpec SPEC = BUILDER.build( );
	
	@SubscribeEvent
	public static void onLoad( ModConfigEvent event )
	{ }
	
	public static ForgeConfigSpec spec( )
	{
		return SPEC;
	}
}
