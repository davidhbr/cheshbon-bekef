package com.mathbekef.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Phase { QUOTIENT, PRODUCT, REMAINDER, BRING_DOWN, DONE }

data class Feedback(val ok: Boolean, val text: String)

private val praises = listOf("מעולה! 🎉", "כל הכבוד! 👏", "נכון! ⭐", "יופי! 😊", "אלופה! 🏆", "מצוין! 💪")

class DivisionGame(val div: LongDivision) {
    var stepIndex by mutableIntStateOf(0)
    var phase by mutableStateOf(Phase.QUOTIENT)
    var input by mutableStateOf("")
    var feedback by mutableStateOf<Feedback?>(null)
    var wrongTries by mutableIntStateOf(0)
    var mistakes by mutableIntStateOf(0)
    var revealed by mutableStateOf(false)

    /** 1 = quotient only, 2 = + remainder, 3 = + bring down, 4 = + multiplication. */
    var level by mutableIntStateOf(3)

    fun asked(p: Phase): Boolean = when (p) {
        Phase.QUOTIENT, Phase.DONE -> true
        Phase.REMAINDER -> level >= 2
        Phase.BRING_DOWN -> level >= 3
        Phase.PRODUCT -> level >= 4
    }

    /** Change the detail level; returns true if this finished the exercise. */
    fun changeLevel(l: Int): Boolean {
        level = l
        if (asked(phase)) return false
        feedback = null
        return advance()
    }

    val step: DivStep get() = div.steps[stepIndex]
    private val d get() = div.divisor

    fun expected(): Int = when (phase) {
        Phase.QUOTIENT -> step.quotientDigit
        Phase.PRODUCT -> step.product
        Phase.REMAINDER -> step.remainder
        Phase.BRING_DOWN -> step.nextNumber!!
        Phase.DONE -> 0
    }

    fun type(digit: Int) {
        if (phase == Phase.DONE || revealed) return
        if (feedback?.ok == true) feedback = null
        if (input.length < 6) input = (input + digit).trimStart('0').ifEmpty { "0" }
    }

    fun delete() {
        if (!revealed) input = input.dropLast(1)
    }

    /** Returns true when the whole exercise has just been finished. */
    fun check(): Boolean {
        val v = input.toIntOrNull() ?: return false
        if (revealed) {
            feedback = null
            return advance()
        }
        if (v == expected()) {
            feedback = Feedback(true, praises.random())
            return advance()
        }
        wrongTries++
        mistakes++
        if (wrongTries >= 3) {
            revealed = true
            input = expected().toString()
            feedback = Feedback(false, "לא נורא! התשובה היא ${ltr(expected())}. לחצי ✓ כדי להמשיך")
        } else {
            feedback = Feedback(false, hint(v))
            input = ""
        }
        return false
    }

    private fun hint(v: Int): String {
        val s = step
        val q = s.quotientDigit
        return when (phase) {
            Phase.QUOTIENT ->
                if (v * d > s.number) "${ltr("$v × $d = ${v * d}")} – זה יותר מ-${ltr(s.number)}. נסי מספר קטן יותר."
                else "${ltr("$v × $d = ${v * d}")} – עוד נשאר מקום ל-${ltr(d)} נוסף! נסי מספר גדול יותר."
            Phase.PRODUCT ->
                if (d >= 10) {
                    val tens = d / 10 * 10
                    "רמז: ${ltr("$q × $tens = ${q * tens}")}, ועוד ${ltr("$q × ${d % 10} = ${q * (d % 10)}")}"
                } else "לא בדיוק. חשבי שוב ${ltr("$q × $d")} 🙂"
            Phase.REMAINDER ->
                (if (v >= d) "השארית תמיד קטנה מ-${ltr(d)}. " else "") +
                    "בדקי שוב את החיסור ${ltr("${s.number} − ${s.product}")}"
            Phase.BRING_DOWN ->
                "כותבים את הספרה ${ltr(s.nextDigit!!)} ליד השארית ${ltr(s.remainder)} – איזה מספר יוצא?"
            Phase.DONE -> ""
        }
    }

    private fun advance(): Boolean {
        input = ""
        wrongTries = 0
        revealed = false
        do nextPhase() while (!asked(phase))
        return phase == Phase.DONE
    }

    private fun nextPhase() {
        when (phase) {
            Phase.QUOTIENT -> phase = Phase.PRODUCT
            Phase.PRODUCT -> phase = Phase.REMAINDER
            Phase.REMAINDER -> phase = if (step.nextNumber != null) Phase.BRING_DOWN else Phase.DONE
            Phase.BRING_DOWN -> { stepIndex++; phase = Phase.QUOTIENT }
            Phase.DONE -> {}
        }
    }

    fun question(): String {
        val s = step
        return when (phase) {
            Phase.QUOTIENT -> "חילוק: כמה פעמים ${ltr(d)} נכנס ב-${ltr(s.number)}?"
            Phase.PRODUCT -> "כפל: כמה זה ${ltr("${s.quotientDigit} × $d")}?"
            Phase.REMAINDER -> "חיסור: כמה זה ${ltr("${s.number} − ${s.product}")}?"
            Phase.BRING_DOWN -> "מורידים את הספרה ${ltr(s.nextDigit!!)} למטה. מה המספר החדש?"
            Phase.DONE -> ""
        }
    }
}

// ---------- The written long-division board ----------

private val DividendColor = Color(0xFF8A7320)
private val ProductColor = Color(0xFF1E4FFF)
private val RemainderColor = Color(0xFF1E8A3A)
private val QuotientColor = Color(0xFF0E9C9C)
private val DivisorColor = Color(0xFF9B1FC4)
private val AskBg = Color(0xFFFFE9A8)
private val WorkBg = Color(0xFFE6E0FF)
private val LineColor = Color(0xFF333333)

private data class Cell(val row: Int, val col: Int, val text: String, val color: Color)
private data class Hl(val row: Int, val c0: Int, val c1: Int, val color: Color)
private data class Line(val row: Int, val c0: Int, val c1: Int)
private data class Arrow(val col: Int, val toRow: Int, val color: Color)

@Composable
fun DivisionBoard(game: DivisionGame, showProductLine: Boolean, modifier: Modifier = Modifier) {
    val showP = showProductLine || game.level >= 4
    val rps = if (showP) 2 else 1 // rows per step
    val div = game.div
    val n = div.steps.size
    val len = div.digits.size
    val k = game.stepIndex
    val ph = game.phase
    val input = game.input

    val left = mutableListOf<Cell>()
    val right = mutableListOf<Cell>()
    val hls = mutableListOf<Hl>()
    val rightHls = mutableListOf<Hl>()
    val lines = mutableListOf<Line>()
    val arrows = mutableListOf<Arrow>()

    fun num(row: Int, endCol: Int, s: String, color: Color) =
        s.forEachIndexed { i, ch -> left += Cell(row, endCol - s.length + 1 + i, ch.toString(), color) }

    /** The cell(s) where the child is currently typing. Returns the first column used. */
    fun ask(row: Int, endCol: Int): Int {
        val s = input.ifEmpty { "?" }
        hls += Hl(row, endCol - s.length + 1, endCol, AskBg)
        num(row, endCol, s, if (input.isEmpty()) Color.Gray else Color.Black)
        return endCol - s.length + 1
    }

    // Dividend (row 0)
    val bringingCol = if (ph == Phase.BRING_DOWN) div.startLength + k else -99
    div.digits.forEachIndexed { i, dg -> left += Cell(0, i, dg.toString(), if (i == bringingCol) Orange else DividendColor) }

    for (j in 0 until n) {
        val s = div.steps[j]
        val e = div.startLength - 1 + j               // column of the last digit of this step's number
        val full = ph == Phase.DONE || j < k            // step completely finished
        val cur = j == k && ph != Phase.DONE
        if (!full && !cur) continue
        val numStart = e - s.number.toString().length + 1

        if (cur && ph == Phase.QUOTIENT) hls += Hl(rps * j, numStart, e, WorkBg)

        // Product row: "-49"
        val pr = 1 + 2 * j
        val productKnown = showP && (full || (cur && ph >= Phase.REMAINDER))
        if (cur && ph == Phase.PRODUCT) {
            left += Cell(pr, ask(pr, e) - 1, "−", ProductColor)
        } else if (productKnown) {
            val p = s.product.toString()
            num(pr, e, p, ProductColor)
            left += Cell(pr, e - p.length, "−", ProductColor)
        }
        if (productKnown || (cur && ph == Phase.PRODUCT)) {
            val pStart = e - maxOf(s.product.toString().length, if (cur && ph == Phase.PRODUCT) maxOf(input.length, 1) else 0) + 1
            lines += Line(pr, minOf(numStart, pStart) - 1, e)
        }

        // Remainder row (+ brought-down digit)
        val rr = rps * (j + 1)
        when {
            cur && ph == Phase.REMAINDER -> ask(rr, e)
            cur && ph == Phase.BRING_DOWN -> {
                if (input.isEmpty()) num(rr, e, s.remainder.toString(), RemainderColor)
                ask(rr, e + 1)
                arrows += Arrow(e + 1, rr, Orange)
            }
            full -> {
                if (s.nextNumber != null) {
                    if (s.remainder > 0) num(rr, e, s.remainder.toString(), RemainderColor)
                    left += Cell(rr, e + 1, s.nextDigit.toString(), DividendColor)
                    arrows += Arrow(e + 1, rr, Color(0xFFAAAAAA))
                } else {
                    num(rr, e, s.remainder.toString(), RemainderColor)
                    if (ph == Phase.DONE) hls += Hl(rr, e - s.remainder.toString().length + 1, e, Color(0xFFD7F5DF))
                }
            }
        }

        // Quotient digit (right side, row 1)
        if (cur && ph == Phase.QUOTIENT) {
            val s2 = input.ifEmpty { "?" }
            rightHls += Hl(1, j, j, AskBg)
            right += Cell(1, j, s2, if (input.isEmpty()) Color.Gray else Color.Black)
        } else {
            right += Cell(1, j, s.quotientDigit.toString(), QuotientColor)
        }
    }
    div.divisor.toString().forEachIndexed { i, ch -> right += Cell(0, i, ch.toString(), DivisorColor) }

    val rows = maxOf(
        2,
        when (ph) {
            Phase.QUOTIENT -> rps * k + 1
            Phase.PRODUCT -> rps * k + 2
            Phase.REMAINDER, Phase.BRING_DOWN -> rps * (k + 1) + 1
            Phase.DONE -> rps * n + 1
        },
    )

    val rightCols = maxOf(div.divisor.toString().length, n, 2)
    val totalCells = (len + 1) + 0.8f + rightCols + 0.4f
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    LtrBox {
        BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val cw = minOf(44.dp, maxWidth / totalCells)
            val rh = cw * 1.3f
            val style = with(density) {
                TextStyle(fontSize = (cw.toPx() * 0.82f).toSp(), fontWeight = FontWeight.Bold)
            }
            Canvas(Modifier.width(cw * totalCells).height(rh * rows + 8.dp)) {
                val cwp = cw.toPx()
                val rhp = rh.toPx()
                val pad = 2.dp.toPx()
                fun lx(col: Int) = (col + 1) * cwp
                val barX = (len + 1) * cwp + 0.4f * cwp
                fun rx(col: Int) = barX + 0.4f * cwp + col * cwp

                fun drawHl(x0: Float, x1: Float, row: Int, c: Color) =
                    drawRoundRect(c, Offset(x0 + pad, row * rhp + pad), Size(x1 - x0 - 2 * pad, rhp - 2 * pad), CornerRadius(8.dp.toPx()))
                hls.forEach { drawHl(lx(it.c0), lx(it.c1) + cwp, it.row, it.color) }
                rightHls.forEach { drawHl(rx(it.c0), rx(it.c1) + cwp, it.row, it.color) }

                fun drawCell(x: Float, row: Int, text: String, color: Color) {
                    val layout = measurer.measure(text, style.copy(color = color))
                    drawText(layout, topLeft = Offset(x + (cwp - layout.size.width) / 2, row * rhp + (rhp - layout.size.height) / 2))
                }
                left.forEach { drawCell(lx(it.col), it.row, it.text, it.color) }
                right.forEach { drawCell(rx(it.col), it.row, it.text, it.color) }

                val stroke = 2.5.dp.toPx()
                lines.forEach {
                    val y = (it.row + 1) * rhp
                    drawLine(LineColor, Offset(lx(it.c0) + pad, y), Offset(lx(it.c1) + cwp, y), stroke)
                }
                // Division bar
                drawLine(LineColor, Offset(barX, 4.dp.toPx()), Offset(barX, size.height), stroke)
                drawLine(LineColor, Offset(barX, rhp), Offset(rx(rightCols), rhp), stroke)

                // Dotted arrows for brought-down digits
                val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                arrows.forEach {
                    val x = lx(it.col) + cwp / 2
                    val y0 = rhp * 0.92f
                    val y1 = it.toRow * rhp + rhp * 0.12f
                    drawLine(it.color, Offset(x, y0), Offset(x, y1), 2.dp.toPx(), pathEffect = dash)
                    val a = 6.dp.toPx()
                    drawPath(Path().apply {
                        moveTo(x - a / 2, y1 - a); lineTo(x + a / 2, y1 - a); lineTo(x, y1); close()
                    }, it.color)
                }
            }
        }
    }
}

// ---------- Screen ----------

@Composable
fun DivisionScreen(dividend: Int, divisor: Int, onBack: () -> Unit, onNext: (() -> Unit)?) {
    val context = LocalContext.current
    val game = remember { DivisionGame(LongDivision(dividend, divisor)).apply { level = Settings.level(context) } }
    var showProduct by remember { mutableStateOf(Settings.showProduct(context)) }
    var settingsOpen by remember { mutableStateOf(false) }
    val div = game.div
    val scroll = rememberScrollState()
    LaunchedEffect(game.stepIndex, game.phase) { scroll.animateScrollTo(scroll.maxValue) }

    Column(Modifier.fillMaxSize()) {
        Header("חילוק ארוך", onBack) {
            TextButton(onClick = { settingsOpen = !settingsOpen }) { Text("⚙", fontSize = 26.sp) }
        }
        if (settingsOpen) {
            DetailSettings(
                level = game.level,
                showProduct = showProduct,
                onLevel = {
                    Settings.setLevel(context, it)
                    if (game.changeLevel(it)) Stats.addSolved(context)
                },
                onShowProduct = { showProduct = it; Settings.setShowProduct(context, it) },
            )
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (game.stepIndex == 0 && game.phase == Phase.QUOTIENT && div.firstNeedsMoreDigits) {
                InfoNote("${ltr(divisor)} לא נכנס ב-${ltr(div.digits.first())}, לכן מתחילים מ-${ltr(div.steps.first().number)}")
            }
            DivisionBoard(game, showProduct)
        }

        if (game.phase == Phase.DONE) {
            DoneBlock(game, onBack, onNext)
        } else {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(game.question(), fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp))
                FeedbackText(game.feedback)
                Keypad(
                    onDigit = game::type,
                    onDelete = game::delete,
                    onOk = { if (game.check()) Stats.addSolved(context) },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun InfoNote(text: String) {
    Text(
        "💡 $text", fontSize = 17.sp,
        modifier = Modifier.fillMaxWidth().background(Color(0xFFFFF4D6), RoundedCornerShape(12.dp)).padding(10.dp),
    )
}

@Composable
fun FeedbackText(f: Feedback?) {
    Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        if (f != null) {
            Text(f.text, color = if (f.ok) GreenOk else RedBad, fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DoneBlock(game: DivisionGame, onBack: () -> Unit, onNext: (() -> Unit)?) {
    val div = game.div
    val stars = when {
        game.mistakes == 0 -> 3
        game.mistakes <= 2 -> 2
        else -> 1
    }
    Column(
        Modifier.fillMaxWidth().padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("⭐".repeat(stars) + "☆".repeat(3 - stars), fontSize = 36.sp)
        Text("סיימת! ${praises.random()}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = GreenOk)
        LtrBox {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${div.dividend} : ${div.divisor} = ${div.quotient}",
                    fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Purple,
                )
                if (div.remainder > 0) {
                    Text(
                        "שארית ${ltr(div.remainder)}",
                        fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White,
                        modifier = Modifier.background(RemainderColor, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text(
            "בדיקה: " + ltr("${div.quotient} × ${div.divisor}" + (if (div.remainder > 0) " + ${div.remainder}" else "") + " = ${div.dividend}") + " ✔",
            fontSize = 17.sp, color = Color.Gray,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (onNext != null) {
                Button(onClick = onNext, modifier = Modifier.height(52.dp)) { Text("תרגיל חדש ➜", fontSize = 20.sp) }
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.height(52.dp)) { Text("לתפריט", fontSize = 20.sp) }
        }
    }
}

private val levelNames = mapOf(
    1 to "רק ספרת התוצאה",
    2 to "תוצאה + שארית",
    3 to "תוצאה + שארית + הורדת ספרה",
    4 to "כל השלבים (גם כפל)",
)

@Composable
private fun DetailSettings(level: Int, showProduct: Boolean, onLevel: (Int) -> Unit, onShowProduct: (Boolean) -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("כמה שלבים לכתוב? ${levelNames[level]}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = level.toFloat(),
                onValueChange = { val l = it.toInt().coerceIn(1, 4); if (l != level) onLevel(l) },
                valueRange = 1f..4f,
                steps = 2,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("להציג את שורת הכפל (למשל ${ltr("−49")})", fontSize = 16.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = showProduct || level >= 4,
                    onCheckedChange = onShowProduct,
                    enabled = level < 4,
                )
            }
        }
    }
}
