package pl.syzygy.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.syzygy.ui.format.DurationInput
import pl.syzygy.ui.format.DurationUnit
import pl.syzygy.ui.format.unitLabel

/**
 * Number field with a minutes / hours / days switch. [units] limits the choice (e.g. only days).
 * On a wide screen both sit in one row; in a narrow space (a dialog) the switch goes under the field.
 */
@Composable
fun DurationField(
    value: DurationInput,
    onValueChange: (DurationInput) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    units: List<DurationUnit> = DurationUnit.entries,
    isError: Boolean = false,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= WIDE_LAYOUT_MIN) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmountField(value, onValueChange, label, isError, Modifier.width(120.dp))
                UnitSwitch(value, onValueChange, units, Modifier.fillMaxWidth())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AmountField(value, onValueChange, label, isError, Modifier.fillMaxWidth())
                UnitSwitch(value, onValueChange, units, Modifier.fillMaxWidth())
            }
        }
    }
}

private val WIDE_LAYOUT_MIN = 340.dp

@Composable
private fun AmountField(
    value: DurationInput,
    onValueChange: (DurationInput) -> Unit,
    label: String,
    isError: Boolean,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = value.amount,
        onValueChange = { text -> onValueChange(value.copy(amount = text.filter(Char::isDigit).take(7))) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        isError = isError || value.minutes == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitSwitch(
    value: DurationInput,
    onValueChange: (DurationInput) -> Unit,
    units: List<DurationUnit>,
    modifier: Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier) {
        units.forEachIndexed { index, unit ->
            SegmentedButton(
                selected = value.unit == unit,
                onClick = { onValueChange(value.copy(unit = unit)) },
                shape = SegmentedButtonDefaults.itemShape(index, units.size),
                icon = {},
            ) { Text(unitLabel(unit), maxLines = 1, softWrap = false) }
        }
    }
}
