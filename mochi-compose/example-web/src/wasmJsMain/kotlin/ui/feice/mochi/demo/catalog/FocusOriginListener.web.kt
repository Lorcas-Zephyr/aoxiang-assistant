// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

/** 从浏览器的全局事件里区分键盘导航与指针操作，页面里没有聚焦节点时也能收到。 */
internal fun installFocusOriginListener() {
    watchFocusOrigin(onPointer = DesktopFocusOrigin::onPointerPress, onKey = DesktopFocusOrigin::onNavigationKey)
}

private fun watchFocusOrigin(onPointer: () -> Unit, onKey: () -> Unit) {
    js(
        """{
            const keys = ['Tab', 'ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'PageUp', 'PageDown', 'Home', 'End'];
            const options = { capture: true, passive: true };
            window.addEventListener('pointerdown', () => onPointer(), options);
            window.addEventListener('wheel', () => onPointer(), options);
            window.addEventListener('keydown', event => {
                if (!event.ctrlKey && !event.metaKey && !event.altKey && keys.includes(event.key)) onKey();
            }, options);
        }""",
    )
}
