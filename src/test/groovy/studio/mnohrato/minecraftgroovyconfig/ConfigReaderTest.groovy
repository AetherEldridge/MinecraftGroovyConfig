package studio.mnohrato.minecraftgroovyconfig

import org.junit.jupiter.api.Test
import studio.mnohrato.minecraftgroovyconfig.cfgio.*
import studio.mnohrato.minecraftgroovyconfig.example.RetryPolicy
import studio.mnohrato.minecraftgroovyconfig.example.ServerSettings

import static org.junit.jupiter.api.Assertions.*

class ConfigReaderTest
{
	@Test
	void readsBasicLiteralsAndCollections()
	{
		ConfigDocument config = ConfigReader.parse(
'''
title = "Garden"
port = 8080
longPort = 8080L
ratio = 0.75
enabled = true
nothing = null
tags = ["home", "planner"]
labels = [env: "dev", "tier": "web", "a-b": 1]
nested = [list: [1, 2], map: [x: true]]
'''
		)
		
		assertEquals( "Garden", config.get( "title" ) )
		assertEquals( 8080, config.get( "port" ) )
		assertEquals( 8080L, config.get( "longPort" ) )
		assertEquals( new BigDecimal( "0.75" ), config.get( "ratio" ) )
		assertEquals( true, config.get( "enabled" ) )
		assertNull( config.get( "nothing" ) )
		assertEquals( [ "home", "planner" ], config.get( "tags" ) )
		assertEquals( [ env: "dev", tier: "web", "a-b": 1 ], config.get( "labels" ) )
		assertEquals( [ list: [ 1, 2 ], map: [ x: true ] ], config.get( "nested" ) )
		assertEquals( 8080, config.port )
		assertEquals( [ 1, 2 ], config.path( "nested.list" ) )
		assertThrows( ConfigException ) { config.path( "nested.missing" ) }
	}
	
	@Test
	void readsNestedBlocks() throws Exception
	{
		ConfigDocument config = ConfigReader.parse(
'''
name = "demo"

server {
	host = "localhost"
	port = 8080
	tls { enabled = true }
}

pipeline {
	first { delay = 10 }
	second { delay = 20 }
}
'''
		)
		
		assertEquals( "localhost", config.server.host )
		assertEquals( 8080, config.path( "server.port" ) )
		assertEquals( true, config.server.tls.enabled )
		assertEquals( 20, config.path( "pipeline.second.delay" ) )
		assertEquals( [ "name", "server", "pipeline" ], config.keySet( ).toList( ) )
	}
	
	@Test
	void blockClosureCanUseExplicitReceiver()
	{
		ConfigDocument config = ConfigReader.parse(
'''
server {
	it.host = "example.org"
	it.port = 9000
}
client { c -> c.timeout = 30 }
'''
		)
		
		assertEquals( "example.org", config.server.host )
		assertEquals( 9000, config.server.port )
		assertEquals( 30, config.client.timeout )
	}
	
	@Test
	void readsClassLiteralsAndInstances()
	{
		ConfigDocument config = ConfigReader.parse(
'''
import studio.mnohrato.minecraftgroovyconfig.example.RetryPolicy
import studio.mnohrato.minecraftgroovyconfig.example.ServerSettings

dateType = java.time.LocalDate
intType = int
server = new ServerSettings(host: "localhost", port: 8080, tls: true)
retry = new RetryPolicy(3, 250L)
'''
		)
		
		assertEquals( java.time.LocalDate, config.get( "dateType" ) )
		assertEquals( Integer.TYPE, config.get( "intType" ) )
		ServerSettings server = ( ServerSettings )config.get( "server" )
		assertEquals( "localhost", server.host )
		assertEquals( 8080, server.port )
		assertTrue( server.tls )
		assertEquals( new RetryPolicy( 3, 250L ), config.get( "retry" ) )
	}
	
	@Test
	void readsAndCallsActions()
	{
		ConfigDocument config = ConfigReader.parse(
'''
greeting = "hello"
onStart = action { event -> greeting + ", " + event + "!" }
noArgs = action { 40 + 2 }
onStop = action { events ->
	events << "stopped"
}
'''
		)
		
		Action onStart = ( Action )config.get( "onStart" )
		Action noArgs = ( Action )config.get( "noArgs" )
		Action onStop = ( Action )config.get( "onStop" )
		
		assertEquals( "hello, world!", onStart.call( "world" ) )
		assertEquals( 42, noArgs.call( ) )
		List<String> events = [ ]
		onStop.call( events )
		assertEquals( [ "stopped" ], events )
		assertEquals( "{ event -> greeting + \", \" + event + \"!\" }", onStart.source )
		assertTrue( onStop.source.startsWith( "{" ) && onStop.source.endsWith( "}" ) )
		assertTrue( onStop.source.contains( "events << \"stopped\"" ) )
	}
	
	@Test
	void keepsImportsForRoundTrip()
	{
		ConfigDocument config = ConfigReader.parse(
			'''
import java.time.LocalDate
import static java.util.Collections.emptyList

types = [LocalDate, studio.mnohrato.minecraftgroovyconfig.example.RetryPolicy]
onStart = action { LocalDate.of(2026, 12, 16).toString() }
'''
		)
		
		assertEquals(
			[ "import java.time.LocalDate", "import static java.util.Collections.emptyList" ],
			config.imports
		)
		String text = ConfigWriter.toText( config )
		assertTrue( text.startsWith( "import java.time.LocalDate\nimport static java.util.Collections.emptyList\n\n" ) )
		ConfigDocument reread = ConfigReader.parse( text )
		assertEquals( config.imports, reread.imports )
		assertEquals( config.types, reread.types )
		assertEquals( "2026-12-16", reread.onStart.call( ) )
	}
}
