package com.iconcraft.studio

import com.iconcraft.studio.engine.MonogramExtractor
import com.iconcraft.studio.model.AiProviderProfile
import com.iconcraft.studio.model.AiProviderType
import com.iconcraft.studio.model.AppDiffUtils
import com.iconcraft.studio.model.AppIconOverride
import com.iconcraft.studio.model.AppLanguage
import com.iconcraft.studio.model.AppSettings
import com.iconcraft.studio.model.ColorMode
import com.iconcraft.studio.model.IconEngineType
import com.iconcraft.studio.model.IconShape
import com.iconcraft.studio.model.IconThemeProject
import com.iconcraft.studio.model.InstalledAppInfo
import com.iconcraft.studio.model.ProceduralConfig
import com.iconcraft.studio.model.TextDecoration
import com.iconcraft.studio.model.TextSymbolConfig
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class MonogramAndProjectModelTest {
    @Test
    fun extractsInitialsByScriptWordCountAndLeadingDigits() {
        val cases = mapOf(
            "微信" to "微",
            "Niagara Launcher" to "NL",
            "Spotify" to "Sp",
            "  …!?  niagara-launcher pro" to "NL",
            "  《微信》" to "微",
            "x" to "X",
            "007" to "00",
            "9" to "9",
            "   !?" to "?",
            "" to "?"
        )
        for ((label, expected) in cases) {
            assertEquals("label=[$label]", expected, MonogramExtractor.extract(label))
        }
    }

    @Test
    fun customTextOverridesLabelAndTruncatesAtFourUnicodeCodePoints() {
        assertEquals("自定", MonogramExtractor.extract("Spotify", "  自定  "))
        assertEquals("Abc🚀", MonogramExtractor.extract("", "Abc🚀x"))
        assertEquals("Sp", MonogramExtractor.extract("Spotify", "  "))
    }

    @Test
    fun projectRoundTripPreservesOverridesExportFieldsAndAdaptedComponents() {
        val component = "com.example.mail/com.example.mail.Main"
        val override = AppIconOverride(
            componentName = component,
            packageName = "com.example.mail",
            engineType = IconEngineType.TEXT_SYMBOL,
            textSymbolConfig = TextSymbolConfig(decoration = TextDecoration.DOT_ACCENT),
            customLabelText = "信",
            updatedAt = 1_700_000_000_001L
        )
        val project = IconThemeProject(
            id = "night",
            name = "夜色 \"Blue\"",
            presetId = "custom",
            defaultEngine = IconEngineType.AI_REDRAW,
            proceduralConfig = ProceduralConfig(
                shape = IconShape.HEXAGON,
                colorMode = ColorMode.CUSTOM_SOLID,
                primaryColorArgb = 0xff001122L,
                foregroundScale = 0.52f
            ),
            textSymbolConfig = TextSymbolConfig(textScale = 0.6f),
            aiDefaultProfileId = "art",
            aiDefaultPrompt = "Draw {appName}",
            overrides = mapOf(component to override),
            exportPackageName = "dev.example.night",
            exportAppName = "Night Pack",
            exportBuildNumber = 42,
            adaptedComponents = setOf(component, "org.test/org.test.Home"),
            updatedAt = 1_700_000_000_002L
        )
        assertEquals(project, Json.decodeFromString<IconThemeProject>(Json.encodeToString(project)))
    }

    @Test
    fun settingsRoundTripPreservesLanguageOrderedProfilesAndActiveTheme() {
        val settings = AppSettings(
            language = AppLanguage.ZH_CN,
            aiProfiles = listOf(
                AiProviderProfile(
                    id = "art",
                    name = "画图",
                    providerType = AiProviderType.GEMINI_IMAGE,
                    baseUrl = "https://example.invalid/",
                    modelName = "custom-image",
                    defaultPromptTemplate = "绘制 {appName}",
                    useOriginalIconAsReference = false,
                    outputSize = "512x512"
                ),
                AiProviderProfile(id = "backup", name = "Backup")
            ),
            activeThemeId = "night"
        )
        assertEquals(settings, Json.decodeFromString<AppSettings>(Json.encodeToString(settings)))
        assertEquals(AppSettings(), Json.decodeFromString<AppSettings>("{}"))
    }

    @Test
    fun freshThemeClearsStaleFlagsWithoutReportingNewApps() {
        val first = app("org.notes", "Editor", "Notes")
        val second = app("org.mail", "Inbox", "Mail")
        val theme = IconThemeProject(id = "new", name = "New")
        val result = AppDiffUtils.markNewlyInstalled(
            listOf(first.copy(isNewlyInstalled = true), second),
            theme.adaptedComponents
        )
        assertEquals(listOf(first, second), result)
    }

    @Test
    fun existingThemeGroupsNewComponentsFirstAndSortsEachGroupByLabel() {
        val inbox = app("org.mail", "Inbox", "alpha")
        val compose = app("org.mail", "Compose", "Zulu")
        val notes = app("org.notes", "Main", "notes")
        val clock = app("org.clock", "Main", "Clock")
        val result = AppDiffUtils.markNewlyInstalled(
            listOf(clock, compose, inbox.copy(isNewlyInstalled = true), notes),
            setOf(inbox.componentName, clock.componentName, "org.removed/org.removed.Main")
        )
        assertEquals(
            listOf(notes.copy(isNewlyInstalled = true), compose.copy(isNewlyInstalled = true), inbox, clock),
            result
        )
    }

    private fun app(pkg: String, activity: String, label: String) =
        InstalledAppInfo(pkg, "$pkg.$activity", "$pkg/$pkg.$activity", label)
}
