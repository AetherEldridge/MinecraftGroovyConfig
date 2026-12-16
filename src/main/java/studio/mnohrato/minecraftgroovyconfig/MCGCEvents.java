package studio.mnohrato.minecraftgroovyconfig;

import net.minecraft.network.chat.Component;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import studio.mnohrato.minecraftgroovyconfig.cfgio.Action;

@Mod.EventBusSubscriber(
	modid = MinecraftGroovyConfig.MOD_ID,
	bus = Mod.EventBusSubscriber.Bus.MOD
)
public class MCGCEvents
{
	@SubscribeEvent
	public static void onPlayerJoin( @NotNull PlayerEvent.PlayerLoggedInEvent event )
	{
		event.getEntity().sendSystemMessage( ( Component )MCGCConfig.getPropertyAs( "sendMessage" , Action.class ).call( event ) );
	}
}
