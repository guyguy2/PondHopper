package com.happypuppy.pondhopper

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must override PondHopperTheme.Base",
            stylesV35Xml.contains("PondHopperTheme.Base"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun androidLauncherPrivacyPolicyUrlMatchesStoreListing() {
        val appDir = resolveAppDir()
        val repoRoot = appDir.parentFile ?: appDir
        val storeListing = File(repoRoot, "docs/store-assets/store_listing.md").readText()
        val urlRegex = Regex("""Privacy Policy URL:\*\*\s*`([^`]+)`""")
        val expectedUrl = urlRegex.find(storeListing)?.groupValues?.get(1)
            ?: error("Privacy Policy URL not found in docs/store-assets/store_listing.md")

        val launcherSrc = File(appDir, "src/main/java/com/happypuppy/pondhopper/AndroidLauncher.kt").readText()
        assertTrue(
            "AndroidLauncher.kt PRIVACY_POLICY_URL must match $expectedUrl",
            launcherSrc.contains("PRIVACY_POLICY_URL = \"$expectedUrl\""),
        )
    }

    @Test
    fun androidLauncherCachesReducedMotionInsteadOfPerFrameIpc() {
        val launcherSrc = File(resolveAppDir(), "src/main/java/com/happypuppy/pondhopper/AndroidLauncher.kt").readText()
        assertTrue(
            "AndroidLauncher.kt must not pass ::readSystemReducedMotion directly (per-frame IPC)",
            !launcherSrc.contains("::readSystemReducedMotion"),
        )
        assertTrue(
            "AndroidLauncher.kt must cache system reduced motion in a @Volatile field refreshed in onResume",
            launcherSrc.contains("cachedSystemReducedMotion") && launcherSrc.contains("override fun onResume()"),
        )
    }

    @Test
    fun manifestDeclaresGameCategoryAndSmallestScreenSize() {
        val manifestXml = File(resolveAppDir(), "src/main/AndroidManifest.xml").readText()
        assertTrue(
            "AndroidManifest.xml must declare android:appCategory=\"game\" for Android 16 large screens",
            manifestXml.contains("android:appCategory=\"game\""),
        )
        assertTrue(
            "AndroidManifest.xml configChanges must include smallestScreenSize for foldables/multi-window",
            manifestXml.contains("smallestScreenSize"),
        )
    }

    @Test
    fun androidLauncherReadsDisplayCutoutAndGestureSafeAreaInsets() {
        val launcherSrc = File(resolveAppDir(), "src/main/java/com/happypuppy/pondhopper/AndroidLauncher.kt").readText()
        assertTrue(
            "AndroidLauncher.kt must attach setOnApplyWindowInsetsListener for cutout safe area",
            launcherSrc.contains("setOnApplyWindowInsetsListener"),
        )
        assertTrue(
            "AndroidLauncher.kt must read WindowInsets.Type.displayCutout()",
            launcherSrc.contains("displayCutout()"),
        )
    }
}
