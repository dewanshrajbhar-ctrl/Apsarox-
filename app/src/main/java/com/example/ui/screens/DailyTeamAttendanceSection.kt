package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DayInfo
import com.example.data.model.EmployeeEntity
import com.example.data.repository.ApsaRoxRepository
import com.example.ui.theme.*
import com.example.ui.viewmodel.ApsaRoxViewModel
import java.text.SimpleDateFormat
import java.util.*

private fun formatDailyDateHeader(isoDate: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
        if (parsed != null) SimpleDateFormat("dd MMM, yyyy | EEE", Locale.US).format(parsed) else isoDate
    } catch (_: Exception) {
        isoDate
    }
}

private fun formatTo12Hr(hhmm: String): String {
    return try {
        val parsed = SimpleDateFormat("HH:mm", Locale.US).parse(hhmm)
        if (parsed != null) SimpleDateFormat("h:mm a", Locale.US).format(parsed).lowercase(Locale.US) else hhmm
    } catch (_: Exception) {
        hhmm
    }
}

/**
 * Page 5 Reference: Daily Team Attendance dashboard with Date Switcher,
 * 6-tile KPI grid (Present, Absent, Half Day, Paid Leave, Less Hours, Overtime Hours),
 * Search Staff bar, and interactive per-staff Punch In/Out cards.
 */
@Composable
fun DailyTeamAttendanceContent(
    viewModel: ApsaRoxViewModel,
    employees: List<EmployeeEntity>,
    selectedDate: String,
    searchQuery: String,
    onEditDay: (EmployeeEntity, DayInfo) -> Unit
) {
    val activeEmployees = employees.filter { it.active }
    val allDayInfos = activeEmployees.map { emp -> emp to viewModel.getDailyDayInfoForEmployee(emp, selectedDate) }

    val presentCount = allDayInfos.count { it.second.status == "Present" || it.second.status == "WFH" }
    val absentCount = allDayInfos.count { it.second.status == "Absent" }
    val halfDayCount = allDayInfos.count { it.second.status == "Half Day" }
    val paidLeaveCount = allDayInfos.count { it.second.status == "Leave" }
    val totalShortMin = allDayInfos.sumOf { it.second.shortMinutes }
    val totalOtMin = allDayInfos.sumOf { it.second.otMinutes }

    val filteredList = allDayInfos.filter { (emp, _) ->
        searchQuery.isBlank() ||
                emp.name.contains(searchQuery, ignoreCase = true) ||
                emp.eid.contains(searchQuery, ignoreCase = true) ||
                emp.dept.contains(searchQuery, ignoreCase = true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Date Navigation Header (< 25 Sep, 2026 | Fri >)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.shiftDailyDate(-1) },
                    modifier = Modifier.testTag("daily_prev_date_button")
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Day", tint = MaterialTheme.colorScheme.secondary)
                }

                Text(
                    text = formatDailyDateHeader(selectedDate),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                IconButton(
                    onClick = { viewModel.shiftDailyDate(1) },
                    modifier = Modifier.testTag("daily_next_date_button")
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next Day", tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        // 6-Tile KPI Summary Grid (2 rows x 3 columns)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DailyKpiTile("Present", "$presentCount", StatusGreen, Modifier.weight(1f))
                DailyKpiTile("Absent", "$absentCount", StatusRed, Modifier.weight(1f))
                DailyKpiTile("Half Day", "$halfDayCount", StatusAmber, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DailyKpiTile("Paid Leave", "$paidLeaveCount", StatusBlue, Modifier.weight(1f))
                DailyKpiTile(
                    "Less Hours",
                    if (totalShortMin > 0) "-${ApsaRoxRepository.minutesToTime(totalShortMin)}" else "0:00",
                    StatusRed,
                    Modifier.weight(1f)
                )
                DailyKpiTile(
                    "Overtime Hours",
                    if (totalOtMin > 0) "+${ApsaRoxRepository.minutesToTime(totalOtMin)}" else "0:00",
                    MaterialTheme.colorScheme.secondary,
                    Modifier.weight(1f)
                )
            }
        }

        // Search Staff Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.dailySearchQuery.value = it },
            placeholder = { Text("Search Staff") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Staff", tint = MaterialTheme.colorScheme.secondary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.dailySearchQuery.value = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear Search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("daily_search_staff_input")
        )

        // Group Header + Quick All Present Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Staff (${filteredList.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { viewModel.bulkMarkAllPresentForDate(selectedDate) }) {
                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Mark All Present", fontSize = 12.sp)
            }
        }

        // Staff Attendance Cards
        filteredList.forEach { (emp, info) ->
            DailyStaffAttendanceCard(
                employee = emp,
                dayInfo = info,
                onPunchIn = { viewModel.punchEmployeeOnDate(emp.id, selectedDate, true) },
                onPunchOut = { viewModel.punchEmployeeOnDate(emp.id, selectedDate, false) },
                onClear = { viewModel.clearAttendanceDay(emp.id, selectedDate) },
                onQuickStatus = { status -> viewModel.markStatus(emp.id, selectedDate, status) },
                onOpenLedger = { viewModel.openStaffLedger(emp.id) },
                onEdit = { onEditDay(emp, info) }
            )
        }
    }
}

@Composable
private fun DailyKpiTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
        }
    }
}

@Composable
private fun DailyStaffAttendanceCard(
    employee: EmployeeEntity,
    dayInfo: DayInfo,
    onPunchIn: () -> Unit,
    onPunchOut: () -> Unit,
    onClear: () -> Unit,
    onQuickStatus: (String) -> Unit,
    onOpenLedger: () -> Unit,
    onEdit: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val firstIn = dayInfo.ins.firstOrNull()
    val lastOut = dayInfo.outs.lastOrNull()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenLedger)
                ) {
                    Text(employee.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "${employee.salaryType} · ${employee.dept} · ${dayInfo.status}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "${ApsaRoxRepository.minutesToTime(dayInfo.workMinutes)} Hrs",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (dayInfo.workMinutes > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Punch In button / recorded timestamp pill
                Button(
                    onClick = onPunchIn,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (firstIn != null) StatusGreen else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (firstIn != null) Color.White else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (firstIn != null) formatTo12Hr(firstIn) else "Punch In",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Punch Out button / recorded timestamp pill
                Button(
                    onClick = onPunchOut,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (lastOut != null) Color(0xFF1F2937) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (lastOut != null) Color.White else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (lastOut != null) formatTo12Hr(lastOut) else "Punch Out",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Trash / Clear
                IconButton(onClick = onClear) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Clear Day",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Expand Chevron
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = "More Actions",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Present", "Half Day", "Absent", "Leave", "WFH").forEach { st ->
                            FilterChip(
                                selected = dayInfo.status == st,
                                onClick = { onQuickStatus(st) },
                                label = { Text(st, fontSize = 11.sp) }
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenLedger,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ledger", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = onEdit,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
