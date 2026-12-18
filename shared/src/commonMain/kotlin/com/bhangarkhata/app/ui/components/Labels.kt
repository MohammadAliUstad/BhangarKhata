package com.bhangarkhata.app.ui.components

import androidx.compose.runtime.Composable
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.expense_diesel
import bhangarkhata.shared.generated.resources.expense_electricity
import bhangarkhata.shared.generated.resources.expense_food
import bhangarkhata.shared.generated.resources.expense_labour
import bhangarkhata.shared.generated.resources.expense_other
import bhangarkhata.shared.generated.resources.expense_rent
import bhangarkhata.shared.generated.resources.expense_transport
import bhangarkhata.shared.generated.resources.mode_bank
import bhangarkhata.shared.generated.resources.mode_cash
import bhangarkhata.shared.generated.resources.mode_cheque
import bhangarkhata.shared.generated.resources.mode_credit
import bhangarkhata.shared.generated.resources.mode_upi
import bhangarkhata.shared.generated.resources.party_type_buyer
import bhangarkhata.shared.generated.resources.party_type_merchant
import bhangarkhata.shared.generated.resources.party_type_mill
import bhangarkhata.shared.generated.resources.party_type_seller
import bhangarkhata.shared.generated.resources.truck_loaded
import bhangarkhata.shared.generated.resources.truck_paid
import bhangarkhata.shared.generated.resources.truck_weighed
import com.bhangarkhata.app.domain.ExpenseKind
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.TruckStatus
import org.jetbrains.compose.resources.stringResource

@Composable
fun paymentModeLabel(mode: PaymentMode): String = stringResource(
    when (mode) {
        PaymentMode.CASH -> Res.string.mode_cash
        PaymentMode.UPI -> Res.string.mode_upi
        PaymentMode.BANK -> Res.string.mode_bank
        PaymentMode.CHEQUE -> Res.string.mode_cheque
        PaymentMode.CREDIT -> Res.string.mode_credit
    }
)

@Composable
fun partyTypeLabel(type: PartyType): String = stringResource(
    when (type) {
        PartyType.SELLER -> Res.string.party_type_seller
        PartyType.MERCHANT -> Res.string.party_type_merchant
        PartyType.MILL -> Res.string.party_type_mill
        PartyType.BUYER -> Res.string.party_type_buyer
    }
)

@Composable
fun expenseKindLabel(kind: ExpenseKind): String = stringResource(
    when (kind) {
        ExpenseKind.LABOUR -> Res.string.expense_labour
        ExpenseKind.DIESEL -> Res.string.expense_diesel
        ExpenseKind.TRANSPORT -> Res.string.expense_transport
        ExpenseKind.FOOD -> Res.string.expense_food
        ExpenseKind.RENT -> Res.string.expense_rent
        ExpenseKind.ELECTRICITY -> Res.string.expense_electricity
        ExpenseKind.OTHER -> Res.string.expense_other
    }
)

@Composable
fun truckStatusLabel(status: TruckStatus): String = stringResource(
    when (status) {
        TruckStatus.LOADED -> Res.string.truck_loaded
        TruckStatus.WEIGHED -> Res.string.truck_weighed
        TruckStatus.PAID -> Res.string.truck_paid
    }
)
