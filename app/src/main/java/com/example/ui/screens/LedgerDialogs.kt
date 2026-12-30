package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.theme.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

private fun launchSmsIntent(context: Context, phone: String, message: String) {
    try {
        val cleanPhone = phone.replace(" ", "").trim()
        val uri = if (cleanPhone.isNotEmpty()) "smsto:$cleanPhone".toUri() else "smsto:".toUri()
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(fallback, "Send Notification").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            // No SMS or share handler available
        }
    }
}

private fun showNativeDatePicker(context: Context, currentIsoDate: String, onDateSelected: (String) -> Unit) {
    val cal = Calendar.getInstance()
    try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(currentIsoDate)
        if (parsed != null) cal.time = parsed
    } catch (_: Exception) {}

    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            onDateSelected(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth))
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun formatDisplayDate(isoDate: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
        if (parsed != null) SimpleDateFormat("dd MMM, yyyy | EEE", Locale.US).format(parsed) else isoDate
    } catch (_: Exception) {
        isoDate
    }
}

fun formatCurrencyInr(amount: Double): String {
    return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN"))
        .format(amount)
        .replace(".00", "")
}

/**
 * Page 3 Reference: Add Deduction Dialog (Date, Amount, PF/ESI/Others chips, Description, Send SMS checkbox, Save)
 */
@Composable
fun AddDeductionDialog(
    employee: EmployeeEntity,
    initialDate: String,
    companyName: String,
    onDismiss: () -> Unit,
    onSave: (DeductionEntity) -> Unit
) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(initialDate) }
    var amountText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("PF") }
    var description by remember { mutableStateOf("") }
    var sendSms by remember { mutableStateOf(true) }
    val types = listOf("PF", "ESI", "Others")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Add Deduction", fontWeight = FontWeight.Bold)
                Text(employee.name, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showNativeDatePicker(context, date) { date = it } },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Date", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatDisplayDate(date), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Icon(Icons.Default.CalendarToday, contentDescription = "Pick Date", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    placeholder = { Text("e.g. 1800") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    leadingIcon = { Text("₹", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deduction_amount_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Deduction Type", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        types.forEach { t ->
                            val selected = selectedType == t
                            FilterChip(
                                selected = selected,
                                onClick = { selectedType = t },
                                label = { Text(t, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                shape = RoundedCornerShape(99.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.testTag("deduction_type_${t.lowercase()}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sendSms = !sendSms }
                ) {
                    Checkbox(checked = sendSms, onCheckedChange = { sendSms = it })
                    Text("Send SMS to Staff", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        val entity = DeductionEntity(
                            id = "d_${System.currentTimeMillis()}",
                            employeeId = employee.id,
                            date = date,
                            amount = amt,
                            type = selectedType,
                            note = description.trim()
                        )
                        onSave(entity)
                        if (sendSms) {
                            launchSmsIntent(
                                context,
                                employee.phone,
                                "$companyName: A $selectedType deduction of ${formatCurrencyInr(amt)} was recorded on $date.${if (description.isNotBlank()) " Note: $description" else ""}"
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_deduction_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Allowance / Bonus Dialog mirroring the Add Deduction experience
 */
@Composable
fun AddAllowanceDialog(
    employee: EmployeeEntity,
    initialDate: String,
    companyName: String,
    onDismiss: () -> Unit,
    onSave: (AllowanceEntity) -> Unit
) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(initialDate) }
    var amountText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("Bonus") }
    var description by remember { mutableStateOf("") }
    var sendSms by remember { mutableStateOf(false) }
    val types = listOf("Bonus", "Travel", "Allowance", "Others")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Add Allowance / Bonus", fontWeight = FontWeight.Bold)
                Text(employee.name, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showNativeDatePicker(context, date) { date = it } },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Date", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatDisplayDate(date), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Icon(Icons.Default.CalendarToday, contentDescription = "Pick Date", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    placeholder = { Text("e.g. 2500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    leadingIcon = { Text("₹", fontWeight = FontWeight.Bold, color = StatusGreen) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("allowance_amount_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Allowance Type", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        types.forEach { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = { selectedType = t },
                                label = { Text(t, fontSize = 12.sp) },
                                shape = RoundedCornerShape(99.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sendSms = !sendSms }
                ) {
                    Checkbox(checked = sendSms, onCheckedChange = { sendSms = it })
                    Text("Send SMS to Staff", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        onSave(
                            AllowanceEntity(
                                id = "al_${System.currentTimeMillis()}",
                                employeeId = employee.id,
                                date = date,
                                amount = amt,
                                type = selectedType,
                                note = description.trim()
                            )
                        )
                        if (sendSms) {
                            launchSmsIntent(
                                context,
                                employee.phone,
                                "$companyName: Great news! A $selectedType of ${formatCurrencyInr(amt)} was credited to your ledger on $date."
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_allowance_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Add Payment / Clear Dues Dialog
 */
@Composable
fun AddPaymentDialog(
    employee: EmployeeEntity,
    monthKey: String,
    initialDate: String,
    suggestedAmount: Double,
    companyName: String,
    isClearDues: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (PaymentEntity) -> Unit
) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(initialDate) }
    var amountText by remember {
        mutableStateOf(
            when {
                suggestedAmount <= 0.0 -> ""
                suggestedAmount % 1.0 == 0.0 -> suggestedAmount.toLong().toString()
                else -> String.format(Locale.US, "%.2f", suggestedAmount)
            }
        )
    }
    var selectedMethod by remember { mutableStateOf("UPI") }
    var note by remember { mutableStateOf(if (isClearDues) "Clear dues for $monthKey" else "") }
    var sendSms by remember { mutableStateOf(true) }
    val methods = listOf("UPI", "Bank", "Cash", "Online")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(if (isClearDues) "Clear Pending Dues" else "Add Salary Payment", fontWeight = FontWeight.Bold)
                Text("${employee.name} · Cycle $monthKey", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showNativeDatePicker(context, date) { date = it } },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Payment Date", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatDisplayDate(date), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Icon(Icons.Default.CalendarToday, contentDescription = "Pick Date", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Payment Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    leadingIcon = { Text("₹", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Payment Mode", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        methods.forEach { m ->
                            FilterChip(
                                selected = selectedMethod == m,
                                onClick = { selectedMethod = m },
                                label = { Text(m, fontSize = 12.sp) },
                                shape = RoundedCornerShape(99.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / Reference (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sendSms = !sendSms }
                ) {
                    Checkbox(checked = sendSms, onCheckedChange = { sendSms = it })
                    Text("Send SMS Receipt to Staff", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        onSave(
                            PaymentEntity(
                                id = "p_${System.currentTimeMillis()}",
                                employeeId = employee.id,
                                monthKey = monthKey,
                                date = date,
                                amount = amt,
                                method = selectedMethod,
                                note = note.trim()
                            )
                        )
                        if (sendSms) {
                            launchSmsIntent(
                                context,
                                employee.phone,
                                "$companyName: Payment of ${formatCurrencyInr(amt)} via $selectedMethod has been processed on $date for cycle $monthKey."
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_payment_button")
            ) {
                Text(if (isClearDues) "Confirm & Clear" else "Save Payment")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Page 2 Reference: Download & Share Salary Slip Dialog
 * From Date / To Date pickers, Full Slip vs Summary radio cards, Share + Download PDF buttons.
 */
@Composable
fun SalarySlipExportDialog(
    summary: SalarySummary,
    companyName: String,
    year: Int,
    month: Int,
    onDismiss: () -> Unit,
    onShareText: (String) -> Unit,
    onDownloadPdf: (fromDate: String, toDate: String, isSummary: Boolean) -> Unit
) {
    val context = LocalContext.current
    val lastDay = com.example.data.repository.ApsaRoxRepository.getDaysInMonth(year, month)
    var fromDate by remember { mutableStateOf(String.format(Locale.US, "%04d-%02d-01", year, month)) }
    var toDate by remember { mutableStateOf(String.format(Locale.US, "%04d-%02d-%02d", year, month, lastDay)) }
    var isSummary by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Download Salary Slip", fontWeight = FontWeight.Bold)
                Text(summary.employee.name, fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showNativeDatePicker(context, fromDate) { fromDate = it } },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("From Date", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatDisplayDate(fromDate), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Icon(Icons.Default.CalendarMonth, contentDescription = "From Date", tint = MaterialTheme.colorScheme.secondary)
                    }
                }

                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showNativeDatePicker(context, toDate) { toDate = it } },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("To Date", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatDisplayDate(toDate), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Icon(Icons.Default.CalendarMonth, contentDescription = "To Date", tint = MaterialTheme.colorScheme.secondary)
                    }
                }

                // Full Slip vs Summary Radio Selector Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (!isSummary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(
                            1.5.dp,
                            if (!isSummary) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { isSummary = false }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            RadioButton(selected = !isSummary, onClick = { isSummary = false })
                            Text("Full Slip", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSummary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(
                            1.5.dp,
                            if (isSummary) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { isSummary = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            RadioButton(selected = isSummary, onClick = { isSummary = true })
                            Text("Summary", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Preview Strip
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Net Payable / Pending:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${formatCurrencyInr(summary.netSalary)} / ${formatCurrencyInr(summary.totalPending)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (summary.pendingLoanBalance > 0 || summary.loanEmi > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Pending Loan Balance:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    formatCurrencyInr(summary.pendingLoanBalance),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (summary.pendingLoanBalance > 0) StatusAmber else StatusGreen
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val slipText = buildString {
                            append("🧾 *$companyName - ${if (isSummary) "Salary Summary" else "Full Salary Slip"}*\n")
                            append("Employee: ${summary.employee.name} (${summary.employee.eid})\n")
                            append("Period: $fromDate to $toDate\n")
                            append("────────────────────\n")
                            append("Earned Salary: ${formatCurrencyInr(summary.earnedSalary)}\n")
                            if (!isSummary) {
                                if (summary.otAmount > 0) append("Overtime Pay: +${formatCurrencyInr(summary.otAmount)}\n")
                                if (summary.allowancesTotal > 0) append("Allowances/Bonus: +${formatCurrencyInr(summary.allowancesTotal)}\n")
                                if (summary.pfDeduction > 0) append("PF Deduction: -${formatCurrencyInr(summary.pfDeduction)}\n")
                                if (summary.esiDeduction > 0) append("ESI Deduction: -${formatCurrencyInr(summary.esiDeduction)}\n")
                                if (summary.otherDeduction > 0) append("Other Deduction: -${formatCurrencyInr(summary.otherDeduction)}\n")
                                if (summary.loanEmi > 0) append("Loan EMI: -${formatCurrencyInr(summary.loanEmi)}\n")
                                if (summary.advanceDeduction > 0) append("Advance: -${formatCurrencyInr(summary.advanceDeduction)}\n")
                            }
                            if (summary.pendingLoanBalance > 0) {
                                append("Pending Loan Balance: ${formatCurrencyInr(summary.pendingLoanBalance)}\n")
                            }
                            append("Net Payable: ${formatCurrencyInr(summary.netSalary)}\n")
                            append("Payments Made: ${formatCurrencyInr(summary.paymentsMade)}\n")
                            append("*Total Pending: ${formatCurrencyInr(summary.totalPending)}*\n")
                            append("🔒 Verified via ApsaRox")
                        }
                        onShareText(slipText)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share", tint = StatusGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }

                Button(
                    onClick = { onDownloadPdf(fromDate, toDate, isSummary) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("download_salary_slip_pdf_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = "Download PDF", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Download")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
