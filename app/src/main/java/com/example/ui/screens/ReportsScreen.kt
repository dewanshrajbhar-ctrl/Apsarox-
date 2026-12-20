package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SalarySummary
import com.example.data.repository.ApsaRoxRepository
import com.example.ui.theme.*
import com.example.ui.viewmodel.ApsaRoxViewModel
import com.example.util.PdfReportGenerator
import java.util.Locale

/**
 * Page 1 Reference: Payments Report + Full Business Reports Suite.
 * Shows Cycle dropdown, Download PDF, and rich per-staff payment cards with
 * Cycle Salary, Payments Made, Previous Closing Balance, Total Pending, and Pay / Clear Dues action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(viewModel: ApsaRoxViewModel) {
    val context = LocalContext.current
    val employees by viewModel.employees.collectAsState()
    val holidays by viewModel.holidays.collectAsState()
    val attendanceRecords by viewModel.currentMonthAttendance.collectAsState()
    val loans by viewModel.loans.collectAsState()
    val advances by viewModel.advances.collectAsState()
    val deductions by viewModel.deductions.collectAsState()
    val allowances by viewModel.allowances.collectAsState()
    val payments by viewModel.payments.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val selectedYear by viewModel.selectedYear.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()

    val reportType by viewModel.reportType.collectAsState()
    val fromDate by viewModel.reportFromDate.collectAsState()
    val toDate by viewModel.reportToDate.collectAsState()
    val deptFilter by viewModel.reportDeptFilter.collectAsState()

    val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    val shortMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val daysInCycle = ApsaRoxRepository.getDaysInMonth(selectedYear, selectedMonth)
    val cycleLabel = "1 ${shortMonths.getOrElse(selectedMonth - 1) { "" }} - $daysInCycle ${shortMonths.getOrElse(selectedMonth - 1) { "" }}"
    val monthKey = String.format(Locale.US, "%04d-%02d", selectedYear, selectedMonth)

    val reportTypes = listOf(
        "payments" to "Payments Report",
        "monthly" to "Monthly Summary",
        "daily" to "Daily Log",
        "overtime" to "Overtime Analysis",
        "late" to "Late Attendance",
        "absence" to "Absence Audit",
        "salary" to "Salary Register"
    )

    val activeEmployees = employees.filter { it.active && (deptFilter.isEmpty() || it.dept == deptFilter) }
    val todayDate = viewModel.getTodayString()
    val repo = remember(context) { ApsaRoxRepository(com.example.data.db.AppDatabase.getInstance(context)) }

    val paymentSummaries = remember(
        activeEmployees, attendanceRecords, holidays, loans, advances, deductions, allowances, payments, settings, selectedYear, selectedMonth
    ) {
        activeEmployees.map { emp ->
            val empAtt = attendanceRecords.filter { it.employeeId == emp.id }.associateBy { it.date }
            val (summary, _) = repo.calculateMonthSummary(emp, selectedYear, selectedMonth, empAtt, holidays, settings, todayDate)
            repo.calculateSalary(
                employee = emp,
                year = selectedYear,
                month = selectedMonth,
                monthSummary = summary,
                loans = loans,
                advances = advances,
                settings = settings,
                deductions = deductions,
                allowances = allowances,
                payments = payments
            )
        }
    }

    var payingSummary by remember { mutableStateOf<SalarySummary?>(null) }

    // Build tabular report data
    val (headers, rows) = remember(reportType, fromDate, toDate, activeEmployees, attendanceRecords, holidays, settings, paymentSummaries) {
        when (reportType) {
            "payments" -> {
                val h = listOf("EID", "Name", "Cycle Salary", "Payments", "Closing Bal", "Total Pending")
                val r = paymentSummaries.map { s ->
                    listOf(
                        s.employee.eid,
                        s.employee.name,
                        formatCurrencyInr(s.netSalary),
                        formatCurrencyInr(s.paymentsMade),
                        formatCurrencyInr(s.previousClosingBalance),
                        formatCurrencyInr(s.totalPending)
                    )
                }
                Pair(h, r)
            }
            "daily" -> {
                val h = listOf("EID", "Name", "Date", "IN", "OUT", "Work (h)", "OT (h)", "Status", "Notes")
                val attMap = attendanceRecords.associateBy { "${it.employeeId}|${it.date}" }
                val r = activeEmployees.map { emp ->
                    val rec = attMap["${emp.id}|$fromDate"]
                    val info = repo.calculateDayInfo(emp, fromDate, rec, holidays, settings, todayDate)
                    listOf(
                        emp.eid, emp.name, fromDate,
                        info.ins.joinToString(", ").ifEmpty { "—" },
                        info.outs.joinToString(", ").ifEmpty { "—" },
                        ApsaRoxRepository.minutesToTime(info.workMinutes),
                        ApsaRoxRepository.minutesToTime(info.otMinutes),
                        info.status, info.notes
                    )
                }
                Pair(h, r)
            }
            "overtime" -> {
                val h = listOf("EID", "Name", "Working Days", "Total Work", "OT Hours", "OT Rate (₹)", "OT Amount (₹)")
                val r = paymentSummaries.map { sal ->
                    listOf(
                        sal.employee.eid, sal.employee.name,
                        "${sal.monthSummary.workingDays}",
                        "${ApsaRoxRepository.minutesToTime(sal.monthSummary.workMinutes)}h",
                        "${ApsaRoxRepository.minutesToTime(sal.monthSummary.otMinutes)}h",
                        String.format(Locale.US, "%.1f", sal.otRatePerHour),
                        String.format(Locale.US, "%.0f", sal.otAmount)
                    )
                }
                Pair(h, r)
            }
            "late" -> {
                val h = listOf("EID", "Name", "Late Days", "Late Minutes", "Fine Rate (₹)", "Deduction (₹)")
                val r = paymentSummaries.map { sal ->
                    listOf(
                        sal.employee.eid, sal.employee.name,
                        "${sal.monthSummary.lateDays}",
                        "${sal.monthSummary.lateMinutesTotal}m",
                        "${settings.lateFine}",
                        String.format(Locale.US, "%.0f", sal.lateDeduction)
                    )
                }
                Pair(h, r)
            }
            "absence" -> {
                val h = listOf("EID", "Name", "Total Days", "Present", "Absent", "Leave", "Att %")
                val r = paymentSummaries.map { sal ->
                    listOf(
                        sal.employee.eid, sal.employee.name,
                        "${sal.monthSummary.workingDays}",
                        "${sal.monthSummary.presentDays + sal.monthSummary.wfhDays}",
                        "${sal.monthSummary.absentDays}",
                        "${sal.monthSummary.leaveDays}",
                        String.format(Locale.US, "%.1f%%", sal.monthSummary.attendancePct)
                    )
                }
                Pair(h, r)
            }
            "salary" -> {
                val h = listOf("EID", "Name", "Base Salary", "Payable", "Earned", "OT/Bonus", "Deduct (-)", "Net Pay")
                val r = paymentSummaries.map { sal ->
                    val totalDeduct = sal.lateDeduction + sal.loanEmi + sal.advanceDeduction + sal.pfDeduction + sal.esiDeduction + sal.otherDeduction
                    listOf(
                        sal.employee.eid, sal.employee.name,
                        formatCurrencyInr(sal.employee.salary),
                        "${sal.payableDays}d",
                        formatCurrencyInr(sal.earnedSalary),
                        formatCurrencyInr(sal.otAmount + sal.allowancesTotal),
                        formatCurrencyInr(totalDeduct),
                        formatCurrencyInr(sal.netSalary)
                    )
                }
                Pair(h, r)
            }
            else -> {
                val h = listOf("EID", "Name", "Working", "Present", "Absent", "Half", "Leave", "Off", "Work (h)", "OT (h)", "Att %")
                val r = paymentSummaries.map { sal ->
                    val s = sal.monthSummary
                    listOf(
                        sal.employee.eid, sal.employee.name,
                        "${s.workingDays}", "${s.presentDays + s.wfhDays}", "${s.absentDays}",
                        "${s.halfDays}", "${s.leaveDays}", "${s.weeklyOffDays}",
                        ApsaRoxRepository.minutesToTime(s.workMinutes),
                        ApsaRoxRepository.minutesToTime(s.otMinutes),
                        String.format(Locale.US, "%.1f%%", s.attendancePct)
                    )
                }
                Pair(h, r)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Filter Controls Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (reportType == "payments") "Payments Report" else "Business Reports",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = {
                                val currentTitle = reportTypes.find { it.first == reportType }?.second ?: "Business"
                                val pdf = PdfReportGenerator.generateCustomReportPdf(
                                    context = context,
                                    companyName = settings.companyName,
                                    reportTitle = currentTitle,
                                    dateRange = "$fromDate to $toDate",
                                    headers = headers,
                                    rows = rows
                                )
                                PdfReportGenerator.openOrSharePdf(context, pdf, "Share $currentTitle PDF Report")
                                viewModel.showNotification("Generated $currentTitle PDF Report")
                            },
                            modifier = Modifier.testTag("generate_pdf_report_button")
                        ) {
                            Text("Download", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.Download, contentDescription = "Download PDF", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Report Type Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        reportTypes.forEach { (key, label) ->
                            FilterChip(
                                selected = reportType == key,
                                onClick = { viewModel.reportType.value = key },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }

                    // Cycle / Month Dropdown
                    var cycleExpanded by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { cycleExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Current Cycle · ${monthNames.getOrElse(selectedMonth - 1) { "" }} $selectedYear ($cycleLabel)")
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = cycleExpanded, onDismissRequest = { cycleExpanded = false }) {
                            monthNames.forEachIndexed { idx, name ->
                                DropdownMenuItem(
                                    text = { Text("$name $selectedYear") },
                                    onClick = {
                                        viewModel.selectedMonth.value = idx + 1
                                        val lastD = ApsaRoxRepository.getDaysInMonth(selectedYear, idx + 1)
                                        viewModel.reportFromDate.value = String.format(Locale.US, "%04d-%02d-01", selectedYear, idx + 1)
                                        viewModel.reportToDate.value = String.format(Locale.US, "%04d-%02d-%02d", selectedYear, idx + 1, lastD)
                                        cycleExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (reportType != "payments") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = fromDate,
                                onValueChange = { viewModel.reportFromDate.value = it },
                                label = { Text("From Date") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = toDate,
                                onValueChange = { viewModel.reportToDate.value = it },
                                label = { Text("To Date") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val csv = buildString {
                                    append(headers.joinToString(",") { "\"$it\"" } + "\n")
                                    rows.forEach { row ->
                                        append(row.joinToString(",") { "\"$it\"" } + "\n")
                                    }
                                }
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, csv)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Report CSV"))
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Report as CSV")
                        }
                    }
                }
            }
        }

        // Page 1 Reference: Rich Payments Report Cards
        if (reportType == "payments") {
            items(paymentSummaries) { summary ->
                val shortMon = shortMonths.getOrElse(selectedMonth - 1) { "" }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(summary.employee.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${summary.employee.salaryType} Staff · ${summary.employee.dept}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(cycleLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                        }

                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("$shortMon Salary", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("(-) ${formatCurrencyInr(summary.netSalary)}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("$shortMon Payments", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatCurrencyInr(summary.paymentsMade), fontSize = 13.sp, color = StatusGreen, fontWeight = FontWeight.Medium)
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("Prev Closing Balance", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatCurrencyInr(summary.previousClosingBalance), fontSize = 13.sp)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("Total Pending", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "(-) ${formatCurrencyInr(summary.totalPending)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (summary.totalPending > 0) StatusRed else StatusGreen
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { payingSummary = summary },
                                enabled = summary.totalPending > 0.0,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(6.dp))
                                Text(if (summary.totalPending > 0.0) "Pay / Record" else "Paid", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.openStaffLedger(summary.employee.id) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Ledger")
                            }
                        }
                    }
                }
            }
        } else {
            // Table Preview for other business reports
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Report Preview (${rows.size} Records)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))

                        Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Column {
                                Row(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    headers.forEach { h ->
                                        Text(
                                            text = h,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.widthIn(min = 80.dp)
                                        )
                                    }
                                }
                                HorizontalDivider()

                                rows.forEach { row ->
                                    Row(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        row.forEach { cell ->
                                            Text(
                                                text = cell,
                                                fontSize = 12.sp,
                                                modifier = Modifier.widthIn(min = 80.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    payingSummary?.let { target ->
        AddPaymentDialog(
            employee = target.employee,
            monthKey = monthKey,
            initialDate = viewModel.getTodayString(),
            suggestedAmount = target.totalPending,
            companyName = settings.companyName,
            isClearDues = true,
            onDismiss = { payingSummary = null },
            onSave = {
                viewModel.savePayment(it)
                payingSummary = null
            }
        )
    }
}
