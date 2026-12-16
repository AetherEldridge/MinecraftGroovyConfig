package studio.mnohrato.minecraftgroovyconfig;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import studio.mnohrato.minecraftgroovyconfig.cfgio.*;
import studio.mnohrato.minecraftgroovyconfig.example.RetryPolicy;
import studio.mnohrato.minecraftgroovyconfig.example.ServerSettings;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 从 Java 侧使用 DSL 的示例测试：
 * 读取示例配置、按路径取原型、调用动作、写回文件。
 */
class ConfigApiTest
{
	@Test
	void readsAndWritesTheExampleFromJava(
		@TempDir
		@NonNull Path directory
	)
	throws Exception
	{
		ConfigDocument config = ConfigReader.read( Path.of( "draft/test", "app.cfg.groovy" ) );
		
		assertEquals( "garden-planner", config.get( "name" ) );
		assertEquals( 3, config.require( "version", Integer.class ) );
		assertEquals( "h2", config.require( "database.driver", String.class ) );
		assertEquals( 4, config.require( "database.pool.size", Integer.class ) );
		
		ServerSettings server = config.require( "server", ServerSettings.class );
		assertEquals( "localhost", server.getHost( ) );
		assertEquals( 8080, server.getPort( ) );
		assertFalse( server.isTls( ) );
		
		RetryPolicy retry = config.require( "retry", RetryPolicy.class );
		assertEquals( 3, retry.maxAttempts( ) );
		assertEquals( 250L, retry.backoffMillis( ) );
		
		Action onStart = config.require( "onStart", Action.class );
		assertTrue( onStart.hasSource( ) );
		assertTrue( onStart.call( "morning" ).toString( ).startsWith( "starting morning at " ) );
		
		@SuppressWarnings( "unchecked")
		java.util.List< Action > callbacks = config.require( "callbacks", java.util.List.class );
		assertEquals( "ready", callbacks.get( 0 ).call( ) );
		assertEquals( 42, callbacks.get( 1 ).call( 21 ) );
		
		Path target = directory.resolve( "copy.cfg.groovy" );
		ConfigWriter.write( config, target );
		ConfigDocument reread = ConfigReader.read( target );
		
		assertEquals( ConfigWriter.toText( config ), Files.readString( target ) );
		assertEquals( ConfigWriter.toText( config ), ConfigWriter.toText( reread ) );
		assertEquals( 4, reread.require( "database.pool.size", Integer.class ) );
		assertTrue( reread.require( "onStart", Action.class )
			.call( "evening" ).toString( ).startsWith( "starting evening at " ) );
	}
	
	@Test
	void buildsAWriteableDocumentFromJava(
		@TempDir
		@NonNull Path directory
	)
	{
		ConfigDocument config = new ConfigDocument( );
		config.put( "name", "built-in-java" );
		config.put( "numbers", java.util.List.of( 1, 2, 3 ) );
		config.put( "shout", Action.of( "{ text -> text.toUpperCase() }" ) );
		config.put( "server", new ServerSettings( "127.0.0.1", 9000, true ) );
		
		Action shout = ( Action )config.get( "shout" );
		assertEquals( "HELLO", shout.call( "hello" ) );
		
		Path target = directory.resolve( "manual.cfg.groovy" );
		ConfigWriter.write( config, target );
		ConfigDocument reread = ConfigReader.read( target );
		
		assertEquals( "built-in-java", reread.get( "name" ) );
		assertEquals( java.util.List.of( 1, 2, 3 ), reread.get( "numbers" ) );
		assertEquals( "HI", reread.require( "shout", Action.class ).call( "hi" ) );
		assertEquals( 9000, reread.require( "server", ServerSettings.class ).getPort( ) );
	}
	
	@Test
	void reportsHelpfulErrorsFromJava( )
	{
		ConfigDocument config = new ConfigDocument( );
		config.put( "bad-key", 1 );
		ConfigException error = assertThrows( ConfigException.class, ( ) -> ConfigWriter.toText( config ) );
		assertTrue( error.getMessage( ).contains( "bad-key" ) );
		
		ConfigDocument readable = ConfigReader.parse( "title = 'ok'\n" );
		assertEquals( "ok", readable.get( "title" ) );
		ConfigException missing = assertThrows( ConfigException.class, ( ) -> readable.path( "title.length" ) );
		assertTrue( missing.getMessage( ).contains( "title.length" ) );
	}
}
