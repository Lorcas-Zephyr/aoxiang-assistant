// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package java.util.concurrent

/** 原生版的界面与窗口消息在同一线程，按普通表处理即可。 */
public class ConcurrentHashMap<K, V> {
    private val inner = HashMap<K, V>()

    public val values: Collection<V> get() = inner.values
    public operator fun get(key: K): V? = inner[key]
    public operator fun set(key: K, value: V) {
        inner[key] = value
    }
    public fun remove(key: K): V? = inner.remove(key)
}
