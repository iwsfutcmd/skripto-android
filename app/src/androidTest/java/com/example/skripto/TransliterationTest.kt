package com.example.skripto

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransliterationTest {

    private lateinit var manager: TransliteratorManager
    private lateinit var charlistProvider: CharlistProvider
    private lateinit var quizEngine: QuizEngine

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        manager = TransliteratorManager(context)
        manager.initialize()
        charlistProvider = CharlistProvider(context)
        quizEngine = QuizEngine(manager, charlistProvider)
    }

    @Test
    fun devanagariToLatinDirect() {
        // und-Deva -> und-Latn-iso15919 via InterIndic (2-hop)
        val result = manager.transliterate("und-Deva", "und-Latn-iso15919", "नमस्ते")
        assertNotEquals("Transliteration should change the script", "नमस्ते", result)
        assertTrue("Result should contain Latin characters", result.all {
            it.code < 0x0900 // not Devanagari block
        })
    }

    @Test
    fun devanagariToLatinWithSaLocale() {
        // sa-Deva -> sa-Latn-iso15919 via sa-Zyyy-x-IntIndic (2-hop)
        val result = manager.transliterate("sa-Deva", "sa-Latn-iso15919", "नमस्ते")
        assertNotEquals("sa-Deva -> sa-Latn-iso15919 should transliterate", "नमस्ते", result)
        assertTrue("Result should contain Latin characters", result.all {
            it.code < 0x0900
        })
    }

    @Test
    fun devanagariToLatinFallback() {
        // sa-Deva -> und-Latn-iso15919 (cross-locale, needs fallback)
        val result = manager.transliterate("sa-Deva", "und-Latn-iso15919", "अ")
        assertNotEquals("Fallback should find a transliterator", "अ", result)
    }

    @Test
    fun quizQuestionsHaveDifferentScripts() {
        quizEngine.loadQuestions(
            baseLocale = "sa-Deva",
            fromLocale = "sa-Deva",
            toLocale = "sa-Latn-iso15919"
        )
        assertTrue("Should have loaded questions", quizEngine.questions.isNotEmpty())

        // Most prompts should differ from their answer (some punctuation/spaces may be the same)
        val different = quizEngine.questions.count { (prompt, answer) -> prompt != answer }
        val total = quizEngine.questions.size
        assertTrue(
            "Most questions should transliterate to different text ($different/$total differ)",
            different > total / 2
        )
    }

    @Test
    fun quizAnswersAreInToScript() {
        quizEngine.loadQuestions(
            baseLocale = "sa-Deva",
            fromLocale = "sa-Deva",
            toLocale = "sa-Latn-iso15919"
        )
        quizEngine.nextPrompt(numAnswers = 4)

        val prompt = quizEngine.currentPrompt
        val correctAnswer = quizEngine.getCorrectAnswer()
        assertTrue("Prompt should not be empty", prompt.isNotEmpty())
        assertTrue("Correct answer should not be empty", correctAnswer.isNotEmpty())
        assertNotEquals(
            "Correct answer should be in a different script than the prompt",
            prompt, correctAnswer
        )
    }
}
