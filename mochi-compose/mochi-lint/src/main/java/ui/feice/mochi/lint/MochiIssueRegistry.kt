// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue

/** Registers the Mochi design-guideline checks. Shipped inside the mochi-compose AAR as lint.jar. */
class MochiIssueRegistry : IssueRegistry() {
    override val issues: List<Issue> = listOf(
        MochiLayoutDetector.NESTED_CARD,
        MochiLayoutDetector.MULTIPLE_HERO_BUTTONS,
        MochiLayoutDetector.TOO_MANY_CARDS,
        MochiTextDetector.DOT_JOINED_TEXT,
        MochiTextDetector.EMOJI_TEXT,
        MochiGradientDetector.GRADIENT_BACKGROUND,
        MochiButtonDetector.FULL_WIDTH_BUTTON,
        MochiButtonDetector.ICON_TEXT_BUTTON,
        MochiSurfaceDetector.CIRCULAR_CORNER,
        MochiSurfaceDetector.DEFAULT_CLICKABLE,
        MochiSurfaceDetector.LIST_ROW_PRESS,
        MochiContentDetector.INSTANT_ICON,
        MochiContentDetector.INSTANT_COUNTER,
        MochiContentDetector.DOUBLE_SIZE_ANIMATION,
        MochiMotionDetector.INLINE_MOTION,
        MochiShadowDetector.UNAUTHORIZED_SHADOW,
        MochiShadowDetector.HARDCODED_SHADOW,
        MochiShadowDetector.UNAUTHORIZED_BORDER,
    )

    override val api: Int = CURRENT_API

    // Lint 8.0 (AGP 8.0) and newer
    override val minApi: Int = 14

    override val vendor: Vendor = Vendor(
        vendorName = "Mochi Compose",
        identifier = "io.github.feice11:mochi-compose",
        feedbackUrl = "https://github.com/feice11/mochi-compose/issues",
    )
}
