package com.example.skripto

import java.text.Normalizer

class QuizEngine(
    private val transliteratorManager: TransliteratorManager,
    private val charlistProvider: CharlistProvider
) {
    // Maps prompt (in fromLocale script) -> correct answer (in toLocale script)
    var questions: Map<String, String> = emptyMap()
        private set

    // Weight cache: prompt -> (answer -> weight)
    private var weightCache: MutableMap<String, MutableMap<String, Int>> = mutableMapOf()

    var currentPrompt: String = ""
        private set
    var currentAnswers: List<String> = emptyList()
        private set
    var mistakes: MutableList<String> = mutableListOf()
        private set
    var correct: Boolean = true
        private set
    var numberCorrect: Int = 0
        private set
    var numberAnswered: Int = 0
        private set

    fun loadQuestions(
        baseLocale: String,
        fromLocale: String,
        toLocale: String,
        withConjuncts: Int = 1,
        withIndepVowels: Int = 1,
        withDigits: Int = 1,
        withCase: Int = 0
    ) {
        val baseParts = baseLocale.split("-")
        val lang = baseParts.firstOrNull() ?: return
        val script = baseParts.getOrNull(1) ?: return

        val charlist = charlistProvider.getCharlist(lang, script, withConjuncts, withIndepVowels, withDigits)
        if (charlist.isEmpty()) return

        // Transliterate each char from base script to from script, apply case, deduplicate
        val charSet = linkedSetOf<String>()
        for (char in charlist) {
            val nfd = Normalizer.normalize(char, Normalizer.Form.NFD)
            var fromChar = transliteratorManager.transliterate(baseLocale, fromLocale, nfd)
            fromChar = when (withCase) {
                1 -> fromChar.lowercase()
                2 -> fromChar.uppercase()
                else -> fromChar
            }
            charSet.add(fromChar)
        }

        // Build questions: fromChar -> transliterated toChar
        val newQuestions = linkedMapOf<String, String>()
        for (fromChar in charSet) {
            val toChar = Normalizer.normalize(
                transliteratorManager.transliterate(fromLocale, toLocale, fromChar),
                Normalizer.Form.NFD
            )
            newQuestions[fromChar] = toChar
        }

        questions = newQuestions
        weightCache.clear()
        numberCorrect = 0
        numberAnswered = 0
    }

    fun nextPrompt(
        numAnswers: Int = 4,
        sortedAnswers: Boolean = false,
        addInversions: Boolean = false,
        symmetricalH: Set<String> = emptySet()
    ) {
        if (questions.isEmpty()) return

        correct = true
        mistakes.clear()

        val keys = questions.keys.toList()

        // Keep trying until we get enough answers (more than 1)
        var attempts = 0
        while (attempts < 100) {
            currentPrompt = keys.random()
            currentAnswers = getAnswers(currentPrompt, numAnswers, sortedAnswers, addInversions, symmetricalH)
            if (currentAnswers.size > 1) break
            attempts++
        }
    }

    fun selectAnswer(answer: String): Boolean {
        val cleanAnswer = answer.removePrefix(INV_H)
        val correctAnswer = questions[currentPrompt] ?: return false

        if (cleanAnswer == correctAnswer || answer == correctAnswer) {
            if (correct) numberCorrect++
            numberAnswered++
            return true
        } else {
            correct = false
            mistakes.add(answer)
            // Increment weight for the wrong answer
            val weights = weightCache.getOrPut(currentPrompt) { mutableMapOf() }
            weights[answer] = (weights[answer] ?: 1) + 1
            return false
        }
    }

    fun getCorrectAnswer(): String = questions[currentPrompt] ?: ""

    fun getWeightForAnswer(answer: String): Int {
        return (weightCache[currentPrompt]?.get(answer) ?: 1) - 1
    }

    fun reverseTransliterate(toLocale: String, fromLocale: String, text: String): String {
        val cleaned = text.removePrefix(INV_H)
        val nfd = Normalizer.normalize(cleaned, Normalizer.Form.NFD)
        return transliteratorManager.transliterate(toLocale, fromLocale, nfd)
    }

    private fun getAnswers(
        prompt: String,
        numAnswers: Int,
        sorted: Boolean,
        addInversions: Boolean,
        symmetricalH: Set<String>
    ): List<String> {
        val correctAnswer = questions[prompt] ?: return emptyList()

        // Build weights map from cache or initialize
        val weights = weightCache.getOrPut(prompt) {
            val allAnswers = questions.values.toList()
            val distractors = allAnswers.filter { it != correctAnswer }
            val inversions = if (addInversions) {
                allAnswers.filter { !symmetricalH.contains(it) }.map { INV_H + it }
            } else {
                emptyList()
            }
            val map = mutableMapOf<String, Int>()
            for (a in distractors + inversions) {
                map[a] = 1
            }
            map
        }

        // Weighted sampling: weight^4 expansion, shuffle, deduplicate, take n-1
        val sampled = weightedSample(weights, numAnswers - 1)
        val answers = mutableListOf(correctAnswer).apply { addAll(sampled) }

        return if (sorted) answers.sorted() else answers.shuffled()
    }

    private fun weightedSample(weights: Map<String, Int>, n: Int): List<String> {
        // Build expanded list where each answer appears weight^4 times
        val expanded = mutableListOf<String>()
        for ((answer, weight) in weights) {
            val count = Math.pow(weight.toDouble(), 4.0).toInt().coerceAtLeast(1)
            repeat(count) { expanded.add(answer) }
        }
        // Shuffle, deduplicate (first occurrence wins), take n
        return expanded.shuffled()
            .distinct()
            .take(n)
    }

    companion object {
        const val INV_H = "\u0091"
    }
}
