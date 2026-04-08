package com.example.skripto

import android.content.Context
import android.util.Log
import com.ibm.icu.text.Transliterator

/**
 * Manages ICU transliterators, mirroring Skripto's transliterate.ts.
 *
 * Uses the full ICU4J library (com.ibm.icu) which exposes registerInstance(),
 * allowing us to register all custom transliterators globally — exactly like
 * Skripto's WASM module. This means RBT files that reference other transliterators
 * by ID (e.g. `:: zxx_Zyyy_x_IntIndic-und_Latn_iso15919;`) work correctly.
 */
class TransliteratorManager(private val context: Context) {

    // Maps fromLocale -> list of toLocales (includes composites)
    private val allLocalePairs = mutableMapOf<String, MutableList<String>>()

    fun initialize() {
        val json = context.assets.open("transliteratorIdOrder.json")
            .bufferedReader().use { it.readText() }
        val entries = parseJsonArray(json)

        val explicitLocalePairs = mutableMapOf<String, MutableList<String>>()

        // Step 1: Register all explicit transliterators from RBT files
        for (entry in entries) {
            val id = entry[0]
            val inverseId = entry[1]
            val filename = entry[2]

            val rules = loadRbtFile(filename) ?: continue

            try {
                val t = Transliterator.createFromRules(id, rules, Transliterator.FORWARD)
                Transliterator.registerInstance(t)
                trackPair(id, explicitLocalePairs)
            } catch (e: Exception) {
                Log.w("TransliteratorManager", "Failed to register $id: ${e.message}")
            }

            if (inverseId.isNotEmpty()) {
                try {
                    val t = Transliterator.createFromRules(inverseId, rules, Transliterator.REVERSE)
                    Transliterator.registerInstance(t)
                    trackPair(inverseId, explicitLocalePairs)
                } catch (e: Exception) {
                    Log.w("TransliteratorManager", "Failed to register $inverseId: ${e.message}")
                }
            }
        }

        // Copy explicit to all
        explicitLocalePairs.forEach { (k, v) ->
            allLocalePairs[k] = v.toMutableList()
        }

        // Step 2: Register composite (2-hop) transliterators
        // Mirrors Skripto's transliterate.ts lines 60-73
        explicitLocalePairs.forEach { (fromLocale, toLocales) ->
            toLocales.forEach { intermediateLocale ->
                (explicitLocalePairs[intermediateLocale] ?: emptyList()).forEach { toLocale ->
                    if (fromLocale != toLocale &&
                        allLocalePairs[fromLocale]?.contains(toLocale) != true
                    ) {
                        val compositeId = "${underscore(fromLocale)}-${underscore(toLocale)}"
                        val compositeRules =
                            "::NFC;" +
                            "::${underscore(fromLocale)}-${underscore(intermediateLocale)};" +
                            "::${underscore(intermediateLocale)}-${underscore(toLocale)};" +
                            "::NFD;"
                        try {
                            val t = Transliterator.createFromRules(
                                compositeId, compositeRules, Transliterator.FORWARD
                            )
                            Transliterator.registerInstance(t)
                            allLocalePairs.getOrPut(fromLocale) { mutableListOf() }.add(toLocale)
                        } catch (e: Exception) {
                            Log.w("TransliteratorManager", "Failed to register composite $compositeId: ${e.message}")
                        }
                    }
                }
            }
        }

        Log.d("TransliteratorManager", "Registered transliterators, " +
                "${allLocalePairs.values.sumOf { it.size }} total pairs")
    }

    fun transliterate(from: String, to: String, text: String): String {
        if (from == to || from.isBlank() || to.isBlank() || text.isBlank()) return text

        val id = resolveTransliteratorId(from, to)
        if (id.isNullOrEmpty()) {
            Log.w("TransliteratorManager", "No transliterator for $from -> $to")
            return text
        }

        return try {
            Transliterator.getInstance(id).transliterate(text)
        } catch (e: Exception) {
            Log.e("TransliteratorManager", "Transliteration failed for $id: ${e.message}")
            text
        }
    }

    fun getAvailableFromLocales(): List<String> = allLocalePairs.keys.sorted()

    fun getAvailableToLocales(fromLocale: String): List<String> {
        val direct = allLocalePairs[fromLocale] ?: emptyList()
        val fallback = allLocalePairs[localeStringFallback(fromLocale)] ?: emptyList()
        return (direct + fallback).distinct().sorted()
    }

    /**
     * Mirrors Skripto's createTransliteratorId: normalizes user-supplied locale strings,
     * tries 4 fallback combinations (exact/exact, exact/fb, fb/exact, fb/fb).
     */
    private fun resolveTransliteratorId(from: String, to: String): String? {
        val fromNorm = normalizeLocale(from)
        val toNorm = normalizeLocale(to)
        val fromFb = localeStringFallback(fromNorm)
        val toFb = localeStringFallback(toNorm)

        val candidates = listOf(
            fromNorm to toNorm,
            fromNorm to toFb,
            fromFb to toNorm,
            fromFb to toFb
        )

        for ((f, t) in candidates) {
            if (allLocalePairs[f]?.contains(t) == true) {
                return "${underscore(f)}-${underscore(t)}"
            }
        }
        return null
    }

    private fun normalizeLocale(locale: String): String {
        if (locale.isBlank()) return ""
        val parts = locale.split("-")
        if (parts.isEmpty()) return locale

        val result = mutableListOf<String>()
        var i = 0

        // First subtag is always language — lowercase it
        result.add(parts[i].lowercase())
        i++

        // Second subtag: if 4 letters, it's a script — title-case it
        if (i < parts.size && parts[i].length == 4 && parts[i].all { it.isLetter() }) {
            result.add(parts[i].lowercase().replaceFirstChar { it.uppercase() })
            i++
        }

        // Remaining subtags: variants, extensions, private use — preserve as-is
        while (i < parts.size) {
            result.add(parts[i])
            i++
        }

        return result.joinToString("-")
    }

    private fun localeStringFallback(locale: String): String {
        if (locale.isBlank()) return ""
        val parts = locale.split("-")
        if (parts.size < 2) return locale
        return "und-" + parts.drop(1).joinToString("-")
    }

    private fun loadRbtFile(filename: String): String? {
        return try {
            context.assets.open("transliterators/$filename")
                .bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.w("TransliteratorManager", "Failed to load $filename: ${e.message}")
            null
        }
    }

    private fun trackPair(id: String, pairs: MutableMap<String, MutableList<String>>) {
        val sepIdx = id.indexOf('-')
        if (sepIdx < 0) return
        val from = id.substring(0, sepIdx).replace('_', '-')
        val to = id.substring(sepIdx + 1).replace('_', '-')
        pairs.getOrPut(from) { mutableListOf() }.add(to)
    }

    private fun underscore(locale: String): String = locale.replace('-', '_')

    private fun parseJsonArray(json: String): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val org = org.json.JSONArray(json.trim())
        for (i in 0 until org.length()) {
            val inner = org.getJSONArray(i)
            val entry = mutableListOf<String>()
            for (j in 0 until inner.length()) {
                entry.add(inner.getString(j))
            }
            result.add(entry)
        }
        return result
    }
}
