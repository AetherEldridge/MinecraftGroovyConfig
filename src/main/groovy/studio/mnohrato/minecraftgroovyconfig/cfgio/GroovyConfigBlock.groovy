package studio.mnohrato.minecraftgroovyconfig.cfgio

import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigDocument
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigException

/**
 * 配置块的委托对象。块的闭包以 DELEGATE_FIRST 策略对它求值：
 * <ul>
 *     <li>{@code port = 8080} 走 {@link #setProperty}，写进子文档；</li>
 *     <li>{@code tls { ... }} 走 {@link #methodMissing}，递归创建子块；</li>
 *     <li>{@code action { ... }} 走 {@link #action}，生成 {@link Action}。</li>
 * </ul>
 */
class GroovyConfigBlock extends GroovyObjectSupport
{
	private final GroovyConfigDocument node
	
	GroovyConfigBlock( GroovyConfigDocument node )
	{
		this.node = node
	}
	
	@Override
	Object getProperty( String name )
	{
		if( name == 'class' || name == 'metaClass' ) return super.getProperty( name )
		if( this.@node.containsKey( name ) ) return this.@node.get( name )
		
		try
		{
			return super.getProperty( name )
		}
		catch( MissingPropertyException ignored )
		{
			throw new MissingPropertyException( name, getClass( ) )
		}
	}
	
	@Override
	void setProperty( String name, Object value )
	{
		if( name == 'metaClass' )
		{
			super.setProperty( name, value )
			return
		}
		this.@node.put( name, value )
	}
	
	@SuppressWarnings(
		value = 'GrMethodMayBeStatic'
	)
	def action( Closure body, String source )
	{
		Action.of( body, source )
	}
	
	@SuppressWarnings(
		value = 'GrMethodMayBeStatic'
	)
	def action( Closure body )
	{
		Action.from( body )
	}
	
	/**
	 * 处理 {@code 块名 { ... }}：创建一个子文档，并在该子文档上执行闭包。
	 */
	def methodMissing( String name, Object args )
	{
		Object[] values = unpack( args )
		if( values.length == 1 && values[ 0 ] instanceof Closure )
		{
			GroovyConfigDocument child = new GroovyConfigDocument( )
			this.@node.put( name, child )
			runBlock( name, child, ( Closure )values[ 0 ] )
			return child
		}
		throw new MissingMethodException( name, getClass( ), values )
	}
	
	static void runBlock( String name, GroovyConfigDocument child, Closure body )
	{
		GroovyConfigBlock delegate = new GroovyConfigBlock( child )
		Closure copy = ( Closure )body.clone( )
		copy.delegate = delegate
		copy.resolveStrategy = Closure.DELEGATE_FIRST
		
		int parameters = copy.maximumNumberOfParameters
		if( parameters == 0 ) copy.call( )
		else if( parameters == 1 )
		{
			// 支持 server { it.host = 'localhost' } 这种显式接收者的写法。
			copy.call( delegate )
		}
		else
		{
			throw new GroovyConfigException( "The closure in the '$name' configuration block can only declare one parameter at most" )
		}
	}
	
	/**
	 * Groovy 会把变参打包成 Object[]；个别调用路径会再多包一层。
	 */
	private static Object[] unpack( Object args )
	{
		if( args instanceof Object[] ) return ( Object[] )args
		return [ args ] as Object[]
	}
	
	@Override
	String toString()
	{
		"ConfigBlock" + this.@node.asMap( )
	}
}
