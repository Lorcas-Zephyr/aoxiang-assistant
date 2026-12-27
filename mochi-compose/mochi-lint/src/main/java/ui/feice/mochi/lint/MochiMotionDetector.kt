// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClassType
import com.intellij.psi.PsiMethod
import com.intellij.psi.PsiNamedElement
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.UResolvable
import org.jetbrains.uast.getParentOfType
import org.jetbrains.uast.skipParenthesizedExprDown

/** Motion specs declared inline in application composables. */
class MochiMotionDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableMethodNames(): List<String> = listOf("spring", "tween")

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        if (context.project.isLibrary || !context.project.isAndroidProject) return
        if (context.evaluator.packageName(method) != "androidx.compose.animation.core") return
        val function = node.getParentOfType<UMethod>() ?: return
        if (function.findAnnotation("androidx.compose.runtime.Composable") == null) return
        // MochiMotionTokens exposes Float specs. Linear timelines often drive a drawing clock.
        val valueType = (node.getExpressionType() as? PsiClassType)?.parameters?.singleOrNull()
        if (valueType != null && valueType.canonicalText !in setOf("float", "java.lang.Float")) return
        val callName = method.kotlinName()
        if (callName == "tween") {
            val arguments = context.evaluator.computeArgumentMapping(node, method)
            val easing = arguments.entries.firstOrNull { it.value.name == "easing" }?.key?.skipParenthesizedExprDown()
            val declaration = (easing as? UResolvable)?.resolve() as? PsiNamedElement
            if (declaration?.name == "LinearEasing" || declaration?.name == "getLinearEasing") return
        }
        context.report(
            INLINE_MOTION,
            node,
            context.getCallLocation(node, includeReceiver = false, includeArguments = false),
            "Consider `MochiMotionTokens` for this `$callName` animation",
        )
    }

    companion object {
        @JvmField
        val INLINE_MOTION: Issue = Issue.create(
            id = "MochiInlineMotion",
            briefDescription = "Inline animation spec in an application composable",
            explanation = """
                Use `MochiMotionTokens` to coordinate changes in a screen. For example, use `Control` for movement \
                and `Fade` for opacity. Keep custom timing when the animation follows its own timeline.

                页面动效优先使用 `MochiMotionTokens`，让同一次变化里的控件同步。
                """,
            category = Category.USABILITY,
            priority = 3,
            severity = Severity.INFORMATIONAL,
            implementation = Implementation(MochiMotionDetector::class.java, Scope.JAVA_FILE_SCOPE),
            moreInfo = LINT_DOC_URL,
        )
    }
}
