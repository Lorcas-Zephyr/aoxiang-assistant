// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.gl.glslFragment

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MochiPrivacyTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun glslTranslatorConvertsPrivacyShaderCleanlyAndMosaicIsRemoved() {
        assertEquals(
            listOf(MochiPrivacyStyle.Particles, MochiPrivacyStyle.Frosted, MochiPrivacyStyle.Redacted),
            MochiPrivacyStyle.entries,
        )
        val glsl = glslFragment(PRIVACY_MASK_AGSL)
        assertTrue(glsl.contains("#version 300 es"))
        assertTrue(glsl.contains("uniform highp sampler2D mochiInput;"))
        assertTrue(glsl.contains("mochiSample("))
        assertTrue(glsl.contains("samplePaletteBicubic("))
        assertTrue(glsl.contains("evalTgParticleLayer("))
        assertFalse(glsl.contains("uPalette.eval"))
        assertFalse(glsl.contains("uStyle == 2"))
    }

    @Test
    fun hiddenPrivacyClearsDescendantSemanticsAndRestoresOnTapReveal() {
        var hidden by mutableStateOf(true)
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    SelectionContainer {
                        MochiPrivacyBox(
                            hidden = hidden,
                            onClick = { hidden = !hidden },
                            hiddenContentDescription = "已隐藏机密文本",
                            modifier = Modifier.size(180.dp, 48.dp),
                        ) {
                            Text("机密口令 849201")
                        }
                    }
                }
            }
        }

        // 隐藏态下对外暴露的无障碍语义树（shouldClearDescendantSemantics = true）完全剔除子树原文与子语义节点
        rule.onNodeWithText("机密口令 849201").assertDoesNotExist()
        val maskedSemantics = rule.onNodeWithContentDescription("已隐藏机密文本").assertExists()
        assertTrue("隐藏态无障碍节点不应暴露任何子语义节点", maskedSemantics.fetchSemanticsNode().children.isEmpty())
        maskedSemantics.performClick()

        rule.runOnIdle {
            assertFalse(hidden)
        }
        rule.onNodeWithText("机密口令 849201").assertIsDisplayed()
    }

    @Test
    fun backgroundPrivacyMasksOnPauseAndRestoresOnResumeOnApi34() {
        var enabled by mutableStateOf(true)
        var policy by mutableStateOf(MochiRecentsPolicy.Auto)
        var maskedState = false

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(systemBarAppearance = false) {
                    MochiPrivacyScreen(
                        enabled = enabled,
                        recentsPolicy = policy,
                        onBackgroundPrivacyChange = { maskedState = it },
                    ) {
                        Box(Modifier.size(200.dp, 80.dp)) {
                            Text("私密余额 128450")
                        }
                    }
                }
            }
        }

        rule.runOnIdle {
            assertFalse(maskedState)
            // API 34 下 Auto 策略走 setRecentsScreenshotEnabled(false)，不设置 FLAG_SECURE（保留前台截屏能力）
            val flags = rule.activity.window.attributes.flags
            assertEquals(0, flags and WindowManager.LayoutParams.FLAG_SECURE)
        }
        rule.onNodeWithText("私密余额 128450").assertIsDisplayed()

        // 切换到 SecureWindow 策略时，API 34 也应显式启用 FLAG_SECURE
        policy = MochiRecentsPolicy.SecureWindow
        rule.runOnIdle {
            val flags = rule.activity.window.attributes.flags
            assertTrue((flags and WindowManager.LayoutParams.FLAG_SECURE) != 0)
        }

        // 模拟退入后台（ON_PAUSE -> STARTED）：立即整页遮盖并清除无障碍原文
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        rule.runOnIdle {
            assertTrue(maskedState)
        }
        rule.onNodeWithText("私密余额 128450", useUnmergedTree = true).assertDoesNotExist()

        // 模拟回到前台（ON_RESUME -> RESUMED）：自动揭开并恢复原文
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.runOnIdle {
            assertFalse(maskedState)
        }
        rule.onNodeWithText("私密余额 128450").assertIsDisplayed()

        // 关闭后台保护开关后立即清除窗口 FLAG_SECURE
        enabled = false
        rule.runOnIdle {
            val flags = rule.activity.window.attributes.flags
            assertEquals(0, flags and WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    @Test
    @Config(sdk = [30])
    fun autoRecentsPolicyUsesFlagSecureFallbackOnApi30AndRestoresCleanly() {
        var enabled by mutableStateOf(true)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiPrivacyScreen(
                    enabled = enabled,
                    recentsPolicy = MochiRecentsPolicy.Auto,
                ) {
                    Text("低版本后台保护")
                }
            }
        }

        rule.runOnIdle {
            val flags = rule.activity.window.attributes.flags
            assertTrue("API 30 下 Auto 策略应启用 FLAG_SECURE 保护最近任务缩略图", (flags and WindowManager.LayoutParams.FLAG_SECURE) != 0)
        }

        enabled = false
        rule.runOnIdle {
            val flags = rule.activity.window.attributes.flags
            assertEquals("关闭开关后应立即移除 FLAG_SECURE", 0, flags and WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
