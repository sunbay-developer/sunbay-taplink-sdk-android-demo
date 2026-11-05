package com.sunmi.tapro.taplink.demo.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sunmi.tapro.taplink.demo.ui.screens.main.PaymentOption
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick

@Composable
internal fun PaymentOptionMenu(
    expanded: Boolean,
    selectedOption: PaymentOption,
    onDismiss: () -> Unit,
    onSelect: (PaymentOption) -> Unit,
    modifier: Modifier = Modifier
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = modifier) {
        PaymentOption.entries.forEachIndexed { index, option ->
            if (index > 0 && PaymentOption.entries[index - 1].group != option.group) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            }
            val isSelected = option == selectedOption
            DropdownMenuItem(
                text = { Text(option.label) },
                modifier = Modifier.semantics { selected = isSelected },
                onClick = rememberDebouncedClick {
                    onDismiss()
                    onSelect(option)
                },
                trailingIcon = if (isSelected) {
                    {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else null
            )
        }
    }
}
