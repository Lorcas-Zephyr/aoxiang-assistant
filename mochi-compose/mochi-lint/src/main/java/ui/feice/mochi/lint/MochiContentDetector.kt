// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UBlockExpression
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.UIfExpression
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.UQualifiedReferenceExpression
import org.jetbrains.uast.UReturnExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.USwitchClauseExpressionWithBody
import org.jetbrains.uast.USwitchExpression
import org.jetbrains.uast.UYieldExpression
import org.jetbrains.uast.getParentOfType
import org.jetbrains.uast.skipParenthesizedExprDown

/** Direct content replacements and overlapping size animations. */
class MochiContentDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> = listOf(UIfExpression::class.java, USwitchExpression::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler = object : UElementHandler() {
        override fun visitIfExpression(node: UIfExpression) {
            checkIcons(node, node.thenExpression, node.elseExpression)
        }

        override fun visitSwitchExpression(node: USwitchExpression) {
            val branches = node.body.expressions.filterIsInstance<USwitchClauseExpressionWithBody>()
            if (branches.size != 2 || branches.last().caseValues.isNotEmpty()) return
            checkIcons(node, branches.first().body.expressions.singleOrNull(), branches.last().body.expressions.singleOrNull())
        }

        private fun checkIcons(node: UExpression, thenBranch: UExpression?, elseBranch: UExpression?) {
            val first = thenBranch?.singleCall() ?: return
            val second = elseBranch?.singleCall() ?: return
            val left = iconArgument(context, first) ?: return
            val right = iconArgument(context, second) ?: return
            if (left.asSourceString() == right.asSourceString() || hasTransition(context, node)) return
            context.report(
                INSTANT_ICON,
                node,
                context.getNameLocation(first),
                "Switch icons in place with `MochiMorphIcon` or `MochiBlurCrossfade`",
            )
        }
    }

    private fun iconArgument(context: JavaContext, call: UCallExpression): UExpression? {
        val method = call.resolve() ?: return null
        val evaluator = context.evaluator
        val name = method.kotlinName()
        if ((name == "Icon" && evaluator.packageName(method) in MATERIAL_PACKAGES) ||
            (name in ICON_FUNCTIONS && evaluator.isMochiMethod(method))
        ) {
            return call.getArgumentForParameter(0)
        }
        return null
    }

    override fun getApplicableMethodNames(): List<String> = listOf("Text", "animateContentSize")

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        when (method.kotlinName()) {
            "Text" -> checkCounter(context, node, method)
            "animateContentSize" -> checkSize(context, node, method)
        }
    }

    private fun checkCounter(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val evaluator = context.evaluator
        if (!evaluator.isMochiMethod(method) && evaluator.packageName(method) !in MATERIAL_PACKAGES) return
        val text = node.getArgumentForParameter(0) ?: return
        val conversion = text.singleCall() ?: return
        if (conversion.methodName != "toString" || conversion.valueArgumentCount != 0) return
        val number = conversion.receiver?.skipParenthesizedExprDown() ?: return
        if (number !is USimpleNameReferenceExpression && number !is UQualifiedReferenceExpression) return
        if (number.getExpressionType()?.canonicalText !in INTEGER_TYPES || number.evaluate() != null) return
        if (hasTransition(context, node)) return
        context.report(
            INSTANT_COUNTER,
            node,
            context.getLocation(text),
            "Use `MochiCounterText` for a changing number",
        )
    }

    private fun hasTransition(context: JavaContext, node: UElement): Boolean {
        var parent = node.uastParent
        while (parent != null && parent !is UMethod) {
            if (parent is UCallExpression) {
                val method = parent.resolve()
                if (method != null && method.kotlinName() in TRANSITIONS &&
                    (context.evaluator.isMochiMethod(method) || context.evaluator.packageName(method) == "androidx.compose.animation")
                ) {
                    return true
                }
            }
            parent = parent.uastParent
        }
        return false
    }

    private fun checkSize(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val evaluator = context.evaluator
        if (evaluator.packageName(method) != "androidx.compose.animation") return
        val chain = node.modifierChain()
        val outer = chain.getParentOfType<UCallExpression>() ?: return
        val owner = outer.resolve() ?: return
        val modifier = evaluator.computeArgumentMapping(outer, owner).entries.firstOrNull { it.value.name == "modifier" }?.key
        if (modifier?.skipParenthesizedExprDown() != chain) return
        val text = if (evaluator.packageName(owner) == "androidx.compose.foundation.layout") {
            val content = outer.valueArguments.filterIsInstance<ULambdaExpression>().singleOrNull() ?: return
            content.body.singleCall() ?: return
        } else {
            outer
        }
        if (evaluator.mochiCallName(text) !in ANIMATED_TEXT) return
        context.report(
            DOUBLE_SIZE_ANIMATION,
            node,
            context.getCallLocation(node, includeReceiver = false, includeArguments = false),
            "Remove `animateContentSize` and let `${text.calleeName()}` own the size transition",
        )
    }

    /** Unwrap a single expression only. A sibling or another container changes the layout. */
    private fun UExpression.singleCall(): UCallExpression? = when (val expression = skipParenthesizedExprDown()) {
        is UBlockExpression -> expression.expressions.singleOrNull()?.singleCall()
        is UReturnExpression -> expression.returnExpression?.singleCall()
        is UYieldExpression -> expression.expression?.singleCall()
        is UQualifiedReferenceExpression -> expression.selector as? UCallExpression
        is UCallExpression -> expression
        else -> null
    }

    companion object {
        private val MATERIAL_PACKAGES = setOf("androidx.compose.material", "androidx.compose.material3")
        private val INTEGER_TYPES = setOf("int", "long")
        private val TRANSITIONS = setOf("MochiBlurCrossfade", "AnimatedContent", "Crossfade")
        private val ANIMATED_TEXT = setOf("MochiBlurText", "MochiCounterText")
        private val IMPLEMENTATION = Implementation(MochiContentDetector::class.java, Scope.JAVA_FILE_SCOPE)

        @JvmField
        val INSTANT_ICON: Issue = Issue.create(
            id = "MochiInstantIcon",
            briefDescription = "Abrupt icon replacement",
            explanation = """
                When both branches show a different icon in the same slot, animate the change with `MochiMorphIcon`. \
                Use `MochiBlurCrossfade` for unrelated silhouettes.

                同一位置的图标切换用 `MochiMorphIcon`，轮廓差异大时用 `MochiBlurCrossfade`。
                """,
            category = Category.USABILITY,
            priority = 4,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val INSTANT_COUNTER: Issue = Issue.create(
            id = "MochiInstantCounter",
            briefDescription = "Abrupt counter replacement",
            explanation = """
                For an integer that changes in place, pass the value as a Long to `MochiCounterText`. Each digit \
                then rolls toward the new value.

                原地变化的整数用 `MochiCounterText`，让各位数字滚动到新值。
                """,
            category = Category.USABILITY,
            priority = 4,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val DOUBLE_SIZE_ANIMATION: Issue = Issue.create(
            id = "MochiDoubleSizeAnimation",
            briefDescription = "Overlapping text size animations",
            explanation = """
                `MochiBlurText` and `MochiCounterText` already animate their size. Another `animateContentSize` \
                can lag behind and clip the text as it grows.

                文字自带尺寸过渡，外层再用 `animateContentSize` 可能裁掉正在变宽的文字。
                """,
            category = Category.USABILITY,
            priority = 4,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )
    }
}
