package studio.mnohrato.minecraftgroovyconfig;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

@Mod(
	value = MinecraftGroovyConfig.MOD_ID
)
public class MinecraftGroovyConfig
{
	public static final String MOD_ID = "minecraftgroovyconfig";
	public static final Logger LOGGER = LogUtils.getLogger( );
	
	public MinecraftGroovyConfig( @NotNull FMLJavaModLoadingContext ctx )
	{
		ctx.registerConfig( ModConfig.Type.COMMON, MCGCConfig.spec( ), "mcgc/common.toml" );
	}
}
