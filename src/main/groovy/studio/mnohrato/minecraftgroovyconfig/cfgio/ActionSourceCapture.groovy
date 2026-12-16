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

package studio.mnohrato.minecraftgroovyconfig.cfgio

import org.codehaus.groovy.ast.ClassNode
import org.codehaus.groovy.ast.ImportNode
import org.codehaus.groovy.ast.MethodNode
import org.codehaus.groovy.ast.expr.*
import org.codehaus.groovy.classgen.GeneratorContext
import org.codehaus.groovy.control.CompilePhase
import org.codehaus.groovy.control.SourceUnit
import org.codehaus.groovy.control.customizers.CompilationCustomizer
import studio.mnohrato.minecraftgroovyconfig.api.GroovyConfigException

/**
 * 编译期改写器：把 {@code action { ... }} 变成
 * {@code action({ ... }, "{ ... }")}，让运行时同时拿到闭包对象和它的源码。
 * <br/>
 * 在 CANONICALIZATION 阶段，AST 已经完整，位置信息也还保留着，
 * 因此可以按行列从原始文本中截出闭包字面量。这个改写只针对名为
 * {@code action}、且只带一个闭包参数的方法调用。
 */
class ActionSourceCapture extends CompilationCustomizer
{
	private final String text
	private final List<Integer> lineStarts = [ ]
	private final Set<ClassNode> visited = Collections.newSetFromMap( new IdentityHashMap<ClassNode, Boolean>( ) )
	private boolean importsCollected = false
	
	/**
	 * 源文件中显式写出的 import，按出现顺序保存。 
	 */
	final List<String> imports = [ ]
	
	ActionSourceCapture( String text )
	{
		super( CompilePhase.CANONICALIZATION )
		this.text = text
		lineStarts << 0
		for( int i = 0; i < text.length( ); i++ ) if( text.charAt( i ) == ( char )'\n' ) lineStarts << i + 1
	}
	
	@Override
	void call( SourceUnit source, GeneratorContext context, ClassNode classNode )
	{
		if( source == null || classNode == null || !visited.add( classNode ) ) return
		
		if( !importsCollected )
		{
			// 普通 import、星号 import、静态 import、静态星号 import 分开存放，
			// 这里合并后按行号排回源文件中的顺序。
			importsCollected = true
			List<ImportNode> allImports = [ ]
			allImports.addAll( source.AST.imports )
			allImports.addAll( source.AST.starImports )
			allImports.addAll( source.AST.staticImports.values( ) )
			allImports.addAll( source.AST.staticStarImports.values( ) )
			allImports.sort { ImportNode left, ImportNode right -> left.lineNumber <=> right.lineNumber }
			allImports.each { ImportNode node ->
				String statement = node.text?.trim( )
				if( statement && !imports.contains( statement ) ) imports << statement
			}
		}
		
		ActionCallRewriter rewriter = new ActionCallRewriter( this, source )
		classNode.methods.each { MethodNode method ->
			if( method.code != null ) rewriter.visitMethod( method )
		}
	}
	
	/**
	 * 由 {@link ActionCallRewriter} 在遍历每个方法调用时回调。 
	 */
	void rewrite( MethodCallExpression call )
	{
		if( call.methodAsString != 'action' || !( call.arguments instanceof TupleExpression ) ) return
		
		List arguments = call.arguments.expressions
		if( arguments.size( ) != 1 || !( arguments[ 0 ] instanceof ClosureExpression ) ) return
		
		ClosureExpression closure = ( ClosureExpression )arguments[ 0 ]
		String closureSource = slice( closure )
		if( closureSource == null ) return
		
		ArgumentListExpression rewritten = new ArgumentListExpression( )
		rewritten.addExpression( closure )
		rewritten.addExpression( new ConstantExpression( closureSource ) )
		call.arguments = rewritten
	}
	
	/**
	 * 根据 AST 的行列位置截出闭包字面量的原始文本。
	 * Groovy 的行号从 1 开始，列号从 0 开始，结束列是“最后一个字符之后”。
	 */
	private String slice( ClosureExpression closure )
	{
		int firstLine = closure.lineNumber
		int lastLine = closure.lastLineNumber
		int firstColumn = closure.columnNumber
		int lastColumn = closure.lastColumnNumber
		def actionInvalid = firstLine < 1 || lastLine < firstLine || lastLine > lineStarts.size( ) || firstColumn < 0 || lastColumn < 0
		
		if( actionInvalid ) throwWith( "Unable to get the source location of the action closure on line $firstLine" )
		
		int start = lineStarts[ firstLine - 1 ] + firstColumn
		int end = lineStarts[ lastLine - 1 ] + lastColumn
		if( start < 0 || end > text.length( ) || end <= start ) throwWith( "The source location of the action closure on line $firstLine is out of the file range" )
		
		// 带显式参数的闭包（{ event -> ... }）在 Groovy 6 的 AST 中，
		// 起始位置指向参数 event，而不是左花括号。向前找到这个左花括号，
		// 截出来的才是完整的闭包字面量。
		if( text.charAt( start ) != ( char )'{' )
		{
			int openingBrace = text.lastIndexOf( ( int )( ( char )'{' ), start )
			if( openingBrace < 0 || openingBrace >= end ) throwWith( "Can't find the opening brace for the action closure on line $firstLine" )
			start = openingBrace
		}
		
		// 当闭包出现在列表里时，AST 的结束位置可能把后面的逗号也算进去。
		// 闭包字面量必然以右花括号结束，因此把结尾收到这个右花括号为止。
		int closingBrace = text.lastIndexOf( ( int )( ( char )'}' ), end - 1 )
		if( closingBrace < start ) throwWith( "Can't find the closing curly brace for the action closure on line $firstLine" )
		end = closingBrace + 1
		return text.substring( start, end ).strip( )
	}
	
	static void throwWith( String message )
	{
		throw new GroovyConfigException( message )
	}
}
