package com.eclipsevault.lkrmvr

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences

@Composable
fun PreferencesScreen(p: Preferences, model: ConverterModel, back: () -> Unit, update: () -> Unit) {
    val stage by model.stage.collectAsState()
    val uri = LocalUriHandler.current
    Column(Modifier.widthIn(max = 580.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Text("Settings", fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
        Group("Appearance") {
            Choice(listOf("Dark","Light","System"), p[themeKey] ?: "Dark") { model.save(themeKey, it) }
            Text("MVR decimal places")
            Choice(listOf("0","2","3","4"), (p[decimals] ?: 2).toString()) { model.save(decimals, it.toInt()) }
        }
        Group("Amount entry") {
            Toggle("Custom number pad", p[customKeypad] != false) { model.save(customKeypad, it) }
            AnimatedVisibility(visible = p[customKeypad] != false) {
                Toggle("Number pad haptics", p[keypadHaptics] != false) { model.save(keypadHaptics, it) }
            }
            Toggle("Open keyboard on launch", p[keyboard] != false) { model.save(keyboard, it) }
            Toggle("Select amount on return", p[selectOnReturn] != false) { model.save(selectOnReturn, it) }
        }
        Group("Exchange rate") {
            Toggle("Daily background refresh", p[daily] != false) { model.save(daily, it) }
            Text("Frankfurter supplies the reference rate. Your bank or card rate may differ.", color = muted)
            Text("Fallback rates by ExchangeRate-API ↗", Modifier.clickable { uri.openUri("https://www.exchangerate-api.com/") },
                color = palette.primary)
        }
        Group("LKR to MVR  ·  " + BuildConfig.VERSION_NAME) {
            Text("Created by Ahmed Solah")
            Button(onClick = update, modifier = Modifier.fillMaxWidth()) {
                Text(if (stage == Stage.Available) "Update available" else "App updates")
            }
            Text("What’s new in 1.3.0", fontWeight = FontWeight.SemiBold)
            Text("Return to the converter and type a new price to replace the selected amount.", color = muted)
        }
    }
}

@Composable
private fun Group(title: String, body: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, color = palette.primary, fontWeight = FontWeight.SemiBold)
            body()
        }
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { change(!value) }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(value, change)
    }
}

@Composable
private fun Choice(options: List<String>, current: String, choose: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(palette.surfaceVariant, CircleShape).padding(4.dp)) {
        options.forEach {
            val color by animateColorAsState(if (it == current) palette.primary else palette.surfaceVariant)
            Surface(onClick = { choose(it) }, modifier = Modifier.weight(1f), shape = CircleShape, color = color,
                contentColor = if (it == current) palette.onPrimary else palette.onSurface) {
                Box(Modifier.heightIn(min = 42.dp), contentAlignment = Alignment.Center) { Text(it) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(model: ConverterModel, stage: Stage, close: () -> Unit) {
    val progress by model.progress.collectAsState()
    val smooth by animateFloatAsState(progress, tween(220))
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = close, containerColor = palette.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(86.dp).background(palette.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                if (stage == Stage.Checking) CircularProgressIndicator(Modifier.fillMaxSize())
                if (stage == Stage.Downloading) CircularProgressIndicator({ smooth }, Modifier.fillMaxSize())
                AnimatedContent(stage) {
                    if (it == Stage.Downloading) Text("${(smooth*100).toInt()}%", color = palette.primary)
                    else Icon(when (it) {
                        Stage.Current, Stage.Ready -> Icons.Default.Check
                        Stage.Error -> Icons.Default.Refresh
                        else -> Icons.Default.KeyboardArrowDown
                    }, null, Modifier.size(34.dp), tint = palette.primary)
                }
            }
            AnimatedContent(stage) { step ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(when (step) {
                        Stage.Checking -> "Checking GitHub…"
                        Stage.Current -> "You’re up to date"
                        Stage.Available -> "Update to " + model.release?.tag
                        Stage.Downloading -> "Downloading update"
                        Stage.Ready -> "Ready to install"
                        Stage.Error -> "Update unavailable"
                    }, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                    Text("LKR to MVR  ·  " + BuildConfig.VERSION_NAME, color = muted)
                    if (step == Stage.Available) {
                        Text(model.release?.notes.orEmpty())
                        Button(onClick = model::download) { Text("Download APK") }
                    }
                    if (step == Stage.Error) Text("Couldn’t retrieve or verify the release. Check your connection and try again.")
                    if (step == Stage.Current || step == Stage.Error)
                        Button(onClick = model::checkUpdates) { Text("Check again") }
                    if (step == Stage.Ready) {
                        Text("If Android asks, allow installs from LKR to MVR, then return and tap Install again.")
                        Button(onClick = { model.install(context) }) { Text("Install") }
                    }
                }
            }
            TextButton(onClick = close) { Text("Close") }
        }
    }
}
