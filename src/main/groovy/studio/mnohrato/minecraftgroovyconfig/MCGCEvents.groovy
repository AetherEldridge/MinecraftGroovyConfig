package studio.mnohrato.minecraftgroovyconfig

import net.minecraft.network.chat.Component
import net.minecraftforge.event.entity.player.PlayerEvent
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod
import org.jetbrains.annotations.NotNull

@Mod.EventBusSubscriber(
	modid = MinecraftGroovyConfig.MOD_ID,
	bus = Mod.EventBusSubscriber.Bus.FORGE
)
class MCGCEvents
{
	@SubscribeEvent
	static void onPlayerJoin( @NotNull PlayerEvent.PlayerLoggedInEvent event )
	{
		event.getEntity( ).sendSystemMessage( ( Component )( MCGCConfig.getPropertyAsClosureAndCall( "sendMessage", event ) ) );
	}
}
