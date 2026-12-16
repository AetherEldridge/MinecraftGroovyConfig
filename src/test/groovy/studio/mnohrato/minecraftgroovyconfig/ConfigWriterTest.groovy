package studio.mnohrato.minecraftgroovyconfig

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import studio.mnohrato.minecraftgroovyconfig.cfgio.Action
import studio.mnohrato.minecraftgroovyconfig.cfgio.ConfigDocument
import studio.mnohrato.minecraftgroovyconfig.cfgio.ConfigReader
import studio.mnohrato.minecraftgroovyconfig.cfgio.ConfigWriter
import studio.mnohrato.minecraftgroovyconfig.example.Endpoint
import studio.mnohrato.minecraftgroovyconfig.example.LogLevel
import studio.mnohrato.minecraftgroovyconfig.example.RetryPolicy

import java.math.BigDecimal
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigWriterTest
{
	@Test
	void roundTripsEverySupportedValueKind()
	{
		String source = '''
import java.math.BigDecimal
import java.math.BigInteger
import java.time.LocalDate
import studio.mnohrato.minecraftgroovyconfig.example.Endpoint
import studio.mnohrato.minecraftgroovyconfig.example.LogLevel
import studio.mnohrato.minecraftgroovyconfig.example.RetryPolicy
import studio.mnohrato.minecraftgroovyconfig.example.ServerSettings

text = "quote: \\" backslash: \\\\ dollar: \\$ newline:\\n tab:\\t unicode: 中文 🚀"
emptyString = ""
character = "x" as char
flag = true
integer = 42
longNumber = 9223372036854775807L
byteNumber = 7 as byte
shortNumber = 7 as short
bigInteger = 123456789012345678901234567890G
bigDecimalWhole = 2.0
bigDecimalFraction = 1.50
bigDecimalExponent = 1.5E+3G
doubleNumber = 1.5d
floatNumber = 1.25f
notANumber = Double.NaN
positiveInfinity = Double.POSITIVE_INFINITY
nullValue = null
list = [1, [2, 3], "four"]
emptyList = []
map = [a: 1, "b-c": [true, false], (1): null]
emptyMap = [: ]
dateType = LocalDate
intType = Integer.TYPE
mapEntryType = Map.Entry
level = LogLevel.WARN
server = new ServerSettings(host: "localhost", port: 8443, tls: true)
retry = new RetryPolicy(3, 250L)
endpoint = new Endpoint(url: "https://example.org", weight: 5)
onStart = action { event -> "started: " + event }
callbacks = [
    action { -> 1 + 1 },
    action { value ->
        value * 2
    }
]
'''
		
		ConfigDocument first = ConfigReader.parse( source )
		String text = ConfigWriter.toText( first )
		ConfigDocument second = ConfigReader.parse( text )
		
		assertEquals( first.imports, second.imports )
		assertEquals( text, ConfigWriter.toText( second ) )
		
		// 类型保真：不仅值相等，运行时类型也要一致。
		assertEquals( first.text, second.text )
		assertEquals( first.map, second.map )
		assertEquals( String.class, second.text.class )
		assertEquals( Character.class, second.character.class )
		assertEquals( Integer.class, second.integer.class )
		assertEquals( Long.class, second.longNumber.class )
		assertEquals( Byte.class, second.byteNumber.class )
		assertEquals( Short.class, second.shortNumber.class )
		assertEquals( BigInteger.class, second.bigInteger.class )
		assertEquals( BigDecimal.class, second.bigDecimalWhole.class )
		assertEquals( new BigDecimal( "1.50" ), second.bigDecimalFraction )
		assertEquals( new BigDecimal( "1.5E+3" ), second.bigDecimalExponent )
		assertEquals( Double.class, second.doubleNumber.class )
		assertEquals( Float.class, second.floatNumber.class )
		assertTrue( Double.isNaN( ( Double )second.notANumber ) )
		assertEquals( Double.POSITIVE_INFINITY, second.positiveInfinity )
		assertEquals( LocalDate, second.dateType )
		assertEquals( Integer.TYPE, second.intType )
		assertEquals( Map.Entry, second.mapEntryType )
		assertEquals( LogLevel.WARN, second.level )
		assertEquals( RetryPolicy, second.retry.class )
		assertEquals( Endpoint, second.endpoint.class )
		assertEquals( "localhost", second.server.host )
		assertEquals( 8443, second.server.port )
		assertTrue( second.server.tls )
		assertEquals( "https://example.org", second.endpoint.url )
		assertEquals( 5, second.endpoint.weight )
		
		// 动作的源码和调用结果都要在写回后保持不变。
		assertEquals( "started: now", second.onStart.call( "now" ) )
		assertEquals( 2, second.callbacks[ 0 ].call( ) )
		assertEquals( 10, second.callbacks[ 1 ].call( 5 ) )
		assertEquals( first.onStart.source, second.onStart.source )
		assertEquals( first.callbacks[ 1 ].source, second.callbacks[ 1 ].source )
	}
	
	@Test
	void writesProgrammaticDocumentAndReadsItBack(
		@TempDir
			Path directory
	) throws Exception
	{
		ConfigDocument config = new ConfigDocument( )
		config.addImport( "import java.util.concurrent.TimeUnit" )
		config.put( "name", "manual" )
		config.put( "server", new ConfigDocument( [ host: "127.0.0.1", port: 9000 ] ) )
		config.put(
			"handlers", [ "first",
			              Action.of( "{ event -> 'handled ' + event }" ) ]
		)
		config.put( "step", Action.of( "value -> value + 1" ) )
		
		Path target = directory.resolve( "nested/config.cfg.groovy" )
		ConfigWriter.write( config, target )
		String text = Files.readString( target, StandardCharsets.UTF_8 )
		
		assertTrue( text.contains( "step = action { value -> value + 1 }\n" ) )
		ConfigDocument reread = ConfigReader.read( target )
		assertEquals( "manual", reread.name )
		assertEquals( 9000, reread.server.port )
		assertEquals( "handled x", reread.handlers[ 1 ].call( "x" ) )
		assertEquals( 4, reread.step.call( 3 ) )
		assertEquals( [ "import java.util.concurrent.TimeUnit" ], reread.imports )
	}
	
	@Test
	void writesEmptyAndImportOnlyDocuments()
	{
		assertEquals( "", ConfigWriter.toText( new ConfigDocument( ) ) )
		
		ConfigDocument importsOnly = new ConfigDocument( )
		importsOnly.addImport( "import java.time.LocalDate" )
		assertEquals( "import java.time.LocalDate\n", ConfigWriter.toText( importsOnly ) )
		assertEquals( "", ConfigWriter.toText( ConfigReader.parse( "// only a comment\n" ) ) )
	}
	
	@Test
	void writesEmptyBlocksAndHandlesWindowsLineEndings()
	{
		ConfigDocument emptyBlock = ConfigReader.parse( "server {\n}\n" )
		assertEquals( "server {\n}\n", ConfigWriter.toText( emptyBlock ) )
		assertEquals( "server {\n}\n", ConfigWriter.toText( ConfigReader.parse( ConfigWriter.toText( emptyBlock ) ) ) )
		
		String crlf = "onStart = action { event ->\r\n    event.toUpperCase()\r\n}\r\nserver {\r\n    port = 8080\r\n}\r\n"
		ConfigDocument windows = ConfigReader.parse( crlf )
		assertEquals( "START", windows.onStart.call( "start" ) )
		assertEquals( 8080, windows.server.port )
		assertEquals( "{ event ->\r\n    event.toUpperCase()\r\n}", windows.onStart.source )
		assertEquals( windows.server.port, ConfigReader.parse( ConfigWriter.toText( windows ) ).server.port )
	}
	
	@Test
	void nestedActionsKeepWorkingAfterRoundTrip()
	{
		String source = '''
factory = action { prefix ->
    [prefix: prefix, inner: action { value -> prefix + value }]
}
'''
		ConfigDocument config = ConfigReader.parse( source )
		Action factory = ( Action )config.factory
		Map built = ( Map )factory.call( "a-" )
		assertEquals( "a-b", built.inner.call( "b" ) )
		assertEquals( "{ value -> prefix + value }", built.inner.source )
		
		String text = ConfigWriter.toText( config )
		ConfigDocument reread = ConfigReader.parse( text )
		assertEquals( "x-y", ( ( Map )reread.factory.call( "x-" ) ).inner.call( "y" ) )
		assertEquals( text, ConfigWriter.toText( reread ) )
	}
	
	@Test
	void keepsStarAndStaticStarImportsInOrder()
	{
		ConfigDocument config = ConfigReader.parse(
			'''import static java.util.Collections.*
import java.time.*
import static java.util.Collections.emptyList

importsWork = [LocalDate, emptyList()]
'''
		)
		
		assertEquals(
			[ "import static java.util.Collections.*",
			  "import java.time.*",
			  "import static java.util.Collections.emptyList" ], config.imports
		)
		String text = ConfigWriter.toText( config )
		assertTrue( text.startsWith( "import static java.util.Collections.*\nimport java.time.*\nimport static java.util.Collections.emptyList\n\n" ) )
		ConfigDocument reread = ConfigReader.parse( text )
		assertEquals( config.imports, reread.imports )
		assertEquals( config.importsWork, reread.importsWork )
	}
}
