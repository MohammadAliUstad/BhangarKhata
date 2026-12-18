package com.bhangarkhata.app.ui.parties

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_cancel
import bhangarkhata.shared.generated.resources.action_save
import bhangarkhata.shared.generated.resources.payment_amount
import bhangarkhata.shared.generated.resources.payment_note
import com.bhangarkhata.app.core.parseRupeesToPaise
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.ui.components.NumberField
import com.bhangarkhata.app.ui.components.PaymentModeChips
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** Amount + mode + note. Used for party payments, mill receipts and expenses. */
@Composable
fun AmountDialog(
    title: String,
    initialMode: PaymentMode = PaymentMode.CASH,
    initialAmountText: String = "",
    extraContent: @Composable () -> Unit = {},
    onSave: (amountPaise: Long, mode: PaymentMode, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amount by remember { mutableStateOf(initialAmountText) }
    var mode by remember { mutableStateOf(initialMode) }
    var note by remember { mutableStateOf("") }
    val paise = parseRupeesToPaise(amount) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                extraContent()
                NumberField(value = amount, onValueChange = { amount = it }, label = stringResource(Res.string.payment_amount), suffix = "₹")
                PaymentModeChips(
                    selected = mode,
                    onSelect = { mode = it },
                    modes = listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK, PaymentMode.CHEQUE)
                )
                TextInput(note, { note = it }, stringResource(Res.string.payment_note))
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(paise, mode, note); onDismiss() }, enabled = paise > 0) {
                Text(stringResource(Res.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } }
    )
}
