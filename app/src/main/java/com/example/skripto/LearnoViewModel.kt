package com.example.skripto

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import org.json.JSONArray

class LearnoViewModel : ViewModel() {

    lateinit var transliteratorManager: TransliteratorManager
    lateinit var charlistProvider: CharlistProvider
    lateinit var quizEngine: QuizEngine

    // Locale settings
    var baseLocale by mutableStateOf("sa-Deva")
    var fromLocale by mutableStateOf("sa-Deva")
    var toLocale by mutableStateOf("sa-Latn-iso15919")

    // Quiz state
    var prompt by mutableStateOf("")
    var answers = mutableStateListOf<String>()
    var mistakes = mutableStateListOf<String>()
    var correct by mutableStateOf(true)
    var selectedCorrectAnswer by mutableStateOf(false)
    var numberCorrect by mutableIntStateOf(0)
    var numberAnswered by mutableIntStateOf(0)
    var isLoading by mutableStateOf(true)
    var questionsLoaded by mutableStateOf(false)

    // Settings
    var numAnswers by mutableIntStateOf(4)
    var withConjuncts by mutableIntStateOf(1)
    var withIndepVowels by mutableIntStateOf(1)
    var withDigits by mutableIntStateOf(1)
    var withCase by mutableIntStateOf(0)
    var sortedAnswers by mutableStateOf(false)
    var addInversions by mutableStateOf(false)
    var showWeight by mutableStateOf(false)
    var showSettings by mutableStateOf(false)

    // Cached metadata
    var symmetricalH: Set<String> = emptySet()

    fun initialize(context: Context) {
        transliteratorManager = TransliteratorManager(context)
        transliteratorManager.initialize()
        charlistProvider = CharlistProvider(context)
        quizEngine = QuizEngine(transliteratorManager, charlistProvider)

        // Load symmetricalH
        try {
            val json = context.assets.open("symmetricalH.json")
                .bufferedReader().use { it.readText() }
            val arr = JSONArray(json)
            symmetricalH = (0 until arr.length()).map { arr.getString(it) }.toSet()
        } catch (_: Exception) {}

        loadQuestions()
    }

    fun loadQuestions() {
        isLoading = true
        quizEngine.loadQuestions(
            baseLocale, fromLocale, toLocale,
            withConjuncts, withIndepVowels, withDigits, withCase
        )
        questionsLoaded = quizEngine.questions.isNotEmpty()
        if (questionsLoaded) {
            nextPrompt()
        }
        isLoading = false
    }

    fun nextPrompt() {
        selectedCorrectAnswer = false
        quizEngine.nextPrompt(numAnswers, sortedAnswers, addInversions, symmetricalH)
        prompt = quizEngine.currentPrompt
        answers.clear()
        answers.addAll(quizEngine.currentAnswers)
        mistakes.clear()
        correct = true
        numberCorrect = quizEngine.numberCorrect
        numberAnswered = quizEngine.numberAnswered
    }

    fun selectAnswer(answer: String) {
        if (mistakes.contains(answer)) return
        val isCorrect = quizEngine.selectAnswer(answer)
        if (isCorrect) {
            selectedCorrectAnswer = true
            numberCorrect = quizEngine.numberCorrect
            numberAnswered = quizEngine.numberAnswered
            nextPrompt()
        } else {
            correct = false
            mistakes.add(answer)
        }
    }

    fun cycleNumAnswers() {
        numAnswers = when (numAnswers) {
            4 -> 9
            9 -> 16
            else -> 4
        }
        nextPrompt()
    }

    fun getWeightForAnswer(answer: String): Int = quizEngine.getWeightForAnswer(answer)

    fun reverseTransliterate(text: String): String =
        quizEngine.reverseTransliterate(toLocale, fromLocale, text)

    fun getCorrectAnswer(): String = quizEngine.getCorrectAnswer()
}
