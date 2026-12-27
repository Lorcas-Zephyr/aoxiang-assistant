// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation.typed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.reflect.KClass
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer
import ui.feice.mochi.navigation.MochiPageTransition

/**
 * key 与路由字符串的编解码：格式 `<serialName>:<json>`。
 * ignoreUnknownKeys 让 key 类后续新增字段时，旧版本存下的路由仍能按默认值恢复。
 */
@PublishedApi
internal val MochiTypedJson: Json = Json { ignoreUnknownKeys = true }

@OptIn(ExperimentalSerializationApi::class)
@PublishedApi
internal fun <T : Any> encodeMochiTypedRoute(serializer: KSerializer<T>, key: T): String = when (serializer.descriptor.kind) {
    // 变量声明成父类型时，编译期给的是父类型的序列化器，名字对不上具体类型的 entry，要还原成具体类型的路由
    PolymorphicKind.SEALED -> {
        val discriminator =
            serializer.descriptor.annotations.filterIsInstance<JsonClassDiscriminator>().firstOrNull()?.discriminator ?: "type"
        val fields = MochiTypedJson.encodeToJsonElement(serializer, key).jsonObject
        typedRoute(fields.getValue(discriminator).jsonPrimitive.content, JsonObject(fields - discriminator).toString())
    }

    PolymorphicKind.OPEN -> {
        val concrete = concreteSerializer(key)
        typedRoute(concrete.descriptor.serialName, MochiTypedJson.encodeToString(concrete, key))
    }

    else -> typedRoute(serializer.descriptor.serialName, MochiTypedJson.encodeToString(serializer, key))
}

private fun typedRoute(name: String, json: String): String {
    // 路由以第一个冒号分隔类型与数据；类型名带冒号会在解码时静默落空，提前报错
    require(':' !in name) { "serialName of a typed route must not contain ':': $name" }
    return "$name:$json"
}

@OptIn(InternalSerializationApi::class)
@Suppress("UNCHECKED_CAST")
private fun <T : Any> concreteSerializer(key: T): KSerializer<T> = runCatching { (key::class as KClass<T>).serializer() }.getOrElse {
    throw IllegalArgumentException(
        "no accessible serializer for ${key::class}: annotate it with @Serializable and make it non-private, " +
            "or make its parent a @Serializable sealed type",
        it,
    )
}

/** 一条 entry 登记：类型的序列化器、该类型页面的默认转场与内容（创建时已按 key 的真实类型包好） */
@PublishedApi
internal class MochiTypedRegistration<T : Any>(
    val serializer: KSerializer<T>,
    val transition: MochiPageTransition?,
    val content: @Composable (Any) -> Unit,
) {
    val serialName: String get() = serializer.descriptor.serialName
}

/** MochiTypedNavHost 的 DSL 构建出的登记表：serialName → 登记。重复登记同一类型直接报错。 */
@OptIn(ExperimentalSerializationApi::class)
internal class MochiTypedRegistry(registrations: List<MochiTypedRegistration<*>>) {
    private val byName: Map<String, MochiTypedRegistration<*>>

    init {
        byName = buildMap {
            for (r in registrations) {
                require(r.serializer.descriptor.kind !is PolymorphicKind) {
                    "entry<T> needs a concrete key class, register each subclass of ${r.serialName} instead"
                }
                require(':' !in r.serialName) { "serialName of a typed route must not contain ':': ${r.serialName}" }
                require(!containsKey(r.serialName)) { "duplicate entry type: ${r.serialName}" }
                put(r.serialName, r)
            }
        }
    }

    fun transitionFor(route: String): MochiPageTransition? = byName[route.substringBefore(':', missingDelimiterValue = "")]?.transition

    /** 未登记或 JSON 损坏时返回 null；不含冒号的外部字符串路由同样返回 null */
    fun decode(route: String): Any? {
        val i = route.indexOf(':')
        if (i <= 0) return null
        val reg = byName[route.substring(0, i)] ?: return null
        return runCatching { MochiTypedJson.decodeFromString(reg.serializer, route.substring(i + 1)) }.getOrNull()
    }

    @Composable
    fun Content(route: String, fallback: (@Composable (String) -> Unit)?) {
        val i = route.indexOf(':')
        val reg = if (i > 0) byName[route.substring(0, i)] else null
        // 同一页始终拿到同一个 key 实例，页面里 remember(key) 不会因为重组而重置
        val key = remember(route, reg != null) { decode(route) }
        if (reg == null || key == null) {
            fallback?.invoke(route)
        } else {
            reg.content(key)
        }
    }
}
