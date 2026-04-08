package com.example.skripto

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class CharlistProvider(private val context: Context) {

    private val indicSyllabicCategories: Map<String, Set<Int>> by lazy {
        val json = loadJsonObject("indicSyllabicCategories.json")
        val map = mutableMapOf<String, Set<Int>>()
        for (key in json.keys()) {
            val arr = json.getJSONArray(key)
            val set = mutableSetOf<Int>()
            for (i in 0 until arr.length()) {
                set.add(arr.getInt(i))
            }
            map[key] = set
        }
        map
    }

    companion object {
        val CONJUNCT_PROPS = listOf(
            "Virama", "Invisible_Stacker", "Consonant_Dead",
            "Consonant_With_Stacker", "Consonant_Prefixed",
            "Consonant_Preceding_Repha", "Consonant_Initial_Postfixed",
            "Consonant_Succeeding_Repha", "Consonant_Subjoined",
            "Consonant_Medial", "Consonant_Final",
            "Consonant_Head_Letter", "Gemination_Mark"
        )
        val INDEP_VOWEL_PROPS = listOf("Vowel_Independent")
        val DIGIT_PROPS = listOf("Number", "Brahmi_Joining_Number")
    }

    fun getCharlist(
        lang: String,
        script: String,
        withConjuncts: Int = 1,
        withIndepVowels: Int = 1,
        withDigits: Int = 1
    ): List<String> {
        val raw = loadCharlistFile(lang, script) ?: return emptyList()

        val positiveFilter = mutableListOf<String>().apply {
            if (withConjuncts == 2) addAll(CONJUNCT_PROPS)
            if (withIndepVowels == 2) addAll(INDEP_VOWEL_PROPS)
            if (withDigits == 2) addAll(DIGIT_PROPS)
        }
        val negativeFilter = mutableListOf<String>().apply {
            if (withConjuncts == 0) addAll(CONJUNCT_PROPS)
            if (withIndepVowels == 0) addAll(INDEP_VOWEL_PROPS)
            if (withDigits == 0) addAll(DIGIT_PROPS)
        }

        var wordlist = raw
        if (positiveFilter.isNotEmpty()) {
            wordlist = filterWordlist(wordlist, positiveFilter, negative = false)
        }
        if (negativeFilter.isNotEmpty()) {
            wordlist = filterWordlist(wordlist, negativeFilter, negative = true)
        }

        return wordlist.shuffled()
    }

    private fun filterWordlist(
        wordlist: List<String>,
        filterProps: List<String>,
        negative: Boolean
    ): List<String> {
        val filterSets = filterProps.mapNotNull { indicSyllabicCategories[it] }
        return wordlist.filter { word ->
            val codePoints = word.codePoints().toArray()
            if (negative) {
                // Keep word only if NONE of its codepoints match any filter set
                codePoints.all { cp -> filterSets.none { it.contains(cp) } }
            } else {
                // Keep word only if SOME codepoint matches some filter set
                codePoints.any { cp -> filterSets.any { it.contains(cp) } }
            }
        }
    }

    private fun loadCharlistFile(lang: String, script: String): List<String>? {
        return try {
            val json = context.assets.open("charlists/$lang-$script.json")
                .bufferedReader().use { it.readText() }
            val arr = JSONArray(json)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (e: Exception) {
            null
        }
    }

    private fun loadJsonObject(filename: String): JSONObject {
        val json = context.assets.open(filename).bufferedReader().use { it.readText() }
        return JSONObject(json)
    }
}
