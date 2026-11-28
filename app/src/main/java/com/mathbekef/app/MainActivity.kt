package com.mathbekef.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MathApp() }
    }
}

// ---------- Theme & helpers ----------

val Purple = Color(0xFF6A4CFF)
val Pink = Color(0xFFFF5FA2)
val Orange = Color(0xFFFF9F1C)
val GreenOk = Color(0xFF2EAD5B)
val RedBad = Color(0xFFE5484D)
val Bg = Color(0xFFF6F3FF)

/** Wrap a math expression so it stays left-to-right inside a Hebrew sentence. */
fun ltr(s: Any): String = "⁦$s⁩"

@Composable
fun LtrBox(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { content() }
}

object Stats {
    private fun prefs(c: Context) = c.getSharedPreferences("stats", Context.MODE_PRIVATE)
    fun solved(c: Context) = prefs(c).getInt("solved", 0)
    fun addSolved(c: Context) = prefs(c).edit().putInt("solved", solved(c) + 1).apply()
}

object Settings {
    private fun prefs(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun level(c: Context) = prefs(c).getInt("level", 3)
    fun setLevel(c: Context, l: Int) = prefs(c).edit().putInt("level", l).apply()
    fun showProduct(c: Context) = prefs(c).getBoolean("showProduct", false)
    fun setShowProduct(c: Context, v: Boolean) = prefs(c).edit().putBoolean("showProduct", v).apply()
}

enum class Level(val title: String, val desc: String, val dividends: IntRange, val divisors: IntRange) {
    VERY_EASY("קל מאוד", "2 ספרות ÷ ספרה אחת", 10..99, 2..9),
    EASY("קל", "3 ספרות ÷ ספרה אחת", 100..999, 2..9),
    MEDIUM("בינוני", "4 ספרות ÷ ספרה אחת", 1000..9999, 2..9),
    HARD("קשה", "4 ספרות ÷ מספר דו-ספרתי", 1000..9999, 11..29);

    fun generate(): Pair<Int, Int> = dividends.random() to divisors.random()
}

sealed interface Screen {
    data object Menu : Screen
    data class Division(val level: Level?, val dividend: Int, val divisor: Int) : Screen
    data object Custom : Screen
    data object Multiplication : Screen
}

// ---------- App ----------

@Composable
fun MathApp() {
    MaterialTheme(colorScheme = lightColorScheme(primary = Purple, secondary = Pink, background = Bg)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = Bg) {
                var screen by remember { mutableStateOf<Screen>(Screen.Menu) }
                BackHandler(enabled = screen != Screen.Menu) { screen = Screen.Menu }
                val toMenu = { screen = Screen.Menu }
                Box(Modifier.systemBarsPadding().imePadding()) {
                    when (val s = screen) {
                        Screen.Menu -> MenuScreen(onSelect = { screen = it })
                        is Screen.Division -> key(s) {
                            DivisionScreen(
                                dividend = s.dividend,
                                divisor = s.divisor,
                                onBack = toMenu,
                                onNext = s.level?.let { lvl ->
                                    { val (a, b) = lvl.generate(); screen = Screen.Division(lvl, a, b) }
                                },
                            )
                        }
                        Screen.Custom -> CustomScreen(onBack = toMenu, onStart = { a, b -> screen = Screen.Division(null, a, b) })
                        Screen.Multiplication -> MultiplicationScreen(onBack = toMenu)
                    }
                }
            }
        }
    }
}

@Composable
fun Header(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) { Text("→ חזרה", fontSize = 18.sp) }
        Spacer(Modifier.weight(1f))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Purple)
        Spacer(Modifier.width(8.dp))
        actions()
    }
}

// ---------- Custom exercise ----------

@Composable
fun CustomScreen(onBack: () -> Unit, onStart: (Int, Int) -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    val av = a.toIntOrNull()
    val bv = b.toIntOrNull()
    val error = when {
        a.isEmpty() || b.isEmpty() -> null
        av == null || av < 1 -> "המספר המחולק צריך להיות לפחות 1"
        bv == null || bv !in 1..99 -> "המחלק צריך להיות בין 1 ל-99"
        else -> null
    }
    Column(Modifier.fillMaxSize()) {
        Header("תרגיל משלי", onBack)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val digitsOnly = { s: String, max: Int -> s.filter(Char::isDigit).take(max) }
            OutlinedTextField(
                value = a, onValueChange = { a = digitsOnly(it, 6) },
                label = { Text("המספר שמחלקים (למשל 545)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                textStyle = LocalTextStyle.current.copy(fontSize = 28.sp),
            )
            OutlinedTextField(
                value = b, onValueChange = { b = digitsOnly(it, 2) },
                label = { Text("מחלקים ב... (למשל 7)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                textStyle = LocalTextStyle.current.copy(fontSize = 28.sp),
            )
            if (error != null) Text(error, color = RedBad, fontSize = 16.sp)
            Button(
                onClick = { onStart(av!!, bv!!) },
                enabled = error == null && av != null && bv != null,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("בואי נתחיל!", fontSize = 20.sp) }
        }
    }
}

// ---------- Shared keypad ----------

@Composable
fun Keypad(onDigit: (Int) -> Unit, onDelete: () -> Unit, onOk: () -> Unit, modifier: Modifier = Modifier) {
    LtrBox {
        Column(modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9)).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { d -> KeyButton(d.toString(), Color.White, Purple, Modifier.weight(1f)) { onDigit(d) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyButton("⌫", Color(0xFFE8E3FF), Purple, Modifier.weight(1f), onDelete)
                KeyButton("0", Color.White, Purple, Modifier.weight(1f)) { onDigit(0) }
                KeyButton("✓", GreenOk, Color.White, Modifier.weight(1f), onOk)
            }
        }
    }
}

@Composable
private fun KeyButton(label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
    ) { Text(label, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
}

/** The box showing what the child is typing. */
@Composable
fun AnswerBox(input: String, borderColor: Color) {
    LtrBox {
        Box(
            Modifier
                .widthIn(min = 120.dp)
                .background(Color.White, RoundedCornerShape(16.dp))
                .padding(2.dp)
                .background(borderColor.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .padding(horizontal = 24.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(input.ifEmpty { "?" }, fontSize = 40.sp, fontWeight = FontWeight.Bold,
                color = if (input.isEmpty()) Color.LightGray else Color.Black, textAlign = TextAlign.Center)
        }
    }
}
