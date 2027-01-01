package com.eclipsevault.lkrmvr

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.*
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

// Keep native cursor and selection handling while suppressing the system IME.
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun KeyboardMode(custom: Boolean, field: @Composable () -> Unit) {
    if (custom) InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }, content = field)
    else field()
}

private fun TextFieldValue.applyKey(key: String): TextFieldValue {
    if (key == "C") return TextFieldValue("")
    val end = selection.max
    val start = if (key == "⌫" && selection.collapsed) (end - 1).coerceAtLeast(0) else selection.min
    val insert = when {
        key == "⌫" -> ""
        key == "." && start == 0 -> "0."
        else -> key
    }
    val candidate = text.replaceRange(start, end, insert)
    return if (validAmount.matches(candidate)) TextFieldValue(candidate, TextRange(start + insert.length)) else this
}

@Composable
fun KeypadLayout(open: Boolean, haptics: Boolean, read: () -> TextFieldValue, edit: (TextFieldValue) -> Unit,
                 dismiss: () -> Unit, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = maxHeight < 470.dp && maxWidth >= 540.dp
        val panel = if (side) maxWidth * .46f else (maxHeight * .41f).coerceIn(212.dp, 312.dp)
        val space by animateDpAsState(if (open) panel else 0.dp, tween(220))
        Box(Modifier.fillMaxSize().padding(end = if (side) space else 0.dp,
            bottom = if (side) 0.dp else space), contentAlignment = Alignment.TopCenter) { content() }

        AnimatedVisibility(visible = open, modifier = Modifier.align(if (side) Alignment.CenterEnd else Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut() + slideOutVertically(tween(180)) { it / 2 }) {
            val bounds = if (side) Modifier.width(panel).fillMaxHeight()
                else Modifier.widthIn(max = 580.dp).fillMaxWidth().height(panel)
            Row(bounds.padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val view = LocalView.current
                val press: (String) -> Boolean = { key ->
                    val before = read()
                    val after = if (key == "Done") before else before.applyKey(key)
                    val accepted = open && (key == "Done" || after != before)
                    if (accepted) {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (key == "Done") dismiss() else edit(after)
                    }
                    accepted
                }
                listOf(listOf("1","4","7","."), listOf("2","5","8","0"),
                    listOf("3","6","9","00"), listOf("⌫","C","Done")).forEach { keys ->
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        keys.forEach { key ->
                            PadKey(key, Modifier.fillMaxWidth().weight(if (key == "Done") 2f else 1f), press)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PadKey(key: String, modifier: Modifier, press: (String) -> Boolean) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val currentPress by rememberUpdatedState(press)
    var repeated by remember { mutableStateOf(false) }
    if (key == "⌫") {
        val holdDelay = LocalViewConfiguration.current.longPressTimeoutMillis
        LaunchedEffect(pressed) {
            repeated = false
            if (pressed) {
                delay(holdDelay)
                repeated = true
                while (currentPress(key)) delay(85L)
            }
        }
    }
    val scale by animateFloatAsState(if (pressed) .91f else 1f,
        if (pressed) tween(55) else spring(dampingRatio = .52f, stiffness = 550f))
    val action = key == "C" || key == "⌫"
    val fill by animateColorAsState(when {
        key == "Done" -> palette.primary
        pressed -> palette.primary.copy(alpha = .32f)
        action -> palette.secondary.copy(alpha = .15f)
        else -> palette.surfaceVariant
    }, tween(100))
    val label = when (key) {
        "⌫" -> "Backspace"
        "C" -> "Clear amount"
        "." -> "Decimal point"
        "00" -> "Double zero"
        else -> key
    }
    Surface(onClick = { if (!repeated) press(key) }, interactionSource = interaction,
        modifier = modifier.scale(scale), shape = RoundedCornerShape(22.dp), color = fill,
        contentColor = when {
            key == "Done" -> palette.onPrimary
            action -> palette.secondary
            else -> palette.onSurface
        }) {
        Box(Modifier.clearAndSetSemantics { contentDescription = label }, contentAlignment = Alignment.Center) {
            if (key == "Done") Icon(Icons.Default.Check, null, Modifier.size(30.dp))
            else Text(key, fontSize = 25.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}
