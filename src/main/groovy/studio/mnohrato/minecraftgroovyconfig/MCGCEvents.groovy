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
		if( !MCGCConfig.getPropertyAs( "sendMessageWhenLoggingIn" , Boolean.class ) ) return
		event.getEntity( ).sendSystemMessage( ( Component )( MCGCConfig.getPropertyAsClosureAndCall( "loginMessage", event ) ) )
	}
}
