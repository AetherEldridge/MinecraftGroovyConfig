package studio.mnohrato.minecraftgroovyconfig.cfgio;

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
