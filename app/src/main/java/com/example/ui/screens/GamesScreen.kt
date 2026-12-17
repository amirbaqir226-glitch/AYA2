package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.GameChoice
import com.example.model.PlayableGameSession
import com.example.viewmodel.TicTacToeState

@Composable
fun GamesScreen(
    settings: AppSettings,
    ticTacToe: TicTacToeState,
    playableGame: PlayableGameSession?,
    gameLoading: Boolean,
    onPlayTicTacToe: (Int) -> Unit,
    onResetTicTacToe: () -> Unit,
    onStartIdeaGame: (String) -> Unit,
    onChooseGameOption: (GameChoice) -> Unit
) {
    val isArabic = settings.useArabicUi
    var gameIdeaInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Turn Any Game Idea / Name into a Playable Game
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) "حوّل أي فكرة أو اسم لعبة إلى لعبة حقيقية 🎮" else "Turn Any Game Idea into a Playable Game 🎮",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = gameIdeaInput,
                        onValueChange = { gameIdeaInput = it },
                        label = { Text(if (isArabic) "اكتب اسم أو فكرة اللعبة" else "Game title or idea") },
                        placeholder = { Text(if (isArabic) "مثال: محقق جرائم في بغداد / نجاة في الفضاء" else "Baghdad Mystery Detective") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("game_idea_input"),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "محقق أسرار في بغداد",
                            "مغامرة النجاة في الفضاء",
                            "تحدي المليون مع ${settings.robotName}"
                        ).forEach { preset ->
                            AssistChip(onClick = { gameIdeaInput = preset }, label = { Text(preset) })
                        }
                    }

                    Button(
                        onClick = { onStartIdeaGame(gameIdeaInput) },
                        enabled = !gameLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_idea_game_btn")
                    ) {
                        if (gameLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(if (isArabic) "ابدأ اللعب الآن" else "Build & Play")
                    }

                    playableGame?.let { session ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(session.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "الجولة ${session.round}/${session.maxRounds}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("HP: ${session.hp}%", style = MaterialTheme.typography.labelSmall)
                                    LinearProgressIndicator(
                                        progress = { session.hp / 100f },
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 8.dp)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    Text(
                                        "النقاط: ${session.score}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(session.narrative, style = MaterialTheme.typography.bodyLarge)

                                if (session.finished) {
                                    Text(
                                        text = if (isArabic) "انتهت المغامرة! نتيجتك النهائية: ${session.score} نقطة 🏆" else "Game Over! Score: ${session.score}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedButton(onClick = { onStartIdeaGame(session.title) }) {
                                        Text(if (isArabic) "لعب مرة ثانية" else "Play Again")
                                    }
                                } else {
                                    session.choices.forEach { choice ->
                                        OutlinedButton(
                                            onClick = { onChooseGameOption(choice) },
                                            enabled = !gameLoading,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(choice.label, modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Classic 1v1 X-O vs AYA
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isArabic) "تحدي X-O ضد ${settings.robotName} (1v1)" else "1v1 Tic-Tac-Toe vs ${settings.robotName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ticTacToe.statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(onClick = onResetTicTacToe) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isArabic) "جديد" else "Reset")
                        }
                    }

                    Text(
                        text = if (isArabic) "فوزك: ${ticTacToe.userWins}  |  فوز ${settings.robotName}: ${ticTacToe.ayaWins}" else "You: ${ticTacToe.userWins} | ${settings.robotName}: ${ticTacToe.ayaWins}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in 0..2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (col in 0..2) {
                                    val idx = row * 3 + col
                                    val cell = ticTacToe.board[idx]
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(
                                            1.dp,
                                            when (cell) {
                                                "X" -> MaterialTheme.colorScheme.primary
                                                "O" -> MaterialTheme.colorScheme.secondary
                                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1.1f)
                                            .clickable(enabled = cell.isEmpty() && !ticTacToe.finished) {
                                                onPlayTicTacToe(idx)
                                            }
                                            .testTag("ttt_cell_$idx")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = cell,
                                                style = MaterialTheme.typography.displayLarge,
                                                color = if (cell == "X") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
