package studio.mnohrato.minecraftgroovyconfig.cfgio

import org.codehaus.groovy.ast.ClassCodeVisitorSupport
import org.codehaus.groovy.ast.expr.MethodCallExpression
import org.codehaus.groovy.control.SourceUnit

/**
 * 遍历一个类中的方法调用，把符合条件的 {@code action { ... }} 交给
 * {@link ActionSourceCapture} 改写。
 * <br/>
 * 单独放一个类而不是写成匿名内部类，是为了让教程代码更短、更直白，
 * 也避开 Groovy 6 解析器在“匿名内部类 + 后续闭包”组合上的一处解析问题。
 */
class ActionCallRewriter extends ClassCodeVisitorSupport
{
	private final ActionSourceCapture capture
	private final SourceUnit sourceUnit
	
	ActionCallRewriter( ActionSourceCapture capture, SourceUnit sourceUnit )
	{
		this.capture = capture
		this.sourceUnit = sourceUnit
	}
	
	@Override
	void visitMethodCallExpression( MethodCallExpression call )
	{
		// 先访问子节点，这样闭包里嵌套的 action { ... } 也会被处理。
		super.visitMethodCallExpression( call )
		capture.rewrite( call )
	}
	
	@Override
	protected SourceUnit getSourceUnit()
	{
		return sourceUnit
	}
}
