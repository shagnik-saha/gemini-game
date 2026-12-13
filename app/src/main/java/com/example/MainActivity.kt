package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppScreen
import com.example.ui.GameViewModel
import com.example.ui.components.CrtScanlineOverlay
import com.example.ui.screens.NotebookDialog
import com.example.ui.screens.QuizScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.StageSelectScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.TitleScreen
import com.example.ui.screens.WorldSelectScreen
import com.example.ui.theme.CrtBlack
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.ProtocolVerifyTheme
import com.example.ui.theme.parseHexColor

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      ProtocolVerifyRoot()
    }
  }
}

@Composable
fun ProtocolVerifyRoot(vm: GameViewModel = viewModel()) {
  val state by vm.uiState.collectAsStateWithLifecycle()
  var showNotebook by rememberSaveable { mutableStateOf(false) }
  var showSettings by rememberSaveable { mutableStateOf(false) }
  var sandboxUnlockAll by rememberSaveable { mutableStateOf(false) }

  val activeWorld = state.selectedWorld
  val primaryColor = activeWorld?.let { parseHexColor(it.primaryHex, PhosphorGreen) } ?: PhosphorGreen
  val bgColor = activeWorld?.let { parseHexColor(it.bgHex, CrtBlack) } ?: CrtBlack
  val accentColor = activeWorld?.let { parseHexColor(it.accentHex, PhosphorGreen) } ?: ColorAccentDefault

  ProtocolVerifyTheme(
    primaryPhosphor = primaryColor,
    backgroundCrt = bgColor,
    accentPhosphor = accentColor,
  ) {
    Surface(
      modifier = Modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.background,
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        if (state.isLoadingArchive) {
          ArchiveLoadingOverlay(message = state.loadingMessage)
        } else {
          when (state.currentScreen) {
            AppScreen.TITLE -> TitleScreen(
              state = state,
              onStartClick = { vm.openWorldSelect() },
              onResumeClick = { vm.resumeSavedRun() },
              onOpenSettings = { showSettings = true },
            )

            AppScreen.WORLD_SELECT -> WorldSelectScreen(
              state = state,
              sandboxUnlockAll = sandboxUnlockAll,
              isWorldUnlocked = { vm.isWorldUnlocked(it) },
              onBack = { vm.navigateTo(AppScreen.TITLE) },
              onSelectWorld = { vm.selectWorld(it) },
              onOpenSettings = { showSettings = true },
            )

            AppScreen.STAGE_SELECT -> StageSelectScreen(
              state = state,
              sandboxUnlockAll = sandboxUnlockAll,
              isStageUnlocked = { w, s -> vm.isStageUnlocked(w, s) },
              onBack = { vm.navigateTo(AppScreen.WORLD_SELECT) },
              onStartStage = { w, s -> vm.startStage(w, s) },
            )

            AppScreen.TERMINAL -> TerminalScreen(
              state = state,
              onBack = { vm.navigateTo(AppScreen.STAGE_SELECT) },
              onSendQuestion = { q, challenge -> vm.submitQuestion(q, challenge) },
              onOpenNotebook = {
                vm.pauseTimer(true)
                showNotebook = true
              },
              onOpenSettings = {
                vm.pauseTimer(true)
                showSettings = true
              },
              onEnterQuiz = { vm.enterQuiz(false) },
            )

            AppScreen.QUIZ -> QuizScreen(
              state = state,
              onBackToStages = { vm.navigateTo(AppScreen.STAGE_SELECT) },
              onSelectOption = { vm.selectQuizOption(it) },
              onSubmitAnswer = { vm.submitQuizAnswer() },
              onAdvance = { vm.advanceQuiz() },
              onRetry = { vm.retryCurrentStage() },
              onProceedNext = { vm.proceedAfterQuizPass() },
            )
          }
        }

        if (showNotebook) {
          NotebookDialog(
            state = state,
            onDismiss = {
              showNotebook = false
              if (state.currentScreen == AppScreen.TERMINAL) vm.pauseTimer(false)
            },
          )
        }

        if (showSettings) {
          SettingsDialog(
            settings = state.settings,
            sandboxUnlockAll = sandboxUnlockAll,
            onToggleSandbox = { sandboxUnlockAll = it },
            onUpdateSettings = { vm.updateSettings(it) },
            onDismiss = {
              showSettings = false
              if (state.currentScreen == AppScreen.TERMINAL) vm.pauseTimer(false)
            },
          )
        }

        CrtScanlineOverlay(
          enabled = state.settings.crtScanlines,
          phosphorColor = primaryColor,
        )
      }
    }
  }
}

private val ColorAccentDefault = androidx.compose.ui.graphics.Color(0xFFA6FFD0)

@Composable
private fun ArchiveLoadingOverlay(message: String) {
  Box(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .border(2.dp, MaterialTheme.colorScheme.primary)
        .background(MaterialTheme.colorScheme.surface)
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
      Text(
        text = message,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = "OFFLINE NEURAL DATABASE · ZERO NETWORK REQUIRED",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
