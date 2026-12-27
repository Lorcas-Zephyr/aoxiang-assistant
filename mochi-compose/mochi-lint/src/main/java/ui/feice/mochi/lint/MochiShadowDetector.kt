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
import com.intellij.psi.PsiClassOwner
import com.intellij.psi.PsiMethod
import com.intellij.psi.PsiNamedElement
import org.jetbrains.uast.UBinaryExpression
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.ULambdaExpression
import org.jetbrains.uast.ULiteralExpression
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.UQualifiedReferenceExpression
import org.jetbrains.uast.UResolvable
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.UVariable
import org.jetbrains.uast.UastBinaryOperator
import org.jetbrains.uast.getParentOfType
import org.jetbrains.uast.skipParenthesizedExprDown
import org.jetbrains.uast.toUElementOfType
import org.jetbrains.uast.visitor.AbstractUastVisitor

/**
 * Enforces Mochi's floating-only shadow whitelist, theme shadow token usage, and decorative border prohibition.
 */
class MochiShadowDetector :
    Detector(),
    SourceCodeScanner {

    override fun getApplicableMethodNames(): List<String> = listOf(
        "drawMochiShadow",
        "drawRoundRectShadow",
        "drawMochiMetaball",
        "elevated",
        "shadow",
        "dropShadow",
        "graphicsLayer",
        "setShadowElevation",
        "setShadowLayer",
        "mochiBorder",
        "border",
    ) + BORDER_FORBIDDEN_COMPONENTS

    override fun getApplicableConstructorTypes(): List<String> = listOf(
        "$MOCHI_PACKAGE.effect.metaball.MochiMetaballShadow",
        "$MOCHI_PACKAGE.theme.MochiShadowLevel",
    )

    override fun getApplicableUastTypes(): List<Class<out UElement>> = listOf(UBinaryExpression::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler = object : UElementHandler() {
        override fun visitBinaryExpression(node: UBinaryExpression) {
            if (node.operator != UastBinaryOperator.ASSIGN) return
            val lhs = node.leftOperand.skipParenthesizedExprDown()
            val propName = when (lhs) {
                is USimpleNameReferenceExpression -> lhs.identifier
                is UQualifiedReferenceExpression -> (lhs.selector as? USimpleNameReferenceExpression)?.identifier
                else -> null
            }
            if (propName != "shadowElevation") return
            val resolved = (lhs as? UResolvable)?.resolve()
            val ownerPkg = (resolved?.containingFile as? PsiClassOwner)?.packageName
            if (ownerPkg != null && !ownerPkg.startsWith("androidx.compose.ui.graphics")) return
            if (isZeroExpression(node.rightOperand)) return

            if (!isShadowAllowlistedFile(context)) {
                context.report(
                    UNAUTHORIZED_SHADOW,
                    node,
                    context.getLocation(node),
                    "Do not cast `shadowElevation` here: only floating chrome, overlays, and control thumbs may cast shadows",
                )
            }
            context.report(
                HARDCODED_SHADOW,
                node,
                context.getLocation(node),
                "Do not use `GraphicsLayerScope.shadowElevation`; resolve a tier from `MochiTheme.shadows` and draw with `drawMochiShadow`",
            )
        }
    }

    override fun visitConstructor(context: JavaContext, node: UCallExpression, constructor: PsiMethod) {
        val pkg = context.uastFile?.packageName.orEmpty()
        val fileName = context.file.name
        val typeName = constructor.containingClass?.qualifiedName.orEmpty()
        val allowed = when (typeName) {
            "$MOCHI_PACKAGE.effect.metaball.MochiMetaballShadow" ->
                (pkg == "$MOCHI_PACKAGE.theme" && fileName == "MochiShadows.kt") ||
                    (pkg == "$MOCHI_PACKAGE.effect.metaball" && fileName == "MochiMetaball.kt")

            "$MOCHI_PACKAGE.theme.MochiShadowLevel" ->
                pkg == "$MOCHI_PACKAGE.theme" && fileName == "MochiShadows.kt"

            else -> false
        }
        if (!allowed) {
            val shortName = typeName.substringAfterLast('.')
            if (!isShadowAllowlistedFile(context)) {
                context.report(
                    UNAUTHORIZED_SHADOW,
                    node,
                    context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                    "`$shortName` is outside the shadow whitelist: in-page indicators, cards, rows, and buttons do not cast shadows",
                )
            }
            context.report(
                HARDCODED_SHADOW,
                node,
                context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                "Do not construct `$shortName` with inline parameters; resolve a tier from `MochiTheme.shadows`",
            )
        }
    }

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val evaluator = context.evaluator
        val pkg = evaluator.packageName(method).orEmpty()
        when (val name = method.kotlinName()) {
            "drawMochiShadow" -> if (pkg == "$MOCHI_PACKAGE.effect.shadow") {
                if (!isShadowAllowlistedFile(context)) {
                    context.report(
                        UNAUTHORIZED_SHADOW,
                        node,
                        context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                        "`drawMochiShadow` is outside the shadow whitelist: " +
                            "only floating bars, FABs, menus, overlays, and control thumbs may cast shadows",
                    )
                }
            }

            "drawRoundRectShadow" -> if (pkg == "$MOCHI_PACKAGE.effect.shadow") {
                val callerPkg = context.uastFile?.packageName.orEmpty()
                if (callerPkg != "$MOCHI_PACKAGE.effect.shadow") {
                    if (!isShadowAllowlistedFile(context)) {
                        context.report(
                            UNAUTHORIZED_SHADOW,
                            node,
                            context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                            "`drawRoundRectShadow` is outside the shadow whitelist",
                        )
                    }
                    context.report(
                        HARDCODED_SHADOW,
                        node,
                        context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                        "Do not call `drawRoundRectShadow` with hardcoded blur/offset; " +
                            "resolve a tier from `MochiTheme.shadows` and call `drawMochiShadow`",
                    )
                }
            }

            "drawMochiMetaball" -> if (pkg == "$MOCHI_PACKAGE.effect.metaball" && !isShadowAllowlistedFile(context)) {
                val mapping = evaluator.computeArgumentMapping(node, method)
                val shadowArg = mapping.entries.firstOrNull { it.value.name == "shadow" }?.key
                if (shadowArg != null && !isNoneMetaballShadow(shadowArg)) {
                    context.report(
                        UNAUTHORIZED_SHADOW,
                        node,
                        context.getLocation(shadowArg),
                        "Do not pass a non-empty `shadow` to `drawMochiMetaball` outside the floating shadow whitelist",
                    )
                }
            }

            "elevated" -> if (pkg == "$MOCHI_PACKAGE.effect.metaball" &&
                method.containingClass?.name?.contains("MochiMetaballShadow") == true
            ) {
                val callerPkg = context.uastFile?.packageName.orEmpty()
                if (callerPkg != "$MOCHI_PACKAGE.effect.metaball") {
                    context.report(
                        HARDCODED_SHADOW,
                        node,
                        context.getCallLocation(node, includeReceiver = true, includeArguments = false),
                        "Do not compute ad-hoc shadows with `MochiMetaballShadow.elevated`; use `MochiTheme.shadows` tiers",
                    )
                }
            }

            "shadow", "dropShadow" -> if (pkg == "androidx.compose.ui.draw") {
                val mapping = evaluator.computeArgumentMapping(node, method)
                val elevationArg = mapping.entries.firstOrNull { it.value.name == "elevation" }?.key
                if (elevationArg != null && isZeroExpression(elevationArg)) return
                if (!isShadowAllowlistedFile(context)) {
                    context.report(
                        UNAUTHORIZED_SHADOW,
                        node,
                        context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                        "`Modifier.$name` is outside the shadow whitelist: " +
                            "in-page cards, selection blocks, rows, and buttons have no shadow by default",
                    )
                }
                context.report(
                    HARDCODED_SHADOW,
                    node,
                    context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                    "Do not use `Modifier.$name`; use `MochiTheme.shadows` with `drawMochiShadow` on whitelisted floating elements",
                )
            }

            "graphicsLayer" -> if (pkg == "androidx.compose.ui.graphics") {
                val mapping = evaluator.computeArgumentMapping(node, method)
                val shadowArg = mapping.entries.firstOrNull { it.value.name == "shadowElevation" }?.key
                if (shadowArg != null && !isZeroExpression(shadowArg)) {
                    if (!isShadowAllowlistedFile(context)) {
                        context.report(
                            UNAUTHORIZED_SHADOW,
                            node,
                            context.getLocation(shadowArg),
                            "`shadowElevation` is outside the shadow whitelist",
                        )
                    }
                    context.report(
                        HARDCODED_SHADOW,
                        node,
                        context.getLocation(shadowArg),
                        "Do not pass `shadowElevation` to `graphicsLayer`; use `MochiTheme.shadows` with `drawMochiShadow`",
                    )
                }
            }

            "setShadowElevation" -> if (pkg.startsWith("androidx.compose.ui.graphics")) {
                val valueArg = node.valueArguments.firstOrNull()
                if (valueArg != null && !isZeroExpression(valueArg)) {
                    if (!isShadowAllowlistedFile(context)) {
                        context.report(
                            UNAUTHORIZED_SHADOW,
                            node,
                            context.getLocation(node),
                            "Do not cast `shadowElevation` outside the shadow whitelist",
                        )
                    }
                    context.report(
                        HARDCODED_SHADOW,
                        node,
                        context.getLocation(node),
                        "Do not set `shadowElevation`; resolve a tier from `MochiTheme.shadows` and draw with `drawMochiShadow`",
                    )
                }
            }

            "setShadowLayer" -> if (pkg == "android.graphics") {
                val callerPkg = context.uastFile?.packageName.orEmpty()
                if (callerPkg != "$MOCHI_PACKAGE.effect.shadow" && callerPkg != "$MOCHI_PACKAGE.effect.metaball") {
                    context.report(
                        HARDCODED_SHADOW,
                        node,
                        context.getCallLocation(node, includeReceiver = false, includeArguments = false),
                        "Do not call `Paint.setShadowLayer` directly; use `MochiTheme.shadows` and `drawMochiShadow`",
                    )
                }
            }

            "mochiBorder", "border" -> checkLibraryBorder(context, node, pkg, name)

            in BORDER_FORBIDDEN_COMPONENTS -> if (evaluator.isMochiMethod(method)) {
                checkComponentBorderModifier(context, node, method, name)
            }
        }
    }

    private fun checkLibraryBorder(context: JavaContext, node: UCallExpression, calleePkg: String, callName: String) {
        val isBorderApi = (callName == "mochiBorder" && calleePkg == "$MOCHI_PACKAGE.shape") ||
            (callName == "border" && calleePkg == "androidx.compose.foundation")
        if (!isBorderApi) return

        val callerPkg = context.uastFile?.packageName.orEmpty()
        if (!isMochiLibraryPackage(callerPkg)) return
        val fileName = context.file.name
        if (fileName in LIBRARY_BORDER_ALLOWLIST_FILES) return

        context.report(
            UNAUTHORIZED_BORDER,
            node,
            context.getCallLocation(node, includeReceiver = false, includeArguments = false),
            "Do not add `$callName` in `$fileName`: solid surfaces, selection indicators, cards, and bars do not carry decorative borders",
        )
    }

    private fun checkComponentBorderModifier(
        context: JavaContext,
        componentCall: UCallExpression,
        method: PsiMethod,
        componentName: String,
    ) {
        val mapping = context.evaluator.computeArgumentMapping(componentCall, method)
        val modifierArg = mapping.entries.firstOrNull { it.value.name == "modifier" }?.key ?: return
        val enclosingFunction = componentCall.getParentOfType<UMethod>()
        val offending = findBorderCall(context, modifierArg, enclosingFunction, depth = 0) ?: return
        val borderName = offending.calleeName() ?: "border"
        context.report(
            UNAUTHORIZED_BORDER,
            offending,
            context.getCallLocation(offending, includeReceiver = false, includeArguments = false),
            "Do not attach `$borderName` to `$componentName`: " +
                "Mochi cards, rows, bars, and selection controls separate layers by surface tone rather than decorative hairlines",
        )
    }

    private fun findBorderCall(context: JavaContext, element: UElement, enclosingFunction: UMethod?, depth: Int): UCallExpression? {
        if (depth > 3) return null
        var hit: UCallExpression? = null
        element.accept(
            object : AbstractUastVisitor() {
                override fun visitLambdaExpression(node: ULambdaExpression): Boolean = true

                override fun visitCallExpression(node: UCallExpression): Boolean {
                    if (hit == null && isBorderModifierCall(context, node)) {
                        hit = node
                        return true
                    }
                    return hit != null || super.visitCallExpression(node)
                }

                override fun visitSimpleNameReferenceExpression(node: USimpleNameReferenceExpression): Boolean {
                    if (hit == null && enclosingFunction != null) {
                        val variable = node.resolve()?.toUElementOfType<UVariable>()
                        val initializer = variable?.uastInitializer
                        if (initializer != null && variable.getParentOfType<UMethod>() == enclosingFunction) {
                            hit = findBorderCall(context, initializer, enclosingFunction, depth + 1)
                        }
                    }
                    return hit != null || super.visitSimpleNameReferenceExpression(node)
                }
            },
        )
        return hit
    }

    private fun isBorderModifierCall(context: JavaContext, call: UCallExpression): Boolean {
        val name = call.calleeName() ?: return false
        if (name != "mochiBorder" && name != "border") return false
        val method = call.resolve() ?: return false
        val pkg = context.evaluator.packageName(method).orEmpty()
        return (name == "mochiBorder" && pkg == "$MOCHI_PACKAGE.shape") ||
            (name == "border" && pkg == "androidx.compose.foundation")
    }

    private fun isShadowAllowlistedFile(context: JavaContext): Boolean {
        val pkg = context.uastFile?.packageName.orEmpty()
        if (!isMochiLibraryPackage(pkg)) return false
        if (pkg == "$MOCHI_PACKAGE.effect.shadow" ||
            pkg == "$MOCHI_PACKAGE.effect.metaball" ||
            pkg == "$MOCHI_PACKAGE.effect.glass" ||
            pkg == "$MOCHI_PACKAGE.effect.glass.engine"
        ) {
            return true
        }
        return context.file.name in LIBRARY_SHADOW_ALLOWLIST_FILES
    }

    private fun isMochiLibraryPackage(pkg: String): Boolean {
        if (pkg != MOCHI_PACKAGE && !pkg.startsWith("$MOCHI_PACKAGE.")) return false
        return pkg != "$MOCHI_PACKAGE.demo" && !pkg.startsWith("$MOCHI_PACKAGE.demo.")
    }

    private fun isNoneMetaballShadow(expression: UExpression): Boolean {
        val clean = expression.skipParenthesizedExprDown()
        if (clean is UQualifiedReferenceExpression) {
            val selectorName = (clean.selector as? USimpleNameReferenceExpression)?.identifier
            if (selectorName == "None") return true
        }
        val resolved = (clean as? UResolvable)?.resolve() as? PsiNamedElement
        return resolved?.name == "None" || resolved?.name == "getNone"
    }

    private fun isZeroExpression(expression: UExpression): Boolean {
        val clean = expression.skipParenthesizedExprDown()
        val evaluated = clean.evaluate()
        if (evaluated is Number) return evaluated.toDouble() == 0.0
        if (clean is ULiteralExpression) {
            val v = clean.value
            if (v is Number) return v.toDouble() == 0.0
        }
        if (clean is UQualifiedReferenceExpression) {
            val receiverVal = clean.receiver.skipParenthesizedExprDown().evaluate()
            if (receiverVal is Number && receiverVal.toDouble() == 0.0) return true
        }
        if (clean is UCallExpression && clean.calleeName() == "toPx") {
            val receiver = (clean.uastParent as? UQualifiedReferenceExpression)?.receiver ?: clean.receiver
            if (receiver != null && isZeroExpression(receiver)) return true
        }
        return false
    }

    companion object {
        /**
         * Explicit library component files permitted to render shadows:
         * floating bar frames, FABs, menus/popovers, modal/non-modal overlays, control thumbs, and lifted drag items.
         */
        internal val LIBRARY_SHADOW_ALLOWLIST_FILES = setOf(
            // Floating bar outer frames (never inner selection indicators)
            "MochiTabBar.kt",
            "TabBarAccessory.kt",
            "RailInteraction.kt",
            "MochiSidebar.kt",
            // Floating action button
            "MochiFloatingActionButton.kt",
            // Menus, popovers, and context-menu floating stages
            "DropdownOverlay.kt",
            "MenuSubmenu.kt",
            "MochiPopover.kt",
            "EditMenuMorph.kt",
            "MochiRadialMenu.kt",
            "MochiReactionBar.kt",
            "ContextMenuPreview.kt",
            // Dialogs, notifications, toasts, magnifier lenses, and floating index bubbles
            "MochiDialog.kt",
            "MochiNotification.kt",
            "MochiToast.kt",
            "MochiFocusLens.kt",
            "MochiIndexBar.kt",
            // Switch, slider, and color-picker thumbs
            "MochiThumb.kt",
            "MochiSwitch.kt",
            "MochiIntensitySlider.kt",
            "ColorPickerParts.kt",
            // Actively lifted drag-reorder items (only while lift > 0)
            "MochiEditableGrid.kt",
            "MochiReorder.kt",
            // Desktop floating window frame and hover tooltip
            "MochiWindowFrame.kt",
            "MochiWindowTooltip.kt",
        )

        /**
         * Explicit library files permitted to draw borders (`Outlined` button variant, unchecked selection rings,
         * avatar group cutout rings, caller-configured morph border, and color-picker swatch hairlines).
         */
        internal val LIBRARY_BORDER_ALLOWLIST_FILES = setOf(
            "MochiBorder.kt",
            "MochiBarButtons.kt",
            "MochiMorphBox.kt",
            "MochiSelectFrame.kt",
            "MochiAvatar.kt",
            "MochiColorPicker.kt",
            "ColorPickerParts.kt",
            "MochiWindowFrame.kt",
        )

        private val BORDER_FORBIDDEN_COMPONENTS = CARD_FUNCTIONS + LIST_ROW_FUNCTIONS + setOf(
            "MochiCardStack",
            "MochiSegmentedControl",
            "MochiTabBar",
            "MochiNavigationRail",
            "MochiFloatingActionButton",
            "MochiDialog",
            "MochiSheet",
        )

        private val IMPLEMENTATION = Implementation(MochiShadowDetector::class.java, Scope.JAVA_FILE_SCOPE)

        @JvmField
        val UNAUTHORIZED_SHADOW: Issue = Issue.create(
            id = "MochiUnauthorizedShadow",
            briefDescription = "Shadow on a non-floating surface or selection indicator",
            explanation = """
                Only elements floating above page content (bottom tab bar outer frame, floating navigation rail \
                outer frame, FAB, menus, dialogs/popovers/toasts/notifications, switch/slider thumbs, color-picker \
                thumbs, and actively lifted drag-reorder items) may cast shadows, and no tier may feel heavier than \
                the tab bar outer frame (`raised`). In-page cards, list rows, selection indicators, and buttons have \
                no shadow by default.

                只有浮在内容之上的元素（底栏/悬浮侧栏外框、FAB、菜单、弹窗/浮层提示、开关/滑块/取色拇指及拖拽拾起项）\
                允许投射阴影；正文卡片、列表行、按钮与选中指示块默认不画阴影。
                """,
            category = Category.USABILITY,
            priority = 6,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val HARDCODED_SHADOW: Issue = Issue.create(
            id = "MochiHardcodedShadow",
            briefDescription = "Hardcoded shadow parameters bypassing `MochiTheme.shadows`",
            explanation = """
                Do not construct `MochiMetaballShadow` or `MochiShadowLevel` inline, call `drawRoundRectShadow` \
                directly, or use `Modifier.shadow` / `GraphicsLayerScope.shadowElevation`. Resolve a semantic tier \
                from `MochiTheme.shadows` (`contact`, `contactPressed`, `low`, `raised`, `lifted`, `floating`) with \
                `MochiTheme.colorScheme.shadow` so light/dark weights and `MochiShadows.None` stay consistent.

                不要硬编码阴影模糊半径、偏移或不透明度，也不要使用 `Modifier.shadow` 或 `shadowElevation`，\
                统一通过 `MochiTheme.shadows` 解析档位并配合 `MochiTheme.colorScheme.shadow` 绘制。
                """,
            category = Category.USABILITY,
            priority = 6,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )

        @JvmField
        val UNAUTHORIZED_BORDER: Issue = Issue.create(
            id = "MochiUnauthorizedBorder",
            briefDescription = "Decorative border on a Mochi card, bar, row, or selection control",
            explanation = """
                Mochi separates cards, bars, menus, and selection indicators by surface container luminance \
                (`groupedBackground` vs `groupedContainer`, `secondaryContainer` indicator) rather than `0.5dp`/`1dp` \
                decorative borders. Reserve borders for `MochiButtonStyle.Outlined`, unchecked radio/checkbox rings, \
                color-swatch contrast hairlines, and focused desktop input fields.

                Mochi 通过表面容器色阶区分层次，不要给卡片、列表行、底栏/侧栏、分段选择器或纯色浮层添加装饰性描边。
                """,
            category = Category.USABILITY,
            priority = 5,
            severity = Severity.WARNING,
            implementation = IMPLEMENTATION,
            moreInfo = LINT_DOC_URL,
        )
    }
}
