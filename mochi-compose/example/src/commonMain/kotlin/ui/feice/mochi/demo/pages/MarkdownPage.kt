// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.markdown.MochiMarkdown

/** 富文本：一份笔记应用的更新日志 */
@Composable
fun MarkdownPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    DemoPage(entry, modifier) {
        demoItem {
            SelectionContainer {
                MochiMarkdown(tr(ChangelogChinese, ChangelogEnglish, ChangelogSpanish))
            }
        }
    }
}

private val ChangelogChinese = """
# 记事 2.4

12 月 20 日发布。这一版可以在没有网络时编辑，并修复了两处同步问题。

## 新功能

- **离线编辑**：没有网络时照常写，联网后自动合并
- 搜索支持多个关键词，用空格隔开
  - 加引号按整句查找，例如 `"周五 例会"`
  - 加减号排除，例如 `会议 -周报`
- 表格可以导出为 CSV，在笔记的分享菜单里

## 修复

1. 两台设备同时修改标题，后保存的一方会丢失内容
2. 从右到左的文字换行后，光标停在错误的一侧
3. 附件超过 25 MB 时上传没有提示，现在会说明原因

## 自建服务器

> 先把服务端更新到 1.8，再更新应用。旧版服务端收不到离线期间的修改。
>
> 第一次同步会重新核对全部笔记，期间可以照常使用。

```shell
notes-server backup --output ~/backups/notes-2026-12-20.tar.gz
notes-server migrate --from 1.7 --to 1.8
```

### 首次同步的耗时

| 笔记数量 | 2.3 | 2.4 |
|:--|--:|--:|
| 500 篇 | 12 秒 | 3 秒 |
| 5000 篇 | 1 分 50 秒 | 21 秒 |
| 20000 篇 | 7 分 6 秒 | 1 分 18 秒 |

### 接下来

- [x] Windows 版支持离线编辑
- [ ] 平板分屏时同时打开两篇笔记
- [ ] ~~每天清空回收站~~ 回收站保留 30 天

---

排版使用 [JetBrains Markdown](https://github.com/JetBrains/markdown) 解析。遇到问题请写信到 <support@example.com>。
""".trim()

private val ChangelogEnglish = """
# Notes 2.4

Released on 20 December. You can now edit without a connection, and two sync problems are fixed.

## New

- **Offline editing**: keep writing without a connection, changes merge when you are back online
- Search accepts several keywords separated by spaces
  - Use quotes for an exact phrase, such as `"friday meeting"`
  - Use a minus sign to exclude a word, such as `meeting -report`
- Export a table as CSV from the share menu of a note

## Fixed

1. Editing a title on two devices at once dropped the later change
2. The cursor stayed on the wrong side after a line break in right-to-left text
3. Attachments over 25 MB failed silently, the app now explains why

## Self-hosted servers

> Update the server to 1.8 before the app. Older servers do not receive changes made offline.
>
> The first sync checks every note again. You can keep working meanwhile.

```shell
notes-server backup --output ~/backups/notes-2026-12-20.tar.gz
notes-server migrate --from 1.7 --to 1.8
```

### Time for the first sync

| Notes | 2.3 | 2.4 |
|:--|--:|--:|
| 500 | 12 s | 3 s |
| 5000 | 1 min 50 s | 21 s |
| 20000 | 7 min 6 s | 1 min 18 s |

### Next

- [x] Offline editing on Windows
- [ ] Two notes side by side on tablets
- [ ] ~~Empty the trash daily~~ Keep deleted notes for 30 days

---

Parsed with [JetBrains Markdown](https://github.com/JetBrains/markdown). Report problems to <support@example.com>.
""".trim()

private val ChangelogSpanish = """
# Notas 2.4

Publicada el 20 de diciembre. Ya se puede editar sin conexión y se corrigen dos fallos de sincronización.

## Novedades

- **Edición sin conexión**: escribe sin red y los cambios se combinan al volver a conectarte
- La búsqueda admite varias palabras separadas por espacios
  - Usa comillas para una frase exacta, por ejemplo `"reunión viernes"`
  - Usa el signo menos para excluir, por ejemplo `reunión -informe`
- Exporta una tabla como CSV desde el menú de compartir

## Correcciones

1. Al editar un título en dos dispositivos se perdía el último cambio
2. El cursor quedaba en el lado incorrecto en textos de derecha a izquierda
3. Los adjuntos de más de 25 MB fallaban sin aviso, ahora se explica el motivo

## Servidores propios

> Actualiza el servidor a la versión 1.8 antes que la aplicación. Los anteriores no reciben los cambios sin conexión.
>
> La primera sincronización revisa todas las notas. Mientras tanto puedes seguir trabajando.

```shell
notes-server backup --output ~/backups/notes-2026-12-20.tar.gz
notes-server migrate --from 1.7 --to 1.8
```

### Duración de la primera sincronización

| Notas | 2.3 | 2.4 |
|:--|--:|--:|
| 500 | 12 s | 3 s |
| 5000 | 1 min 50 s | 21 s |
| 20000 | 7 min 6 s | 1 min 18 s |

### Próximamente

- [x] Edición sin conexión en Windows
- [ ] Dos notas a la vez en tabletas
- [ ] ~~Vaciar la papelera cada día~~ Conservar lo eliminado 30 días

---

Interpretado con [JetBrains Markdown](https://github.com/JetBrains/markdown). Escribe a <support@example.com> si hay problemas.
""".trim()
