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
