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
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.UVariable
import org.jetbrains.uast.getParentOfType
import org.jetbrains.uast.toUElementOfType
import org.jetbrains.uast.visitor.AbstractUastVisitor

/** Flags gradient brushes passed to `Modifier.background(...)` in files that use Mochi. */
class MochiGradientDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableMethodNames(): List<String> = listOf("background")

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        if (!importsMochi(context)) return
        val function = node.getParentOfType<UMethod>()
        for (argument in node.valueArguments) {
            if (containsGradient(argument, function, depth = 0)) {
                context.report(
                    GRADIENT_BACKGROUND,
                    node,
                    context.getLocation(argument),
                    "Gradient background: no gradient fills, background colors come from the theme",
                )
                return
            }
        }
    }

    private fun importsMochi(context: JavaContext): Boolean {
        val file = context.uastFile ?: return false
        return file.imports.any { import ->
            val reference = import.importReference?.asRenderString() ?: return@any false
            reference == MOCHI_PACKAGE || reference.startsWith("$MOCHI_PACKAGE.")
        }
    }

    /** Searches [element] for a gradient brush call, following local `val`s declared in [function]. */
    private fun containsGradient(element: UElement, function: UMethod?, depth: Int): Boolean {
        if (depth > 3) return false
        var found = false
        element.accept(
            object : AbstractUastVisitor() {
                override fun visitCallExpression(node: UCallExpression): Boolean {
                    if (isGradientCall(node)) found = true
                    return found || super.visitCallExpression(node)
                }

                override fun visitSimpleNameReferenceExpression(node: USimpleNameReferenceExpression): Boolean {
                    if (!found) {
                        val variable = node.resolve()?.toUElementOfType<UVariable>()
                        val initializer = variable?.uastInitializer
                        if (initializer != null &&
                            function != null &&
                            variable.getParentOfType<UMethod>() == function &&
                            containsGradient(initializer, function, depth + 1)
                        ) {
                            found = true
                        }
                    }
                    return super.visitSimpleNameReferenceExpression(node)
                }
            },
        )
        return found
    }

    private fun isGradientCall(call: UCallExpression): Boolean {
        if (call.calleeName() !in GRADIENT_FUNCTIONS) return false
        val owner = call.resolve()?.containingClass?.qualifiedName
        if (owner != null) return owner.endsWith(".Brush") || owner.endsWith(".Brush.Companion")
        return call.receiver?.asSourceString()?.substringAfterLast('.') == "Brush"
    }

    companion object {
        private val GRADIENT_FUNCTIONS = setOf(
            "linearGradient",
            "verticalGradient",
            "horizontalGradient",
            "radialGradient",
            "sweepGradient",
        )

        @JvmField
        val GRADIENT_BACKGROUND: Issue = Issue.create(
            id = "MochiGradientBackground",
            briefDescription = "Gradient background",
            explanation = """
                Gradient fills behind pages, cards and buttons are a hallmark of template layouts and fight the \
                theme's materials. Backgrounds come from the theme: `MochiDefaults.groupedBackground()` for pages, \
                `MochiTheme.colorScheme` for surfaces, and the glass materials for bars, menus and sheets.

                不用渐变底色，背景颜色来自主题。
                """,
            category = Category.USABILITY,
            priority = 4,
            severity = Severity.WARNING,
            implementation = Implementation(MochiGradientDetector::class.java, Scope.JAVA_FILE_SCOPE),
            moreInfo = LINT_DOC_URL,
        )
    }
}
