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
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigDocument
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigException
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigReader
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigSpec
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigWriter
import studio.mnohrato.minecraftgroovyconfig.cfgio.*
import studio.mnohrato.minecraftgroovyconfig.example.LogLevel

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.util.regex.Pattern

import static org.junit.jupiter.api.Assertions.*

class GroovyConfigSpecTest
{
	@Test
	void buildsDefaultDocumentInDeclarationOrder( )
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.define( "name", "demo" )
			.define( "enabled", true )
			.define( "level", LogLevel.INFO )
			.push( "server" )
			.define( "host", "localhost" )
			.define( "port", 8080 )
			.pop( )
			.build( )
		
		GroovyConfigDocument config = spec.createDefaultDocument( )
		
		assertEquals( [ "name", "enabled", "level", "server" ], config.keySet( ).toList( ) )
		assertEquals( "demo", config.name )
		assertEquals( true, config.enabled )
		assertEquals( LogLevel.INFO, config.level )
		assertEquals( "localhost", config.server.host )
		assertEquals( 8080, config.server.port )
		assertEquals(
			'name = "demo"\n' +
				'enabled = true\n' +
				'level = studio.mnohrato.minecraftgroovyconfig.example.LogLevel.INFO\n' +
				'server {\n' +
				'    host = "localhost"\n' +
				'    port = 8080\n' +
				'}\n',
			GroovyConfigWriter.toText( config )
		)
	}
	
	@Test
	void generatesFileOnFirstLoadAndLeavesExistingFileAlone(
		@TempDir
			Path directory
	)
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.define( "name", "demo" )
			.push( "server" )
			.define( "port", 8080 )
			.pop( )
			.build( )
		
		Path target = directory.resolve( "nested/demo.cfg.groovy" )
		assertFalse( Files.exists( target ) )
		assertTrue( spec.ensureFile( target ) )
		assertTrue( Files.exists( target ) )
		assertEquals( GroovyConfigWriter.toText( spec.createDefaultDocument( ) ), Files.readString( target, StandardCharsets.UTF_8 ) )
		assertFalse( spec.ensureFile( target ) )
		
		Files.writeString( target, 'name = "custom"\n', StandardCharsets.UTF_8 )
		GroovyConfigDocument loaded = spec.load( target )
		assertEquals( "custom", loaded.name )
		assertEquals( 8080, loaded.server.port )
		assertEquals( 'name = "custom"\n', Files.readString( target, StandardCharsets.UTF_8 ) )
	}
	
	@Test
	void playerValuesWinWhileMissingValuesFallBackToDefaults(
		@TempDir
			Path directory
	)
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.define( "name", "default-name" )
			.define( "count", 1 )
			.push( "server" )
			.define( "host", "localhost" )
			.define( "port", 8080 )
			.pop( )
			.build( )
		
		Path target = directory.resolve( "app.cfg.groovy" )
		Files.writeString(
			target,
			'''
name = "player"
extra = "kept"
server {
    port = 9000
}
''',
			StandardCharsets.UTF_8
		)
		
		GroovyConfigDocument config = spec.load( target )
		assertEquals( "player", config.name )
		assertEquals( 1, config.count )
		assertEquals( "localhost", config.server.host )
		assertEquals( 9000, config.server.port )
		assertEquals( "kept", config.extra )
		assertEquals( [ "name", "extra", "server", "count" ], config.keySet( ).toList( ) )
	}
	
	@Test
	void missingBlocksAreCreatedFromDefaults(
		@TempDir
			Path directory
	)
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.define( "name", "demo" )
			.push( "database" )
			.define( "driver", "h2" )
			.push( "pool" )
			.define( "size", 4 )
			.pop( )
			.pop( )
			.build( )
		
		Path target = directory.resolve( "app.cfg.groovy" )
		Files.writeString( target, 'name = "player"\n', StandardCharsets.UTF_8 )
		
		GroovyConfigDocument config = spec.load( target )
		assertEquals( "player", config.name )
		assertEquals( "h2", config.database.driver )
		assertEquals( 4, config.database.pool.size )
	}
	
	@Test
	void rawSourcesAreWrittenVerbatimAndReadBack(
		@TempDir
			Path directory
	)
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.addImport( "import java.time.LocalDate" )
			.defineRaw( "pattern", 'java.util.regex.Pattern.compile("a*b")' )
			.defineRaw( "day", 'LocalDate.of(2026, 12, 16)' )
			.build( )
		
		GroovyConfigDocument defaults = spec.createDefaultDocument( )
		assertTrue( defaults.pattern instanceof Pattern )
		assertEquals( "a*b", ( ( Pattern )defaults.pattern ).pattern( ) )
		assertEquals( LocalDate.of( 2026, 12, 16 ), defaults.day )
		
		GroovyConfigDocument template = spec.createTemplateDocument( )
		assertTrue( template.pattern instanceof RawValue )
		assertTrue( GroovyConfigWriter.toText( template ).contains( 'pattern = java.util.regex.Pattern.compile("a*b")\n' ) )
		
		Path target = directory.resolve( "raw.cfg.groovy" )
		GroovyConfigDocument loaded = spec.load( target )
		String text = Files.readString( target, StandardCharsets.UTF_8 )
		assertTrue( text.startsWith( "import java.time.LocalDate\n\n" ) )
		assertTrue( text.contains( 'pattern = java.util.regex.Pattern.compile("a*b")\n' ) )
		assertTrue( text.contains( 'day = LocalDate.of(2026, 12, 16)\n' ) )
		assertEquals( "a*b", ( ( Pattern )loaded.pattern ).pattern( ) )
		assertEquals( LocalDate.of( 2026, 12, 16 ), loaded.day )
	}
	
	@Test
	void rawAndOmittedDefaultsApplyOnlyWhenTheKeyIsAbsent(
		@TempDir
			Path directory
	)
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.defineRaw( "computed", 99, "3 + 4" )
			.defineOmitted( "secret", "hidden" )
			.define( "visible", "yes" )
			.build( )
		
		GroovyConfigDocument generated = spec.createDefaultDocument( )
		assertFalse( generated.containsKey( "secret" ) )
		assertEquals( 7, generated.computed )
		
		Path target = directory.resolve( "omit.cfg.groovy" )
		Files.writeString( target, 'visible = "player"\n', StandardCharsets.UTF_8 )
		
		GroovyConfigDocument loaded = spec.load( target )
		assertEquals( "player", loaded.visible )
		assertEquals( 99, loaded.computed )
		assertEquals( "hidden", loaded.secret )
		String fileText = Files.readString( target, StandardCharsets.UTF_8 )
		assertEquals( 'visible = "player"\n', fileText )
		
		assertTrue( spec.ensureFile( directory.resolve( "fresh.cfg.groovy" ) ) )
		String fresh = Files.readString( directory.resolve( "fresh.cfg.groovy" ), StandardCharsets.UTF_8 )
		assertTrue( fresh.contains( "computed = 3 + 4\n" ) )
		assertFalse( fresh.contains( "secret" ) )
	}
	
	@Test
	void unwritableDefaultsExplainTheRawAndOmittedAlternatives( )
	{
		GroovyConfigException error = assertThrows( GroovyConfigException ) {
			new GroovyConfigSpec.Builder( ).define( "pattern", Pattern.compile( "a*b" ) ).build( )
		}
		assertTrue( error.message.contains( "pattern" ) )
		assertTrue( error.message.contains( "defineRaw" ) )
		assertTrue( error.message.contains( "defineOmitted" ) )
		
		GroovyConfigException rawAsValue = assertThrows( GroovyConfigException ) {
			new GroovyConfigSpec.Builder( ).define( "pattern", RawValue.of( 'java.util.regex.Pattern.compile("a*b")' ) ).build( )
		}
		assertTrue( rawAsValue.message.contains( "defineRaw" ) )
	}
	
	@Test
	void builderRejectsMalformedDeclarations( )
	{
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).define( "a", 1 ).define( "a", 2 ) }
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).define( "a", 1 ).push( "a" ) }
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).push( "a" ).define( "x", 1 ).pop( ).define( "a", 1 ) }
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).push( "a" ).build( ) }
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).pop( ) }
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).define( "bad-key", 1 ) }
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).push( "class" ) }
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).addImport( "java.time.LocalDate" ) }
		assertThrows( GroovyConfigException ) { new GroovyConfigSpec.Builder( ).define( "block", new GroovyConfigDocument( ) ) }
	}
	
	@Test
	void applyingDefaultsRejectsBlocksWrittenAsValues( )
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.push( "server" )
			.define( "port", 8080 )
			.pop( )
			.build( )
		
		GroovyConfigDocument wrongBlock = GroovyConfigReader.parse( "server = 8080\n" )
		GroovyConfigException blockError = assertThrows( GroovyConfigException ) { spec.applyDefaults( wrongBlock ) }
		assertTrue( blockError.message.contains( "server" ) )
		assertTrue( blockError.message.contains( "block" ) )
		
		GroovyConfigSpec scalarSpec = new GroovyConfigSpec.Builder( ).define( "port", 8080 ).build( )
		GroovyConfigDocument wrongValue = GroovyConfigReader.parse( "port { value = 1 }\n" )
		assertThrows( GroovyConfigException ) { scalarSpec.applyDefaults( wrongValue ) }
	}
	
	@Test
	void addsSpecImportsWhenApplyingDefaults( )
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.addImport( "import java.time.LocalDate" )
			.importClass( Pattern )
			.define( "x", 1 )
			.build( )
		
		GroovyConfigDocument document = spec.applyDefaults( GroovyConfigReader.parse( "x = 2\n" ) )
		assertEquals( [ "import java.time.LocalDate", "import java.util.regex.Pattern" ], document.imports )
		assertEquals( 2, document.x )
	}
	
	@Test
	void actionDefaultsKeepTheirSource( )
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.define( "onStart", Action.of( "{ value -> value * 2 }" ) )
			.build( )
		
		GroovyConfigDocument config = spec.createDefaultDocument( )
		Action onStart = ( Action )config.onStart
		assertEquals( 6, onStart.call( 3 ) )
		assertEquals( "{ value -> value * 2 }", onStart.getSource( ) )
		assertTrue( GroovyConfigWriter.toText( config ).contains( "onStart = action { value -> value * 2 }\n" ) )
	}
	
	@Test
	void returnsIndependentCopiesOfDefaults( )
	{
		GroovyConfigSpec spec = new GroovyConfigSpec.Builder( )
			.define( "values", [ 1, 2 ] )
			.push( "server" )
			.define( "host", "localhost" )
			.pop( )
			.build( )
		
		GroovyConfigDocument first = spec.createDefaultDocument( )
		first.values << 3
		first.server.put( "host", "changed" )
		first.put( "new", 1 )
		
		GroovyConfigDocument second = spec.createDefaultDocument( )
		assertEquals( [ 1, 2 ], second.values )
		assertEquals( "localhost", second.server.host )
		assertFalse( second.containsKey( "new" ) )
		
		GroovyConfigDocument defaults = spec.applyDefaults( new GroovyConfigDocument( ) )
		defaults.values << 4
		assertEquals( [ 1, 2 ], spec.createDefaultDocument( ).values )
	}
}
