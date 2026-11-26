package com.example.ui.components

import com.example.model.RoutePoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

object RouteGeometryOptimizer {
    fun simplify(points: List<RoutePoint>, toleranceDegrees: Double, protectedTimestamps: Set<Long> = emptySet()): List<RoutePoint> {
        if (points.size <= 2 || toleranceDegrees <= 0.0) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true
        points.forEachIndexed { index, point -> if (point.timestamp in protectedTimestamps) keep[index] = true }
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.add(0 to points.lastIndex)
        while (stack.isNotEmpty()) {
            val (start, end) = stack.removeLast()
            if (end - start <= 1) continue
            var maxDistance = 0.0
            var maxIndex = -1
            for (index in start + 1 until end) {
                val distance = perpendicularDistance(points[index], points[start], points[end])
                if (distance > maxDistance || keep[index]) {
                    maxDistance = if (keep[index]) Double.MAX_VALUE else distance
                    maxIndex = index
                }
            }
            if (maxIndex >= 0 && (maxDistance > toleranceDegrees || keep[maxIndex])) {
                keep[maxIndex] = true
                stack.add(start to maxIndex)
                stack.add(maxIndex to end)
            }
        }
        return points.filterIndexed { index, _ -> keep[index] }
    }

    fun visibleSegments(segments: List<List<RoutePoint>>, minLat: Double, maxLat: Double, minLng: Double, maxLng: Double): List<List<RoutePoint>> =
        segments.filter { segment ->
            segment.any { point -> point.lat in minLat..maxLat && point.lng in minLng..maxLng }
        }

    private fun perpendicularDistance(point: RoutePoint, start: RoutePoint, end: RoutePoint): Double {
        val dx = end.lng - start.lng
        val dy = end.lat - start.lat
        if (abs(dx) + abs(dy) < 1e-12) {
            val px = point.lng - start.lng
            val py = point.lat - start.lat
            return sqrt(px * px + py * py)
        }
        val numerator = abs(dy * point.lng - dx * point.lat + end.lng * start.lat - end.lat * start.lng)
        return numerator / max(sqrt(dx * dx + dy * dy), 1e-12)
    }
}
