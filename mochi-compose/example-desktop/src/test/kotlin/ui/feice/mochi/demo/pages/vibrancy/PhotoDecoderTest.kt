// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages.vibrancy

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.demo.R

class PhotoDecoderTest {
    @Test
    fun catalogPhotosDecodeAtFullWidth() = runBlocking {
        val photos = listOf(
            R.drawable.photo_blood_oranges,
            R.drawable.photo_blueberries,
            R.drawable.photo_bumblebee,
            R.drawable.photo_jellyfish,
            R.drawable.photo_kingfisher,
            R.drawable.photo_ladybug,
            R.drawable.photo_lemons,
            R.drawable.photo_lorikeet,
            R.drawable.photo_macarons,
            R.drawable.photo_strawberries,
        )
        for (photo in photos) {
            assertEquals(1080, PhotoDecoder.decode(photo).width)
        }
    }

    @Test
    fun vibrancyPreviewsKeepLightAndDarkBackgrounds() = runBlocking {
        for (photo in listOf(R.drawable.photo_lemons, R.drawable.photo_jellyfish)) {
            val preview = PhotoDecoder.preview(photo)
            assertEquals(135, preview.width)
            val luma = preview.averageLuma(0.45f, 1f)
            assertTrue(if (photo == R.drawable.photo_lemons) luma > 0.5f else luma < 0.5f)

            val blurSource = PhotoDecoder.preview(photo, 96)
            assertEquals(96, blurSource.width)
            assertEquals(64, blurSource.height)
        }
    }

    @Test
    fun blurredPixelsKeepArgbChannelOrder() {
        val colors = intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFF123456.toInt())
        val decoded = IntArray(colors.size)
        photoBitmap(colors, 2, 2).readPixels(decoded)
        assertArrayEquals(colors, decoded)
    }
}
