package com.example.skripto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.sqrt

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE2B714),
    onPrimary = Color.Black,
    surface = Color(0xFF323437),
    onSurface = Color(0xFFD1D0C5),
    background = Color(0xFF2C2E31),
    onBackground = Color(0xFFD1D0C5),
    error = Color(0xFFCA4754),
    outline = Color(0xFF646669)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkScrim = android.graphics.Color.parseColor("#2C2E31")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(darkScrim),
            navigationBarStyle = SystemBarStyle.dark(darkScrim)
        )
        setContent {
            MaterialTheme(colorScheme = DarkColors) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val vm: LearnoViewModel = viewModel()
                    if (!vm.questionsLoaded && vm.isLoading) {
                        // First-time initialization
                        vm.initialize(applicationContext)
                    }
                    LearnoScreen(vm)
                }
            }
        }
    }
}

@Composable
fun LearnoScreen(vm: LearnoViewModel) {
    if (vm.showSettings) {
        SettingsScreen(vm)
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "learno",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = { vm.showSettings = true }) {
                Text("⚙", fontSize = 24.sp)
            }
            Text(
                text = "${vm.numberCorrect} / ${vm.numberAnswered}",
                color = MaterialTheme.colorScheme.outline
            )
        }

        if (vm.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return
        }

        if (!vm.questionsLoaded) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No characters found for this locale combination.",
                    color = MaterialTheme.colorScheme.outline)
            }
            return
        }

        // Prompt
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = vm.prompt.replace(' ', '\u00A0'),
                fontSize = 64.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }

        // Answer grid
        val cols = sqrt(vm.numAnswers.toDouble()).toInt()
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(4.dp)
        ) {
            itemsIndexed(vm.answers.toList()) { _, answer ->
                AnswerButton(
                    answer = answer,
                    isMistake = vm.mistakes.contains(answer),
                    isCorrectReveal = vm.selectedCorrectAnswer && answer == vm.getCorrectAnswer(),
                    showWeight = vm.showWeight || vm.mistakes.contains(answer),
                    weight = vm.getWeightForAnswer(answer),
                    hintText = if (vm.mistakes.contains(answer)) {
                        vm.reverseTransliterate(answer)
                    } else null,
                    onClick = { vm.selectAnswer(answer) }
                )
            }
        }

        // Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { vm.nextPrompt() }) {
                Text("⏭", fontSize = 28.sp)
            }
            IconButton(onClick = { vm.cycleNumAnswers() }) {
                Text(
                    when (vm.numAnswers) {
                        4 -> "2×2"
                        9 -> "3×3"
                        else -> "4×4"
                    },
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
fun AnswerButton(
    answer: String,
    isMistake: Boolean,
    isCorrectReveal: Boolean,
    showWeight: Boolean,
    weight: Int,
    hintText: String?,
    onClick: () -> Unit
) {
    val isFlipped = answer.startsWith(QuizEngine.INV_H)
    val displayText = answer.removePrefix(QuizEngine.INV_H).replace(' ', '\u00A0')

    val borderColor = when {
        isMistake -> MaterialTheme.colorScheme.error
        isCorrectReveal -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    val textColor = when {
        isMistake -> MaterialTheme.colorScheme.error
        isCorrectReveal -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    OutlinedButton(
        onClick = { if (!isMistake) onClick() },
        modifier = Modifier
            .aspectRatio(1f)
            .fillMaxWidth(),
        border = BorderStroke(2.dp, borderColor),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = textColor,
            containerColor = Color.Transparent
        ),
        contentPadding = PaddingValues(4.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Main answer text
            Text(
                text = displayText,
                fontSize = 28.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .then(
                        if (isFlipped) Modifier.graphicsLayer(scaleX = -1f)
                        else Modifier
                    ),
                color = textColor
            )

            // Weight indicator (bottom-end corner)
            if (showWeight) {
                Text(
                    text = "$weight",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                )
            }

            // Hint (top-end corner) — shows reverse transliteration when wrong
            if (hintText != null) {
                Text(
                    text = hintText,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                )
            }

            // Flip indicator
            if (isFlipped && isMistake) {
                Text(
                    text = "↔",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                )
            }
        }
    }
}
