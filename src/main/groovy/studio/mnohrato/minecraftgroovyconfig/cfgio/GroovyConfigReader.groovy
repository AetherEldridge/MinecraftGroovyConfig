package studio.mnohrato.minecraftgroovyconfig.cfgio


import org.codehaus.groovy.control.CompilationFailedException
import org.codehaus.groovy.control.CompilerConfiguration
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigDocument
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigException

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * 读取器：用 GroovyShell 把配置脚本文本编译并执行，收集成 ConfigDocument。
 * <br/>
 * 配置脚本是 Groovy 代码，例如 {@code port = 8080}、{@code server { ... }}、
 * {@code onStart = action { ... }}。真正的“解析”工作由 Groovy 编译器完成，
 * 这个类只负责提供基类、安装源码截取改写器，并在运行后取回文档。
 */
class GroovyConfigReader
{
	static GroovyConfigDocument read( Path path )
	{
		Objects.requireNonNull( path, 'path' )
		String text
		try
		{
			text = Files.readString( path, StandardCharsets.UTF_8 )
		}
		catch( IOException e )
		{
			throw new GroovyConfigException( "Can't read the config file $path", e )
		}
		return parse( text, path.toString( ) )
	}
	
	static GroovyConfigDocument read( File file )
	{
		read( Objects.requireNonNull( file, 'file' ).toPath( ) )
	}
	
	static GroovyConfigDocument read( URL url )
	{
		Objects.requireNonNull( url, 'url' )
		try
		{
			return parse( url.getText( 'UTF-8' ), url.toString( ) )
		}
		catch( IOException e )
		{
			throw new GroovyConfigException( "Can't read the config file $url", e )
		}
	}
	
	static GroovyConfigDocument read( Reader reader )
	{
		Objects.requireNonNull( reader, 'reader' )
		return parse( reader.text )
	}
	
	static GroovyConfigDocument parse( String source )
	{
		parse( source, '<config>' )
	}
	
	/**
	 * 解析一段配置脚本文本。每次解析都使用独立的改写器，
	 * 这样 import 和源码位置不会和其他读取操作互相干扰。
	 */
	static GroovyConfigDocument parse( String source, String name )
	{
		Objects.requireNonNull( source, 'source' )
		Objects.requireNonNull( name, 'name' )
		
		ActionSourceCapture capture = new ActionSourceCapture( source )
		CompilerConfiguration configuration = new CompilerConfiguration( )
		configuration.scriptBaseClass = GroovyConfigScript.name
		configuration.addCompilationCustomizers( capture )
		
		ClassLoader loader = Thread.currentThread( ).contextClassLoader ?: GroovyConfigReader.classLoader
		GroovyShell shell = new GroovyShell( loader, new Binding( ), configuration )
		
		Script script
		try
		{
			script = shell.parse( source, name )
		}
		catch( CompilationFailedException e )
		{
			throw new GroovyConfigException( "The configuration file $name can't compile:\n$e.message", e )
		}
		
		GroovyConfigDocument document = new GroovyConfigDocument( )
		capture.imports.each { String statement -> document.addImport( statement ) }
		( ( GroovyConfigScript )script ).attachDocument( document )
		
		try
		{
			script.run( )
		}
		catch( GroovyConfigException e )
		{
			throw e
		}
		catch( Exception e )
		{
			throw new GroovyConfigException( "Configuration file $name failed to execute: $e.message", e )
		}
		return document
	}
}
