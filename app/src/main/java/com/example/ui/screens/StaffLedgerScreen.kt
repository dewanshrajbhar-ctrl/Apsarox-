package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.core.net.toUri
import java.util.Locale
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LoanEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppNavTab
import com.example.ui.viewmodel.ApsaRoxViewModel
import com.example.util.PdfReportGenerator

/**
 * Page 4 Reference: Automatic Salary Calculation & Individual Staff Ledger Screen.
 * Shows Total Pending hero card, Salary Slip export, Add Payment / Attendance / Overtime /
 * Allowance / Deduction (PF, ESI) / Loans tiles, monthly breakdown, Clear Dues CTA, and ledger history.
 */
@Composable
fun StaffLedgerScreen(
    employeeId: String,
    viewModel: ApsaRoxViewModel
) {
    val context = LocalContext.current
    val employees by viewModel.employees.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val selectedYear by viewModel.selectedYear.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val deductions by viewModel.deductions.collectAsState()
    val allowances by viewModel.allowances.collectAsState()
    val payments by viewModel.payments.collectAsState()
    val loans by viewModel.loans.collectAsState()
    val advances by viewModel.advances.collectAsState()
    val holidays by viewModel.holidays.collectAsState()
    val currentMonthAttendance by viewModel.currentMonthAttendance.collectAsState()

    val employee = employees.find { it.id == employeeId }
    if (employee == null) {
        LaunchedEffect(employeeId) {
            viewModel.closeStaffLedger()
        }
        return
    }

    BackHandler { viewModel.closeStaffLedger() }

    val monthKey = String.format(Locale.US, "%04d-%02d", selectedYear, selectedMonth)
    val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    val monthLabel = monthNames.getOrElse(selectedMonth - 1) { "" }

    val salarySummary = remember(
        employee, selectedYear, selectedMonth, currentMonthAttendance,
        deductions, allowances, payments, loans, advances, holidays, settings
    ) {
        viewModel.getSalarySummaryForEmployee(employeeId)
    }

    val empDeductions = deductions.filter { it.employeeId == employeeId && it.date.startsWith(monthKey) }
    val empAllowances = allowances.filter { it.employeeId == employeeId && it.date.startsWith(monthKey) }
    val empPayments = payments.filter {
        it.employeeId == employeeId &&
            (if (it.monthKey.isNotBlank()) it.monthKey == monthKey else it.date.startsWith(monthKey))
    }
    val empLoans = loans.filter { it.employeeId == employeeId }

    var showDeductionDialog by remember { mutableStateOf(false) }
    var showAllowanceDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var isClearDuesMode by remember { mutableStateOf(false) }
    var showSlipDialog by remember { mutableStateOf(false) }
    var showLoanDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("staff_ledger_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row: Back + Staff Name + Phone + Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = { viewModel.closeStaffLedger() },
                        modifier = Modifier.testTag("ledger_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.secondary)
                    }
                    Column {
                        Text(employee.name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        val phoneLabel = employee.phone.ifBlank { "${employee.eid} · ${employee.dept}" }
                        Text(
                            text = phoneLabel,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.clickable(enabled = employee.phone.isNotBlank()) {
                                try {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, "tel:${employee.phone.replace(" ", "")}".toUri())
                                    context.startActivity(dialIntent)
                                } catch (_: Exception) {
                                    viewModel.showNotification("No phone dialer available on this device", true)
                                }
                            }
                        )
                    }
                }

                TextButton(
                    onClick = {
                        viewModel.closeStaffLedger()
                        viewModel.currentTab.value = AppNavTab.SETTINGS
                    }
                ) {
                    Text("Setting", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Settings, contentDescription = "Settings", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        // Total Pending Hero Card + Salary Slip CTA
        salarySummary?.let { summary ->
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                        )
                    ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Total Pending ($monthLabel)",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "(-) ${formatCurrencyInr(summary.totalPending)}",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${employee.salaryType} · ${summary.payableDays}/${summary.monthSummary.workingDays} Paid Days",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        FilledTonalButton(
                            onClick = { showSlipDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("ledger_salary_slip_button")
                        ) {
                            Icon(Icons.Default.Description, contentDescription = "Salary Slip", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Salary Slip", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Primary Pair: Add Payment & Attendance
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LedgerPrimaryActionCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "Add Payment",
                        subtitle = "Advance, Salary",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ledger_add_payment_card"),
                        onClick = {
                            isClearDuesMode = false
                            showPaymentDialog = true
                        }
                    )
                    LedgerPrimaryActionCard(
                        icon = Icons.Default.EventAvailable,
                        title = "Attendance",
                        subtitle = "Overtime, Late Fine",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.selectedEmployeeId.value = employee.id
                            viewModel.dashboardSubMode.value = "monthly"
                            viewModel.closeStaffLedger()
                            viewModel.currentTab.value = AppNavTab.DASHBOARD
                        }
                    )
                }
            }

            // 4 Quick Action Icon Tiles (Overtime, Allowance/Bonus, Deduction PF/ESI, Loans)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LedgerQuickTile(
                        icon = Icons.Default.MoreTime,
                        label = "Overtime",
                        tint = StatusGreen,
                        modifier = Modifier.weight(1f)
                    ) {
                        viewModel.reportType.value = "overtime"
                        viewModel.closeStaffLedger()
                        viewModel.currentTab.value = AppNavTab.REPORTS
                    }
                    LedgerQuickTile(
                        icon = Icons.Default.CardGiftcard,
                        label = "Allowance /\nBonus",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ledger_add_allowance_tile")
                    ) {
                        showAllowanceDialog = true
                    }
                    LedgerQuickTile(
                        icon = Icons.Default.ContentCut,
                        label = "Deduction\n(PF, ESI)",
                        tint = StatusRed,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ledger_add_deduction_tile")
                    ) {
                        showDeductionDialog = true
                    }
                    LedgerQuickTile(
                        icon = Icons.Default.Savings,
                        label = "Loans",
                        tint = StatusAmber,
                        modifier = Modifier.weight(1f)
                    ) {
                        showLoanDialog = true
                    }
                }
            }

            // Monthly Automatic Salary Breakdown Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LedgerBreakdownRow(
                            title = "$monthLabel Salary",
                            subtitle = "Salary Till Date (${summary.payableDays}d)",
                            value = "(-) ${formatCurrencyInr(summary.earnedSalary + summary.otAmount)}",
                            valueColor = MaterialTheme.colorScheme.onSurface
                        )
                        if (summary.allowancesTotal > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            LedgerBreakdownRow(
                                title = "Allowances / Bonus",
                                subtitle = "${empAllowances.size} credit(s)",
                                value = "(+) ${formatCurrencyInr(summary.allowancesTotal)}",
                                valueColor = StatusGreen
                            )
                        }
                        val totalDed = summary.pfDeduction + summary.esiDeduction + summary.otherDeduction + summary.loanEmi + summary.advanceDeduction + summary.lateDeduction
                        if (totalDed > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            LedgerBreakdownRow(
                                title = "Deductions & Recoveries",
                                subtitle = "PF ${formatCurrencyInr(summary.pfDeduction)} · ESI ${formatCurrencyInr(summary.esiDeduction)} · Loan/Adv",
                                value = "${formatCurrencyInr(totalDed)}",
                                valueColor = StatusRed
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        LedgerBreakdownRow(
                            title = "$monthLabel Payments",
                            subtitle = "${empPayments.size} payout(s) recorded",
                            value = formatCurrencyInr(summary.paymentsMade),
                            valueColor = MaterialTheme.colorScheme.secondary
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        LedgerBreakdownRow(
                            title = "Previous Closing Balance",
                            subtitle = "Carried forward",
                            value = formatCurrencyInr(summary.previousClosingBalance),
                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(4.dp))

                        // Clear Dues Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    isClearDuesMode = true
                                    showPaymentDialog = true
                                },
                                enabled = summary.totalPending > 0.0,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("ledger_clear_dues_button")
                            ) {
                                Text(if (summary.totalPending > 0.0) "Clear Dues" else "All Dues Settled", fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                                Text("Pending Dues", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "(-) ${formatCurrencyInr(summary.totalPending)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = if (summary.totalPending > 0.0) StatusRed else StatusGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        // Deductions History
        if (empDeductions.isNotEmpty()) {
            item {
                Text("Deductions (PF / ESI / Others)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary)
            }
            items(empDeductions) { d ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${d.type} Deduction · ${formatCurrencyInr(d.amount)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = StatusRed)
                            Text("${d.date}${if (d.note.isNotBlank()) " · ${d.note}" else ""}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteDeduction(d.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Deduction", tint = StatusRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Allowances History
        if (empAllowances.isNotEmpty()) {
            item {
                Text("Allowances & Bonuses", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary)
            }
            items(empAllowances) { al ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${al.type} · +${formatCurrencyInr(al.amount)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = StatusGreen)
                            Text("${al.date}${if (al.note.isNotBlank()) " · ${al.note}" else ""}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteAllowance(al.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Allowance", tint = StatusRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Payments History
        item {
            Text("Payments & Settlements", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary)
        }
        if (empPayments.isEmpty()) {
            item {
                Text("No payments recorded for $monthLabel $selectedYear yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(empPayments) { pay ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${formatCurrencyInr(pay.amount)} via ${pay.method}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
                            Text("${pay.date}${if (pay.note.isNotBlank()) " · ${pay.note}" else ""}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deletePayment(pay.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Payment", tint = StatusRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Active Loans snapshot
        if (empLoans.isNotEmpty()) {
            item {
                Text("Active Loans", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary)
            }
            items(empLoans) { loan ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Loan ${formatCurrencyInr(loan.amount)} · EMI ${formatCurrencyInr(loan.emi)}/mo", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Starts ${loan.startMonth} · ${loan.note}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteLoan(loan.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Loan", tint = StatusRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showDeductionDialog) {
        AddDeductionDialog(
            employee = employee,
            initialDate = viewModel.getTodayString(),
            companyName = settings.companyName,
            onDismiss = { showDeductionDialog = false },
            onSave = {
                viewModel.saveDeduction(it)
                showDeductionDialog = false
            }
        )
    }

    if (showAllowanceDialog) {
        AddAllowanceDialog(
            employee = employee,
            initialDate = viewModel.getTodayString(),
            companyName = settings.companyName,
            onDismiss = { showAllowanceDialog = false },
            onSave = {
                viewModel.saveAllowance(it)
                showAllowanceDialog = false
            }
        )
    }

    if (showPaymentDialog && salarySummary != null) {
        AddPaymentDialog(
            employee = employee,
            monthKey = monthKey,
            initialDate = viewModel.getTodayString(),
            suggestedAmount = if (isClearDuesMode) salarySummary.totalPending else 0.0,
            companyName = settings.companyName,
            isClearDues = isClearDuesMode,
            onDismiss = { showPaymentDialog = false },
            onSave = {
                viewModel.savePayment(it)
                showPaymentDialog = false
            }
        )
    }

    if (showSlipDialog && salarySummary != null) {
        SalarySlipExportDialog(
            summary = salarySummary,
            companyName = settings.companyName,
            year = selectedYear,
            month = selectedMonth,
            onDismiss = { showSlipDialog = false },
            onShareText = { text ->
                val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_TEXT, text)
                    type = "text/plain"
                }
                try {
                    context.startActivity(Intent.createChooser(sendIntent, "Share Salary Slip"))
                } catch (_: Exception) {
                    viewModel.showNotification("No app available to share salary slip", true)
                }
            },
            onDownloadPdf = { fromDate, toDate, isSummary ->
                val pdf = PdfReportGenerator.generateSalarySlipPdf(
                    context = context,
                    companyName = settings.companyName,
                    year = selectedYear,
                    month = selectedMonth,
                    salarySummary = salarySummary,
                    isSummary = isSummary,
                    dateRangeLabel = "$fromDate to $toDate"
                )
                PdfReportGenerator.openOrSharePdf(context, pdf, "Download / Share Salary Slip PDF")
                viewModel.showNotification("Generated ${if (isSummary) "Summary" else "Full"} Salary Slip PDF")
                showSlipDialog = false
            }
        )
    }

    if (showLoanDialog) {
        var amountText by remember { mutableStateOf("") }
        var emiText by remember { mutableStateOf("") }
        var noteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLoanDialog = false },
            title = { Text("Add Loan · ${employee.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Loan Amount (₹)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = emiText, onValueChange = { emiText = it }, label = { Text("Monthly EMI (₹)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = noteText, onValueChange = { noteText = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    val emi = emiText.toDoubleOrNull() ?: 0.0
                    if (amt > 0 && emi > 0) {
                        viewModel.saveLoan(LoanEntity("l_${System.currentTimeMillis()}", employee.id, amt, emi, monthKey, noteText))
                        showLoanDialog = false
                    }
                }) { Text("Save Loan") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showLoanDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LedgerPrimaryActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accentColor.copy(alpha = 0.16f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(20.dp))
                }
            }
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LedgerQuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LedgerBreakdownRow(
    title: String,
    subtitle: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = valueColor)
    }
}
