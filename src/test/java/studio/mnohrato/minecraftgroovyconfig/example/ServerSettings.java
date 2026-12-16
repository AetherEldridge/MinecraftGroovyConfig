package studio.mnohrato.minecraftgroovyconfig.example;

public class ServerSettings
{
	private String host = "localhost";
	private int port = 8080;
	private boolean tls = false;
	
	public ServerSettings( )
	{
	}
	
	public ServerSettings( String host, int port, boolean tls )
	{
		this.host = host;
		this.port = port;
		this.tls = tls;
	}
	
	public String getHost( )
	{
		return host;
	}
	
	public void setHost( String host )
	{
		this.host = host;
	}
	
	public int getPort( )
	{
		return port;
	}
	
	public void setPort( int port )
	{
		this.port = port;
	}
	
	public boolean isTls( )
	{
		return tls;
	}
	
	public void setTls( boolean tls )
	{
		this.tls = tls;
	}
	
	@Override
	public String toString( )
	{
		return "ServerSettings{host='" + host + "', port=" + port + ", tls=" + tls + "}";
	}
}
