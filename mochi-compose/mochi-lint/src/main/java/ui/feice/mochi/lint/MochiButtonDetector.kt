// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.client.api.JavaEvaluator
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.visitor.AbstractUastVisitor

/** Body text-button checks for `MochiButton`. */
class MochiButtonDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableMethodNames(): List<String> = listOf("MochiButton")

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val evaluator = context.evaluator
        if (!evaluator.isMochiMethod(method)) return
        val mapping = evaluator.computeArgumentMapping(node, method)
        val modifier = mapping.entries.firstOrNull { it.value.name == "modifier" }?.key
        if (modifier != null && callsAny(modifier, setOf("fillMaxWidth"))) {
            context.report(
                FULL_WIDTH_BUTTON,
                node,
                context.getLocation(modifier),
                "Full-width `MochiButton`: body buttons wrap their content width by default",
            )
        }
        val content = node.valueArguments.filterIsInstance<ULambdaExpression>()
        if (content.any { hasIconAndText(it, evaluator) }) {
            context.report(
                ICON_TEXT_BUTTON,
                node,
                context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                "`MochiButton` with an icon and text: text buttons stay text-only, use `MochiIconButton` for universal glyphs",
            )
        }
    }

    private fun hasIconAndText(lambda: ULambdaExpression, evaluator: JavaEvaluator): Boolean {
        var icon = false
        var text = false
        lambda.body.accept(
            object : AbstractUastVisitor() {
                override fun visitCallExpression(node: UCallExpression): Boolean {
                    when (node.calleeName()) {
                        "Text" -> text = true
                        in ICON_FUNCTIONS -> if (evaluator.isMochiMethod(node.resolve())) icon = true
                    }
                    return super.visitCallExpression(node)
                }
            },
        )
        return icon && text
    }

    private fun callsAny(element: UElement, names: Set<String>): Boolean {
        var found = false
        element.accept(
            object : AbstractUastVisitor() {
                override fun visitCallExpression(node: UCallExpression): Boolean {
                    if (node.calleeName() in names) found = true
                    return found || super.visitCallExpression(node)
                }
            },
        )
        return found
    }

    companion object {
        private val IMPLEMENTATION = Implementation(MochiButtonDetector::class.java, Scope.JAVA_FILE_SCOPE)

        @JvmField
        val FULL_WIDTH_BUTTON: Issue = Issue.create(
            id = "MochiFullWidthButton",
            briefDescription = "Full-width body button",
            explanation = """
                Body buttons wrap their content width by default. Stretching every `MochiButton` with \
                `fillMaxWidth()` produces the uniform slab buttons of template screens. Keep the natural width \
                and let the verb-plus-object label decide the size; reserve full width for layouts that really \
                need it, and suppress this check there.

                正文按钮默认包裹内容宽度，不必总是通栏。
                """,
            category = Category.USABILITY,
            priority = 3,
            severity = Severity.INFORMATIONAL,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val ICON_TEXT_BUTTON: Issue = Issue.create(
            id = "MochiIconTextButton",
            briefDescription = "Text button with a leading icon",
            explanation = """
                Text buttons state a concrete consequence in words ("Save track", "Export logs") and stay \
                text-only. Universal meanings such as play, send, close, add or share use `MochiIconButton` with \
                a `contentDescription` instead of an icon stacked in front of the label.

                文字按钮保持纯文字，通用图形含义用 `MochiIconButton`。
                """,
            category = Category.USABILITY,
            priority = 3,
            severity = Severity.INFORMATIONAL,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )
    }
}
