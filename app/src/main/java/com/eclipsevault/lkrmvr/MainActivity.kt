package com.eclipsevault.lkrmvr

import android.os.Bundle
import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import androidx.datastore.preferences.core.Preferences
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model by viewModels<ConverterModel>()
    private var returning by mutableStateOf(false)

    override fun onRestart() {
        super.onRestart()
        returning = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Restoring a background process after Android reclaimed it skips onRestart.
        returning = savedInstanceState != null && lastNonConfigurationInstance == null
        enableEdgeToEdge()
        setContent {
            val prefs by model.prefs.collectAsState()
            val p = prefs ?: return@setContent
            val dark = when (p[themeKey]) {
                "System" -> isSystemInDarkTheme()
                "Light" -> false
                else -> true
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            val colors = if (dark) darkColorScheme(
                primary = Color(0xFF70E4C5), onPrimary = Color(0xFF00382D),
                background = Color(0xFF0C1215), surface = Color(0xFF182125),
                surfaceVariant = Color(0xFF212D31), onSurfaceVariant = Color(0xFFA6B9BC),
                onSurface = Color(0xFFF1F7F7), secondary = Color(0xFFFFD899)
            ) else lightColorScheme(
                primary = Color(0xFF006D59), background = Color(0xFFF1F6F5),
                surface = Color.White, surfaceVariant = Color(0xFFE1ECE9),
                onSurfaceVariant = Color(0xFF506461), onSurface = Color(0xFF101D1B),
                secondary = Color(0xFF855300)
            )
            val bg by animateColorAsState(colors.background)
            val accent by animateColorAsState(colors.primary)
            MaterialTheme(colorScheme = colors.copy(primary = accent, background = bg)) {
                Surface(Modifier.fillMaxSize(), color = bg, contentColor = colors.onSurface) {
                    App(model, p, returning) { returning = false }
                }
            }
        }
    }
}

val palette @Composable get() = MaterialTheme.colorScheme
val muted @Composable get() = palette.onSurfaceVariant

@Composable
fun App(model: ConverterModel, p: Preferences, returning: Boolean, consumeReturn: () -> Unit) {
    var settings by rememberSaveable { mutableStateOf(false) }
    var updates by rememberSaveable { mutableStateOf(false) }
    val stage by model.stage.collectAsState()
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var focusOnOpen by rememberSaveable { mutableStateOf(p[keyboard] != false) }
    LaunchedEffect(returning) {
        if (returning) {
            if (!settings && !updates) {
                if (p[selectOnReturn] != false && value.text.isNotEmpty()) {
                    value = TextFieldValue(value.text, TextRange(0, value.text.length))
                }
                if (p[keyboard] != false && p[customKeypad] != false) focusOnOpen = true
            }
            consumeReturn()
        }
    }
    BackHandler(settings) { settings = false }
    Box(Modifier.safeDrawingPadding().fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        AnimatedContent(settings, transitionSpec = {
            val dir = if (targetState) 1 else -1
            (fadeIn() + slideInHorizontally { dir * it / 6 }) togetherWith
                (fadeOut() + slideOutHorizontally { -dir * it / 6 })
        }) {
            if (it) PreferencesScreen(p, model, { settings = false }, { updates = true })
            else Converter(p, model, { value }, { v -> value = v }, focusOnOpen, { focusOnOpen = false },
                { settings = true }, stage, { updates = true })
        }
        if (updates) UpdateSheet(model, stage) { updates = false }
    }
}

@Composable
fun Converter(p: Preferences, model: ConverterModel, read: () -> TextFieldValue, edit: (TextFieldValue) -> Unit,
              auto: Boolean, focused: () -> Unit, settings: () -> Unit, stage: Stage, update: () -> Unit) {
    val value = read()
    val busy by model.busy.collectAsState()
    val quote = p[rate]?.toBigDecimalOrNull()
    val places = p[decimals] ?: 2
    val result = if (quote != null || value.text.isEmpty()) convert(value.text, quote ?: java.math.BigDecimal.ZERO, places) else "—"
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val custom = p[customKeypad] != false
    var inputFocused by remember { mutableStateOf(false) }
    val padOpen = custom && inputFocused
    val manager = LocalFocusManager.current
    BackHandler(padOpen) { manager.clearFocus() }
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(auto) {
        if (auto) { focus.requestFocus(); focused() }
    }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(300))
    }
    KeypadLayout(padOpen, p[keypadHaptics] != false, read, edit, { manager.clearFocus() }) {
    BoxWithConstraints(Modifier.widthIn(max = 580.dp).fillMaxSize()) {
        val compact = padOpen || maxHeight < 500.dp
        val tiny = maxHeight < 290.dp
        val height = maxHeight
        Column(Modifier.fillMaxWidth().graphicsLayer {
            alpha = entrance.value
            translationY = (1f - alpha) * 25f
        }.verticalScroll(rememberScrollState()).heightIn(min = height).padding(horizontal = 20.dp)) {
            if (!tiny) Row(Modifier.fillMaxWidth().height(if (compact) 50.dp else 72.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.mark), null, Modifier.size(40.dp).background(Color(0xFF0D2329), CircleShape))
                Text("LKR to MVR", Modifier.padding(start = 12.dp).weight(1f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                if (stage in listOf(Stage.Available, Stage.Downloading, Stage.Ready))
                    TextButton(onClick = update) { Text("Update") }
                IconButton(onClick = settings) { Icon(Icons.Default.Settings, "Settings") }
            }
            Spacer(Modifier.height(if (compact) 6.dp else height * .13f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("MALDIVIAN RUFIYAA", Modifier.weight(1f), color = muted, letterSpacing = 1.6.sp, fontSize = 12.sp)
                IconButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("MVR", "MVR $result"))
                    scope.launch { host.currentSnackbarData?.dismiss(); host.showSnackbar("MVR amount copied") }
                }, enabled = quote != null) {
                    Icon(painterResource(R.drawable.copy), "Copy MVR amount", tint = muted)
                }
            }
            Rolling(result, compact)
            Spacer(Modifier.height(if (compact) 12.dp else 36.dp))
            KeyboardMode(custom) {
                Amount(value, edit, focus, compact, custom) { inputFocused = it }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("100","500","1000","2000","5000","10000").forEach { n ->
                    Surface(onClick = { edit(TextFieldValue(n, TextRange(n.length))) }, shape = CircleShape,
                        color = if (value.text == n) palette.primary else palette.surfaceVariant) {
                        Text(grouped(n), Modifier.padding(horizontal = 17.dp, vertical = 10.dp), fontSize = 15.sp)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            RateInfo(p, busy, model::refresh)
        }
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter))
    }
    }
}

@Composable
private fun Rolling(result: String, compact: Boolean) {
    var previous by remember { mutableStateOf(result) }
    val up = remember(result) {
        (result.replace(",", "").toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO) >=
            (previous.replace(",", "").toBigDecimalOrNull() ?: java.math.BigDecimal.ZERO)
    }
    SideEffect { previous = result }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "MVR $result" },
        verticalAlignment = Alignment.CenterVertically) {
        Text("MVR", color = palette.primary, fontWeight = FontWeight.Bold, fontSize = 21.sp)
        Spacer(Modifier.width(10.dp))
        BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            val size = with(LocalDensity.current) { (maxWidth.toSp().value / (result.length * .59f)).coerceAtMost(if (compact) 56f else 78f).sp }
            Row(verticalAlignment = Alignment.CenterVertically) {
                result.forEachIndexed { i, digit ->
                    key(result.length - i) {
                        AnimatedContent(digit, transitionSpec = {
                            val direction = if (up) 1 else -1
                            (slideInVertically(tween(175)) { direction * it } + fadeIn(tween(140))) togetherWith
                                (slideOutVertically(tween(160)) { -direction * it } + fadeOut(tween(110)))
                        }, modifier = Modifier.clipToBounds()) {
                            Text(it.toString(), style = TextStyle(fontSize = size, fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"), color = palette.primary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Amount(v: TextFieldValue, edit: (TextFieldValue) -> Unit, focus: FocusRequester, compact: Boolean,
                   custom: Boolean, onFocus: (Boolean) -> Unit) {
    var active by remember { mutableStateOf(false) }
    val border by animateColorAsState(if (active) palette.primary else Color.Transparent)
    val shape = RoundedCornerShape(26.dp)
    val keyboardController = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxWidth().background(palette.surface, shape).border(1.5.dp, border, shape)
        .clip(shape).clickable { focus.requestFocus(); if (!custom) keyboardController?.show() }
        .padding(horizontal = 20.dp, vertical = if (compact) 10.dp else 20.dp)) {
        Text("SRI LANKAN RUPEES", color = muted, fontSize = 12.sp, letterSpacing = 1.3.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("LKR", color = palette.secondary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            BasicTextField(v, { next ->
                val raw = next.text.replace(",", if (next.text.matches(Regex("[0-9]*,[0-9]{0,2}"))) "." else "")
                if (validAmount.matches(raw)) edit(if (raw == next.text) next else TextFieldValue(raw, TextRange(raw.length)))
            }, Modifier.weight(1f).padding(start = 8.dp).focusRequester(focus).onFocusChanged { active = it.isFocused; onFocus(active) }
                .semantics { contentDescription = "Amount in LKR" },
                textStyle = TextStyle(color = palette.onSurface, fontSize = if (v.text.length > 9) 22.sp else 34.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(palette.primary), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                visualTransformation = grouping, decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterEnd) {
                        if (v.text.isEmpty()) Text("0", color = muted, fontSize = 34.sp)
                        field()
                    }
                })
            if (v.text.isNotEmpty()) IconButton(onClick = { edit(TextFieldValue("")) }) {
                Icon(Icons.Default.Clear, "Clear amount", tint = muted, modifier = Modifier.size(20.dp))
            }
        }
    }
}

val grouping = VisualTransformation { input ->
    val output = grouped(input.text)
    TransformedText(AnnotatedString(output), object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int =
            if (offset == input.length) output.length else output.indices.filter { output[it] != ',' }[offset]
        override fun transformedToOriginal(offset: Int) = output.take(offset).count { it != ',' }
    })
}

@Composable
fun RateInfo(p: Preferences, busy: Boolean, refresh: () -> Unit) {
    val r = p[rate]
    val stamp = p[checked]?.let { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it)) }
    val cached = p[failed] == true || System.currentTimeMillis() - (p[checked] ?: 0L) > 86400000L
    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(when {
                r != null -> "1 LKR = $r MVR"
                busy -> "Getting exchange rate…"
                else -> "Connect and tap refresh to get a rate"
            }, fontWeight = FontWeight.Medium)
            if (r != null) {
                Text("${p[source]}  ·  ${p[date]}", fontSize = 13.sp, color = muted)
                Text((if (cached) "Cached" else "Checked") + "  ·  $stamp", fontSize = 13.sp,
                    color = if (cached) palette.secondary else muted)
            }
        }
        IconButton(onClick = refresh, enabled = !busy) {
            val turn = if (busy) rememberInfiniteTransition().animateFloat(0f, 360f,
                infiniteRepeatable(tween(800, easing = LinearEasing))).value else 0f
            Icon(Icons.Default.Refresh, "Refresh rate", Modifier.rotate(turn), tint = palette.primary)
        }
    }
}
