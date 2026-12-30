package com.iconcraft.studio.model

import kotlinx.serialization.Serializable

@Serializable
enum class IconEngineType {
    PROCEDURAL,
    TEXT_SYMBOL,
    AI_REDRAW
}

@Serializable
enum class IconShape {
    SQUIRCLE,
    CIRCLE,
    ROUNDED_SQUARE,
    TEARDROP,
    HEXAGON,
    FRAMELESS
}

@Serializable
enum class ColorMode {
    ORIGINAL_PALETTE,
    MATERIAL_YOU,
    MONOCHROME_LIGHT,
    MONOCHROME_DARK,
    CUSTOM_SOLID,
    CUSTOM_GRADIENT
}

@Serializable
enum class MaterialStyle {
    FLAT,
    FROSTED_GLASS,
    NEUMORPHIC,
    LINE_OUTLINE,
    MINIMAL_GLYPH
}

@Serializable
enum class TextDecoration {
    NONE,
    RING,
    DOT_ACCENT,
    CORNER_BADGE,
    GEOMETRIC_GRID,
    DIAGONAL_SPLIT
}

@Serializable
enum class FontWeightChoice {
    LIGHT,
    REGULAR,
    MEDIUM,
    BOLD
}

@Serializable
enum class FontStyleChoice {
    SANS,
    SERIF,
    MONO
}

@Serializable
data class ProceduralConfig(
    val shape: IconShape = IconShape.SQUIRCLE,
    val colorMode: ColorMode = ColorMode.ORIGINAL_PALETTE,
    val materialStyle: MaterialStyle = MaterialStyle.FLAT,
    val foregroundScale: Float = 0.68f,
    val extractAdaptiveForeground: Boolean = true,
    val removeBackground: Boolean = true,
    val backgroundRemovalTolerance: Float = 0.36f,
    val invertGlyphMask: Boolean = false,
    val tintForeground: Boolean = false,
    val strokeWidth: Float = 0f,
    val shadowStrength: Float = 0.18f,
    val cornerRadiusRatio: Float = 0.28f,
    val primaryColorArgb: Long = 0xFF5B8DEF,
    val secondaryColorArgb: Long = 0xFFA77BFF,
    val foregroundTintArgb: Long = 0xFFFFFFFF
)

@Serializable
data class TextSymbolConfig(
    val shape: IconShape = IconShape.CIRCLE,
    val colorMode: ColorMode = ColorMode.MATERIAL_YOU,
    val materialStyle: MaterialStyle = MaterialStyle.FLAT,
    val decoration: TextDecoration = TextDecoration.RING,
    val fontWeight: FontWeightChoice = FontWeightChoice.BOLD,
    val fontStyle: FontStyleChoice = FontStyleChoice.SANS,
    val textScale: Float = 0.44f,
    val strokeWidth: Float = 2f,
    val shadowStrength: Float = 0.12f,
    val cornerRadiusRatio: Float = 0.30f,
    val primaryColorArgb: Long = 0xFF2B2F3A,
    val secondaryColorArgb: Long = 0xFF4F5D75,
    val textColorArgb: Long = 0xFFFFFFFF
)

@Serializable
enum class AiProviderType {
    OPENAI_IMAGES,
    OPENAI_CHAT_IMAGE,
    GEMINI_IMAGE
}

@Serializable
data class AiProviderProfile(
    val id: String,
    val name: String,
    val providerType: AiProviderType = AiProviderType.OPENAI_IMAGES,
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val modelName: String = "gpt-image-1",
    val defaultPromptTemplate: String = "Minimalist flat vector app icon for {appName}, clean geometry, centered on transparent or solid dark slate background, no text, Niagara Launcher aesthetic",
    val useOriginalIconAsReference: Boolean = true,
    val outputSize: String = "1024x1024"
)

@Serializable
data class AppIconOverride(
    val componentName: String,
    val packageName: String,
    val engineType: IconEngineType,
    val proceduralConfig: ProceduralConfig? = null,
    val textSymbolConfig: TextSymbolConfig? = null,
    val aiCustomPrompt: String? = null,
    val cachedAiImagePath: String? = null,
    val customLabelText: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class IconThemeProject(
    val id: String,
    val name: String,
    val presetId: String = "niagara_frameless",
    val defaultEngine: IconEngineType = IconEngineType.PROCEDURAL,
    val proceduralConfig: ProceduralConfig = ProceduralConfig(),
    val textSymbolConfig: TextSymbolConfig = TextSymbolConfig(),
    val aiDefaultPrompt: String = "Minimalist sleek app icon for {appName}, uniform aesthetic, centered composition, no words",
    val aiDefaultProfileId: String? = null,
    val overrides: Map<String, AppIconOverride> = emptyMap(),
    val exportPackageName: String = DEFAULT_EXPORT_PACKAGE_NAME,
    val exportAppName: String = "IconCraft Pack",
    val exportBuildNumber: Int = 1,
    val adaptedComponents: Set<String> = emptySet(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_EXPORT_PACKAGE_NAME = "com.iconcraft.studio.pack"
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val activityName: String,
    val componentName: String,
    val label: String,
    val isNewlyInstalled: Boolean = false
)

@Serializable
enum class AppLanguage {
    SYSTEM,
    EN,
    ZH_CN
}

@Serializable
data class AppSettings(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val aiProfiles: List<AiProviderProfile> = emptyList(),
    val activeThemeId: String? = null
)

object AppDiffUtils {
    /**
     * Marks apps whose componentName is not in [adaptedComponents] as newly installed.
     * On a brand-new theme with empty [adaptedComponents], none are flagged yet so the
     * user isn't greeted with a noisy banner before their first export/adapt.
     */
    fun markNewlyInstalled(
        apps: List<InstalledAppInfo>,
        adaptedComponents: Set<String>
    ): List<InstalledAppInfo> {
        if (adaptedComponents.isEmpty()) return apps.map { it.copy(isNewlyInstalled = false) }
        return apps
            .map { it.copy(isNewlyInstalled = it.componentName !in adaptedComponents) }
            .sortedWith(compareByDescending<InstalledAppInfo> { it.isNewlyInstalled }.thenBy { it.label.lowercase() })
    }
}
