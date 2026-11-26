package com.example.service

import com.example.model.RouteMilestone
import com.example.model.RoutePoint
import kotlin.math.roundToLong

object MilestoneTracker {
    fun crossings(
        previousDistanceKm: Double,
        newDistanceKm: Double,
        intervalMeters: Int,
        previousPoint: RoutePoint?,
        currentPoint: RoutePoint,
        existingDistancesMeters: Set<Int>
    ): List<RouteMilestone> {
        if (intervalMeters <= 0 || newDistanceKm <= previousDistanceKm) return emptyList()
        val previousMeters = previousDistanceKm * 1_000.0
        val newMeters = newDistanceKm * 1_000.0
        val first = (((previousMeters / intervalMeters).toInt() + 1) * intervalMeters)
        if (first > newMeters) return emptyList()
        val segmentMeters = (newMeters - previousMeters).coerceAtLeast(0.001)
        val start = previousPoint ?: currentPoint
        val result = ArrayList<RouteMilestone>()
        var distance = first
        while (distance <= newMeters + 0.0001) {
            if (distance !in existingDistancesMeters) {
                val fraction = ((distance - previousMeters) / segmentMeters).coerceIn(0.0, 1.0)
                result += RouteMilestone(
                    distanceMeters = distance,
                    lat = start.lat + (currentPoint.lat - start.lat) * fraction,
                    lng = start.lng + (currentPoint.lng - start.lng) * fraction,
                    timestamp = (start.timestamp + (currentPoint.timestamp - start.timestamp) * fraction).roundToLong()
                )
            }
            distance += intervalMeters
        }
        return result
    }
}
