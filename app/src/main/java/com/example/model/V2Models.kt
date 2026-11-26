package com.example.model

import java.util.concurrent.TimeUnit

enum class MaintenanceType(val label: String) {
    OIL("Oil Check"),
    BRAKE("Brake Check"),
    TIRE("Tire Check"),
    SERVICE("Service Check")
}

enum class MaintenanceStatus {
    GREEN,
    YELLOW,
    ORANGE,
    RED
}

data class MaintenanceThresholds(
    val yellowKm: Double,
    val orangeKm: Double,
    val redKm: Double
) {
    init {
        require(yellowKm >= 0.0)
        require(orangeKm >= yellowKm)
        require(redKm >= orangeKm)
    }
}

data class MaintenanceSummary(
    val type: MaintenanceType,
    val thresholds: MaintenanceThresholds,
    val lastServiceOdometerKm: Double,
    val lastServiceAtMillis: Long,
    val optionalIntervalDays: Int?,
    val distanceSinceServiceKm: Double,
    val remainingKm: Double,
    val progressRemaining: Float,
    val status: MaintenanceStatus,
    val timeStatus: MaintenanceStatus?
)

fun calculateMaintenanceSummary(
    type: MaintenanceType,
    thresholds: MaintenanceThresholds,
    lastServiceOdometerKm: Double,
    lastServiceAtMillis: Long,
    optionalIntervalDays: Int?,
    currentOdometerKm: Double,
    nowMillis: Long = System.currentTimeMillis()
): MaintenanceSummary {
    val distance = (currentOdometerKm - lastServiceOdometerKm).coerceAtLeast(0.0)
    val distanceStatus = when {
        distance >= thresholds.redKm -> MaintenanceStatus.RED
        distance >= thresholds.orangeKm -> MaintenanceStatus.ORANGE
        distance >= thresholds.yellowKm -> MaintenanceStatus.YELLOW
        else -> MaintenanceStatus.GREEN
    }
    val timeStatus = optionalIntervalDays?.takeIf { it > 0 }?.let { intervalDays ->
        val elapsedDays = TimeUnit.MILLISECONDS.toDays((nowMillis - lastServiceAtMillis).coerceAtLeast(0L))
        val fraction = elapsedDays.toDouble() / intervalDays.toDouble()
        when {
            fraction >= 1.0 -> MaintenanceStatus.RED
            fraction >= 0.85 -> MaintenanceStatus.ORANGE
            fraction >= 0.65 -> MaintenanceStatus.YELLOW
            else -> MaintenanceStatus.GREEN
        }
    }
    val status = listOfNotNull(distanceStatus, timeStatus).maxBy { it.ordinal }
    val redThreshold = thresholds.redKm.coerceAtLeast(0.001)
    val remaining = (redThreshold - distance).coerceAtLeast(0.0)
    val progress = (remaining / redThreshold).toFloat().coerceIn(0f, 1f)
    return MaintenanceSummary(
        type = type,
        thresholds = thresholds,
        lastServiceOdometerKm = lastServiceOdometerKm,
        lastServiceAtMillis = lastServiceAtMillis,
        optionalIntervalDays = optionalIntervalDays,
        distanceSinceServiceKm = distance,
        remainingKm = remaining,
        progressRemaining = progress,
        status = status,
        timeStatus = timeStatus
    )
}

enum class MilestoneInterval(val meters: Int, val label: String) {
    OFF(0, "Nonaktif"),
    M500(500, "500 meter"),
    KM1(1_000, "1 km"),
    KM2(2_000, "2 km"),
    KM5(5_000, "5 km")
}

data class FuelEstimate(
    val distanceKm: Double,
    val liters: Double,
    val cost: Double,
    val kmPerLiter: Double,
    val pricePerLiter: Double,
    val isHistoricalEstimate: Boolean
)
