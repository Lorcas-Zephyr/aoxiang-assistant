// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import java.text.Normalizer
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoLocale
import ui.feice.mochi.demo.tr
import ui.feice.mochi.shape.MochiCornerScaleInfo
import ui.feice.mochi.shape.MochiShapeCategory
import ui.feice.mochi.shape.MochiShapeInfo

private data class SpanishShape(val name: String, val keywords: String)

private val spanishShapes = mapOf(
    "Circle" to SpanishShape("Círculo", "redondo, punto, disco, avatar, esfera"),
    "Square" to SpanishShape("Cuadrado", "caja, baldosa, bloque, cuadrado redondeado"),
    "Slanted" to SpanishShape("Paralelogramo", "inclinado, oblicuo, romboide"),
    "Arch" to SpanishShape("Arco", "cúpula, puerta, ventana, portal"),
    "Fan" to SpanishShape("Abanico", "sector, cuarto de círculo, cuña"),
    "Arrow" to SpanishShape("Flecha", "puntero, cursor, dirección, navegación"),
    "SemiCircle" to SpanishShape("Semicírculo", "medio círculo, cúpula, arco"),
    "Oval" to SpanishShape("Óvalo", "elipse, huevo, alargado"),
    "Pill" to SpanishShape("Cápsula", "pastilla, comprimido, estadio"),
    "Triangle" to SpanishShape("Triángulo", "reproducir, delta, pirámide, tres lados"),
    "Diamond" to SpanishShape("Rombo", "diamante, cometa, cuatro lados"),
    "ClamShell" to SpanishShape("Concha", "almeja, molusco, hexágono ancho"),
    "Pentagon" to SpanishShape("Pentágono", "cinco lados, casa, polígono"),
    "Gem" to SpanishShape("Gema", "joya, cristal, rubí, faceta"),
    "Sunny" to SpanishShape("Sol", "luz, cálido, ocho puntas, insignia, sello"),
    "VerySunny" to SpanishShape("Sol radiante", "rayos, destello, brillo, ocho puntas"),
    "Cookie4Sided" to SpanishShape("Galleta de 4 lóbulos", "cuatro, galleta, borde ondulado"),
    "Cookie6Sided" to SpanishShape("Galleta de 6 lóbulos", "seis, galleta, borde ondulado"),
    "Cookie7Sided" to SpanishShape("Galleta de 7 lóbulos", "siete, galleta, borde ondulado"),
    "Cookie9Sided" to SpanishShape("Galleta de 9 lóbulos", "nueve, galleta, borde ondulado"),
    "Cookie12Sided" to SpanishShape("Galleta de 12 lóbulos", "doce, galleta, sello"),
    "Ghostish" to SpanishShape("Fantasma", "monstruo, susto, comecocos, tierno"),
    "Clover4Leaf" to SpanishShape("Trébol de 4 hojas", "cuatro, hoja, suerte"),
    "Clover8Leaf" to SpanishShape("Trébol de 8 hojas", "ocho, hoja, suerte, loto"),
    "Burst" to SpanishShape("Destello", "estrella, explosión, doce puntas, chispa"),
    "SoftBurst" to SpanishShape("Destello suave", "estrella, diez puntas, pegatina, sello"),
    "Boom" to SpanishShape("Explosión", "cómic, estallido, quince puntas"),
    "SoftBoom" to SpanishShape("Explosión suave", "halo, pétalo, dieciséis puntas, medalla"),
    "Flower" to SpanishShape("Flor", "pétalo, margarita, floración"),
    "Puffy" to SpanishShape("Nube", "esponjosa, burbuja, algodón"),
    "PuffyDiamond" to SpanishShape("Rombo acolchado", "cojín, almohada, abultado"),
    "PixelCircle" to SpanishShape("Círculo pixelado", "píxel, 8 bits, retro, recreativa"),
    "PixelTriangle" to SpanishShape("Triángulo pixelado", "píxel, 8 bits, retro, reproducir"),
    "Bun" to SpanishShape("Bollo", "mochi, dango, muñeco de nieve, hamburguesa"),
    "Heart" to SpanishShape("Corazón", "amor, me gusta, favorito, marcador"),
    "Squircle" to SpanishShape("Superelipse", "cuadrado redondeado, icono, curvatura continua"),
    "Hexagon" to SpanishShape("Hexágono", "seis lados, panal, tuerca"),
    "Octagon" to SpanishShape("Octágono", "ocho lados, señal de alto"),
    "Shield" to SpanishShape("Escudo", "protección, seguridad, armadura, emblema"),
    "Drop" to SpanishShape("Gota", "agua, lágrima, lluvia, tinta"),
)

internal val MochiShapeInfo.localizedTitle: String
    get() = tr(titleZh, titleEn, spanishShapes[id]?.name ?: titleEn)

internal val MochiShapeCategory.localizedTitle: String
    get() = tr(
        titleZh,
        titleEn,
        when (this) {
            MochiShapeCategory.Geometric -> "Geométricas"
            MochiShapeCategory.CookieAndOrganic -> "Galletas y formas orgánicas"
            MochiShapeCategory.BurstAndStar -> "Destellos y estrellas"
            MochiShapeCategory.PlayfulAndSymbol -> "Figuras y símbolos"
        },
    )

internal fun MochiShapeInfo.description(prop: String): String {
    val property = "MochiExpressiveShapes.$prop"
    val source = if (isMaterialExpressive) {
        tr("Material 3 Expressive 标准形状集", "the Material 3 Expressive collection", "la colección Material 3 Expressive")
    } else {
        tr("Mochi 扩展形状集", "the Mochi extension collection", "la colección adicional de Mochi")
    }
    return when (DemoLanguage.locale) {
        DemoLocale.Chinese -> buildString {
            append("$titleEn，归属「${category.titleZh}」，来自 $source。")
            append("\n属性名：$property\n标识：$kebabName")
            if (keywordsZh.isNotEmpty()) append("\n中文关键词：").append(keywordsZh.joinToString("、"))
            if (tags.isNotEmpty()) append("\n英文标签：").append(tags.joinToString(", "))
        }

        DemoLocale.English -> buildString {
            append("$titleEn belongs to ${category.localizedTitle} in $source.")
            append("\nProperty: $property\nID: $kebabName")
            if (tags.isNotEmpty()) append("\nSearch tags: ").append(tags.joinToString(", "))
        }

        DemoLocale.Spanish -> buildString {
            append("$localizedTitle pertenece a la categoría «${category.localizedTitle}» de $source.")
            append("\nNombre en inglés: $titleEn\nPropiedad: $property\nIdentificador: $kebabName")
            spanishShapes[id]?.let { append("\nPalabras clave: ").append(it.keywords) }
        }
    }
}

private data class CornerText(val titleEn: String, val titleEs: String, val usageEn: String, val usageEs: String)

private val cornerText = mapOf(
    "extraSmall" to
        CornerText(
            "Extra small",
            "Muy pequeño",
            "Concentric insets, compact badges and small embedded elements",
            "Márgenes concéntricos, insignias compactas y elementos pequeños",
        ),
    "small" to
        CornerText(
            "Small",
            "Pequeño",
            "Menu highlights, compact labels and small input fields",
            "Opciones de menú resaltadas, etiquetas compactas y campos pequeños",
        ),
    "medium" to
        CornerText(
            "Medium",
            "Mediano",
            "Embedded thumbnails, overlays and compact containers",
            "Miniaturas, paneles superpuestos y contenedores compactos",
        ),
    "large" to
        CornerText(
            "Large",
            "Grande",
            "Secondary content, media previews and medium panels",
            "Contenido secundario, vistas previas y paneles medianos",
        ),
    "largeIncreased" to
        CornerText(
            "Large increased",
            "Grande ampliado",
            "Pop-up menus, floating tool cards and close-fitting containers",
            "Menús emergentes, tarjetas de herramientas flotantes y contenedores ajustados",
        ),
    "extraLarge" to
        CornerText(
            "Extra large",
            "Extragrande",
            "Content cards and the top corners of bottom sheets",
            "Tarjetas de contenido y esquinas superiores de los paneles inferiores",
        ),
    "extraLargeIncreased" to
        CornerText(
            "Extra large increased",
            "Extragrande ampliado",
            "Introductory banners and alert dialogs",
            "Tarjetas de presentación y cuadros de alerta",
        ),
    "extraExtraLarge" to
        CornerText("Largest", "Máximo", "Large canvases and featured visual content", "Lienzos grandes y contenido visual destacado"),
    "full" to
        CornerText(
            "Fully rounded",
            "Redondeo completo",
            "Buttons, selected tabs, filter chips and swipe actions",
            "Botones, pestañas seleccionadas, filtros y acciones por deslizamiento",
        ),
)

internal val MochiCornerScaleInfo.localizedTitle: String
    get() = cornerText[id]?.let { tr(titleZh, it.titleEn, it.titleEs) } ?: id

internal val MochiCornerScaleInfo.localizedUsage: String
    get() = cornerText[id]?.let { tr(usageZh, it.usageEn, it.usageEs) } ?: tr(usageZh, "", "")

private fun folded(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Diacritics, "")
private val Diacritics = Regex("\\p{M}+")
private val Whitespace = Regex("\\s+")

internal fun localizedSearchTerms(query: String): List<String> = folded(query.trim()).split(Whitespace).filter { it.isNotEmpty() }

internal fun MochiShapeInfo.matchesSpanish(terms: List<String>): Boolean {
    val text = spanishShapes[id] ?: return false
    val searchable = folded("${text.name} ${text.keywords}")
    return terms.all(searchable::contains)
}

internal fun MochiCornerScaleInfo.matchesLocalized(terms: List<String>): Boolean {
    val searchable = folded("$localizedTitle $localizedUsage")
    return terms.all(searchable::contains)
}
