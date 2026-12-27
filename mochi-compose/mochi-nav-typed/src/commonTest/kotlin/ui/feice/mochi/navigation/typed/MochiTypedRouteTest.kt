// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation.typed

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import ui.feice.mochi.navigation.MochiPageTransition

@Serializable
private object HomeKey

@Serializable
private data class DetailKey(val id: Long)

@Serializable
private data class RichKey(val id: Int, val tags: List<String>, val meta: Map<String, Int>)

/** since 有默认值：模拟「旧版本存的路由 + 新版本加的字段」恢复 */
@Serializable
private data class EvolvedKey(val id: Int, val since: Long = 7L)

@Serializable
@SerialName("bad:name")
private object ColonKey

@Serializable
private sealed interface ParentKey

class MochiTypedRouteTest {
    private fun registry(): MochiTypedRegistry = MochiTypedRegistry(
        listOf(
            MochiTypedRegistration(serializer<HomeKey>(), null) { },
            MochiTypedRegistration(serializer<DetailKey>(), MochiPageTransition.IosPush) { },
            MochiTypedRegistration(serializer<RichKey>(), null) { },
            MochiTypedRegistration(serializer<EvolvedKey>(), null) { },
        ),
    )

    @Test
    fun objectKeyRoundTrips() {
        val route = encodeMochiTypedRoute(serializer<HomeKey>(), HomeKey)
        assertEquals(HomeKey, registry().decode(route))
    }

    @Test
    fun dataClassRoundTrips() {
        val route = encodeMochiTypedRoute(serializer<DetailKey>(), DetailKey(42L))
        assertTrue(route.startsWith("ui.feice.mochi.navigation.typed.DetailKey:"))
        assertEquals(DetailKey(42L), registry().decode(route))
    }

    @Test
    fun nestedCollectionsRoundTrip() {
        val key = RichKey(1, listOf("a", "b"), mapOf("x" to 2))
        assertEquals(key, registry().decode(encodeMochiTypedRoute(serializer<RichKey>(), key)))
    }

    @Test
    fun oldRouteRestoresWithDefaultForNewField() {
        // 旧版只有 id 的路由，新版类多了 since：按默认值恢复
        val legacy = "ui.feice.mochi.navigation.typed.EvolvedKey:{\"id\":3}"
        assertEquals(EvolvedKey(3, 7L), registry().decode(legacy))
    }

    @Test
    fun unknownOrMalformedRoutesDecodeToNull() {
        val reg = registry()
        assertNull(reg.decode("external/route"))
        assertNull(reg.decode("unknown.Type:{\"id\":1}"))
        assertNull(reg.decode(encodeMochiTypedRoute(serializer<DetailKey>(), DetailKey(1)).dropLast(2)))
        assertNull(reg.decode(""))
        assertNull(reg.decode(":{\"id\":1}"))
    }

    @Test
    fun duplicateRegistrationThrows() {
        assertFailsWith<IllegalArgumentException> {
            MochiTypedRegistry(
                listOf(
                    MochiTypedRegistration(serializer<HomeKey>(), null) { },
                    MochiTypedRegistration(serializer<HomeKey>(), null) { },
                ),
            )
        }
    }

    @Test
    fun parentTypeEntryFailsFast() {
        assertFailsWith<IllegalArgumentException> {
            MochiTypedRegistry(listOf(MochiTypedRegistration(serializer<ParentKey>(), null) { }))
        }
    }

    @Test
    fun colonInSerialNameFailsFast() {
        assertFailsWith<IllegalArgumentException> {
            encodeMochiTypedRoute(serializer<ColonKey>(), ColonKey)
        }
    }

    @Test
    fun transitionLookupByRouteType() {
        val reg = registry()
        val detailRoute = encodeMochiTypedRoute(serializer<DetailKey>(), DetailKey(1))
        val homeRoute = encodeMochiTypedRoute(serializer<HomeKey>(), HomeKey)
        assertEquals(MochiPageTransition.IosPush, reg.transitionFor(detailRoute))
        assertNull(reg.transitionFor(homeRoute))
        assertNull(reg.transitionFor("external/route"))
    }
}
