package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AudioRecorderManager
import com.example.ai.GeminiService
import com.example.ai.RecordingState
import com.example.data.db.AppDatabase
import com.example.data.model.*
import com.example.data.repository.ApsaRoxRepository
import com.example.util.crypto.CryptoManager
import com.example.util.crypto.EncryptedBackupPackage
import com.example.util.crypto.EncryptedPayload
import com.example.util.crypto.SecurityAuditInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

enum class AppNavTab(val title: String, val iconName: String) {
    DASHBOARD("Attendance", "event_available"),
    PAYROLL("Payroll", "payments"),
    EMPLOYEES("Staff & Off", "group"),
    REPORTS("Reports", "analytics"),
    GEMINI_AI("Gemini AI", "auto_awesome"),
    SETTINGS("Rules", "tune")
}

data class UiNotification(
    val message: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ApsaRoxViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ApsaRoxRepository(AppDatabase.getInstance(application))
    val audioRecorderManager = AudioRecorderManager(application)

    private val prefs = application.getSharedPreferences("apsarox_prefs", android.content.Context.MODE_PRIVATE)
    // Separate hardware-keystore encrypted prefs excluded from OS cloud backup
    private val securePrefs = application.getSharedPreferences("apsarox_secure_prefs", android.content.Context.MODE_PRIVATE)

    // Theme mode: "dark" (Black), "light" (White), or "system" (Auto)
    val themeMode = MutableStateFlow(prefs.getString("theme_mode", "dark") ?: "dark")

    fun setThemeMode(mode: String) {
        themeMode.value = mode
        prefs.edit { putString("theme_mode", mode) }
    }

    fun toggleDarkLightTheme(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) "light" else "dark")
    }

    // Current navigation tab
    val currentTab = MutableStateFlow(AppNavTab.DASHBOARD)

    // Default to device's real current date in local timezone
    private val initialTodayCal = Calendar.getInstance()
    private val initialTodayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(initialTodayCal.time)
    private val initialYear = initialTodayCal.get(Calendar.YEAR)
    private val initialMonth = initialTodayCal.get(Calendar.MONTH) + 1
    private val initialLastDay = initialTodayCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    // Filter states
    val selectedYear = MutableStateFlow(initialYear)
    val selectedMonth = MutableStateFlow(initialMonth)
    val selectedEmployeeId = MutableStateFlow<String?>("e0")
    val ledgerEmployeeId = MutableStateFlow<String?>(null) // Non-null opens Staff Profile & Ledger screen
    val dashboardSubMode = MutableStateFlow("daily") // "daily" (team sheet) or "monthly" (individual)
    val selectedDailyDate = MutableStateFlow(initialTodayIso)
    val dailySearchQuery = MutableStateFlow("")
    val attendanceViewMode = MutableStateFlow("table") // "table" or "calendar"
    val employeeSearchQuery = MutableStateFlow("")
    val employeeDeptFilter = MutableStateFlow("")
    val employeeStatusFilter = MutableStateFlow("")

    // Reports filter
    val reportType = MutableStateFlow("payments") // payments, monthly, daily, employee, overtime, late, absence, salary
    val reportFromDate = MutableStateFlow(String.format(Locale.US, "%04d-%02d-01", initialYear, initialMonth))
    val reportToDate = MutableStateFlow(String.format(Locale.US, "%04d-%02d-%02d", initialYear, initialMonth, initialLastDay))
    val reportDeptFilter = MutableStateFlow("")
    val reportStatusFilter = MutableStateFlow("")

    // Notification toast / snackbar
    val notification = MutableStateFlow<UiNotification?>(null)

    // DB flows
    val employees = repository.employees.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val holidays = repository.holidays.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val loans = repository.loans.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val advances = repository.advances.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val deductions = repository.deductions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val allowances = repository.allowances.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val payments = repository.payments.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val settings = repository.settings.map { it ?: CompanySettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CompanySettingsEntity())

    private val monthPrefix = combine(selectedYear, selectedMonth) { y, m ->
        String.format(Locale.US, "%04d-%02d", y, m)
    }

    val currentMonthAttendance = monthPrefix.flatMapLatest { prefix ->
        repository.getAllMonthAttendance(prefix)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Today's date string YYYY-MM-DD
    fun getTodayString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    // Audio & Gemini AI State
    val audioRecordingState = audioRecorderManager.recordingState
    val isTranscribing = MutableStateFlow(false)
    val transcriptionResult = MutableStateFlow("")
    val aiPromptInput = MutableStateFlow("")
    val aiResponseText = MutableStateFlow("")
    val isAiGenerating = MutableStateFlow(false)
    val selectedAiModel = MutableStateFlow(GeminiService.MODEL_GENERAL)

    fun showNotification(message: String, isError: Boolean = false) {
        notification.value = UiNotification(message, isError)
    }

    fun clearNotification() {
        notification.value = null
    }

    // Punch IN / OUT for today
    fun punch(employeeId: String, isCheckIn: Boolean) {
        viewModelScope.launch {
            val result = repository.punch(employeeId, isCheckIn)
            result.onSuccess {
                val empName = employees.value.find { it.id == employeeId }?.name ?: "Employee"
                val action = if (isCheckIn) "Check IN" else "Check OUT"
                showNotification("$action recorded for $empName")
                triggerAutoBackupIfEnabled()
            }.onFailure {
                showNotification(it.message ?: "Punch failed", true)
            }
        }
    }

    // Punch IN / OUT on any chosen date (used by Daily Team Attendance screen)
    fun punchEmployeeOnDate(employeeId: String, date: String, isCheckIn: Boolean) {
        viewModelScope.launch {
            val nowTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val existing = repository.getAttendanceRecord(employeeId, date)
                ?: AttendanceEntity(employeeId = employeeId, date = date, punchesJson = "[]")
            val punches = ApsaRoxRepository.parsePunches(existing.punchesJson).toMutableList()
            val isOdd = punches.size % 2 != 0
            if (isCheckIn && isOdd) {
                showNotification("Already punched IN. Tap Punch Out first.", true)
                return@launch
            }
            if (!isCheckIn && !isOdd) {
                punches.add(settings.value.startTime)
            }
            punches.add(nowTime)
            repository.updateAttendanceRecord(
                existing.copy(punchesJson = JSONArray(punches).toString(), manualStatus = "")
            )
            val empName = employees.value.find { it.id == employeeId }?.name ?: "Staff"
            showNotification("${if (isCheckIn) "Punched IN" else "Punched OUT"} $empName at $nowTime")
            triggerAutoBackupIfEnabled()
        }
    }

    fun shiftDailyDate(deltaDays: Int) {
        try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = sdf.parse(selectedDailyDate.value) ?: Date()
            val cal = Calendar.getInstance().apply {
                time = date
                add(Calendar.DAY_OF_MONTH, deltaDays)
            }
            val newDateStr = sdf.format(cal.time)
            selectedDailyDate.value = newDateStr
            val newYear = cal.get(Calendar.YEAR)
            val newMonth = cal.get(Calendar.MONTH) + 1
            if (selectedYear.value != newYear) selectedYear.value = newYear
            if (selectedMonth.value != newMonth) selectedMonth.value = newMonth
        } catch (_: Exception) {}
    }

    fun jumpDailyToToday() {
        val cal = Calendar.getInstance()
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        selectedDailyDate.value = todayStr
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        if (selectedYear.value != y) selectedYear.value = y
        if (selectedMonth.value != m) selectedMonth.value = m
    }

    // Deduction, Allowance, Payment CRUD
    fun saveDeduction(deduction: DeductionEntity) {
        viewModelScope.launch {
            repository.insertOrUpdateDeduction(deduction)
            showNotification("Saved ${deduction.type} deduction of ₹${deduction.amount.toInt()}")
            triggerAutoBackupIfEnabled()
        }
    }

    fun deleteDeduction(id: String) {
        viewModelScope.launch {
            repository.deleteDeduction(id)
            showNotification("Deduction removed")
            triggerAutoBackupIfEnabled()
        }
    }

    fun saveAllowance(allowance: AllowanceEntity) {
        viewModelScope.launch {
            repository.insertOrUpdateAllowance(allowance)
            showNotification("Saved ${allowance.type} allowance of ₹${allowance.amount.toInt()}")
            triggerAutoBackupIfEnabled()
        }
    }

    fun deleteAllowance(id: String) {
        viewModelScope.launch {
            repository.deleteAllowance(id)
            showNotification("Allowance removed")
            triggerAutoBackupIfEnabled()
        }
    }

    fun savePayment(payment: PaymentEntity) {
        viewModelScope.launch {
            repository.insertOrUpdatePayment(payment)
            showNotification("Recorded ₹${payment.amount.toInt()} payment (${payment.method})")
            triggerAutoBackupIfEnabled()
        }
    }

    fun deletePayment(id: String) {
        viewModelScope.launch {
            repository.deletePayment(id)
            showNotification("Payment removed")
            triggerAutoBackupIfEnabled()
        }
    }

    fun openStaffLedger(employeeId: String) {
        selectedEmployeeId.value = employeeId
        ledgerEmployeeId.value = employeeId
    }

    fun closeStaffLedger() {
        ledgerEmployeeId.value = null
    }

    // Mark status directly (e.g. Leave, Holiday, Absent, WFH, Half Day)
    fun markStatus(employeeId: String, date: String, status: String) {
        viewModelScope.launch {
            val current = repository.getAttendanceRecord(employeeId, date)
                ?: AttendanceEntity(employeeId = employeeId, date = date)
            val updated = current.copy(manualStatus = status)
            repository.updateAttendanceRecord(updated)
            showNotification("Status marked as $status for $date")
            triggerAutoBackupIfEnabled()
        }
    }

    // Bulk mark all active employees Present for a specific date with standard shift hours
    fun bulkMarkAllPresentForDate(date: String) {
        viewModelScope.launch {
            val cfg = settings.value
            val defaultPunches = JSONArray(listOf(cfg.startTime, cfg.endTime)).toString()
            val activeStaff = employees.value.filter { it.active }
            activeStaff.forEach { emp ->
                val existing = repository.getAttendanceRecord(emp.id, date)
                val updated = (existing ?: AttendanceEntity(employeeId = emp.id, date = date)).copy(
                    punchesJson = defaultPunches,
                    manualStatus = "Present"
                )
                repository.updateAttendanceRecord(updated)
            }
            showNotification("Marked all ${activeStaff.size} active staff Present for $date")
            triggerAutoBackupIfEnabled()
        }
    }

    // Bulk mark all active employees Present for today and switch view to today's date
    fun bulkMarkAllPresentToday() {
        val today = getTodayString()
        val parts = today.split("-").mapNotNull { it.toIntOrNull() }
        if (parts.size == 3) {
            selectedYear.value = parts[0]
            selectedMonth.value = parts[1]
            selectedDailyDate.value = today
        }
        bulkMarkAllPresentForDate(today)
    }

    // Auto-fill standard shift attendance for working days of the selected month for an employee
    fun autoFillMonthForEmployee(employeeId: String) {
        viewModelScope.launch {
            val emp = employees.value.find { it.id == employeeId } ?: return@launch
            val y = selectedYear.value
            val m = selectedMonth.value
            val cfg = settings.value
            val hols = holidays.value
            val today = getTodayString()
            val attMap = currentMonthAttendance.value.filter { it.employeeId == employeeId }.associateBy { it.date }
            val (_, days) = repository.calculateMonthSummary(emp, y, m, attMap, hols, cfg, today)
            val defaultPunches = JSONArray(listOf(cfg.startTime, cfg.endTime)).toString()
            var filledCount = 0
            days.forEach { day ->
                if (!day.isOffDay && day.holidayName == null && day.punches.isEmpty() && day.status != "Leave") {
                    repository.updateAttendanceRecord(
                        AttendanceEntity(
                            employeeId = employeeId,
                            date = day.date,
                            punchesJson = defaultPunches,
                            breakMinutes = 60,
                            manualStatus = "Present",
                            notes = "Auto-filled shift"
                        )
                    )
                    filledCount++
                }
            }
            showNotification("Auto-filled $filledCount working days for ${emp.name}")
        }
    }

    // Clear attendance day
    fun clearAttendanceDay(employeeId: String, date: String) {
        viewModelScope.launch {
            repository.deleteAttendanceRecord(employeeId, date)
            showNotification("Cleared attendance record for $date")
        }
    }

    // Edit attendance record
    fun saveAttendanceRecord(
        employeeId: String,
        date: String,
        punchesList: List<String>,
        breakMin: Int,
        manualStatus: String,
        notes: String
    ) {
        viewModelScope.launch {
            val punchesJson = JSONArray(punchesList).toString()
            val record = AttendanceEntity(
                employeeId = employeeId,
                date = date,
                punchesJson = punchesJson,
                breakMinutes = breakMin,
                manualStatus = manualStatus,
                notes = notes
            )
            repository.updateAttendanceRecord(record)
            showNotification("Updated record for $date")
            triggerAutoBackupIfEnabled()
        }
    }

    // Employee CRUD
    fun saveEmployee(employee: EmployeeEntity) {
        viewModelScope.launch {
            repository.insertOrUpdateEmployee(employee)
            showNotification("Saved employee ${employee.name}")
            triggerAutoBackupIfEnabled()
        }
    }

    fun deleteEmployee(employeeId: String) {
        viewModelScope.launch {
            repository.deleteEmployee(employeeId)
            showNotification("Employee deleted")
            if (ledgerEmployeeId.value == employeeId) {
                ledgerEmployeeId.value = null
            }
            if (selectedEmployeeId.value == employeeId) {
                selectedEmployeeId.value = employees.value.firstOrNull { it.id != employeeId }?.id
            }
            triggerAutoBackupIfEnabled()
        }
    }

    // Holiday CRUD
    fun saveHoliday(holiday: HolidayEntity) {
        viewModelScope.launch {
            repository.insertOrUpdateHoliday(holiday)
            showNotification("Holiday saved: ${holiday.name}")
            triggerAutoBackupIfEnabled()
        }
    }

    fun deleteHoliday(id: String) {
        viewModelScope.launch {
            repository.deleteHoliday(id)
            showNotification("Holiday removed")
            triggerAutoBackupIfEnabled()
        }
    }

    fun importHolidays(csvLines: String) {
        viewModelScope.launch {
            var count = 0
            val lines = csvLines.split("\n")
            for (line in lines) {
                val parts = line.split(",").map { it.trim() }
                if (parts.size >= 2 && parts[0].matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                    val date = parts[0]
                    val name = parts[1]
                    val type = if (parts.size >= 3 && parts[2].isNotEmpty()) parts[2] else "Festival"
                    val id = "h_" + System.currentTimeMillis() + "_" + count
                    repository.insertOrUpdateHoliday(
                        HolidayEntity(id = id, date = date, name = name, type = type)
                    )
                    count++
                }
            }
            if (count > 0) {
                showNotification("Imported $count holiday(s)")
            } else {
                showNotification("No valid holiday lines found in format: YYYY-MM-DD,Name,Type", true)
            }
        }
    }

    // Loan & Advance CRUD
    fun saveLoan(loan: LoanEntity) {
        viewModelScope.launch {
            repository.insertOrUpdateLoan(loan)
            showNotification("Loan saved for employee")
            triggerAutoBackupIfEnabled()
        }
    }

    fun deleteLoan(id: String) {
        viewModelScope.launch {
            repository.deleteLoan(id)
            showNotification("Loan deleted")
            triggerAutoBackupIfEnabled()
        }
    }

    fun saveAdvance(advance: AdvanceEntity) {
        viewModelScope.launch {
            repository.insertOrUpdateAdvance(advance)
            showNotification("Advance payment recorded")
            triggerAutoBackupIfEnabled()
        }
    }

    fun deleteAdvance(id: String) {
        viewModelScope.launch {
            repository.deleteAdvance(id)
            showNotification("Advance record deleted")
            triggerAutoBackupIfEnabled()
        }
    }

    // Settings
    fun saveSettings(updated: CompanySettingsEntity) {
        viewModelScope.launch {
            repository.saveSettings(updated)
            showNotification("Settings updated")
            triggerAutoBackupIfEnabled()
        }
    }

    fun resetToDemo() {
        viewModelScope.launch {
            repository.resetToDemoData()
            showNotification("Reset all data to demo defaults")
        }
    }

    // Google Drive Backup & Auto-Restore (via Android SAF + OS Auto Backup)
    val driveBackupUri = MutableStateFlow(prefs.getString("drive_backup_uri", null))
    val driveBackupName = MutableStateFlow(prefs.getString("drive_backup_name", "ApsaRox_Backup.apsarox.enc") ?: "ApsaRox_Backup.apsarox.enc")
    val driveAutoBackupEnabled = MutableStateFlow(prefs.getBoolean("drive_auto_backup_enabled", false))
    val driveAutoRestoreEnabled = MutableStateFlow(prefs.getBoolean("drive_auto_restore_enabled", true))
    val driveLastBackupTime = MutableStateFlow(prefs.getString("drive_last_backup_time", "Never") ?: "Never")
    val isDriveSyncing = MutableStateFlow(false)
    val hasSavedDrivePassphrase = MutableStateFlow(!securePrefs.getString("drive_vault_pass_enc", null).isNullOrEmpty())

    private var autoBackupJob: Job? = null

    // End-to-End Encryption (E2EE) State & Backups
    val securityAuditInfo = MutableStateFlow(CryptoManager.getSecurityAuditInfo())
    val isE2eeActive = MutableStateFlow(true)
    val lastBackupFile = MutableStateFlow<File?>(null)
    val lastBackupChecksum = MutableStateFlow<String?>(null)
    val isExportingBackup = MutableStateFlow(false)
    val isRestoringBackup = MutableStateFlow(false)
    val lastRestoreResult = MutableStateFlow<RestoreResult?>(null)
    val availableBackups = MutableStateFlow<List<File>>(emptyList())

    init {
        refreshBackupsList()
        maybeAutoRestoreOnLaunch()
    }

    private fun saveDrivePassphrase(passphrase: String) {
        try {
            val encrypted = CryptoManager.encryptLocal(passphrase).toSerialized()
            securePrefs.edit { putString("drive_vault_pass_enc", encrypted) }
            hasSavedDrivePassphrase.value = true
        } catch (_: Exception) {
            hasSavedDrivePassphrase.value = false
        }
    }

    private fun loadDrivePassphrase(): String? {
        val raw = securePrefs.getString("drive_vault_pass_enc", null) ?: return null
        return try {
            val payload = EncryptedPayload.fromSerialized(raw) ?: return null
            CryptoManager.decryptLocal(payload)
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        val app = getApplication<Application>()
        return try {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "ApsaRox_Backup.apsarox.enc"
    }

    private fun takePersistablePermission(uri: Uri) {
        val app = getApplication<Application>()
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            app.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
            try {
                app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Provider may not support persistable permissions
            }
        }
    }

    private fun saveLinkedDriveInfo(uri: Uri, name: String) {
        driveBackupUri.value = uri.toString()
        driveBackupName.value = name
        prefs.edit {
            putString("drive_backup_uri", uri.toString())
            putString("drive_backup_name", name)
        }
    }

    private fun recordBackupSuccess(checksum: String, isoTimestamp: String) {
        val displayTime = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        driveLastBackupTime.value = displayTime
        lastBackupChecksum.value = checksum
        prefs.edit {
            putString("drive_last_backup_time", displayTime)
            putString("drive_last_backup_checksum", checksum)
            putString("drive_last_backup_iso", isoTimestamp)
        }
    }

    fun setDriveAutoBackupEnabled(enabled: Boolean) {
        driveAutoBackupEnabled.value = enabled
        prefs.edit { putBoolean("drive_auto_backup_enabled", enabled) }
        if (enabled && !driveBackupUri.value.isNullOrEmpty() && hasSavedDrivePassphrase.value) {
            syncNowToDrive()
        }
    }

    fun setDriveAutoRestoreEnabled(enabled: Boolean) {
        driveAutoRestoreEnabled.value = enabled
        prefs.edit { putBoolean("drive_auto_restore_enabled", enabled) }
    }

    fun unlinkGoogleDrive() {
        driveBackupUri.value = null
        driveBackupName.value = "ApsaRox_Backup.apsarox.enc"
        driveAutoBackupEnabled.value = false
        driveLastBackupTime.value = "Never"
        hasSavedDrivePassphrase.value = false
        prefs.edit {
            remove("drive_backup_uri")
            remove("drive_backup_name")
            remove("drive_auto_backup_enabled")
            remove("drive_last_backup_time")
            remove("drive_last_backup_checksum")
            remove("drive_last_backup_iso")
        }
        securePrefs.edit { remove("drive_vault_pass_enc") }
        showNotification("Google Drive backup unlinked")
    }

    fun linkAndBackupToDrive(uri: Uri, passphrase: String) {
        if (passphrase.length < 4) {
            showNotification("Passphrase must be at least 4 characters", true)
            return
        }
        viewModelScope.launch {
            isDriveSyncing.value = true
            try {
                takePersistablePermission(uri)
                val name = resolveDisplayName(uri)
                saveLinkedDriveInfo(uri, name)
                saveDrivePassphrase(passphrase)

                val pkg = repository.exportEncryptedBackup(passphrase)
                val app = getApplication<Application>()
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(pkg.toJson().toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IllegalStateException("Unable to write to selected Drive location.")
                }
                recordBackupSuccess(pkg.sha256Checksum, pkg.timestamp)
                showNotification("Backed up to Google Drive: $name")
            } catch (e: Exception) {
                showNotification("Drive backup failed: ${e.message}", true)
            } finally {
                isDriveSyncing.value = false
            }
        }
    }

    fun syncNowToDrive(silent: Boolean = false) {
        val uriStr = driveBackupUri.value
        val passphrase = loadDrivePassphrase()
        if (uriStr.isNullOrEmpty() || passphrase.isNullOrEmpty()) {
            if (!silent) {
                showNotification("Link a Google Drive backup file first", true)
            }
            return
        }
        viewModelScope.launch {
            if (isDriveSyncing.value) return@launch
            isDriveSyncing.value = true
            try {
                val uri = uriStr.toUri()
                val pkg = repository.exportEncryptedBackup(passphrase)
                val app = getApplication<Application>()
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(pkg.toJson().toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IllegalStateException("Unable to open Drive file for writing.")
                }
                recordBackupSuccess(pkg.sha256Checksum, pkg.timestamp)
                if (!silent) {
                    showNotification("Synced latest data to ${driveBackupName.value}")
                }
            } catch (e: Exception) {
                if (!silent) {
                    showNotification("Drive sync failed: ${e.message}", true)
                }
            } finally {
                isDriveSyncing.value = false
            }
        }
    }

    private fun triggerAutoBackupIfEnabled() {
        if (!driveAutoBackupEnabled.value) return
        if (driveBackupUri.value.isNullOrEmpty() || !hasSavedDrivePassphrase.value) return
        autoBackupJob?.cancel()
        autoBackupJob = viewModelScope.launch {
            delay(2500L)
            syncNowToDrive(silent = true)
        }
    }

    fun restoreFromDriveUri(uri: Uri, passphrase: String, rememberAsLinked: Boolean = true) {
        if (passphrase.isEmpty()) {
            showNotification("Enter backup passphrase to restore", true)
            return
        }
        viewModelScope.launch {
            isDriveSyncing.value = true
            isRestoringBackup.value = true
            try {
                if (rememberAsLinked) {
                    takePersistablePermission(uri)
                }
                val app = getApplication<Application>()
                val content = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw IllegalStateException("Unable to read selected Drive file.")
                }
                val pkg = EncryptedBackupPackage.fromJson(content)
                val result = repository.restoreEncryptedBackup(content, passphrase)
                result.onSuccess { restored ->
                    lastRestoreResult.value = restored
                    if (rememberAsLinked) {
                        val name = resolveDisplayName(uri)
                        saveLinkedDriveInfo(uri, name)
                        saveDrivePassphrase(passphrase)
                    }
                    recordBackupSuccess(pkg.sha256Checksum, pkg.timestamp)
                    showNotification("Restored from Drive: ${restored.employeeCount} staff, ${restored.attendanceCount} logs")
                }.onFailure { err ->
                    showNotification("Drive restore failed: ${err.message}", true)
                }
            } catch (e: Exception) {
                showNotification("Drive restore error: ${e.message}", true)
            } finally {
                isDriveSyncing.value = false
                isRestoringBackup.value = false
            }
        }
    }

    fun restoreFromLinkedDrive(passphraseOverride: String? = null) {
        val uriStr = driveBackupUri.value
        val pass = passphraseOverride?.takeIf { it.isNotEmpty() } ?: loadDrivePassphrase()
        if (uriStr.isNullOrEmpty()) {
            showNotification("No Google Drive backup file linked", true)
            return
        }
        if (pass.isNullOrEmpty()) {
            showNotification("Enter your backup passphrase to restore", true)
            return
        }
        restoreFromDriveUri(uriStr.toUri(), pass, rememberAsLinked = true)
    }

    private fun maybeAutoRestoreOnLaunch() {
        if (!driveAutoRestoreEnabled.value) return
        val uriStr = driveBackupUri.value ?: return
        val passphrase = loadDrivePassphrase() ?: return

        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val content = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uriStr.toUri())?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    }
                } ?: return@launch

                val pkg = EncryptedBackupPackage.fromJson(content)
                val localEmployeesEmpty = repository.employees.first().isEmpty()
                val lastChecksum = prefs.getString("drive_last_backup_checksum", "") ?: ""
                val lastIso = prefs.getString("drive_last_backup_iso", "") ?: ""
                val isNewerRemote = pkg.sha256Checksum.isNotEmpty() &&
                    pkg.sha256Checksum != lastChecksum &&
                    (lastIso.isEmpty() || pkg.timestamp > lastIso)

                if (localEmployeesEmpty || isNewerRemote) {
                    val result = repository.restoreEncryptedBackup(content, passphrase)
                    result.onSuccess { restored ->
                        lastRestoreResult.value = restored
                        recordBackupSuccess(pkg.sha256Checksum, pkg.timestamp)
                        showNotification("Auto-restored from Google Drive (${restored.employeeCount} staff)")
                    }
                }
            } catch (_: Exception) {
                // Silent skip on launch if offline, unpermitted, or passphrase invalid
            }
        }
    }

    fun refreshBackupsList() {
        val app = getApplication<Application>()
        val dir = app.getExternalFilesDir("backups") ?: app.filesDir
        val files = dir.listFiles { _, name -> name.endsWith(".apsarox.enc") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
        availableBackups.value = files
    }

    fun exportEncryptedBackup(passphrase: String, onComplete: (File?, String?, String?) -> Unit) {
        if (passphrase.length < 4) {
            showNotification("Passphrase must be at least 4 characters", true)
            onComplete(null, null, "Passphrase must be at least 4 characters")
            return
        }
        viewModelScope.launch {
            isExportingBackup.value = true
            try {
                val pkg = repository.exportEncryptedBackup(passphrase)
                val app = getApplication<Application>()
                val dir = app.getExternalFilesDir("backups") ?: app.filesDir
                if (!dir.exists()) dir.mkdirs()

                val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val file = File(dir, "apsarox_backup_${timeStamp}.apsarox.enc")
                file.writeText(pkg.toJson(), Charsets.UTF_8)

                lastBackupFile.value = file
                lastBackupChecksum.value = pkg.sha256Checksum
                refreshBackupsList()
                showNotification("E2EE Encrypted backup saved: ${file.name}")
                onComplete(file, pkg.sha256Checksum, null)
            } catch (e: Exception) {
                showNotification("Export failed: ${e.message}", true)
                onComplete(null, null, e.message)
            } finally {
                isExportingBackup.value = false
            }
        }
    }

    fun restoreEncryptedBackup(
        file: File,
        passphrase: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            isRestoringBackup.value = true
            try {
                val content = file.readText(Charsets.UTF_8)
                val result = repository.restoreEncryptedBackup(content, passphrase)
                result.onSuccess { restored ->
                    lastRestoreResult.value = restored
                    showNotification("E2EE Restore Success: ${restored.employeeCount} staff, ${restored.attendanceCount} logs")
                    onComplete(true, "Successfully restored ${restored.employeeCount} staff and ${restored.attendanceCount} records.")
                }.onFailure { err ->
                    showNotification("Restore error: ${err.message}", true)
                    onComplete(false, err.message ?: "Decryption or integrity verification failed.")
                }
            } catch (e: Exception) {
                showNotification("Restore error: ${e.message}", true)
                onComplete(false, e.message ?: "File read error.")
            } finally {
                isRestoringBackup.value = false
            }
        }
    }

    fun restoreEncryptedBackupFromText(
        payloadJson: String,
        passphrase: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            isRestoringBackup.value = true
            try {
                val result = repository.restoreEncryptedBackup(payloadJson.trim(), passphrase)
                result.onSuccess { restored ->
                    lastRestoreResult.value = restored
                    showNotification("E2EE Restore Success: ${restored.employeeCount} staff, ${restored.attendanceCount} logs")
                    onComplete(true, "Successfully restored ${restored.employeeCount} staff and ${restored.attendanceCount} records.")
                }.onFailure { err ->
                    showNotification("Restore error: ${err.message}", true)
                    onComplete(false, err.message ?: "Decryption or integrity verification failed.")
                }
            } catch (e: Exception) {
                showNotification("Restore error: ${e.message}", true)
                onComplete(false, e.message ?: "Invalid backup payload format.")
            } finally {
                isRestoringBackup.value = false
            }
        }
    }

    // Audio Transcription with gemini-3.5-transcribe
    fun startAudioRecording() {
        val result = audioRecorderManager.startRecording()
        result.onFailure {
            showNotification("Microphone recording error: ${it.message}", true)
        }
    }

    fun stopAudioRecordingAndTranscribe() {
        val file = audioRecorderManager.stopRecording()
        if (file == null || !file.exists() || file.length() == 0L) {
            showNotification("No audio recorded.", true)
            return
        }

        viewModelScope.launch {
            isTranscribing.value = true
            val result = GeminiService.transcribeAudio(file)
            isTranscribing.value = false
            result.onSuccess { transcript ->
                transcriptionResult.value = transcript
                aiPromptInput.value = transcript
                showNotification("Audio transcribed with gemini-3.5-transcribe!")
            }.onFailure { err ->
                showNotification("Transcription error: ${err.message}", true)
            }
        }
    }

    fun cancelAudioRecording() {
        audioRecorderManager.reset()
    }

    // Gemini Text Generation
    fun askGemini(prompt: String, model: String = selectedAiModel.value) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            isAiGenerating.value = true
            aiResponseText.value = ""

            val activeEmp = employees.value.filter { it.active }
            val systemContext = buildString {
                append("You are the AI Intelligence system embedded in ApsaRox, an enterprise Attendance and Payroll Management solution. ")
                append("Current company: ${settings.value.companyName}. ")
                append("Active employees count: ${activeEmp.size}. ")
                append("Available employee names: ${activeEmp.joinToString { it.name + " (" + it.eid + ")" }}. ")
                append("Standard working hours: ${settings.value.standardHours}h. Official shift: ${settings.value.startTime} to ${settings.value.endTime}. ")
                append("Format your answers cleanly with bullet points, concise insights, and clear formatting.")
            }

            val result = GeminiService.generateText(
                prompt = prompt,
                model = model,
                systemInstruction = systemContext
            )

            isAiGenerating.value = false
            result.onSuccess {
                aiResponseText.value = it
            }.onFailure {
                aiResponseText.value = "AI Request Failed: ${it.message}"
                showNotification(it.message ?: "AI generation failed", true)
            }
        }
    }



    // Helper calculations
    fun getSalarySummaries(): List<SalarySummary> {
        val y = selectedYear.value
        val m = selectedMonth.value
        val allMonthAtt = currentMonthAttendance.value
        val hols = holidays.value
        val cfg = settings.value
        val today = getTodayString()

        return employees.value.filter { it.active }.map { emp ->
            val empAttMap = allMonthAtt.filter { it.employeeId == emp.id }.associateBy { it.date }
            val (summary, _) = repository.calculateMonthSummary(emp, y, m, empAttMap, hols, cfg, today)
            repository.calculateSalary(
                employee = emp,
                year = y,
                month = m,
                monthSummary = summary,
                loans = loans.value,
                advances = advances.value,
                settings = cfg,
                deductions = deductions.value,
                allowances = allowances.value,
                payments = payments.value
            )
        }
    }

    fun getSalarySummaryForEmployee(empId: String): SalarySummary? {
        val emp = employees.value.find { it.id == empId } ?: return null
        val y = selectedYear.value
        val m = selectedMonth.value
        val empAttMap = currentMonthAttendance.value.filter { it.employeeId == empId }.associateBy { it.date }
        val (summary, _) = repository.calculateMonthSummary(emp, y, m, empAttMap, holidays.value, settings.value, getTodayString())
        return repository.calculateSalary(
            employee = emp,
            year = y,
            month = m,
            monthSummary = summary,
            loans = loans.value,
            advances = advances.value,
            settings = settings.value,
            deductions = deductions.value,
            allowances = allowances.value,
            payments = payments.value
        )
    }

    fun getMonthSummaryForEmployee(emp: EmployeeEntity): MonthSummary {
        val y = selectedYear.value
        val m = selectedMonth.value
        val empAttMap = currentMonthAttendance.value.filter { it.employeeId == emp.id }.associateBy { it.date }
        val (summary, _) = repository.calculateMonthSummary(
            employee = emp,
            year = y,
            month = m,
            attendanceMap = empAttMap,
            holidays = holidays.value,
            settings = settings.value,
            todayDate = getTodayString()
        )
        return summary
    }

    fun getDailyDayInfoForEmployee(emp: EmployeeEntity, date: String): DayInfo {
        val rec = currentMonthAttendance.value.find { it.employeeId == emp.id && it.date == date }
        return repository.calculateDayInfo(
            employee = emp,
            date = date,
            attendance = rec,
            holidays = holidays.value,
            settings = settings.value,
            todayDate = getTodayString()
        )
    }

    fun getDayInfoListForSelectedEmployee(): Pair<MonthSummary?, List<DayInfo>> {
        val empId = selectedEmployeeId.value ?: return Pair(null, emptyList())
        val emp = employees.value.find { it.id == empId } ?: return Pair(null, emptyList())
        val y = selectedYear.value
        val m = selectedMonth.value
        val attMap = currentMonthAttendance.value.filter { it.employeeId == empId }.associateBy { it.date }
        val hols = holidays.value
        val cfg = settings.value
        val today = getTodayString()

        val (summary, days) = repository.calculateMonthSummary(emp, y, m, attMap, hols, cfg, today)
        return Pair(summary, days)
    }
}
