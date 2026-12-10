package com.nivitus.fittrack.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nivitus.fittrack.data.model.BodyEntry
import com.nivitus.fittrack.data.model.Sex

/**
 * Log weight and (optionally) measurements for one day. Waist enables the more accurate
 * waist-based body fat estimate; neck (+ hip for women) adds the Navy estimate as a second opinion.
 */
@Composable
fun BodyEntryDialog(
    initial: BodyEntry,
    sex: Sex,
    onSave: (BodyEntry) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Weight & measurements",
) {
    fun s(d: Double?) = d?.let { fmt(it) } ?: ""
    var weight by rememberSaveable { mutableStateOf(s(initial.weightKg)) }
    var waist by rememberSaveable { mutableStateOf(s(initial.waistCm)) }
    var neck by rememberSaveable { mutableStateOf(s(initial.neckCm)) }
    var hip by rememberSaveable { mutableStateOf(s(initial.hipCm)) }
    var measured by rememberSaveable { mutableStateOf(s(initial.measuredBodyFatPct)) }

    fun parse(text: String, range: ClosedFloatingPointRange<Double>): Pair<Double?, Boolean> {
        if (text.isBlank()) return null to true
        val v = text.toDoubleOrNull() ?: return null to false
        return v to (v in range)
    }
    val (w, wOk) = parse(weight, 25.0..300.0)
    val (wa, waOk) = parse(waist, 40.0..200.0)
    val (n, nOk) = parse(neck, 20.0..70.0)
    val (h, hOk) = parse(hip, 50.0..200.0)
    val (m, mOk) = parse(measured, 2.0..70.0)
    val valid = wOk && waOk && nOk && hOk && mOk && (w != null || wa != null || n != null || h != null || m != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NumberField(weight, { weight = it.take(5) }, "Weight", suffix = "kg", isError = !wOk)
                Text(
                    "Measurements (optional) give a better body fat estimate than weight alone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NumberField(waist, { waist = it.take(5) }, "Waist", suffix = "cm", isError = !waOk,
                    supportingText = "At belly-button level, standing relaxed, after breathing out")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(neck, { neck = it.take(4) }, "Neck", Modifier.weight(1f), suffix = "cm", isError = !nOk)
                    if (sex == Sex.FEMALE) {
                        NumberField(hip, { hip = it.take(5) }, "Hip", Modifier.weight(1f), suffix = "cm", isError = !hOk)
                    }
                }
                NumberField(measured, { measured = it.take(4) }, "Measured body fat", suffix = "%", isError = !mOk,
                    supportingText = "Only if you have a real measurement (DEXA scan, smart scale, calipers)")
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(initial.copy(weightKg = w, waistCm = wa, neckCm = n, hipCm = if (sex == Sex.FEMALE) h else initial.hipCm,
                        measuredBodyFatPct = m))
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
