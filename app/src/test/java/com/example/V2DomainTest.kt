package com.example

import com.example.data.RouteJsonCodec
import com.example.model.MaintenanceStatus
import com.example.model.MaintenanceThresholds
import com.example.model.MaintenanceType
import com.example.model.RoutePoint
import com.example.model.calculateMaintenanceSummary
import com.example.service.MilestoneTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V2DomainTest {
    @Test
    fun routeCodecKeepsEveryRawPoint() {
        val points = List(100_000) { index ->
            RoutePoint(
                lat = -6.2 + index * 0.000001,
                lng = 106.8 + index * 0.000001,
                speedKmh = 35f,
                timestamp = 1_700_000_000_000L + index * 1_000L
            )
        }

        val decoded = RouteJsonCodec.decodeRoutePoints(RouteJsonCodec.encodeRoutePoints(points))

        assertEquals(points.size, decoded.size)
        assertEquals(points.first(), decoded.first())
        assertEquals(points.last(), decoded.last())
    }

    @Test
    fun milestoneCrossingUsesDistanceAlongSegmentAndInterpolatesCoordinate() {
        val start = RoutePoint(-6.0, 106.0, 30f, 1_000L)
        val end = RoutePoint(-6.01, 106.02, 40f, 2_000L)

        val milestones = MilestoneTracker.crossings(
            previousDistanceKm = 0.8,
            newDistanceKm = 2.2,
            intervalMeters = 1_000,
            previousPoint = start,
            currentPoint = end,
            existingDistancesMeters = emptySet()
        )

        assertEquals(listOf(1_000, 2_000), milestones.map { it.distanceMeters })
        assertTrue(milestones[0].lat in -6.01..-6.0)
        assertTrue(milestones[1].lng in 106.0..106.02)
    }

    @Test
    fun maintenanceUsesFourIndependentDistanceStatuses() {
        val thresholds = MaintenanceThresholds(1_000.0, 1_500.0, 2_000.0)

        fun status(distance: Double) = calculateMaintenanceSummary(
            type = MaintenanceType.OIL,
            thresholds = thresholds,
            lastServiceOdometerKm = 10_000.0,
            lastServiceAtMillis = 0L,
            optionalIntervalDays = null,
            currentOdometerKm = 10_000.0 + distance,
            nowMillis = 0L
        ).status

        assertEquals(MaintenanceStatus.GREEN, status(999.0))
        assertEquals(MaintenanceStatus.YELLOW, status(1_000.0))
        assertEquals(MaintenanceStatus.ORANGE, status(1_500.0))
        assertEquals(MaintenanceStatus.RED, status(2_000.0))
    }

    @Test
    fun maintenanceResetBaselineNeverChangesPermanentOdometerMath() {
        val summary = calculateMaintenanceSummary(
            type = MaintenanceType.SERVICE,
            thresholds = MaintenanceThresholds(2_000.0, 3_000.0, 4_000.0),
            lastServiceOdometerKm = 50_000.0,
            lastServiceAtMillis = 100L,
            optionalIntervalDays = null,
            currentOdometerKm = 50_125.5,
            nowMillis = 200L
        )

        assertEquals(125.5, summary.distanceSinceServiceKm, 0.0001)
        assertEquals(3_874.5, summary.remainingKm, 0.0001)
    }
}
