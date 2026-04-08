package com.example.skripto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(vm: LearnoViewModel) {
    var baseLocale by remember { mutableStateOf(vm.baseLocale) }
    var fromLocale by remember { mutableStateOf(vm.fromLocale) }
    var toLocale by remember { mutableStateOf(vm.toLocale) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary)

        Spacer(modifier = Modifier.height(8.dp))

        // Locale fields
        Text("Locales", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground)

        OutlinedTextField(
            value = baseLocale,
            onValueChange = { baseLocale = it },
            label = { Text("Base Locale") },
            placeholder = { Text("e.g. sa-Deva") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = fromLocale,
            onValueChange = { fromLocale = it },
            label = { Text("From Locale (prompt script)") },
            placeholder = { Text("e.g. sa-Deva") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = toLocale,
            onValueChange = { toLocale = it },
            label = { Text("To Locale (answer script)") },
            placeholder = { Text("e.g. sa-Latn-iso15919") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Filters
        Text("Indic Filters", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground)
        Text("Exclude (0) / Include (1) / Only (2)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline)

        TriStateRow("Conjuncts", vm.withConjuncts) { vm.withConjuncts = it }
        TriStateRow("Independent Vowels", vm.withIndepVowels) { vm.withIndepVowels = it }
        TriStateRow("Digits", vm.withDigits) { vm.withDigits = it }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Case
        Text("Case", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground)
        TriStateRow("Case (mixed/lower/upper)", vm.withCase) { vm.withCase = it }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Quiz options
        Text("Quiz Options", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground)

        SwitchRow("Sorted answers", vm.sortedAnswers) { vm.sortedAnswers = it }
        SwitchRow("Add inversions", vm.addInversions) { vm.addInversions = it }
        SwitchRow("Show weight", vm.showWeight) { vm.showWeight = it }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Grid size
        Text("Grid Size", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 9, 16).forEach { n ->
                FilterChip(
                    selected = vm.numAnswers == n,
                    onClick = { vm.numAnswers = n },
                    label = { Text("${kotlin.math.sqrt(n.toDouble()).toInt()}×${kotlin.math.sqrt(n.toDouble()).toInt()}") }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Apply & close
        Button(
            onClick = {
                val localesChanged = baseLocale != vm.baseLocale ||
                        fromLocale != vm.fromLocale ||
                        toLocale != vm.toLocale
                vm.baseLocale = baseLocale
                vm.fromLocale = fromLocale
                vm.toLocale = toLocale
                vm.showSettings = false
                if (localesChanged) {
                    vm.loadQuestions()
                } else {
                    vm.nextPrompt()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Apply & Close")
        }
    }
}

@Composable
private fun TriStateRow(label: String, value: Int, onValueChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(0 to "Off", 1 to "All", 2 to "Only").forEach { (v, text) ->
                FilterChip(
                    selected = value == v,
                    onClick = { onValueChange(v) },
                    label = { Text(text) }
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onBackground)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
