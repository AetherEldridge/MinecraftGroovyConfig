package studio.mnohrato.minecraftgroovyconfig.cfgio


import org.codehaus.groovy.control.CompilationFailedException
import org.codehaus.groovy.control.CompilerConfiguration

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * 读取器：用 GroovyShell 把配置脚本文本编译并执行，收集成 ConfigDocument。
 * <p>
 * 配置脚本是 Groovy 代码，例如 {@code port = 8080}、{@code server { ... }}、
 * {@code onStart = action { ... }}。真正的“解析”工作由 Groovy 编译器完成，
 * 这个类只负责提供基类、安装源码截取改写器，并在运行后取回文档。
 */
class ConfigReader
{
	static ConfigDocument read( Path path )
	{
		Objects.requireNonNull( path, 'path' )
		String text
		try
		{
			text = Files.readString( path, StandardCharsets.UTF_8 )
		}
		catch( IOException e )
		{
			throw new ConfigException( "Can't read the config file $path", e )
		}
		return parse( text, path.toString( ) )
	}
	
	static ConfigDocument read( File file )
	{
		read( Objects.requireNonNull( file, 'file' ).toPath( ) )
	}
	
	static ConfigDocument read( URL url )
	{
		Objects.requireNonNull( url, 'url' )
		try
		{
			return parse( url.getText( 'UTF-8' ), url.toString( ) )
		}
		catch( IOException e )
		{
			throw new ConfigException( "Can't read the config file $url", e )
		}
	}
	
	static ConfigDocument read( Reader reader )
	{
		Objects.requireNonNull( reader, 'reader' )
		return parse( reader.text )
	}
	
	static ConfigDocument parse( String source )
	{
		parse( source, '<config>' )
	}
	
	/**
	 * 解析一段配置脚本文本。每次解析都使用独立的改写器，
	 * 这样 import 和源码位置不会和其他读取操作互相干扰。
	 */
	static ConfigDocument parse( String source, String name )
	{
		Objects.requireNonNull( source, 'source' )
		Objects.requireNonNull( name, 'name' )
		
		ActionSourceCapture capture = new ActionSourceCapture( source )
		CompilerConfiguration configuration = new CompilerConfiguration( )
		configuration.scriptBaseClass = ConfigScript.name
		configuration.addCompilationCustomizers( capture )
		
		ClassLoader loader = Thread.currentThread( ).contextClassLoader ?: ConfigReader.classLoader
		GroovyShell shell = new GroovyShell( loader, new Binding( ), configuration )
		
		Script script
		try
		{
			script = shell.parse( source, name )
		}
		catch( CompilationFailedException e )
		{
			throw new ConfigException( "The configuration file $name can't compile:\n$e.message", e )
		}
		
		ConfigDocument document = new ConfigDocument( )
		capture.imports.each { String statement -> document.addImport( statement ) }
		( ( ConfigScript )script ).attachDocument( document )
		
		try
		{
			script.run( )
		}
		catch( ConfigException e )
		{
			throw e
		}
		catch( Exception e )
		{
			throw new ConfigException( "Configuration file $name failed to execute: $e.message", e )
		}
		return document
	}
}
