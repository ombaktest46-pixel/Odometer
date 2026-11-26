package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.OdometerPreferences
import com.example.data.FuelConfigEntity
import com.example.data.ExplorationPointEntity
import com.example.data.MaintenanceHistoryEntity
import com.example.data.MaintenanceItemEntity
import com.example.data.MilestoneEntity
import com.example.data.TripEntity
import com.example.data.TripRepository
import com.example.model.GpsAccuracyFilter
import com.example.model.LiveTelemetryState
import com.example.model.MaintenanceSummary
import com.example.model.MaintenanceThresholds
import com.example.model.MaintenanceType
import com.example.model.MilestoneInterval
import com.example.model.PowerMode
import com.example.model.SensitivityLevel
import com.example.model.SettingsState
import com.example.model.SpeedUnit
import com.example.model.ThemeMode
import com.example.model.WidgetThemeStyle
import com.example.service.AutoTrackingService
import com.example.service.TelemetryStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MotoOdoViewModel(
    private val odometerPreferences: OdometerPreferences,
    private val tripRepository: TripRepository
) : ViewModel() {

    val telemetryState: StateFlow<LiveTelemetryState> = TelemetryStateHolder.telemetryState

    val settingsState: StateFlow<SettingsState> = odometerPreferences.persistedDataFlow
        .combine(TelemetryStateHolder.telemetryState) { persisted, live ->
            persisted.settings.copy(
                isAutoTrackingEnabled = persisted.settings.isAutoTrackingEnabled || live.isAutoTrackingEnabled
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SettingsState()
        )

    val tripsState: StateFlow<List<TripEntity>> = tripRepository.allTripsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val explorationState: StateFlow<List<ExplorationPointEntity>> = tripRepository.explorationPointsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val milestonesState: StateFlow<List<MilestoneEntity>> = tripRepository.milestonesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val maintenanceState: StateFlow<List<MaintenanceSummary>> = tripRepository.maintenanceStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val maintenanceHistoryState: StateFlow<List<MaintenanceHistoryEntity>> = tripRepository.maintenanceHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fuelConfigsState: StateFlow<List<FuelConfigEntity>> = tripRepository.fuelConfigsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statisticsState: StateFlow<RideStatistics> = combine(
        tripRepository.allTripsFlow,
        odometerPreferences.persistedDataFlow,
        TelemetryStateHolder.telemetryState,
        tripRepository.fuelConfigsFlow
    ) { trips, persisted, live, fuelConfigs ->
        val activeFuelConfig = fuelConfigs.firstOrNull()
        StatisticsCalculator.compute(
            trips = trips,
            permanentTotalOdometerKm = maxOf(persisted.totalOdometerKm, live.totalOdometerKm),
            activeTripDistanceKm = live.activeRideDistanceKm,
            activeTripDurationSeconds = live.activeRideDurationSeconds,
            activeMinMovingSpeedKmh = live.minMovingSpeedKmh,
            fuelKmPerLiter = activeFuelConfig?.kmPerLiter ?: 40.0,
            fuelPricePerLiter = activeFuelConfig?.pricePerLiter ?: 10_000.0
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RideStatistics()
    )

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            odometerPreferences.cleanUpSimulationResidueOnce()
            tripRepository.deleteSimulatedTrips()
            tripRepository.ensureV2Defaults()
            odometerPreferences.persistedDataFlow.collect { persisted ->
                TelemetryStateHolder.syncFromPersisted(
                    totalOdoKm = persisted.totalOdometerKm,
                    tripOdoKm = persisted.tripOdometerKm,
                    tripDurationSec = persisted.tripDurationSeconds,
                    tripMaxSpeed = persisted.tripMaxSpeedKmh,
                    isAutoTracking = persisted.settings.isAutoTrackingEnabled
                )
            }
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    fun startAutoTracking(context: Context) {
        viewModelScope.launch {
            odometerPreferences.setAutoTrackingEnabled(true)
            AutoTrackingService.startService(context, AutoTrackingService.ACTION_START_AUTO_TRACKING)
            com.example.widget.MotoOdoWidgetProvider.updateAllWidgets(context)
            showMessage("Auto Tracking aktif • Memantau pergerakan GPS motor otomatis")
        }
    }

    fun stopAutoTracking(context: Context) {
        viewModelScope.launch {
            odometerPreferences.setAutoTrackingEnabled(false)
            AutoTrackingService.stopService(context)
            TelemetryStateHolder.onTrackingStopped()
            com.example.widget.MotoOdoWidgetProvider.updateAllWidgets(context)
            showMessage("Auto Tracking dimatikan • Sesi perjalanan disimpan")
        }
    }

    fun resetTripOdometer(context: Context) {
        viewModelScope.launch {
            if (telemetryState.value.activeRideDistanceKm >= 0.01) {
                AutoTrackingService.startService(context, AutoTrackingService.ACTION_SAVE_CURRENT_RIDE_NOW)
            }
            odometerPreferences.resetTripOdometer()
            TelemetryStateHolder.onTripReset()
            com.example.widget.MotoOdoWidgetProvider.updateAllWidgets(context)
            showMessage("Trip Odometer di-reset ke 0,0 km (Total Odometer tetap permanen)")
        }
    }

    fun requestPinHomeWidget(context: Context) {
        com.example.widget.MotoOdoWidgetProvider.updateAllWidgets(context)
        val pinned = com.example.widget.MotoOdoWidgetProvider.requestPinWidget(context)
        if (pinned) {
            showMessage("Konfirmasi pemasangan Widget 2x2 ke Layar Utama...")
        } else {
            showMessage("Tekan lama Layar Utama HP -> Pilih Widgets -> Cari 'MOTO ODO'")
        }
    }

    fun setBikeName(context: Context, name: String) {
        viewModelScope.launch {
            val cleaned = name.trim().ifEmpty { "Motor Saya" }
            odometerPreferences.setBikeName(cleaned)
            com.example.widget.MotoOdoWidgetProvider.updateAllWidgets(context)
            showMessage("Nama motor diperbarui ke: $cleaned")
        }
    }

    fun setWidgetTheme(context: Context, theme: WidgetThemeStyle) {
        viewModelScope.launch {
            odometerPreferences.setWidgetTheme(theme)
            com.example.widget.MotoOdoWidgetProvider.updateAllWidgets(context)
            showMessage("Tema widget diatur ke: ${theme.label}")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            odometerPreferences.setThemeMode(mode)
            showMessage("Tema tampilan diatur ke: ${mode.label}")
        }
    }

    fun toggleDarkLightMode(isSystemDark: Boolean) {
        val current = settingsState.value.themeMode
        val currentlyDark = when (current) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> isSystemDark
        }
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next)
    }

    fun deleteSingleTrip(tripId: Long) {
        viewModelScope.launch {
            tripRepository.deleteTripById(tripId)
            showMessage("Riwayat perjalanan dihapus • Total Odometer permanen tetap utuh")
        }
    }

    fun deleteAllTripsHistory() {
        viewModelScope.launch {
            tripRepository.deleteAllTripsHistoryOnly()
            showMessage("Seluruh riwayat perjalanan dihapus • Total Odometer permanen tidak berubah")
        }
    }

    fun setSensitivityLevel(level: SensitivityLevel) {
        viewModelScope.launch {
            odometerPreferences.setSensitivityLevel(level)
            showMessage("Sensitivitas gerak diatur ke: ${level.title}")
        }
    }

    fun setGpsAccuracyFilter(filter: GpsAccuracyFilter) {
        viewModelScope.launch {
            odometerPreferences.setGpsAccuracyFilter(filter)
            showMessage("Filter akurasi GPS diatur ke: ${filter.title}")
        }
    }

    fun setPowerMode(mode: PowerMode) {
        viewModelScope.launch {
            odometerPreferences.setPowerMode(mode)
            showMessage("Mode daya GPS diatur ke: ${mode.title}")
        }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch {
            odometerPreferences.setSpeedUnit(unit)
            showMessage("Satuan kecepatan diubah ke ${unit.symbol}")
        }
    }

    fun setCalibrationFactor(factor: Float) {
        viewModelScope.launch {
            odometerPreferences.setCalibrationFactor(factor)
            showMessage("Kalibrasi GPS disimpan: ${(factor * 100).toInt()}%")
        }
    }

    fun setProtectedTotalOdometer(newTotalKm: Double, context: Context? = null) {
        viewModelScope.launch {
            val clamped = newTotalKm.coerceIn(0.0, 999_999.0)
            odometerPreferences.setCalibratedTotalOdometer(clamped)
            if (context != null) {
                com.example.widget.MotoOdoWidgetProvider.updateAllWidgets(context)
            }
            showMessage("Total Odometer disesuaikan ke ${String.format("%.1f", clamped)} km")
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            odometerPreferences.setNotificationsEnabled(enabled)
        }
    }

    fun setMilestoneInterval(interval: MilestoneInterval) {
        viewModelScope.launch {
            odometerPreferences.setMilestoneInterval(interval)
            showMessage("Interval milestone: ${interval.label}")
        }
    }

    fun updateMaintenance(
        type: MaintenanceType,
        thresholds: MaintenanceThresholds,
        lastServiceOdometerKm: Double,
        lastServiceAtMillis: Long,
        optionalIntervalDays: Int?
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            tripRepository.upsertMaintenanceItem(
                MaintenanceItemEntity(
                    type = type.name,
                    yellowThresholdKm = thresholds.yellowKm,
                    orangeThresholdKm = thresholds.orangeKm,
                    redThresholdKm = thresholds.redKm,
                    lastServiceOdometerKm = lastServiceOdometerKm.coerceAtLeast(0.0),
                    lastServiceAtMillis = lastServiceAtMillis,
                    optionalIntervalDays = optionalIntervalDays?.takeIf { it > 0 }
                )
            )
            showMessage("Pengingat ${type.label} diperbarui")
        }
    }

    fun resetMaintenance(type: MaintenanceType, note: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            tripRepository.resetMaintenance(type, telemetryState.value.totalOdometerKm, note)
            showMessage("${type.label} di-reset tanpa mengubah odometer permanen")
        }
    }

    fun setFuelConfig(kmPerLiter: Double, pricePerLiter: Double, fuelType: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            tripRepository.setFuelConfig(kmPerLiter, pricePerLiter, fuelType)
            showMessage("Konfigurasi estimasi bensin disimpan mulai hari ini")
        }
    }

    fun deleteExplorationData() {
        viewModelScope.launch(Dispatchers.IO) {
            tripRepository.deleteExplorationData()
            showMessage("Data Exploration Map dihapus terpisah dari odometer")
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = tripRepository.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Tidak dapat menulis ke file tujuan")
                }
            }
            result.onSuccess {
                showMessage("Backup data MOTO ODO berhasil disimpan ke file JSON")
            }.onFailure { err ->
                showMessage("Gagal melakukan backup: ${err.localizedMessage}")
            }
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Tidak dapat membaca file backup")
                    tripRepository.importBackupJson(json).getOrThrow()
                }
            }
            result.onSuccess { count ->
                showMessage("Restore berhasil! Total Odometer & $count riwayat perjalanan dipulihkan")
            }.onFailure { err ->
                showMessage("Gagal melakukan restore: ${err.localizedMessage}")
            }
        }
    }

    class Factory(
        private val odometerPreferences: OdometerPreferences,
        private val tripRepository: TripRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MotoOdoViewModel(odometerPreferences, tripRepository) as T
        }
    }
}
