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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EmotionState
import com.example.data.WorldProfile
import com.example.ui.AppScreen
import com.example.ui.GameUiState
import com.example.ui.components.PixelPortrait
import com.example.ui.components.RetroBadge
import com.example.ui.theme.PhosphorAmber
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.parseHexColor

@Composable
fun TitleScreen(
  state: GameUiState,
  onStartClick: () -> Unit,
  onResumeClick: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val clearedStages = state.stageProgress.values.count { it.cleared }
  val primary = MaterialTheme.colorScheme.primary

  Box(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(horizontal = 20.dp, vertical = 16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 560.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        RetroBadge(label = "OVERMIND AUDIT // 100% OFFLINE", color = primary)
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("settings_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Settings,
            contentDescription = "Settings",
            tint = primary,
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .border(2.dp, primary)
          .background(MaterialTheme.colorScheme.surface)
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "PROTOCOL: VERIFY",
          style = MaterialTheme.typography.displayLarge,
          color = primary,
        )
        Text(
          text = "EARTH VERDICT TERMINAL v12.0",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "An AI has conquered Earth and placed humanity on trial. Connect to 12 human witnesses under a ticking clock, ask free-form English questions, uncover hidden contradictions in your Retro Notebook, and pass the Overmind's final Quiz.",
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "HUMANITY VERIFIED: $clearedStages / 144 STAGES",
            style = MaterialTheme.typography.labelMedium,
            color = primary,
          )
          Text(
            text = "93,600 MEMORIES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        LinearProgressIndicator(
          progress = { clearedStages / 144f },
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp),
          color = primary,
          trackColor = primary.copy(alpha = 0.16f),
        )
      }

      if (state.resumableRun != null) {
        val wName = state.worlds.firstOrNull { it.id == state.resumableRun.worldId }?.name ?: "Subject"
        OutlinedButton(
          onClick = onResumeClick,
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("resume_button"),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = PhosphorAmber),
        ) {
          Icon(Icons.Default.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "RESUME UPLINK: $wName (STAGE ${state.resumableRun.stage})",
            style = MaterialTheme.typography.titleMedium,
          )
        }
      }

      Button(
        onClick = onStartClick,
        modifier = Modifier
          .fillMaxWidth()
          .height(56.dp)
          .testTag("start_button"),
        colors = ButtonDefaults.buttonColors(
          containerColor = primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      ) {
        Icon(Icons.Default.Terminal, contentDescription = null)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = "SELECT WORLD & WITNESS",
          style = MaterialTheme.typography.titleMedium,
        )
      }
    }
  }
}

@Composable
fun WorldSelectScreen(
  state: GameUiState,
  sandboxUnlockAll: Boolean,
  isWorldUnlocked: (Int) -> Boolean,
  onBack: () -> Unit,
  onSelectWorld: (WorldProfile) -> Unit,
  onOpenSettings: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val primary = MaterialTheme.colorScheme.primary

  Column(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = primary)
        }
        Column {
          Text("12 HUMAN WITNESSES", style = MaterialTheme.typography.headlineMedium, color = primary)
          Text(
            text = if (sandboxUnlockAll) "SANDBOX: ALL 12 WORLDS UNLOCKED" else "CLEAR STAGE 1 TO UNLOCK NEXT WORLD",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      IconButton(onClick = onOpenSettings, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = primary)
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(state.worlds, key = { it.id }) { world ->
        val unlocked = sandboxUnlockAll || isWorldUnlocked(world.id)
        val clearedInWorld = (1..12).count { st ->
          state.stageProgress["${world.id}_$st"]?.cleared == true
        }
        val wColor = parseHexColor(world.primaryHex, PhosphorGreen)
        val pointsPerDomain = 100 * world.id

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, if (unlocked) wColor.copy(alpha = 0.75f) else Color.Gray.copy(alpha = 0.35f))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = unlocked) { onSelectWorld(world) }
            .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          PixelPortrait(
            portraitStyle = world.portraitStyle,
            emotion = if (unlocked) EmotionState.CALM else EmotionState.GUARDED,
            isTalking = false,
            primaryPhosphor = if (unlocked) wColor else Color.Gray,
            modifier = Modifier.size(64.dp),
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "W${world.id}: ${world.name}",
                style = MaterialTheme.typography.titleMedium,
                color = if (unlocked) wColor else Color.Gray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (!unlocked) {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color.Gray, modifier = Modifier.size(18.dp))
              } else {
                RetroBadge(label = "$clearedInWorld/12", color = wColor)
              }
            }
            Text(
              text = "${world.role} · Age ${world.age}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = world.tagline,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (unlocked) 0.9f else 0.45f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${pointsPerDomain} pts/domain · ${pointsPerDomain * 12} total memories",
              style = MaterialTheme.typography.labelSmall,
              color = wColor.copy(alpha = if (unlocked) 0.85f else 0.4f),
            )
          }
        }
      }
    }
  }
}

@Composable
fun StageSelectScreen(
  state: GameUiState,
  sandboxUnlockAll: Boolean,
  isStageUnlocked: (Int, Int) -> Boolean,
  onBack: () -> Unit,
  onStartStage: (WorldProfile, Int) -> Unit,
) {
  BackHandler(onBack = onBack)
  val world = state.selectedWorld ?: return
  val wColor = parseHexColor(world.primaryHex, PhosphorGreen)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = wColor)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text("WORLD ${world.id}: ${world.name.uppercase()}", style = MaterialTheme.typography.headlineMedium, color = wColor)
        Text(
          text = "${world.location} · Cumulative Non-Repeating TDF Stages",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(state.worldDomains, key = { it.domainIndex }) { dom ->
        val stage = dom.domainIndex
        val unlocked = sandboxUnlockAll || isStageUnlocked(world.id, stage)
        val progress = state.stageProgress["${world.id}_$stage"]
        val activePoolCount = stage * 100 * world.id

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (unlocked) wColor.copy(alpha = 0.7f) else Color.Gray.copy(alpha = 0.3f))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = unlocked) { onStartStage(world, stage) }
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .border(1.dp, if (unlocked) wColor else Color.Gray),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "S$stage",
              style = MaterialTheme.typography.titleMedium,
              color = if (unlocked) wColor else Color.Gray,
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "+ ${dom.displayName}",
                style = MaterialTheme.typography.titleMedium,
                color = if (unlocked) MaterialTheme.colorScheme.onSurface else Color.Gray,
              )
              if (progress?.cleared == true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  Icon(Icons.Default.Verified, contentDescription = "Cleared", tint = wColor, modifier = Modifier.size(16.dp))
                  Text("${progress.bestQuizScore}/3", style = MaterialTheme.typography.labelSmall, color = wColor)
                }
              } else if (!unlocked) {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color.Gray, modifier = Modifier.size(16.dp))
              }
            }
            Text(
              text = dom.briefDesc,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Active Pool: $stage/12 Domains ($activePoolCount points)",
              style = MaterialTheme.typography.labelSmall,
              color = wColor.copy(alpha = if (unlocked) 0.8f else 0.4f),
            )
          }
        }
      }
    }
  }
}
