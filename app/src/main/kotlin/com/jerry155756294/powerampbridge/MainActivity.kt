package com.jerry155756294.powerampbridge

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jerry155756294.powerampbridge.bridge.BridgeService
import com.jerry155756294.powerampbridge.bridge.BridgeUiState
import com.jerry155756294.powerampbridge.bridge.LogEntry
import com.jerry155756294.powerampbridge.data.BridgeSettings
import com.jerry155756294.powerampbridge.data.BridgeSettingsRepository
import com.jerry155756294.powerampbridge.ui.BridgeTheme
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiText
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {
  private val notificationPermission =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
  private val mediaAudioPermission =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

  override fun onCreate(savedInstanceState: Bundle?) {
    mochiEnableEdgeToEdge()
    super.onCreate(savedInstanceState)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
      mediaAudioPermission.launch(Manifest.permission.READ_MEDIA_AUDIO)
    } else {
      mediaAudioPermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    val app = application as BridgeApplication
    setContent {
      BridgeTheme {
        BridgeApp(
          state = app.appContainer.stateRepository.state,
          settingsRepository = app.appContainer.settingsRepository,
          onStart = { serviceRunning -> BridgeService.startOrRestart(this, serviceRunning) },
          onStop = { BridgeService.stop(this) }
        )
      }
    }
    BridgeService.start(this)
  }
}

@Composable
private fun BridgeApp(
  state: StateFlow<BridgeUiState>,
  settingsRepository: BridgeSettingsRepository,
  onStart: (serviceRunning: Boolean) -> Unit,
  onStop: () -> Unit
) {
  val uiState by state.collectAsStateWithLifecycle()
  val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = BridgeSettings())
  var selectedDestination by remember { mutableStateOf(BridgeDestination.Connect) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MochiTheme.colorScheme.background)
      .navigationBarsPadding()
  ) {
    Box(modifier = Modifier.weight(1f)) {
      when (selectedDestination) {
        BridgeDestination.Connect -> ConnectTab(uiState, settings, onStart, onStop, settingsRepository)
        BridgeDestination.Diagnostics -> DiagnosticsTab(uiState)
      }
    }
    BottomNavigationBar(selectedDestination) { selectedDestination = it }
  }
}

private enum class BridgeDestination(val titleRes: Int, val subtitleRes: Int) {
  Connect(R.string.tab_connect, R.string.tab_connect_subtitle),
  Diagnostics(R.string.tab_diagnostics, R.string.tab_diagnostics_subtitle)
}

@Composable
private fun BottomNavigationBar(
  selectedDestination: BridgeDestination,
  onSelectDestination: (BridgeDestination) -> Unit
) {
  MochiSurface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
  ) {
    Row(
      modifier = Modifier.padding(6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      BridgeDestination.entries.forEach { destination ->
        MochiButton(
          onClick = { onSelectDestination(destination) },
          modifier = Modifier.weight(1f),
          style = if (selectedDestination == destination) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
          content = { MochiText(stringResource(destination.titleRes)) }
        )
      }
    }
  }
}

@Composable
private fun ConnectTab(
  uiState: BridgeUiState,
  settings: BridgeSettings,
  onStart: (serviceRunning: Boolean) -> Unit,
  onStop: () -> Unit,
  repository: BridgeSettingsRepository
) {
  val running = uiState.listenerActive
  val address = uiState.localAddresses.firstOrNull()
  val scope = rememberCoroutineScope()
  var portText by remember(settings.port) { mutableStateOf(settings.port.toString()) }
  val serviceStatus = when {
    uiState.serviceStopping -> stringResource(R.string.service_restarting)
    running -> stringResource(R.string.service_ready)
    else -> stringResource(R.string.service_stopped)
  }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    ScreenHero(
      destination = BridgeDestination.Connect,
      accent = serviceStatus,
      summary = stringResource(if (uiState.activeClient == null) R.string.connection_none else R.string.connection_active)
    )

    SectionCard(stringResource(R.string.connection_address_title)) {
      if (address == null) {
        MochiText(stringResource(R.string.connection_no_address))
      } else {
        MochiText(
          text = "$address:${if (running) uiState.listenPort else settings.port}",
          style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.Bold)
        )
        MochiText(stringResource(R.string.connection_address_hint), style = MochiTheme.textStyles.footnote)
      }
      uiState.localAddresses.drop(1).forEach { extraAddress ->
        StatusLine(stringResource(R.string.connection_other_address), "$extraAddress:${settings.port}")
      }
    }

    ServiceActionRow(uiState.serviceRunning, uiState.serviceStopping, onStart, onStop)
    StatusHighlights(uiState)

    SectionCard(stringResource(R.string.poweramp_section_title)) {
      StatusLine(
        stringResource(R.string.poweramp_availability),
        stringResource(if (uiState.powerampAvailable) R.string.connected else R.string.not_detected)
      )
      StatusLine(stringResource(R.string.playback_status), playbackStateLabel(uiState.playback.state))
    }

    SectionCard(stringResource(R.string.settings_network_title)) {
      MochiTextField(
        value = portText,
        onValueChange = {
          portText = it.filter(Char::isDigit)
          portText.toIntOrNull()?.let { port -> scope.launch { repository.updatePort(port) } }
        },
        placeholder = stringResource(R.string.settings_port_label),
        supportingText = stringResource(R.string.settings_port_hint),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
      )
    }

    SectionCard(stringResource(R.string.settings_service_title)) {
      SettingSwitch(stringResource(R.string.settings_start_on_boot), settings.startOnBoot) {
        scope.launch { repository.updateStartOnBoot(it) }
      }
      SettingSwitch(stringResource(R.string.settings_foreground_persistent), settings.foregroundPersistent) {
        scope.launch { repository.updateForegroundPersistent(it) }
      }
      MochiText(stringResource(R.string.settings_foreground_explanation), style = MochiTheme.textStyles.footnote)
    }

    BatteryOptimizationCard()
  }
}

@Composable
private fun DiagnosticsTab(uiState: BridgeUiState) {
  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    ScreenHero(
      destination = BridgeDestination.Diagnostics,
      accent = stringResource(R.string.diagnostics_protocol_raw),
      summary = stringResource(R.string.diagnostics_summary)
    )
    SectionCard(stringResource(R.string.diagnostics_protocol_raw)) { EventList(uiState.recentProtocolEvents) }
    SectionCard(stringResource(R.string.diagnostics_commands)) { EventList(uiState.recentCommands) }
    SectionCard(stringResource(R.string.diagnostics_poweramp)) { EventList(uiState.recentPowerampEvents) }
  }
}

@Composable
private fun ScreenHero(destination: BridgeDestination, accent: String, summary: String) {
  MochiSurface(
    modifier = Modifier.fillMaxWidth(),
    color = MochiTheme.colorScheme.primaryContainer,
    contentColor = MochiTheme.colorScheme.onPrimaryContainer
  ) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      MochiText(stringResource(R.string.app_name), style = MochiTheme.textStyles.labelLarge)
      MochiText(
        stringResource(destination.titleRes),
        style = MochiTheme.textStyles.largeTitle.copy(fontWeight = FontWeight.Bold)
      )
      MochiText(stringResource(destination.subtitleRes), style = MochiTheme.textStyles.body)
      MochiSurface(
        color = MochiTheme.colorScheme.surface.copy(alpha = 0.78f),
        contentColor = MochiTheme.colorScheme.onSurface
      ) {
        MochiText(
          "$accent | $summary",
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          style = MochiTheme.textStyles.body
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusHighlights(uiState: BridgeUiState) {
  FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    HighlightChip(
      stringResource(R.string.listener),
      stringResource(
        when {
          uiState.serviceStopping -> R.string.listener_restarting
          uiState.listenerActive -> R.string.online
          else -> R.string.offline
        }
      )
    )
    HighlightChip(stringResource(R.string.client), uiState.activeClient ?: stringResource(R.string.none))
    HighlightChip(stringResource(R.string.playback), playbackStateLabel(uiState.playback.state))
    HighlightChip(
      stringResource(R.string.position_sync),
      stringResource(if (uiState.positionSyncActive) R.string.in_progress else R.string.idle)
    )
  }
}

@Composable
private fun HighlightChip(label: String, value: String) {
  MochiSurface(color = MochiTheme.colorScheme.surfaceVariant) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      MochiText(label, style = MochiTheme.textStyles.labelMedium)
      MochiText(
        value,
        style = MochiTheme.textStyles.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun ServiceActionRow(
  serviceRunning: Boolean,
  serviceStopping: Boolean,
  onStart: (serviceRunning: Boolean) -> Unit,
  onStop: () -> Unit
) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    MochiButton(
      onClick = { onStart(serviceRunning) },
      enabled = !serviceStopping,
      modifier = Modifier.weight(1f),
      content = { MochiText(stringResource(if (serviceRunning) R.string.restart_bridge else R.string.start_bridge)) }
    )
    MochiButton(
      onClick = onStop,
      enabled = !serviceStopping,
      modifier = Modifier.weight(1f),
      style = MochiButtonStyle.Text,
      content = { MochiText(stringResource(R.string.stop_bridge)) }
    )
  }
}

@Composable
private fun EventList(events: List<LogEntry>) {
  if (events.isEmpty()) {
    MochiText(stringResource(R.string.no_events))
    return
  }
  events.forEach { entry ->
    MochiListRow(title = entry.timestamp, subtitle = entry.message)
  }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
  MochiListSection(header = title, content = content)
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  MochiListRow(title = label, trailing = { MochiSwitch(checked = checked, onCheckedChange = onCheckedChange) })
}

@Composable
private fun StatusLine(label: String, value: String) {
  MochiListRow(title = label, value = value)
}

@Composable
private fun BatteryOptimizationCard() {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var isExempt by remember { mutableStateOf(context.isIgnoringBatteryOptimizations()) }

  DisposableEffect(context, lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) isExempt = context.isIgnoringBatteryOptimizations()
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  if (isExempt) return

  SectionCard(stringResource(R.string.settings_background_title)) {
    MochiText(
      stringResource(R.string.settings_background_restricted),
      style = MochiTheme.textStyles.titleSmall.copy(fontWeight = FontWeight.SemiBold)
    )
    MochiText(stringResource(R.string.settings_background_restricted_summary), style = MochiTheme.textStyles.footnote)
    MochiButton(
      onClick = {
        context.requestBatteryOptimizationExemption()
        isExempt = context.isIgnoringBatteryOptimizations()
      },
      modifier = Modifier.fillMaxWidth(),
      content = { MochiText(stringResource(R.string.settings_allow_unrestricted)) }
    )
  }
}

private fun Context.isIgnoringBatteryOptimizations(): Boolean {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
  return getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) ?: false
}

private fun Context.requestBatteryOptimizationExemption() {
  val packageUri = Uri.parse("package:$packageName")
  val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !isIgnoringBatteryOptimizations()) {
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(packageUri)
  } else {
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(packageUri)
  }
  runCatching { startActivity(intent) }
    .onFailure { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(packageUri)) }
}

@Composable
private fun playbackStateLabel(state: String): String = when (state) {
  "playing" -> stringResource(R.string.playing)
  "paused" -> stringResource(R.string.paused)
  "stopped" -> stringResource(R.string.stopped)
  else -> state
}
