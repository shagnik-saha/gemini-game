package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ClaimStatus
import com.example.data.UserSettings
import com.example.ui.GameUiState
import com.example.ui.components.RetroBadge
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.PhosphorRed
import com.example.ui.theme.parseHexColor

@Composable
fun NotebookDialog(
  state: GameUiState,
  onDismiss: () -> Unit,
) {
  val world = state.selectedWorld ?: return
  val primary = parseHexColor(world.primaryHex, PhosphorGreen)
  var selectedDomainIdx by remember { mutableIntStateOf(state.selectedStage) }
  val targetDomain = state.worldDomains.firstOrNull { it.domainIndex == selectedDomainIdx }
  val domainNotes = state.discoveredNotes.filter { it.domainIndex == selectedDomainIdx }
  val totalInDomain = 100 * world.id

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .fillMaxHeight(0.86f)
        .border(2.dp, primary)
        .background(MaterialTheme.colorScheme.background)
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("RETRO NOTEBOOK // ${world.name.uppercase()}", style = MaterialTheme.typography.titleLarge, color = primary)
          Text(
            "STAGE ${state.selectedStage} ACTIVE · ${state.discoveredNotes.count { it.domainIndex <= state.selectedStage }} LOGGED",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Default.Close, contentDescription = "Close Notebook", tint = primary)
        }
      }

      // Domain Tabs (Unlocked vs Sealed)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(state.worldDomains, key = { it.domainIndex }) { dom ->
          val unlocked = dom.domainIndex <= state.selectedStage
          val isSelected = dom.domainIndex == selectedDomainIdx
          val count = state.discoveredNotes.count { it.domainIndex == dom.domainIndex }
          Box(
            modifier = Modifier
              .border(1.dp, if (isSelected) primary else primary.copy(alpha = 0.3f))
              .background(if (isSelected) primary.copy(alpha = 0.22f) else Color.Transparent)
              .clickable(enabled = unlocked) { selectedDomainIdx = dom.domainIndex }
              .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(
              text = if (unlocked) "${dom.domainIndex}. ${dom.displayName} ($count)" else "${dom.domainIndex}. [SEALED]",
              style = MaterialTheme.typography.labelSmall,
              color = if (unlocked) primary else Color.Gray,
            )
          }
        }
      }

      targetDomain?.let { dom ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(dom.briefDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
          Spacer(modifier = Modifier.width(8.dp))
          RetroBadge(label = "${domainNotes.size}/$totalInDomain", color = primary)
        }
      }

      if (domainNotes.isEmpty()) {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .border(1.dp, primary.copy(alpha = 0.25f))
            .padding(20.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "No entries logged under this domain yet.\nAsk ${world.name} questions in the terminal to uncover memories here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(domainNotes, key = { it.factId }) { note ->
            val stCol = when (note.status) {
              ClaimStatus.VERIFIED -> primary
              ClaimStatus.CLAIMED -> PhosphorAmber
              ClaimStatus.CONTRADICTION -> PhosphorRed
            }
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, stCol.copy(alpha = 0.6f))
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              RetroBadge(
                label = when (note.status) {
                  ClaimStatus.VERIFIED -> "[VERIFIED]"
                  ClaimStatus.CLAIMED -> "[CLAIMED — CHALLENGE WITH LIE CHECK]"
                  ClaimStatus.CONTRADICTION -> "[CONTRADICTION!]"
                },
                color = stCol,
              )
              Text(note.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
          }
        }
      }
    }
  }
}

@Composable
fun QuizScreen(
  state: GameUiState,
  onBackToStages: () -> Unit,
  onSelectOption: (Int) -> Unit,
  onSubmitAnswer: () -> Unit,
  onAdvance: () -> Unit,
  onRetry: () -> Unit,
  onProceedNext: () -> Unit,
) {
  BackHandler(onBack = onBackToStages)
  val world = state.selectedWorld ?: return
  val primary = parseHexColor(world.primaryHex, PhosphorGreen)
  val quiz = state.quiz

  Box(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 600.dp)
        .border(2.dp, primary)
        .background(MaterialTheme.colorScheme.surface)
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (quiz.isFinished) {
        val verdictColor = if (quiz.passed) primary else PhosphorRed
        Text(
          text = if (quiz.passed) "VERDICT: HUMANITY SURVIVES" else "VERDICT: ANNIHILATION",
          style = MaterialTheme.typography.displayLarge,
          color = verdictColor,
        )
        Text(
          text = "Score: ${quiz.correctCount} / ${quiz.questions.size} Verified · ${world.name} (Stage ${state.selectedStage})",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = if (quiz.passed) {
            "Your dossier held under Overmind scrutiny. Humanity retains another cycle—and the next domain is ready to unlock."
          } else {
            "Insufficient verification. The Overmind rejected the dossier—review your Retro Notebook and question ${world.name} again."
          },
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = onBackToStages,
            modifier = Modifier.weight(1f).height(50.dp),
          ) {
            Text("STAGES", style = MaterialTheme.typography.labelMedium)
          }
          if (quiz.passed) {
            Button(
              onClick = onProceedNext,
              colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = MaterialTheme.colorScheme.onPrimary),
              modifier = Modifier.weight(1f).height(50.dp).testTag("quiz_next_button"),
            ) {
              Text(if (state.selectedStage < 12) "NEXT STAGE" else "NEXT WORLD", style = MaterialTheme.typography.labelMedium)
            }
          } else {
            Button(
              onClick = onRetry,
              colors = ButtonDefaults.buttonColors(containerColor = PhosphorRed, contentColor = Color.White),
              modifier = Modifier.weight(1f).height(50.dp).testTag("quiz_retry_button"),
            ) {
              Text("RETRY STAGE", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      } else {
        val q = quiz.questions.getOrNull(quiz.currentIndex)
        if (q == null) {
          Text("No quiz questions loaded.", color = PhosphorRed)
          Button(onClick = onBackToStages) { Text("BACK") }
          return@Column
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RetroBadge(label = "OVERMIND QUIZ · Q${quiz.currentIndex + 1}/${quiz.questions.size}", color = primary)
          Text("NEED 2/3 TO PASS", style = MaterialTheme.typography.labelSmall, color = PhosphorAmber)
        }

        Text(q.prompt, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          q.options.forEachIndexed { idx, optText ->
            val isSelected = quiz.selectedOption == idx
            val borderCol = when {
              quiz.isSubmitted && idx == q.correctIndex -> primary
              quiz.isSubmitted && isSelected && idx != q.correctIndex -> PhosphorRed
              isSelected -> MaterialTheme.colorScheme.secondary
              else -> primary.copy(alpha = 0.35f)
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, borderCol)
                .background(if (isSelected) borderCol.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(enabled = !quiz.isSubmitted) { onSelectOption(idx) }
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text("${'A' + idx}.", style = MaterialTheme.typography.titleMedium, color = borderCol)
              Text(optText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
          }
        }

        if (quiz.isSubmitted) {
          val ok = quiz.selectedOption == q.correctIndex
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, if (ok) primary else PhosphorRed)
              .background((if (ok) primary else PhosphorRed).copy(alpha = 0.12f))
              .padding(10.dp),
          ) {
            Text(
              text = (if (ok) "VERIFIED: " else "MISMATCH: ") + q.explanation,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        Button(
          onClick = if (quiz.isSubmitted) onAdvance else onSubmitAnswer,
          enabled = quiz.selectedOption != null,
          colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = MaterialTheme.colorScheme.onPrimary),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("quiz_action_button"),
        ) {
          Text(
            text = when {
              !quiz.isSubmitted -> "SUBMIT ANSWER"
              quiz.currentIndex + 1 < quiz.questions.size -> "NEXT QUESTION"
              else -> "VIEW OVERMIND VERDICT"
            },
            style = MaterialTheme.typography.titleMedium,
          )
        }
      }
    }
  }
}

@Composable
fun SettingsDialog(
  settings: UserSettings,
  sandboxUnlockAll: Boolean,
  onToggleSandbox: (Boolean) -> Unit,
  onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
  onDismiss: () -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  Dialog(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(2.dp, primary)
        .background(MaterialTheme.colorScheme.background)
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("TERMINAL SETTINGS", style = MaterialTheme.typography.headlineMedium, color = primary)

      SettingToggleRow("CRT Scanline Effect", settings.crtScanlines) { v ->
        onUpdateSettings { it.copy(crtScanlines = v) }
      }
      SettingToggleRow("8-Bit Retro Sound FX", settings.sfxEnabled) { v ->
        onUpdateSettings { it.copy(sfxEnabled = v) }
      }
      SettingToggleRow("Instant Text (Skip Typewriter)", settings.instantText) { v ->
        onUpdateSettings { it.copy(instantText = v) }
      }
      SettingToggleRow("Relaxed Timer (+90s Accessibility)", settings.relaxedTimer) { v ->
        onUpdateSettings { it.copy(relaxedTimer = v) }
      }
      SettingToggleRow("Unlock All 12 Worlds & Stages", sandboxUnlockAll) { v ->
        onToggleSandbox(v)
      }

      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("DONE", style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}

@Composable
private fun SettingToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f).padding(end = 8.dp),
    )
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
