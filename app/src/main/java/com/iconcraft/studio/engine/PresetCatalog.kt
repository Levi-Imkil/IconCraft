package com.iconcraft.studio.engine

import com.iconcraft.studio.model.ColorMode
import com.iconcraft.studio.model.FontStyleChoice
import com.iconcraft.studio.model.FontWeightChoice
import com.iconcraft.studio.model.IconEngineType
import com.iconcraft.studio.model.IconShape
import com.iconcraft.studio.model.IconThemeProject
import com.iconcraft.studio.model.MaterialStyle
import com.iconcraft.studio.model.ProceduralConfig
import com.iconcraft.studio.model.TextDecoration
import com.iconcraft.studio.model.TextSymbolConfig

data class StylePreset(
    val id: String,
    val nameEn: String,
    val nameZh: String,
    val descriptionEn: String,
    val descriptionZh: String,
    val engineType: IconEngineType,
    val proceduralConfig: ProceduralConfig,
    val textSymbolConfig: TextSymbolConfig
)

object PresetCatalog {
    val all: List<StylePreset> = listOf(
        StylePreset(
            id = "pure_white_glyph",
            nameEn = "Pure White",
            nameZh = "纯白去底",
            descriptionEn = "Strip icon backdrops and keep crisp pure-white glyphs",
            descriptionZh = "智能去掉原图标底色，保留纯白干净的主体轮廓",
            engineType = IconEngineType.PROCEDURAL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.FRAMELESS,
                colorMode = ColorMode.MONOCHROME_DARK,
                materialStyle = MaterialStyle.MINIMAL_GLYPH,
                foregroundScale = 0.78f,
                extractAdaptiveForeground = true,
                removeBackground = true,
                backgroundRemovalTolerance = 0.36f,
                tintForeground = true,
                foregroundTintArgb = 0xFFFFFFFF,
                strokeWidth = 0f,
                shadowStrength = 0.24f
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.FRAMELESS,
                colorMode = ColorMode.MONOCHROME_DARK,
                materialStyle = MaterialStyle.MINIMAL_GLYPH,
                decoration = TextDecoration.NONE,
                textScale = 0.56f,
                textColorArgb = 0xFFFFFFFF
            )
        ),
        StylePreset(
            id = "niagara_frameless",
            nameEn = "Frameless",
            nameZh = "无底板极简",
            descriptionEn = "Clean floating glyphs crafted for Niagara's list",
            descriptionZh = "契合 Niagara 列表的悬浮无底板极简风格",
            engineType = IconEngineType.PROCEDURAL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.FRAMELESS,
                colorMode = ColorMode.ORIGINAL_PALETTE,
                materialStyle = MaterialStyle.MINIMAL_GLYPH,
                foregroundScale = 0.78f,
                extractAdaptiveForeground = true,
                removeBackground = true,
                backgroundRemovalTolerance = 0.36f,
                tintForeground = false,
                strokeWidth = 0f,
                shadowStrength = 0.22f
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.FRAMELESS,
                colorMode = ColorMode.ORIGINAL_PALETTE,
                materialStyle = MaterialStyle.MINIMAL_GLYPH,
                decoration = TextDecoration.NONE,
                textScale = 0.56f
            )
        ),
        StylePreset(
            id = "material_you",
            nameEn = "Material You",
            nameZh = "动态取色",
            descriptionEn = "Adaptive system wallpaper palette on soft squircles",
            descriptionZh = "跟随系统壁纸动态取色的柔和超椭圆图标",
            engineType = IconEngineType.PROCEDURAL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.SQUIRCLE,
                colorMode = ColorMode.MATERIAL_YOU,
                materialStyle = MaterialStyle.FLAT,
                foregroundScale = 0.62f,
                extractAdaptiveForeground = true,
                removeBackground = true,
                backgroundRemovalTolerance = 0.36f,
                tintForeground = true,
                strokeWidth = 0f,
                shadowStrength = 0.10f
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.SQUIRCLE,
                colorMode = ColorMode.MATERIAL_YOU,
                materialStyle = MaterialStyle.FLAT,
                decoration = TextDecoration.DOT_ACCENT,
                textScale = 0.44f
            )
        ),
        StylePreset(
            id = "frosted_glass",
            nameEn = "Frosted Glass",
            nameZh = "磨砂毛玻璃",
            descriptionEn = "Translucent layered glass with crisp specular rim",
            descriptionZh = "通透渐变底板叠加细腻高光玻璃描边",
            engineType = IconEngineType.PROCEDURAL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.ROUNDED_SQUARE,
                colorMode = ColorMode.ORIGINAL_PALETTE,
                materialStyle = MaterialStyle.FROSTED_GLASS,
                foregroundScale = 0.66f,
                extractAdaptiveForeground = true,
                removeBackground = false,
                tintForeground = false,
                strokeWidth = 2.5f,
                shadowStrength = 0.24f,
                cornerRadiusRatio = 0.30f
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.ROUNDED_SQUARE,
                colorMode = ColorMode.CUSTOM_GRADIENT,
                materialStyle = MaterialStyle.FROSTED_GLASS,
                decoration = TextDecoration.RING,
                primaryColorArgb = 0xFF4F7CAC,
                secondaryColorArgb = 0xFF8E7CC3,
                strokeWidth = 2.5f
            )
        ),
        StylePreset(
            id = "mono_lineart",
            nameEn = "Mono Outline",
            nameZh = "单色线性",
            descriptionEn = "Restrained dark outline icons with light glyphs",
            descriptionZh = "克制的深色线框与纯白单色前景图标",
            engineType = IconEngineType.PROCEDURAL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.CIRCLE,
                colorMode = ColorMode.MONOCHROME_DARK,
                materialStyle = MaterialStyle.LINE_OUTLINE,
                foregroundScale = 0.56f,
                extractAdaptiveForeground = true,
                removeBackground = true,
                backgroundRemovalTolerance = 0.36f,
                tintForeground = true,
                strokeWidth = 3.5f,
                shadowStrength = 0f,
                foregroundTintArgb = 0xFFF2F4F8
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.CIRCLE,
                colorMode = ColorMode.MONOCHROME_DARK,
                materialStyle = MaterialStyle.LINE_OUTLINE,
                decoration = TextDecoration.RING,
                fontWeight = FontWeightChoice.MEDIUM,
                strokeWidth = 3f,
                textColorArgb = 0xFFF2F4F8
            )
        ),
        StylePreset(
            id = "soft_neumorphic",
            nameEn = "Neumorphic",
            nameZh = "柔和微拟物",
            descriptionEn = "Tactile dual-lit surface with subtle depth",
            descriptionZh = "温柔双侧光影塑造的立体浮雕触感",
            engineType = IconEngineType.PROCEDURAL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.SQUIRCLE,
                colorMode = ColorMode.MONOCHROME_LIGHT,
                materialStyle = MaterialStyle.NEUMORPHIC,
                foregroundScale = 0.62f,
                extractAdaptiveForeground = true,
                removeBackground = true,
                backgroundRemovalTolerance = 0.36f,
                tintForeground = false,
                strokeWidth = 1f,
                shadowStrength = 0.30f
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.SQUIRCLE,
                colorMode = ColorMode.MONOCHROME_LIGHT,
                materialStyle = MaterialStyle.NEUMORPHIC,
                decoration = TextDecoration.NONE,
                textColorArgb = 0xFF283044
            )
        ),
        StylePreset(
            id = "minimal_monogram",
            nameEn = "Monogram",
            nameZh = "极简纯文字",
            descriptionEn = "Typography-first initials without icon clutter",
            descriptionZh = "仅用首字或缩写构建极致纯粹的桌面",
            engineType = IconEngineType.TEXT_SYMBOL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.CIRCLE,
                colorMode = ColorMode.CUSTOM_SOLID,
                materialStyle = MaterialStyle.FLAT,
                primaryColorArgb = 0xFF202530
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.CIRCLE,
                colorMode = ColorMode.CUSTOM_SOLID,
                materialStyle = MaterialStyle.FLAT,
                decoration = TextDecoration.RING,
                fontWeight = FontWeightChoice.BOLD,
                fontStyle = FontStyleChoice.SANS,
                textScale = 0.44f,
                strokeWidth = 2f,
                primaryColorArgb = 0xFF202530,
                textColorArgb = 0xFFF5F7FA
            )
        ),
        StylePreset(
            id = "geometric_badge",
            nameEn = "Geo Badge",
            nameZh = "几何徽章",
            descriptionEn = "Hexagonal badges with subtle grid & accent dots",
            descriptionZh = "六边形几何底板叠加辅助线与圆点装饰",
            engineType = IconEngineType.TEXT_SYMBOL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.HEXAGON,
                colorMode = ColorMode.CUSTOM_GRADIENT,
                materialStyle = MaterialStyle.FLAT,
                primaryColorArgb = 0xFF3A506B,
                secondaryColorArgb = 0xFF5BC0BE
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.HEXAGON,
                colorMode = ColorMode.CUSTOM_GRADIENT,
                materialStyle = MaterialStyle.FLAT,
                decoration = TextDecoration.GEOMETRIC_GRID,
                fontWeight = FontWeightChoice.BOLD,
                fontStyle = FontStyleChoice.MONO,
                textScale = 0.42f,
                strokeWidth = 2.5f,
                primaryColorArgb = 0xFF3A506B,
                secondaryColorArgb = 0xFF5BC0BE,
                textColorArgb = 0xFFFFFFFF
            )
        ),
        StylePreset(
            id = "vibrant_squircle",
            nameEn = "Vibrant",
            nameZh = "炫彩圆角",
            descriptionEn = "Balanced saturated backdrops with crisp glyphs",
            descriptionZh = "色彩饱满的统一圆角底板与锐利前景",
            engineType = IconEngineType.PROCEDURAL,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.TEARDROP,
                colorMode = ColorMode.ORIGINAL_PALETTE,
                materialStyle = MaterialStyle.FROSTED_GLASS,
                foregroundScale = 0.65f,
                extractAdaptiveForeground = true,
                removeBackground = false,
                tintForeground = false,
                strokeWidth = 1.5f,
                shadowStrength = 0.20f
            ),
            textSymbolConfig = TextSymbolConfig(
                shape = IconShape.TEARDROP,
                colorMode = ColorMode.ORIGINAL_PALETTE,
                materialStyle = MaterialStyle.FLAT,
                decoration = TextDecoration.CORNER_BADGE,
                textScale = 0.45f
            )
        )
    )

    fun byId(id: String): StylePreset = all.firstOrNull { it.id == id } ?: all.first()

    fun applyToProject(project: IconThemeProject, preset: StylePreset): IconThemeProject {
        return project.copy(
            presetId = preset.id,
            defaultEngine = preset.engineType,
            proceduralConfig = preset.proceduralConfig,
            textSymbolConfig = preset.textSymbolConfig,
            updatedAt = System.currentTimeMillis()
        )
    }
}
