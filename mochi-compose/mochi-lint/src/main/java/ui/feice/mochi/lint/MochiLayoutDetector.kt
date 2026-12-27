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
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.visitor.AbstractUastVisitor

/** Page-composition checks: card nesting, card density and the single hero action per screen. */
class MochiLayoutDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> = listOf(UMethod::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler = object : UElementHandler() {
        override fun visitMethod(node: UMethod) {
            val body = node.uastBody ?: return
            val evaluator = context.evaluator
            val cards = mutableListOf<UCallExpression>()
            val heroes = mutableListOf<UCallExpression>()
            body.accept(
                object : AbstractUastVisitor() {
                    override fun visitCallExpression(node: UCallExpression): Boolean {
                        when (evaluator.mochiCallName(node)) {
                            in CARD_FUNCTIONS -> cards += node
                            "MochiHeroIconButton" -> heroes += node
                        }
                        return super.visitCallExpression(node)
                    }
                },
            )
            val cardSet = cards.toSet()
            for (card in cards) {
                val outer = outerCard(card, cardSet) ?: continue
                context.report(
                    NESTED_CARD,
                    card,
                    context.getCallLocation(card, includeReceiver = false, includeArguments = false),
                    "`${card.methodName}` is nested inside `${outer.methodName}`: keep at most one card layer, do not nest cards",
                )
            }
            for (hero in heroes.drop(1)) {
                context.report(
                    MULTIPLE_HERO_BUTTONS,
                    hero,
                    context.getCallLocation(hero, includeReceiver = false, includeArguments = false),
                    "More than one `MochiHeroIconButton` in `${node.name}`: keep one visual focal point per screen, use `MochiIconButton` for secondary actions",
                )
            }
            if (cards.size > MAX_CARDS) {
                context.report(
                    TOO_MANY_CARDS,
                    node,
                    context.getNameLocation(node),
                    "`${node.name}` builds ${cards.size} cards: lower the density and let free layouts (hero, readouts, stages) sit on the background without cards",
                )
            }
        }
    }

    private fun outerCard(card: UCallExpression, cards: Set<UCallExpression>): UCallExpression? {
        var parent = card.uastParent
        while (parent != null && parent !is UMethod) {
            if (parent is UCallExpression && parent in cards) return parent
            parent = parent.uastParent
        }
        return null
    }

    companion object {
        private const val MAX_CARDS = 4

        private val IMPLEMENTATION = Implementation(MochiLayoutDetector::class.java, Scope.JAVA_FILE_SCOPE)

        @JvmField
        val NESTED_CARD: Issue = Issue.create(
            id = "MochiNestedCard",
            briefDescription = "Card nested inside another card",
            explanation = """
                Body content uses at most one card layer. `MochiListCard`, `MochiListSection` and \
                `mochiListSection` group settings, key-value properties or rows of the same kind; placing one \
                inside another produces the boxed-in look of template layouts. Flatten the inner group into rows, \
                or move it out as a sibling section separated by `MochiDefaults.SectionSpacing`.

                正文卡片最多一层，不要在卡片里再套卡片。
                """,
            category = Category.USABILITY,
            priority = 6,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val MULTIPLE_HERO_BUTTONS: Issue = Issue.create(
            id = "MochiMultipleHeroButtons",
            briefDescription = "More than one hero button in a screen",
            explanation = """
                A screen has one visual focal point. `MochiHeroIconButton` is the anchor for the single \
                high-frequency primary action (play/pause, record, shutter). Additional actions next to it use \
                48dp or 36dp `MochiIconButton` so the hierarchy stays readable.

                一屏只有一个视觉重心，次要操作用 `MochiIconButton`。
                """,
            category = Category.USABILITY,
            priority = 5,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val TOO_MANY_CARDS: Issue = Issue.create(
            id = "MochiTooManyCards",
            briefDescription = "Too many cards in one function",
            explanation = """
                Screens that stack many equally weighted cards read as templates. Cards are for grouping \
                settings, key-value properties or rows of the same kind. Hero media, large readouts, primary \
                action stages and empty states sit directly on `MochiDefaults.groupedBackground()`, separated by \
                `MochiDefaults.SectionSpacing` or `MochiDefaults.StageSpacing`.

                降低信息密度，头图、读数、主操作舞台直接放在背景上，不套卡片。
                """,
            category = Category.USABILITY,
            priority = 3,
            severity = Severity.INFORMATIONAL,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )
    }
}
