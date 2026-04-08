package com.example.skripto

import android.util.Log
import com.ibm.icu.text.Transliterator
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PairResolutionTest {

    private lateinit var manager: TransliteratorManager

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        manager = TransliteratorManager(context)
        manager.initialize()
    }

    @Test
    fun saDevaHasExplicitPairs() {
        val toLocales = manager.getAvailableToLocales("sa-Deva")
        Log.d("PairTest", "sa-Deva can reach: $toLocales")
        assertTrue("sa-Deva should have available targets, got: $toLocales", toLocales.isNotEmpty())
    }

    @Test
    fun saDevaCanReachSaLatnIso15919() {
        val toLocales = manager.getAvailableToLocales("sa-Deva")
        Log.d("PairTest", "sa-Deva targets: $toLocales")
        assertTrue(
            "sa-Deva should be able to reach sa-Latn-iso15919, available: $toLocales",
            toLocales.contains("sa-Latn-iso15919")
        )
    }

    @Test
    fun undDevaTransliterates() {
        val result = manager.transliterate("und-Deva", "und-Latn-iso15919", "अ")
        Log.d("PairTest", "und-Deva -> und-Latn-iso15919: अ -> '$result'")
        assertNotEquals("Should transliterate अ", "अ", result)
    }

    @Test
    fun saDevaTransliterates() {
        val result = manager.transliterate("sa-Deva", "sa-Latn-iso15919", "अ")
        Log.d("PairTest", "sa-Deva -> sa-Latn-iso15919: अ -> '$result'")
        assertNotEquals("Should transliterate अ", "अ", result)
    }

    @Test
    fun rawRbtRulesWorkOnAndroid() {
        // Load the sa-specific RBT file directly and test createFromRules
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rules = context.assets.open("transliterators/sa_Deva_InterIndic.rbt")
            .bufferedReader().use { it.readText() }
        Log.d("PairTest", "sa_Deva_InterIndic.rbt first 200 chars: ${rules.take(200)}")

        val t = Transliterator.createFromRules("test_sa_deva_fwd", rules, Transliterator.FORWARD)
        val result = t.transliterate("अ")
        Log.d("PairTest", "Direct sa_Deva_InterIndic: अ -> '$result' (codepoints: ${result.map { it.code }})")
        assertNotEquals("Direct RBT should transliterate अ", "अ", result)
    }

    @Test
    fun twoHopSaDevaToSaLatn() {
        // Manually chain: sa-Deva -> sa-IntIndic -> sa-Latn-iso15919
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        val rules1 = context.assets.open("transliterators/sa_Deva_InterIndic.rbt")
            .bufferedReader().use { it.readText() }
        val rules2 = context.assets.open("transliterators/InterIndic_sa_Latn_iso15919.rbt")
            .bufferedReader().use { it.readText() }

        val t1 = Transliterator.createFromRules("test_hop1", rules1, Transliterator.FORWARD)
        val t2 = Transliterator.createFromRules("test_hop2", rules2, Transliterator.FORWARD)

        val intermediate = t1.transliterate("नमस्ते")
        Log.d("PairTest", "Hop1 (sa_Deva->IntIndic): नमस्ते -> '$intermediate' (codepoints: ${intermediate.map { it.code }})")

        val result = t2.transliterate(intermediate)
        Log.d("PairTest", "Hop2 (IntIndic->sa_Latn): '$intermediate' -> '$result'")

        assertNotEquals("Two-hop should transliterate", "नमस्ते", result)
        assertTrue("Result should be Latin", result.all { it.code < 0x0900 })
    }
}
