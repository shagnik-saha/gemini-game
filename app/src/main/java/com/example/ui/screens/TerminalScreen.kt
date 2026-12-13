package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ClaimStatus
import com.example.data.EmotionState
import com.example.data.MessageSender
import com.example.data.TerminalEntry
import com.example.ui.GameUiState
import com.example.ui.components.PixelPortrait
import com.example.ui.components.RetroBadge
import com.example.ui.components.TypewriterText
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.PhosphorRed
import com.example.ui.theme.parseHexColor

@Composable
fun TerminalScreen(
  state: GameUiState,
  onBack: () -> Unit,
  onSendQuestion: (String, Boolean) -> Unit,
  onOpenNotebook: () -> Unit,
  onOpenSettings: () -> Unit,
  onEnterQuiz: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val world = state.selectedWorld ?: return
  val primary = parseHexColor(world.primaryHex, PhosphorGreen)
  var inputText by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(state.transcript.size) {
    if (state.transcript.isNotEmpty()) {
      listState.animateScrollToItem(state.transcript.lastIndex)
    }
  }

  val mins = state.remainingSeconds / 60
  val secs = state.remainingSeconds % 60
  val timeFormatted = "%02d:%02d".format(mins, secs)
  val timerColor = when {
    state.remainingSeconds <= 30 -> PhosphorRed
    state.remainingSeconds <= 60 -> PhosphorAmber
    else -> primary
  }

  val discoveredInStage = state.discoveredNotes.count { it.domainIndex <= state.selectedStage }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .imePadding(),
  ) {
    // 1. Top Terminal HUD
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, primary.copy(alpha = 0.4f))
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit to Stages", tint = primary)
        }
        Column {
          Text(
            text = "W${world.id} · STAGE ${state.selectedStage}/12",
            style = MaterialTheme.typography.labelMedium,
            color = primary,
          )
          Text(
            text = timeFormatted,
            style = MaterialTheme.typography.headlineMedium,
            color = timerColor,
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
          onClick = onOpenNotebook,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("notebook_button"),
        ) {
          Icon(Icons.Default.Book, contentDescription = "Notebook", modifier = Modifier.size(16.dp), tint = primary)
          Spacer(modifier = Modifier.width(4.dp))
          Text("NOTES ($discoveredInStage)", style = MaterialTheme.typography.labelSmall, color = primary)
        }
        Button(
          onClick = onEnterQuiz,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          colors = ButtonDefaults.buttonColors(containerColor = PhosphorAmber, contentColor = Color(0xFF1A1000)),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("enter_quiz_button"),
        ) {
          Icon(Icons.Default.Gavel, contentDescription = "Start Quiz", modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("QUIZ", style = MaterialTheme.typography.labelSmall)
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Default.Settings, contentDescription = "Settings", tint = primary)
        }
      }
    }

    // 2. Subject Telemetry & Reactive Pixel Portrait
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
        .padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PixelPortrait(
        portraitStyle = world.portraitStyle,
        emotion = state.currentEmotion,
        isTalking = state.isTalking,
        primaryPhosphor = primary,
        modifier = Modifier.size(72.dp),
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = world.name.uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          RetroBadge(
            label = "STATE: ${state.currentEmotion.name}",
            color = emotionBadgeColor(state.currentEmotion, primary),
          )
        }
        Text(
          text = world.role,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("TRUST ${state.trust}%", style = MaterialTheme.typography.labelSmall, color = primary)
            LinearProgressIndicator(
              progress = { state.trust / 100f },
              modifier = Modifier.fillMaxWidth().height(4.dp),
              color = primary,
              trackColor = primary.copy(alpha = 0.15f),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("STRESS ${state.stress}%", style = MaterialTheme.typography.labelSmall, color = PhosphorAmber)
            LinearProgressIndicator(
              progress = { state.stress / 100f },
              modifier = Modifier.fillMaxWidth().height(4.dp),
              color = if (state.stress >= 70) PhosphorRed else PhosphorAmber,
              trackColor = PhosphorAmber.copy(alpha = 0.15f),
            )
          }
        }
      }
    }

    // Active TDF Domains Strip
    LazyRow(
      modifier = Modifier
        .fillMaxWidth()
        .background(Color.Black.copy(alpha = 0.35f))
        .padding(vertical = 5.dp),
      contentPadding = PaddingValues(horizontal = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      items(state.worldDomains.take(state.selectedStage), key = { it.domainIndex }) { dom ->
        RetroBadge(
          label = "${dom.domainIndex}. ${dom.displayName}",
          color = if (dom.domainIndex == state.selectedStage) primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Auto-Updating Notebook Toast Banner
    AnimatedVisibility(visible = state.lastNotebookBanner != null) {
      state.lastNotebookBanner?.let { msg ->
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(primary.copy(alpha = 0.15f))
            .border(1.dp, primary.copy(alpha = 0.6f))
            .clickable { onOpenNotebook() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Text(
            text = msg,
            style = MaterialTheme.typography.labelSmall,
            color = primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // 3. CRT Terminal Transcript
    LazyColumn(
      state = listState,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      itemsIndexed(state.transcript, key = { _, item -> item.id }) { index, entry ->
        val isNewestSubject = entry.sender == MessageSender.SUBJECT && index == state.transcript.lastIndex
        TerminalMessageCard(
          entry = entry,
          primary = primary,
          animateTypewriter = isNewestSubject,
          instantMode = state.settings.instantText,
        )
      }
    }

    // 4. Suggested Prompts + Press/Check Lie + Free-Form Input
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, primary.copy(alpha = 0.35f))
        .navigationBarsPadding()
        .padding(top = 6.dp, bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        item {
          Box(
            modifier = Modifier
              .border(1.dp, PhosphorAmber)
              .background(PhosphorAmber.copy(alpha = 0.15f))
              .clickable { onSendQuestion("", true) }
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .testTag("challenge_lie_button"),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(Icons.Default.Psychology, contentDescription = null, tint = PhosphorAmber, modifier = Modifier.size(14.dp))
              Text("PRESS / CHECK LIE", style = MaterialTheme.typography.labelSmall, color = PhosphorAmber)
            }
          }
        }
        items(state.suggestedPrompts) { prompt ->
          Box(
            modifier = Modifier
              .border(1.dp, primary.copy(alpha = 0.5f))
              .background(primary.copy(alpha = 0.08f))
              .clickable { onSendQuestion(prompt, false) }
              .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(prompt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = inputText,
          onValueChange = { inputText = it },
          placeholder = {
            Text(
              "Ask any English question...",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = primary,
            unfocusedBorderColor = primary.copy(alpha = 0.45f),
            cursorColor = primary,
          ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(
            onSend = {
              if (inputText.isNotBlank()) {
                onSendQuestion(inputText, false)
                inputText = ""
              }
            }
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("question_input"),
        )
        IconButton(
          onClick = {
            if (inputText.isNotBlank()) {
              onSendQuestion(inputText, false)
              inputText = ""
            }
          },
          modifier = Modifier
            .size(48.dp)
            .background(primary)
            .testTag("send_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "Send Question",
            tint = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }
    }
  }
}

@Composable
private fun TerminalMessageCard(
  entry: TerminalEntry,
  primary: Color,
  animateTypewriter: Boolean,
  instantMode: Boolean,
) {
  when (entry.sender) {
    MessageSender.SYSTEM -> {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, primary.copy(alpha = 0.35f))
          .background(primary.copy(alpha = 0.06f))
          .padding(10.dp),
      ) {
        Text(
          text = entry.text,
          style = MaterialTheme.typography.labelMedium,
          color = primary,
        )
      }
    }

    MessageSender.PLAYER -> {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box(
          modifier = Modifier
            .fillMaxWidth(0.86f)
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f))
            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f))
            .padding(10.dp),
        ) {
          Text(
            text = "> ${entry.text}",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }
    }

    MessageSender.SUBJECT -> {
      val borderCol = when {
        entry.claimStatus == ClaimStatus.CONTRADICTION -> PhosphorRed
        entry.isDeflection -> emotionBadgeColor(entry.emotion, primary)
        else -> primary.copy(alpha = 0.55f)
      }
      Column(
        modifier = Modifier
          .fillMaxWidth(0.92f)
          .border(1.dp, borderCol)
          .background(MaterialTheme.colorScheme.surface)
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          if (entry.isDeflection) {
            RetroBadge(label = "DEFLECTION: ${entry.emotion.name}", color = borderCol)
          } else {
            entry.domainLabel?.let { dom ->
              RetroBadge(label = dom.uppercase(), color = primary)
            }
            entry.claimStatus?.let { st ->
              val stCol = when (st) {
                ClaimStatus.VERIFIED -> primary
                ClaimStatus.CLAIMED -> PhosphorAmber
                ClaimStatus.CONTRADICTION -> PhosphorRed
              }
              RetroBadge(label = "[${st.name}]", color = stCol)
            }
          }
        }
        TypewriterText(
          fullText = entry.text,
          animate = animateTypewriter,
          instantMode = instantMode,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

private fun emotionBadgeColor(emotion: EmotionState, primary: Color): Color {
  return when (emotion) {
    EmotionState.ANGER -> PhosphorRed
    EmotionState.SHYNESS -> Color(0xFFFF88B8)
    EmotionState.CONFUSION -> PhosphorAmber
    EmotionState.SHOCK -> PhosphorCyan
    EmotionState.LYING -> Color(0xFFFF7A59)
    else -> primary
  }
}
