package com.electric.tools.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

// ── Colors ────────────────────────────────────────────────────────────────────
private val MBg      = Color(0xFF121212)
private val MSurface = Color(0xFF1E1E1E)
private val MField   = Color(0xFF2A2A2A)
private val MBorder  = Color(0xFF3A3A3A)
private val MText    = Color(0xFFEEEEEE)
private val MSub     = Color(0xFF9E9E9E)
private val MBlue    = Color(0xFF4FC3F7)   // Source
private val MIndigo  = Color(0xFF7986CB)   // Meter Spec
private val MPurple  = Color(0xFFBA68C8)   // Sub-Standard
private val MTeal    = Color(0xFF4DB6AC)   // Time
private val MYellow  = Color(0xFFFDD835)
private val MOrange  = Color(0xFFFF7043)
private val MEmerald = Color(0xFF00C853)
private val MRed     = Color(0xFFEF5350)
private val MAmber   = Color(0xFFFFB300)

private val meterClasses = listOf("0.2", "0.5", "1.0", "2.0")

// ── Default values (mirrors JS initView) ─────────────────────────────────────
private const val DEF_VOLT     = "240"
private const val DEF_AMP      = "1"
private const val DEF_LOAD     = "240"       // 240 * 1
private const val DEF_CONST    = "1600"
private const val DEF_KH       = "0.625"     // 1000 / 1600
private const val DEF_PULSE    = "1"
private const val DEF_REF_KH   = "21.6"
// stdTime = (pulse * kh * 3600) / load = (1 * 0.625 * 3600) / 240 = 9.375
private const val DEF_STD_TIME = "9.3750"
// refStdRev = (pulse * kh) / refKh = (1 * 0.625) / 21.6
private val DEF_REF_STD_REV = fmtF((1.0 * 0.625) / 21.6)

// ── Format helpers ────────────────────────────────────────────────────────────
private fun fmtF(v: Double) = String.format("%.4f", v)
private fun fmt2(v: Double) = String.format("%.2f", v)
private fun d(s: String)    = s.toDoubleOrNull() ?: 0.0

// ── Derived calculations (mirrors JS logic functions) ─────────────────────────

/** logicSource('volt' | 'load') — updates stdTime & refStdRev */
private fun deriveFromSource(
    volt: String, amp: String, load: String,
    kh: String, pulse: String, refKh: String
): Pair<String, String> {
    val w  = d(load).takeIf { it > 0 } ?: return ("" to "")
    val kd = d(kh)
    val p  = d(pulse)
    val rk = d(refKh).takeIf { it > 0 } ?: return ("" to "")
    val stdTime    = (p * kd * 3600.0) / w
    val refStdRev  = (p * kd) / rk
    return fmtF(stdTime) to fmtF(refStdRev)
}

private fun calcError(stdTime: String, obsTime: String): Double? {
    val s = d(stdTime).takeIf { it > 0 } ?: return null
    val o = d(obsTime).takeIf { it > 0 } ?: return null
    return (s - o) / o * 100.0
}

private enum class MStatus { NORMAL, FAST, SLOW }

private fun meterStatus(error: Double, cls: String): MStatus {
    val lim = d(cls).takeIf { it > 0 } ?: 1.0
    return when {
        error > lim  -> MStatus.FAST
        error < -lim -> MStatus.SLOW
        else         -> MStatus.NORMAL
    }
}

private fun statusColor(s: MStatus) = when (s) {
    MStatus.NORMAL -> MEmerald
    MStatus.FAST   -> MRed
    MStatus.SLOW   -> MAmber
}

// ── Screen ────────────────────────────────────────────────────────────────────
@Composable
fun MeterTestBenchScreen(onClose: () -> Unit = {}) {

    // Source Parameters
    var meterClass by rememberSaveable { mutableStateOf("1.0") }
    var volt       by rememberSaveable { mutableStateOf(DEF_VOLT) }
    var amp        by rememberSaveable { mutableStateOf(DEF_AMP) }
    var activeLoad by rememberSaveable { mutableStateOf(DEF_LOAD) }

    // Meter Spec
    var constant    by rememberSaveable { mutableStateOf(DEF_CONST) }
    var kh          by rememberSaveable { mutableStateOf(DEF_KH) }
    var targetPulse by rememberSaveable { mutableStateOf(DEF_PULSE) }

    // Sub-Standard
    var refStdRev by rememberSaveable { mutableStateOf(DEF_REF_STD_REV) }
    var refObsRev by rememberSaveable { mutableStateOf("") }

    // Time Observation
    var stdTime by rememberSaveable { mutableStateOf(DEF_STD_TIME) }
    var obsTime by rememberSaveable { mutableStateOf("") }

    // ── Helper: recalculate stdTime & refStdRev after any source change ───────
    fun syncDerived() {
        val (st, rsr) = deriveFromSource(volt, amp, activeLoad, kh, targetPulse, DEF_REF_KH)
        if (st.isNotEmpty())  stdTime   = st
        if (rsr.isNotEmpty()) refStdRev = rsr
    }

    // ── Bidirectional: volt/amp → load; load → amp ────────────────────────────
    fun onVoltChange(v: String) {
        volt = v
        val vd = d(v); val ad = d(amp)
        if (vd > 0 && ad > 0) activeLoad = fmtF(vd * ad)
        syncDerived()
    }
    fun onAmpChange(a: String) {
        amp = a
        val vd = d(volt); val ad = d(a)
        if (vd > 0 && ad > 0) activeLoad = fmtF(vd * ad)
        syncDerived()
    }
    fun onLoadChange(w: String) {
        activeLoad = w
        val wd = d(w); val vd = d(volt)
        if (wd > 0 && vd > 0) amp = fmtF(wd / vd)
        syncDerived()
    }

    // ── Constant ↔ Kh sync ────────────────────────────────────────────────────
    fun onConstantChange(c: String) {
        constant = c
        val cd = d(c).takeIf { it > 0 } ?: return
        kh = fmtF(1000.0 / cd)
        syncDerived()
    }
    fun onKhChange(k: String) {
        kh = k
        val kd = d(k).takeIf { it > 0 } ?: return
        constant = fmtF(1000.0 / kd)
        syncDerived()
    }
    fun onPulseChange(p: String) {
        targetPulse = p
        syncDerived()
    }

    // ── Preset buttons ────────────────────────────────────────────────────────
    fun applyPreset(a: Double) {
        volt = "240"; amp = fmtF(a)
        activeLoad = fmtF(240.0 * a)
        syncDerived()
    }

    // ── Results ───────────────────────────────────────────────────────────────
    val error    = calcError(stdTime, obsTime)
    val accuracy = error?.let { 100.0 + it }
    val status   = error?.let { meterStatus(it, meterClass) }

    // ── UI ────────────────────────────────────────────────────────────────────
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Header
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Speed, null, tint = MBlue, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("Meter Test Bench", fontSize = 19.sp, fontWeight = FontWeight.Bold,
                color = MText, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, "Close", tint = MSub)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Preset buttons
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PresetBtn("⚡ Light Load (1A)",  MYellow, Color(0xFF1A1600)) { applyPreset(1.0) }
            PresetBtn("⚡ Full Load (10A)", MOrange, Color(0xFF1A0800)) { applyPreset(10.0) }
        }

        Spacer(Modifier.height(16.dp))

        // ── Card 1: Source Parameters (Blue) ──────────────────────────────────
        MSection(title = "Source Parameters", accentColor = MBlue) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    MLabel("Meter Class")
                    ClassDropdown(meterClass) { meterClass = it }
                }
                Column(Modifier.weight(1f)) {
                    MLabel("Volt (V)")
                    MField(value = volt, onValueChange = { onVoltChange(it) })
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    MLabel("Amp (A)")
                    MField(value = amp, onValueChange = { onAmpChange(it) })
                }
                Column(Modifier.weight(1f)) {
                    MLabel("Active Load (W)")
                    MField(value = activeLoad, onValueChange = { onLoadChange(it) })
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ── Card 2: Meter Spec (Indigo) ───────────────────────────────────────
        MSection(title = "Meter Spec", accentColor = MIndigo) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    MLabel("Constant (Imp/kWh)")
                    MField(value = constant, onValueChange = { onConstantChange(it) })
                }
                Column(Modifier.weight(1f)) {
                    MLabel("Kh (Wh/p)")
                    MField(value = kh, onValueChange = { onKhChange(it) })
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth(0.5f)) {
                MLabel("Target Pulse")
                MField(value = targetPulse, onValueChange = { onPulseChange(it) })
            }
        }

        Spacer(Modifier.height(12.dp))

        // ── Card 3 & 4 side-by-side ───────────────────────────────────────────
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {

            // Sub-Standard (Purple)
            MSection(
                modifier = Modifier.weight(1f),
                title = "Sub-Standard",
                accentColor = MPurple
            ) {
                MLabel("Ref. Kh (Fixed)")
                MField(value = DEF_REF_KH, onValueChange = {}, enabled = false)
                Spacer(Modifier.height(8.dp))
                MLabel("Ref. Std. Rev")
                MField(value = refStdRev, onValueChange = {}, enabled = false)
                Spacer(Modifier.height(8.dp))
                MLabel("Ref. Obs. Rev")
                MField(value = refObsRev, onValueChange = { refObsRev = it })
            }

            // Time Observation (Teal)
            MSection(
                modifier = Modifier.weight(1f),
                title = "Time Observation",
                accentColor = MTeal
            ) {
                MLabel("Standard Time (s)")
                MField(value = stdTime, onValueChange = {}, enabled = false)
                Spacer(Modifier.height(8.dp))
                MLabel("Observed Time (s)")
                MField(value = obsTime, onValueChange = { obsTime = it })
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── Results row ───────────────────────────────────────────────────────
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val errLimit = d(meterClass).takeIf { it > 0 } ?: 1.0
            ResultCard(
                modifier = Modifier.weight(1f),
                label = "PERCENTAGE ERROR",
                value = error?.let { "${fmt2(it)} %" } ?: "—",
                valueColor = when {
                    error == null          -> MSub
                    abs(error) <= errLimit -> MEmerald
                    else                   -> MRed
                }
            )
            ResultCard(
                modifier = Modifier.weight(1f),
                label = "ACCURACY",
                value = accuracy?.let { "${fmt2(it)} %" } ?: "100.00 %",
                valueColor = MBlue
            )
        }

        Spacer(Modifier.height(12.dp))

        // ── Status badge ──────────────────────────────────────────────────────
        val displayStatus = status ?: MStatus.NORMAL
        val sColor = statusColor(displayStatus)
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = sColor.copy(alpha = 0.10f)),
            elevation = CardDefaults.elevatedCardElevation(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, sColor, RoundedCornerShape(16.dp))
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayStatus.name,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = sColor,
                    letterSpacing = 4.sp
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ── Reusable composables ──────────────────────────────────────────────────────

@Composable
private fun PresetBtn(text: String, tint: Color, bg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(bg)
            .border(1.dp, tint, RoundedCornerShape(50.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tint)
    }
}

@Composable
private fun MSection(
    modifier: Modifier = Modifier,
    title: String,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MSurface),
        elevation = CardDefaults.elevatedCardElevation(4.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                color = accentColor, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ResultCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = Color(0xFF1E293B)),
        elevation = CardDefaults.elevatedCardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 10.sp, color = MSub,
                letterSpacing = 0.8.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                color = valueColor, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun MLabel(text: String) {
    Text(text, fontSize = 10.sp, color = MSub, letterSpacing = 0.4.sp)
    Spacer(Modifier.height(3.dp))
}

@Composable
private fun MField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        textStyle = TextStyle(fontSize = 13.sp, color = MText),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MBlue,
            unfocusedBorderColor = MBorder,
            disabledBorderColor = MBorder,
            focusedTextColor = MText,
            unfocusedTextColor = MText,
            disabledTextColor = MSub,
            cursorColor = MBlue,
            focusedContainerColor = MField,
            unfocusedContainerColor = MField,
            disabledContainerColor = MField
        )
    )
}

@Composable
private fun ClassDropdown(selected: String, onSelect: (String) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MField)
                .border(1.dp, MBorder, RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Text(selected, fontSize = 13.sp, color = MText)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.wrapContentSize().background(MSurface)
        ) {
            meterClasses.forEach { cls ->
                DropdownMenuItem(
                    text = { Text(cls, color = MText, fontSize = 13.sp) },
                    onClick = { onSelect(cls); expanded = false },
                    colors = MenuDefaults.itemColors(textColor = MText)
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, widthDp = 420)
@Composable
private fun MeterTestPreview() {
    MeterTestBenchScreen()
}
