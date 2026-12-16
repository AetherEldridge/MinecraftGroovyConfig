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

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import studio.mnohrato.minecraftgroovyconfig.cfgio.Action
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigDocument
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigReader
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigWriter
import studio.mnohrato.minecraftgroovyconfig.cfgio.RawValue
import studio.mnohrato.minecraftgroovyconfig.example.Endpoint
import studio.mnohrato.minecraftgroovyconfig.example.LogLevel
import studio.mnohrato.minecraftgroovyconfig.example.RetryPolicy

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate

import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroovyConfigWriterTest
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
		
		GroovyConfigDocument first = GroovyConfigReader.parse( source )
		String text = GroovyConfigWriter.toText( first )
		GroovyConfigDocument second = GroovyConfigReader.parse( text )
		
		assertEquals( first.imports, second.imports )
		assertEquals( text, GroovyConfigWriter.toText( second ) )
		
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
		GroovyConfigDocument config = new GroovyConfigDocument( )
		config.addImport( "import java.util.concurrent.TimeUnit" )
		config.put( "name", "manual" )
		config.put( "server", new GroovyConfigDocument( [ host: "127.0.0.1", port: 9000 ] ) )
		config.put(
			"handlers", [ "first",
			              Action.of( "{ event -> 'handled ' + event }" ) ]
		)
		config.put( "step", Action.of( "value -> value + 1" ) )
		
		Path target = directory.resolve( "nested/config.cfg.groovy" )
		GroovyConfigWriter.write( config, target )
		String text = Files.readString( target, StandardCharsets.UTF_8 )
		
		assertTrue( text.contains( "step = action { value -> value + 1 }\n" ) )
		GroovyConfigDocument reread = GroovyConfigReader.read( target )
		assertEquals( "manual", reread.name )
		assertEquals( 9000, reread.server.port )
		assertEquals( "handled x", reread.handlers[ 1 ].call( "x" ) )
		assertEquals( 4, reread.step.call( 3 ) )
		assertEquals( [ "import java.util.concurrent.TimeUnit" ], reread.imports )
	}
	
	@Test
	void writesEmptyAndImportOnlyDocuments()
	{
		assertEquals( "", GroovyConfigWriter.toText( new GroovyConfigDocument( ) ) )
		
		GroovyConfigDocument importsOnly = new GroovyConfigDocument( )
		importsOnly.addImport( "import java.time.LocalDate" )
		assertEquals( "import java.time.LocalDate\n", GroovyConfigWriter.toText( importsOnly ) )
		assertEquals( "", GroovyConfigWriter.toText( GroovyConfigReader.parse( "// only a comment\n" ) ) )
	}
	
	@Test
	void writesEmptyBlocksAndHandlesWindowsLineEndings()
	{
		GroovyConfigDocument emptyBlock = GroovyConfigReader.parse( "server {\n}\n" )
		assertEquals( "server {\n}\n", GroovyConfigWriter.toText( emptyBlock ) )
		assertEquals( "server {\n}\n", GroovyConfigWriter.toText( GroovyConfigReader.parse( GroovyConfigWriter.toText( emptyBlock ) ) ) )
		
		String crlf = "onStart = action { event ->\r\n    event.toUpperCase()\r\n}\r\nserver {\r\n    port = 8080\r\n}\r\n"
		GroovyConfigDocument windows = GroovyConfigReader.parse( crlf )
		assertEquals( "START", windows.onStart.call( "start" ) )
		assertEquals( 8080, windows.server.port )
		assertEquals( "{ event ->\r\n    event.toUpperCase()\r\n}", windows.onStart.source )
		assertEquals( windows.server.port, GroovyConfigReader.parse( GroovyConfigWriter.toText( windows ) ).server.port )
	}
	
	@Test
	void nestedActionsKeepWorkingAfterRoundTrip()
	{
		String source = '''
factory = action { prefix ->
    [prefix: prefix, inner: action { value -> prefix + value }]
}
'''
		GroovyConfigDocument config = GroovyConfigReader.parse( source )
		Action factory = ( Action )config.factory
		Map built = ( Map )factory.call( "a-" )
		assertEquals( "a-b", built.inner.call( "b" ) )
		assertEquals( "{ value -> prefix + value }", built.inner.source )
		
		String text = GroovyConfigWriter.toText( config )
		GroovyConfigDocument reread = GroovyConfigReader.parse( text )
		assertEquals( "x-y", ( ( Map )reread.factory.call( "x-" ) ).inner.call( "y" ) )
		assertEquals( text, GroovyConfigWriter.toText( reread ) )
	}
	
	@Test
	void keepsStarAndStaticStarImportsInOrder()
	{
		GroovyConfigDocument config = GroovyConfigReader.parse(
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
		String text = GroovyConfigWriter.toText( config )
		assertTrue( text.startsWith( "import static java.util.Collections.*\nimport java.time.*\nimport static java.util.Collections.emptyList\n\n" ) )
		GroovyConfigDocument reread = GroovyConfigReader.parse( text )
		assertEquals( config.imports, reread.imports )
		assertEquals( config.importsWork, reread.importsWork )
	}
	
	@Test
	void writesRawValuesVerbatim()
	{
		GroovyConfigDocument config = new GroovyConfigDocument( )
		config.put( "pattern", RawValue.of( 'java.util.regex.Pattern.compile("a*b")' ) )
		config.put( "values", [ RawValue.of( "1 + 1" ), 2 ] )
		
		String text = GroovyConfigWriter.toText( config )
		assertEquals(
			'pattern = java.util.regex.Pattern.compile("a*b")\n' +
				'values = [1 + 1, 2]\n',
			text
		)
		
		GroovyConfigDocument reread = GroovyConfigReader.parse( text )
		assertEquals( "a*b", reread.pattern.pattern( ) )
		assertEquals( [ 2, 2 ], reread.values )
	}
}
