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

package studio.mnohrato.minecraftgroovyconfig;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import studio.mnohrato.minecraftgroovyconfig.api.*;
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
		GroovyConfigDocument config = GroovyConfigReader.read( Path.of( "draft/test", "app.cfg.groovy" ) );
		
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
		GroovyConfigWriter.write( config, target );
		GroovyConfigDocument reread = GroovyConfigReader.read( target );
		
		assertEquals( GroovyConfigWriter.toText( config ), Files.readString( target ) );
		assertEquals( GroovyConfigWriter.toText( config ), GroovyConfigWriter.toText( reread ) );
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
		GroovyConfigDocument config = new GroovyConfigDocument( );
		config.put( "name", "built-in-java" );
		config.put( "numbers", java.util.List.of( 1, 2, 3 ) );
		config.put( "shout", Action.of( "{ text -> text.toUpperCase() }" ) );
		config.put( "server", new ServerSettings( "127.0.0.1", 9000, true ) );
		
		Action shout = ( Action )config.get( "shout" );
		assertEquals( "HELLO", shout.call( "hello" ) );
		
		Path target = directory.resolve( "manual.cfg.groovy" );
		GroovyConfigWriter.write( config, target );
		GroovyConfigDocument reread = GroovyConfigReader.read( target );
		
		assertEquals( "built-in-java", reread.get( "name" ) );
		assertEquals( java.util.List.of( 1, 2, 3 ), reread.get( "numbers" ) );
		assertEquals( "HI", reread.require( "shout", Action.class ).call( "hi" ) );
		assertEquals( 9000, reread.require( "server", ServerSettings.class ).getPort( ) );
	}
	
	@Test
	void reportsHelpfulErrorsFromJava( )
	{
		GroovyConfigDocument config = new GroovyConfigDocument( );
		config.put( "bad-key", 1 );
		GroovyConfigException error = assertThrows( GroovyConfigException.class, ( ) -> GroovyConfigWriter.toText( config ) );
		assertTrue( error.getMessage( ).contains( "bad-key" ) );
		
		GroovyConfigDocument readable = GroovyConfigReader.parse( "title = 'ok'\n" );
		assertEquals( "ok", readable.get( "title" ) );
		GroovyConfigException missing = assertThrows( GroovyConfigException.class, ( ) -> readable.path( "title.length" ) );
		assertTrue( missing.getMessage( ).contains( "title.length" ) );
	}
	
	@Test
	void buildsAndGeneratesFromAConfigSpec(
		@TempDir
		@NonNull Path directory
	)
	throws Exception
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.define( "name", "spec-java" )
			.push( "server" )
			.define( "port", 8080 )
			.pop( )
			.build( );
		
		GroovyConfigDocument defaults = spec.createDefaultDocument( );
		assertEquals( "spec-java", defaults.get( "name" ) );
		assertEquals( 8080, defaults.path( "server.port" ) );
		
		Path target = directory.resolve( "generated/spec.cfg.groovy" );
		assertTrue( spec.ensureFile( target ) );
		assertFalse( spec.ensureFile( target ) );
		assertEquals( GroovyConfigWriter.toText( defaults ), Files.readString( target ) );
		
		GroovyConfigDocument loaded = spec.load( target );
		assertEquals( "spec-java", loaded.get( "name" ) );
		assertEquals( 8080, loaded.path( "server.port" ) );
	}
}
