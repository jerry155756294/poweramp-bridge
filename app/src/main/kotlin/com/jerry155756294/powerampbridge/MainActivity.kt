package com.jerry155756294.powerampbridge

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.basic.Text as MochiText
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold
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
  val tabs = persistentListOf(
    MochiTabItem(stringResource(R.string.tab_connect)) { tint ->
      MochiLucideIcon("link", tint = tint)
    },
    MochiTabItem(stringResource(R.string.tab_diagnostics)) { tint ->
      MochiLucideIcon("code", tint = tint)
    }
  )

  MochiTabScaffold(
    items = tabs,
    adaptiveNavigation = false,
    collapseOnScroll = false,
    background = MochiTheme.colorScheme.background
  ) { index ->
    when (BridgeDestination.entries[index]) {
      BridgeDestination.Connect -> ConnectTab(uiState, settings, onStart, onStop, settingsRepository)
      BridgeDestination.Diagnostics -> DiagnosticsTab(uiState)
    }
  }
}

private enum class BridgeDestination(val titleRes: Int, val subtitleRes: Int) {
  Connect(R.string.tab_connect, R.string.tab_connect_subtitle),
  Diagnostics(R.string.tab_diagnostics, R.string.tab_diagnostics_subtitle)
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
  var portText by rememberSaveable(settings.port) { mutableStateOf(settings.port.toString()) }
  var addressesExpanded by rememberSaveable { mutableStateOf(false) }
  val serviceStatus = when {
    uiState.serviceStopping -> stringResource(R.string.service_restarting)
    running -> stringResource(R.string.service_ready)
    else -> stringResource(R.string.service_stopped)
  }

  MochiLazyLargeTitleScaffold(
    title = stringResource(R.string.tab_connect),
    subtitle = stringResource(R.string.tab_connect_subtitle),
    contentSpacing = 24.dp
  ) {
    item(key = "connection-address") {
      AddressCard(
        address = address,
        otherAddresses = uiState.localAddresses.drop(1),
        port = if (running) uiState.listenPort else settings.port,
        expanded = addressesExpanded,
        onToggleExpanded = { addressesExpanded = !addressesExpanded }
      )
    }

    item(key = "service-actions") {
      SectionCard(stringResource(R.string.service_section_title)) {
        StatusLine(stringResource(R.string.service_status_label), serviceStatus)
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          MochiButton(
            onClick = { onStart(uiState.serviceRunning) },
            enabled = !uiState.serviceStopping,
            modifier = Modifier.weight(1f),
            style = if (running) MochiButtonStyle.Tonal else MochiButtonStyle.Filled,
            content = {
              MochiText(stringResource(if (running) R.string.restart_bridge else R.string.start_bridge))
            }
          )
          MochiButton(
            onClick = onStop,
            enabled = !uiState.serviceStopping && uiState.serviceRunning,
            style = MochiButtonStyle.Text,
            content = { MochiText(stringResource(R.string.stop_bridge)) }
          )
        }
      }
    }

    item(key = "current-status") {
      SectionCard(stringResource(R.string.connection_status_title)) {
        StatusLine(
          stringResource(R.string.listener),
          stringResource(
            when {
              uiState.serviceStopping -> R.string.listener_restarting
              uiState.listenerActive -> R.string.online
              else -> R.string.offline
            }
          )
        )
        StatusLine(stringResource(R.string.client), uiState.activeClient ?: stringResource(R.string.none))
        StatusLine(
          stringResource(R.string.poweramp_availability),
          stringResource(if (uiState.powerampAvailable) R.string.connected else R.string.not_detected)
        )
        StatusLine(stringResource(R.string.playback_status), playbackStateLabel(uiState.playback.state))
        StatusLine(
          stringResource(R.string.position_sync),
          stringResource(if (uiState.positionSyncActive) R.string.in_progress else R.string.idle)
        )
      }
    }

    item(key = "network-settings") {
      Column(modifier = Modifier.fillMaxWidth()) {
        MochiText(
          stringResource(R.string.settings_network_title),
          modifier = Modifier.padding(start = 16.dp, bottom = 10.dp),
          style = MochiTheme.textStyles.labelLarge
        )
        MochiTextField(
          value = portText,
          onValueChange = {
            portText = it.filter(Char::isDigit)
            it.toIntOrNull()?.let { port -> scope.launch { repository.updatePort(port) } }
          },
          placeholder = stringResource(R.string.settings_port_label),
          supportingText = stringResource(R.string.settings_port_hint),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth()
        )
      }
    }

    item(key = "service-settings") {
      MochiListSection(header = stringResource(R.string.settings_service_title)) {
        SettingSwitch(stringResource(R.string.settings_start_on_boot), settings.startOnBoot) {
          scope.launch { repository.updateStartOnBoot(it) }
        }
        SettingSwitch(stringResource(R.string.settings_foreground_persistent), settings.foregroundPersistent) {
          scope.launch { repository.updateForegroundPersistent(it) }
        }
        MochiText(
          stringResource(R.string.settings_foreground_explanation),
          modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 14.dp),
          style = MochiTheme.textStyles.footnote
        )
      }
    }

    item(key = "battery-optimization") { BatteryOptimizationCard() }
    item(key = "project-credit") { ProjectCredit() }
  }
}

@Composable
private fun DiagnosticsTab(uiState: BridgeUiState) {
  val protocolTitle = stringResource(R.string.diagnostics_protocol_raw)
  val commandsTitle = stringResource(R.string.diagnostics_commands)
  val powerampTitle = stringResource(R.string.diagnostics_poweramp)
  val noEvents = stringResource(R.string.no_events)

  MochiLazyLargeTitleScaffold(
    title = stringResource(R.string.tab_diagnostics),
    contentSpacing = 24.dp
  ) {
    mochiListSection("protocol", header = protocolTitle) {
      if (uiState.recentProtocolEvents.isEmpty()) {
        row { MochiText(noEvents, modifier = Modifier.padding(horizontal = 16.dp)) }
      } else {
        rows(uiState.recentProtocolEvents) { entry -> EventRow(entry) }
      }
    }
    mochiListSection("commands", header = commandsTitle) {
      if (uiState.recentCommands.isEmpty()) {
        row { MochiText(noEvents, modifier = Modifier.padding(horizontal = 16.dp)) }
      } else {
        rows(uiState.recentCommands) { entry -> EventRow(entry) }
      }
    }
    mochiListSection("poweramp", header = powerampTitle) {
      if (uiState.recentPowerampEvents.isEmpty()) {
        row { MochiText(noEvents, modifier = Modifier.padding(horizontal = 16.dp)) }
      } else {
        rows(uiState.recentPowerampEvents) { entry -> EventRow(entry) }
      }
    }
  }
}

@Composable
private fun AddressCard(
  address: String?,
  otherAddresses: List<String>,
  port: Int,
  expanded: Boolean,
  onToggleExpanded: () -> Unit
) {
  MochiListCard {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
      MochiText(stringResource(R.string.connection_primary_address), style = MochiTheme.textStyles.labelLarge)
      if (address == null) {
        MochiText(
          stringResource(R.string.connection_no_address),
          modifier = Modifier.padding(top = 6.dp),
          style = MochiTheme.textStyles.body
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          MochiText(
            address,
            modifier = Modifier.weight(1f),
            style = MochiTheme.textStyles.titleLarge.copy(fontWeight = FontWeight.Bold)
          )
          CopyButton(address)
        }
        MochiText(
          stringResource(R.string.connection_port, port),
          modifier = Modifier.padding(top = 4.dp),
          style = MochiTheme.textStyles.footnote
        )
        MochiText(
          stringResource(R.string.connection_address_hint),
          modifier = Modifier.padding(top = 6.dp),
          style = MochiTheme.textStyles.footnote
        )
      }
      if (otherAddresses.isNotEmpty()) {
        val arrowRotation by animateFloatAsState(
          targetValue = if (expanded) 90f else 0f,
          label = "otherAddressesArrow"
        )
        MochiListRow(
          title = stringResource(R.string.connection_other_addresses, otherAddresses.size),
          onClick = onToggleExpanded,
          trailing = {
            MochiIconButton(
              onClick = onToggleExpanded,
              style = MochiButtonStyle.Text,
              size = 40.dp,
              content = {
                MochiLucideIcon(
                  "chevron-right",
                  modifier = Modifier.graphicsLayer { rotationZ = arrowRotation },
                  contentDescription = null
                )
              }
            )
          },
          modifier = Modifier.padding(top = 8.dp)
        )
        if (expanded) {
          otherAddresses.forEach { otherAddress ->
            ReadOnlyAddressField(otherAddress)
          }
        }
      }
    }
  }
}

@Composable
private fun ReadOnlyAddressField(address: String) {
  val context = LocalContext.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(modifier = Modifier.weight(1f)) {
      MochiTextField(
        value = address,
        onValueChange = {},
        enabled = false,
        clearButton = false,
        colors = MochiTextFieldDefaults.colors(content = Color.Transparent),
        modifier = Modifier
          .fillMaxWidth()
          .clickable { context.copyBridgeAddress(address) }
      )
      MochiText(
        address,
        modifier = Modifier
          .align(Alignment.CenterStart)
          .padding(start = 16.dp, end = 62.dp),
        color = MochiTheme.colorScheme.onSurface,
        style = MochiTheme.textStyles.body,
        maxLines = 1
      )
      MochiIconButton(
        onClick = { context.copyBridgeAddress(address) },
        style = MochiButtonStyle.Text,
        size = 40.dp,
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
        content = {
          MochiLucideIcon("link", contentDescription = stringResource(R.string.connection_copy_address))
        }
      )
    }
  }
}

@Composable
private fun CopyButton(value: String) {
  val context = LocalContext.current
  MochiButton(
    onClick = { context.copyBridgeAddress(value) },
    style = MochiButtonStyle.Tonal,
    content = { MochiText(stringResource(R.string.connection_copy_address)) }
  )
}

@Composable
private fun ProjectCredit() {
  val context = LocalContext.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 4.dp, bottom = 24.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically
  ) {
    MochiText(
      stringResource(R.string.project_credit_prefix),
      style = MochiTheme.textStyles.footnote,
      color = MochiTheme.colorScheme.onSurfaceVariant
    )
    MochiText(
      "jerry155756294",
      modifier = Modifier.clickable {
        runCatching {
          context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/jerry155756294")))
        }
      },
      style = MochiTheme.textStyles.footnote.copy(textDecoration = TextDecoration.Underline),
      color = MochiTheme.colorScheme.primary
    )
  }
}

private fun Context.copyBridgeAddress(value: String) {
  getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
    ClipData.newPlainText("Poweramp Bridge", value)
  )
}

@Composable
private fun EventRow(entry: LogEntry) {
  MochiListRow(title = entry.timestamp, subtitle = entry.message)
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
