package com.electric.tools.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

// ── Colors ───────────────────────────────────────────────────────────────────
private val BgColor       = Color(0xFF121212)
private val SurfaceColor  = Color(0xFF1E1E1E)
private val PfCardColor   = Color(0xFF1E293B)
private val AvgCardColor  = Color(0xFF00C853)
private val AccentBlue    = Color(0xFF4FC3F7)
private val AccentOrange  = Color(0xFFFFB74D)
private val AccentGreen   = Color(0xFF66BB6A)
private val TextPrimary   = Color(0xFFEEEEEE)
private val TextSecondary = Color(0xFF9E9E9E)
private val FieldBg       = Color(0xFF2A2A2A)
private val BorderDefault = Color(0xFF3A3A3A)

// ── Data ─────────────────────────────────────────────────────────────────────
private data class PfiResult(
    val usedKwh: Double,
    val usedLag: Double,
    val usedLead: Double,
    val pf: Double,
    val avgLoad: Double,
    val isLagging: Boolean,
    val reqKvar: Double
)

// ── Logic (mirrors pfi_calculator.js exactly) ────────────────────────────────
private fun compute(
    kwPrev: String, kwCurr: String,
    lagPrev: String, lagCurr: String,
    leadPrev: String, leadCurr: String
): PfiResult {
    fun d(s: String) = s.toDoubleOrNull() ?: 0.0

    val usedKwh  = max(0.0, d(kwCurr)   - d(kwPrev))
    val usedLag  = max(0.0, d(lagCurr)  - d(lagPrev))
    val usedLead = max(0.0, d(leadCurr) - d(leadPrev))

    val netKvar  = Math.abs(usedLag - usedLead)
    val kva      = sqrt(usedKwh * usedKwh + netKvar * netKvar)
    val pf       = if (kva > 0) usedKwh / kva else 0.0

    // 300 hours/month as per JS
    val avgLoad  = usedKwh / 300.0

    val isLagging = usedLag >= usedLead

    // reqKVAR = Load * (tan(acos(PF)) - tan(acos(0.98)))
    val reqKvar = if (pf < 0.98 && pf > 0.0 && isLagging) {
        val tanPf     = tan(acos(pf))
        val tanTarget = tan(acos(0.98))
        max(0.0, avgLoad * (tanPf - tanTarget))
    } else 0.0

    return PfiResult(usedKwh, usedLag, usedLead, pf, avgLoad, isLagging, reqKvar)
}

// ── Suggestion ───────────────────────────────────────────────────────────────
private fun suggestion(r: PfiResult): String {
    val pfStr = String.format("%.3f", r.pf)
    return when {
        !r.isLagging && r.usedLead > 0 ->
            "PF লিডিং অবস্থায় আছে। ক্যাপাসিটর ব্যাংক কমিয়ে আনুন।"
        r.pf >= 0.98 ->
            "চমৎকার! PF ($pfStr) লক্ষ্যমাত্রা ০.৯৮ এর উপরে। কোনো ক্যাপাসিটর প্রয়োজন নেই।"
        r.pf > 0.0 ->
            "PF ল্যাগিং অবস্থায় আছে। এটি ০.৯৮-এ উন্নীত করতে সিস্টেমে " +
            "${String.format("%.2f", r.reqKvar)} kVAR মানের ক্যাপাসিটর যোগ করতে হবে।"
        else ->
            "সকল ইনপুট পূরণ করুন — ফলাফল এখানে দেখাবে।"
    }
}

private fun adviceBorderColor(r: PfiResult): Color = when {
    r.pf >= 0.98 -> Color(0xFF00C853)
    r.pf > 0.0   -> Color(0xFFEF5350)
    else         -> BorderDefault
}

// ── Screen ───────────────────────────────────────────────────────────────────
@Composable
fun PfiCalculatorScreen(onClose: () -> Unit = {}) {
    // rememberSaveable — survives rotation
    var kwPrev   by rememberSaveable { mutableStateOf("0") }
    var kwCurr   by rememberSaveable { mutableStateOf("") }
    var lagPrev  by rememberSaveable { mutableStateOf("0") }
    var lagCurr  by rememberSaveable { mutableStateOf("") }
    var leadPrev by rememberSaveable { mutableStateOf("0") }
    var leadCurr by rememberSaveable { mutableStateOf("") }

    val r = compute(kwPrev, kwCurr, lagPrev, lagCurr, leadPrev, leadCurr)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgColor)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // ── Header ───────────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Calculate,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "PFI & Load Calculator",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextSecondary)
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── Three Input Cards (horizontal row like web) ───────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InputCard(
                modifier = Modifier.weight(1f),
                label = "Active Power (KWh)",
                icon = Icons.Filled.Calculate,
                accentColor = AccentBlue,
                prev = kwPrev,   onPrevChange = { kwPrev = it },
                curr = kwCurr,   onCurrChange = { kwCurr = it },
                used = r.usedKwh
            )
            InputCard(
                modifier = Modifier.weight(1f),
                label = "Inductive Kvarh(Lag)",
                icon = Icons.Filled.Calculate,
                accentColor = AccentOrange,
                prev = lagPrev,  onPrevChange = { lagPrev = it },
                curr = lagCurr,  onCurrChange = { lagCurr = it },
                used = r.usedLag
            )
            InputCard(
                modifier = Modifier.weight(1f),
                label = "Capacitive Kvarh(Lead)",
                icon = Icons.Filled.Calculate,
                accentColor = AccentGreen,
                prev = leadPrev, onPrevChange = { leadPrev = it },
                curr = leadCurr, onCurrChange = { leadCurr = it },
                used = r.usedLead
            )
        }

        Spacer(Modifier.height(14.dp))

        // ── Result Row ───────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Power Factor card
            ElevatedCard(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = PfCardColor),
                elevation = CardDefaults.elevatedCardElevation(4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "POWER FACTOR (LAGGING)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary,
                        letterSpacing = 0.8.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (r.usedKwh > 0) String.format("%.3f", r.pf) else "—",
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                        color = pfColor(r.pf, r.usedKwh),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Target: 0.98",
                        fontSize = 11.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Avg Load card — green background
            ElevatedCard(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = AvgCardColor),
                elevation = CardDefaults.elevatedCardElevation(4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "AVG LOAD (30 DAYS)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.85f),
                        letterSpacing = 0.8.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = if (r.usedKwh > 0) String.format("%.2f", r.avgLoad) else "—",
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (r.usedKwh > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "kW",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Based on 1Kh/day usage",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.75f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ── Advice Box ───────────────────────────────────────────────────────
        ElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, adviceBorderColor(r), RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = SurfaceColor),
            elevation = CardDefaults.elevatedCardElevation(2.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Lightbulb,
                    contentDescription = null,
                    tint = AccentOrange,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "পরামর্শ:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = suggestion(r),
                        fontSize = 13.sp,
                        color = TextPrimary,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

private fun pfColor(pf: Double, usedKwh: Double): Color = when {
    usedKwh <= 0  -> TextSecondary
    pf >= 0.98    -> AccentGreen
    pf >= 0.90    -> AccentOrange
    else          -> Color(0xFFEF5350)
}

// ── Input Card ────────────────────────────────────────────────────────────────
@Composable
private fun InputCard(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    accentColor: Color,
    prev: String, onPrevChange: (String) -> Unit,
    curr: String, onCurrChange: (String) -> Unit,
    used: Double
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = SurfaceColor),
        elevation = CardDefaults.elevatedCardElevation(4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Card label
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(10.dp))

            // Previous field
            Text("PREVIOUS", fontSize = 9.sp, color = TextSecondary, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(4.dp))
            PfiTextField(value = prev, onValueChange = onPrevChange, placeholder = "0")

            Spacer(Modifier.height(8.dp))

            // Current field
            Text("CURRENT", fontSize = 9.sp, color = TextSecondary, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(4.dp))
            PfiTextField(value = curr, onValueChange = onCurrChange, placeholder = "0")

            Spacer(Modifier.height(10.dp))

            // Used row
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Used: ", fontSize = 11.sp, color = TextSecondary)
                Text(
                    text = String.format("%.1f", used),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun PfiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = TextSecondary, fontSize = 13.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AccentBlue,
            unfocusedBorderColor = BorderDefault,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = AccentBlue,
            focusedContainerColor = FieldBg,
            unfocusedContainerColor = FieldBg
        ),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp)
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, widthDp = 420)
@Composable
private fun PfiPreview() {
    PfiCalculatorScreen()
}
