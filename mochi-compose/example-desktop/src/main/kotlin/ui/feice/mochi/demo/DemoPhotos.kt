// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import ui.feice.mochi.demo.resources.Res

// 保留演示页面和 Android 基准测试使用的整数键。
internal object R {
    val drawable = Drawables

    object Drawables {
        const val avatar_feice = 0
        const val photo_blood_oranges = 1
        const val photo_blueberries = 2
        const val photo_bumblebee = 3
        const val photo_jellyfish = 4
        const val photo_kingfisher = 5
        const val photo_ladybug = 6
        const val photo_lemons = 7
        const val photo_lorikeet = 8
        const val photo_macarons = 9
        const val photo_strawberries = 10
        const val credit_kyant0 = 11
        const val credit_movtery = 12
        const val credit_xenith = 13
        const val credit_bear = 14
        const val credit_nevoit = 15
        const val credit_nf = 16
        const val credit_yushu789 = 17
    }
}

private val photoNames = mapOf(
    R.drawable.avatar_feice to "avatar_feice",
    R.drawable.photo_blood_oranges to "photo_blood_oranges",
    R.drawable.photo_blueberries to "photo_blueberries",
    R.drawable.photo_bumblebee to "photo_bumblebee",
    R.drawable.photo_jellyfish to "photo_jellyfish",
    R.drawable.photo_kingfisher to "photo_kingfisher",
    R.drawable.photo_ladybug to "photo_ladybug",
    R.drawable.photo_lemons to "photo_lemons",
    R.drawable.photo_lorikeet to "photo_lorikeet",
    R.drawable.photo_macarons to "photo_macarons",
    R.drawable.photo_strawberries to "photo_strawberries",
    R.drawable.credit_kyant0 to "credit_kyant0",
    R.drawable.credit_movtery to "credit_movtery",
    R.drawable.credit_xenith to "credit_xenith",
    R.drawable.credit_bear to "credit_bear",
    R.drawable.credit_nevoit to "credit_nevoit",
    R.drawable.credit_nf to "credit_nf",
    R.drawable.credit_yushu789 to "credit_yushu789",
)

internal suspend fun demoPhotoBytes(resId: Int) = Res.readBytes("files/drawable-nodpi/${photoNames.getValue(resId)}.webp")
