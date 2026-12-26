package com.jerry155756294.powerampbridge.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController

@Composable
fun BridgeTheme(content: @Composable () -> Unit) {
  val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
  MochiTheme(controller = controller, content = content)
}
