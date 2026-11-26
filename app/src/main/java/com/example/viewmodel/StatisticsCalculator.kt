package com.example.viewmodel

import com.example.data.TripEntity
import com.example.data.FuelConfigEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ChartBarPoint(
    val label: String,
    val fullLabel: String,
    val distanceKm: Double,
    val tripCount: Int
)

data class RideStatistics(
    val todayDistanceKm: Double = 0.0,
    val thisWeekDistanceKm: Double = 0.0,
    val thisMonthDistanceKm: Double = 0.0,
    val totalPermanentOdometerKm: Double = 0.0,
    val totalRecordedTripsCount: Int = 0,
    val totalDrivingDurationSeconds: Long = 0L,
    val allTimeMaxSpeedKmh: Float = 0f,
    val allTimeMinMovingSpeedKmh: Float = 0f,
    val overallAvgSpeedKmh: Float = 0f,
    val estimatedFuelLitersThisMonth: Double = 0.0,
    val estimatedFuelCostThisMonth: Double = 0.0,
    val estimatedFuelLitersToday: Double = 0.0,
    val estimatedFuelCostToday: Double = 0.0,
    val estimatedFuelLitersThisWeek: Double = 0.0,
    val estimatedFuelCostThisWeek: Double = 0.0,
    val fuelKmPerLiter: Double = 40.0,
    val fuelPricePerLiter: Double = 10_000.0,
    val dailyChartPoints: List<ChartBarPoint> = emptyList(),
    val monthlyChartPoints: List<ChartBarPoint> = emptyList()
)

object StatisticsCalculator {

    private val indoLocale = Locale("id", "ID")

    fun compute(
        trips: List<TripEntity>,
        permanentTotalOdometerKm: Double,
        activeTripDistanceKm: Double,
        activeTripDurationSeconds: Long,
        activeMinMovingSpeedKmh: Float = 0f,
        fuelConfigs: List<FuelConfigEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): RideStatistics {
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }

        // Start of Today (00:00:00)
        val startOfTodayMillis = (calNow.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Start of This Week (Monday 00:00:00)
        val startOfWeekMillis = (calNow.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val dow = get(Calendar.DAY_OF_WEEK)
            val diff = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
            add(Calendar.DAY_OF_YEAR, diff)
        }.timeInMillis

        // Start of This Month (1st 00:00:00)
        val startOfMonthMillis = (calNow.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        var todayKm = activeTripDistanceKm
        var weekKm = activeTripDistanceKm
        var monthKm = activeTripDistanceKm
        var totalDurationSec = activeTripDurationSeconds
        var maxSpd = 0f
        var minMovingSpd = activeMinMovingSpeedKmh.takeIf { it > 0f } ?: Float.MAX_VALUE
        var weightedSpeedSum = 0.0

        for (trip in trips) {
            if (trip.startTimeMillis >= startOfTodayMillis) {
                todayKm += trip.distanceKm
            }
            if (trip.startTimeMillis >= startOfWeekMillis) {
                weekKm += trip.distanceKm
            }
            if (trip.startTimeMillis >= startOfMonthMillis) {
                monthKm += trip.distanceKm
            }
            totalDurationSec += trip.durationSeconds
            if (trip.maxSpeedKmh > maxSpd) {
                maxSpd = trip.maxSpeedKmh
            }
            if (trip.minMovingSpeedKmh > 0f && trip.minMovingSpeedKmh < minMovingSpd) {
                minMovingSpd = trip.minMovingSpeedKmh
            }
            weightedSpeedSum += trip.avgSpeedKmh * trip.durationSeconds
        }

        val overallAvgSpd = if (totalDurationSec > 0L) {
            (weightedSpeedSum / totalDurationSec).toFloat()
        } else {
            0f
        }

        // Build Last 7 Days Chart
        val dayShortFmt = SimpleDateFormat("EEE", indoLocale)
        val dayFullFmt = SimpleDateFormat("dd MMM", indoLocale)
        val dailyBars = ArrayList<ChartBarPoint>(7)

        for (offset in 6 downTo 0) {
            val dayStartCal = (calNow.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val dStart = dayStartCal.timeInMillis
            val dEnd = dStart + 86_400_000L

            val dayTrips = trips.filter { it.startTimeMillis in dStart until dEnd }
            val sumKm = dayTrips.sumOf { it.distanceKm } + if (offset == 0) activeTripDistanceKm else 0.0
            val count = dayTrips.size + if (offset == 0 && activeTripDistanceKm > 0.01) 1 else 0

            dailyBars.add(
                ChartBarPoint(
                    label = dayShortFmt.format(Date(dStart)).take(3).uppercase(indoLocale),
                    fullLabel = dayFullFmt.format(Date(dStart)),
                    distanceKm = sumKm,
                    tripCount = count
                )
            )
        }

        // Build Last 6 Months Chart
        val monthShortFmt = SimpleDateFormat("MMM", indoLocale)
        val monthFullFmt = SimpleDateFormat("MMMM yyyy", indoLocale)
        val monthlyBars = ArrayList<ChartBarPoint>(6)

        for (mOffset in 5 downTo 0) {
            val mStartCal = (calNow.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MONTH, -mOffset)
            }
            val mEndCal = (mStartCal.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
            }
            val mStart = mStartCal.timeInMillis
            val mEnd = mEndCal.timeInMillis

            val mTrips = trips.filter { it.startTimeMillis in mStart until mEnd }
            val sumKm = mTrips.sumOf { it.distanceKm } + if (mOffset == 0) activeTripDistanceKm else 0.0
            val count = mTrips.size + if (mOffset == 0 && activeTripDistanceKm > 0.01) 1 else 0

            monthlyBars.add(
                ChartBarPoint(
                    label = monthShortFmt.format(Date(mStart)).take(3).uppercase(indoLocale),
                    fullLabel = monthFullFmt.format(Date(mStart)),
                    distanceKm = sumKm,
                    tripCount = count
                )
            )
        }

        val sortedFuelConfigs = fuelConfigs.sortedByDescending { it.effectiveFromMillis }
        val activeFuel = sortedFuelConfigs.firstOrNull()
        val defaultConsumption = activeFuel?.kmPerLiter?.coerceAtLeast(0.1) ?: 40.0
        val defaultPrice = activeFuel?.pricePerLiter?.coerceAtLeast(0.0) ?: 10_000.0
        fun fuelForPeriod(startMillis: Long): Pair<Double, Double> {
            var liters = 0.0
            var cost = 0.0
            trips.asSequence().filter { it.startTimeMillis >= startMillis }.forEach { trip ->
                val config = sortedFuelConfigs.firstOrNull { it.effectiveFromMillis <= trip.startTimeMillis }
                    ?: sortedFuelConfigs.lastOrNull()
                val consumption = config?.kmPerLiter?.coerceAtLeast(0.1) ?: defaultConsumption
                val price = config?.pricePerLiter?.coerceAtLeast(0.0) ?: defaultPrice
                val tripLiters = trip.distanceKm / consumption
                liters += tripLiters
                cost += tripLiters * price
            }
            if (activeTripDistanceKm > 0.0) {
                val activeLiters = activeTripDistanceKm / defaultConsumption
                liters += activeLiters
                cost += activeLiters * defaultPrice
            }
            return liters to cost
        }
        val todayFuel = fuelForPeriod(startOfTodayMillis)
        val weekFuel = fuelForPeriod(startOfWeekMillis)
        val monthFuel = fuelForPeriod(startOfMonthMillis)
        return RideStatistics(
            todayDistanceKm = todayKm,
            thisWeekDistanceKm = weekKm,
            thisMonthDistanceKm = monthKm,
            totalPermanentOdometerKm = permanentTotalOdometerKm,
            totalRecordedTripsCount = trips.size,
            totalDrivingDurationSeconds = totalDurationSec,
            allTimeMaxSpeedKmh = maxSpd,
            allTimeMinMovingSpeedKmh = minMovingSpd.takeUnless { it == Float.MAX_VALUE } ?: 0f,
            overallAvgSpeedKmh = overallAvgSpd,
            estimatedFuelLitersThisMonth = monthFuel.first,
            estimatedFuelCostThisMonth = monthFuel.second,
            estimatedFuelLitersToday = todayFuel.first,
            estimatedFuelCostToday = todayFuel.second,
            estimatedFuelLitersThisWeek = weekFuel.first,
            estimatedFuelCostThisWeek = weekFuel.second,
            fuelKmPerLiter = defaultConsumption,
            fuelPricePerLiter = defaultPrice,
            dailyChartPoints = dailyBars,
            monthlyChartPoints = monthlyBars
        )
    }
}
