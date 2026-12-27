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
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.ULiteralExpression
import org.jetbrains.uast.visitor.AbstractUastVisitor

/** Copy checks on string literals passed to `Text(...)` or any Mochi composable. */
class MochiTextDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> = listOf(UCallExpression::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler = object : UElementHandler() {
        override fun visitCallExpression(node: UCallExpression) {
            if (node.calleeName() != "Text" && context.evaluator.mochiCallName(node) == null) return
            for (argument in node.valueArguments) {
                if (argument is ULambdaExpression) continue
                val text = literalText(argument)
                if (text.isEmpty()) continue
                if (isDotJoined(text)) {
                    context.report(
                        DOT_JOINED_TEXT,
                        argument,
                        context.getLocation(argument),
                        "Text glues facts together with a dot: put counts in the row's trailing `value` and explanations in `subtitle`",
                    )
                }
                if (containsEmoji(text)) {
                    context.report(
                        EMOJI_TEXT,
                        argument,
                        context.getLocation(argument),
                        "Text contains emoji: no emoji decoration, use `MochiLucideIcon` where an icon carries meaning",
                    )
                }
            }
        }
    }

    /** Literal parts of [argument], including the constant parts of string templates; nested calls and lambdas are skipped. */
    private fun literalText(argument: UExpression): String {
        val builder = StringBuilder()
        argument.accept(
            object : AbstractUastVisitor() {
                override fun visitLiteralExpression(node: ULiteralExpression): Boolean {
                    (node.value as? String)?.let(builder::append)
                    return super.visitLiteralExpression(node)
                }

                override fun visitLambdaExpression(node: ULambdaExpression): Boolean = true

                override fun visitCallExpression(node: UCallExpression): Boolean = true
            },
        )
        return builder.toString()
    }

    companion object {
        private val IMPLEMENTATION = Implementation(MochiTextDetector::class.java, Scope.JAVA_FILE_SCOPE)

        internal fun isDotJoined(text: String): Boolean = '·' in text || " • " in text

        internal fun containsEmoji(text: String): Boolean {
            var i = 0
            while (i < text.length) {
                val cp = text.codePointAt(i)
                if (isEmojiCodePoint(cp)) return true
                i += Character.charCount(cp)
            }
            return false
        }

        private fun isEmojiCodePoint(cp: Int): Boolean = cp == 0xFE0F ||
            cp in 0x2600..0x27BF ||
            cp in 0x1F000..0x1F2FF ||
            cp in 0x1F300..0x1FAFF

        @JvmField
        val DOT_JOINED_TEXT: Issue = Issue.create(
            id = "MochiDotJoinedText",
            briefDescription = "Heterogeneous facts glued with a dot",
            explanation = """
                Strings such as `"12 items · Updated today"` pack unrelated facts into one line, a common \
                template pattern. Give each fact its own slot: counts or short states go in the trailing `value` \
                of `MochiListRow`, a supporting explanation goes in `subtitle`, and anything else gets its own row.

                不要用 `·` 硬拼异质信息，数量放行尾 `value`，补充说明放 `subtitle`。
                """,
            category = Category.USABILITY,
            priority = 4,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val EMOJI_TEXT: Issue = Issue.create(
            id = "MochiEmojiText",
            briefDescription = "Emoji used as decoration",
            explanation = """
                Emoji in labels, titles and buttons render differently on every device and make the interface \
                look generated. Write the fact in plain words; when a glyph carries meaning, use `MochiLucideIcon` \
                from `mochi-icons`, which follows the theme's size, weight and tint.

                不用 emoji 装饰，需要图标时用 `MochiLucideIcon`。
                """,
            category = Category.USABILITY,
            priority = 4,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )
    }
}
