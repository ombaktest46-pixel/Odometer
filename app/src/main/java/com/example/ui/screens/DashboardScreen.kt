package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ExplorationPointEntity
import com.example.model.LiveTelemetryState
import com.example.model.MaintenanceStatus
import com.example.model.MaintenanceSummary
import com.example.model.MaintenanceType
import com.example.model.RouteMilestone
import com.example.model.RoutePoint
import com.example.model.SettingsState
import com.example.model.TelemetryFormatter
import com.example.model.WidgetThemeStyle
import com.example.ui.components.RouteGeometryOptimizer
import com.example.ui.theme.MotoActiveRoute
import com.example.ui.theme.MotoDanger
import com.example.ui.theme.MotoHistoricalRoute
import com.example.ui.theme.MotoInactiveRoad
import com.example.ui.theme.MotoOrange
import com.example.ui.theme.MotoPrimary
import com.example.ui.theme.MotoSurface
import com.example.ui.theme.MotoSurfaceSecondary
import com.example.ui.theme.MotoWarning
import com.example.viewmodel.ChartBarPoint
import com.example.viewmodel.RideStatistics
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max

@Composable
fun DashboardScreen(
    telemetryState: LiveTelemetryState,
    settingsState: SettingsState,
    hasLocationPermission: Boolean,
    statistics: RideStatistics = RideStatistics(),
    explorationPoints: List<ExplorationPointEntity> = emptyList(),
    maintenance: List<MaintenanceSummary> = emptyList(),
    onRequestPermissionsAndStart: () -> Unit,
    onStopAutoTracking: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onResetTrip: () -> Unit,
    onOpenHistoryTab: () -> Unit,
    onPinWidgetClick: () -> Unit,
    onToggleThemeMode: () -> Unit,
    onBikeNameChanged: (String) -> Unit,
    onWidgetThemeSelected: (WidgetThemeStyle) -> Unit,
    onQuickCalibrateOdometer: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val historicalSegments = remember(explorationPoints) {
        explorationPoints
            .groupBy { it.sessionStartMillis }
            .values
            .map { segment ->
                segment.sortedBy { it.sequence }.map {
                    RoutePoint(it.latitude, it.longitude, it.speedKmh, it.timestampMillis)
                }
            }
    }
    val isTracking = telemetryState.isAutoTrackingEnabled || settingsState.isAutoTrackingEnabled

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Image(
                painter = painterResource(R.drawable.dashboard_landscape),
                contentDescription = "Motor di jalan pegunungan",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.95f)
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OdometerCard(
                    telemetry = telemetryState,
                    settings = settingsState,
                    isTracking = isTracking,
                    hasLocationPermission = hasLocationPermission,
                    onToggleTracking = if (isTracking) onStopAutoTracking else onRequestPermissionsAndStart,
                    onOpenGps = onOpenLocationSettings,
                    modifier = Modifier.weight(0.95f)
                )
                ExplorationPreviewCard(
                    historicalSegments = historicalSegments,
                    activeRoute = telemetryState.currentRoutePoints,
                    milestones = telemetryState.currentMilestones,
                    activeDistanceKm = telemetryState.activeRideDistanceKm,
                    onOpen = onOpenHistoryTab,
                    modifier = Modifier.weight(1.05f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MaintenanceType.entries.forEach { type ->
                    MaintenanceCard(
                        type = type,
                        summary = maintenance.firstOrNull { it.type == type },
                        modifier = Modifier.width(118.dp)
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DailyDistanceCard(
                    statistics = statistics,
                    modifier = Modifier.weight(1.25f)
                )
                FuelCard(
                    statistics = statistics,
                    modifier = Modifier.weight(0.75f)
                )
            }
        }
        item {
            Text(
                text = "Trip ${TelemetryFormatter.formatOdometer(telemetryState.tripOdometerKm)} ${settingsState.speedUnit.distanceSymbol} • Kecepatan ${TelemetryFormatter.formatSpeedOneDecimal(telemetryState.currentSpeedKmh)} ${settingsState.speedUnit.symbol}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun V2Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MotoSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)),
        content = content
    )
}

@Composable
private fun OdometerCard(
    telemetry: LiveTelemetryState,
    settings: SettingsState,
    isTracking: Boolean,
    hasLocationPermission: Boolean,
    onToggleTracking: () -> Unit,
    onOpenGps: () -> Unit,
    modifier: Modifier
) {
    V2Card(modifier.heightIn(min = 252.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, null, tint = MotoPrimary, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Odometer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(7.dp))
            AnimatedContent(targetState = telemetry.totalOdometerKm, label = "odometer") { value ->
                Text(
                    text = "${TelemetryFormatter.formatOdometer(value)} km",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 31.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(10.dp))
            StatLine("Rata-rata", telemetry.avgSpeedKmh, settings.speedUnit.symbol)
            StatLine("Terendah", telemetry.minMovingSpeedKmh, settings.speedUnit.symbol)
            StatLine("Tertinggi", telemetry.maxSpeedKmh, settings.speedUnit.symbol)
            Spacer(Modifier.weight(1f))
            Surface(
                color = if (isTracking) MotoActiveRoute.copy(alpha = 0.18f) else MotoSurfaceSecondary,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleTracking)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.PowerSettingsNew, null, tint = if (isTracking) MotoActiveRoute else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isTracking) "Auto Tracking ON" else "Auto Tracking OFF", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.clickable(enabled = !telemetry.isGpsHardwareEnabled || !hasLocationPermission, onClick = onOpenGps),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.GpsFixed, null, tint = gpsColor(telemetry, isTracking), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(gpsLabel(telemetry, isTracking, hasLocationPermission), style = MaterialTheme.typography.labelSmall, color = gpsColor(telemetry, isTracking), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: Float, unit: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${TelemetryFormatter.formatSpeedOneDecimal(value)} $unit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    Spacer(Modifier.height(4.dp))
}

private fun gpsColor(telemetry: LiveTelemetryState, tracking: Boolean): Color = when {
    !tracking -> Color(0xFF829097)
    !telemetry.isGpsHardwareEnabled -> MotoWarning
    telemetry.gpsSignalQuality.bars >= 2 -> MotoActiveRoute
    else -> MotoWarning
}

private fun gpsLabel(telemetry: LiveTelemetryState, tracking: Boolean, permission: Boolean): String = when {
    !permission -> "Izin GPS diperlukan"
    !tracking -> "GPS standby"
    !telemetry.isGpsHardwareEnabled -> "GPS nonaktif"
    telemetry.gpsSignalQuality.bars == 0 -> "Menunggu GPS"
    else -> telemetry.gpsSignalQuality.label
}

@Composable
private fun ExplorationPreviewCard(
    historicalSegments: List<List<RoutePoint>>,
    activeRoute: List<RoutePoint>,
    milestones: List<RouteMilestone>,
    activeDistanceKm: Double,
    onOpen: () -> Unit,
    modifier: Modifier
) {
    val protectedTimes = remember(milestones) { milestones.mapTo(mutableSetOf()) { it.timestamp } }
    val simplifiedHistory = remember(historicalSegments, protectedTimes) {
        historicalSegments.map { RouteGeometryOptimizer.simplify(it, 0.000035, protectedTimes) }
    }
    val simplifiedActive = remember(activeRoute, protectedTimes) {
        RouteGeometryOptimizer.simplify(activeRoute, 0.000015, protectedTimes)
    }
    V2Card(modifier.heightIn(min = 252.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF10212A))
                .clickable(onClick = onOpen)
        ) {
            ExplorationCanvas(simplifiedHistory, simplifiedActive, milestones, Modifier.fillMaxSize())
            Surface(
                shape = CircleShape,
                color = MotoSurface.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
            ) {
                Icon(Icons.Outlined.OpenInFull, "Buka peta", tint = MotoPrimary, modifier = Modifier.padding(7.dp).size(16.dp))
            }
            Surface(
                color = MotoSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
            ) {
                Text(
                    "Trip ${TelemetryFormatter.formatOdometer(activeDistanceKm)} km",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ExplorationCanvas(
    historical: List<List<RoutePoint>>,
    active: List<RoutePoint>,
    milestones: List<RouteMilestone>,
    modifier: Modifier
) {
    val all = remember(historical, active) { historical.flatten() + active }
    Canvas(modifier) {
        drawLine(MotoInactiveRoad.copy(alpha = 0.38f), Offset(0f, size.height * .28f), Offset(size.width, size.height * .42f), 2f)
        drawLine(MotoInactiveRoad.copy(alpha = 0.34f), Offset(size.width * .18f, 0f), Offset(size.width * .68f, size.height), 2f)
        if (all.isEmpty()) return@Canvas
        val minLat = all.minOf { it.lat }
        val maxLat = all.maxOf { it.lat }
        val minLng = all.minOf { it.lng }
        val maxLng = all.maxOf { it.lng }
        val latSpan = max(maxLat - minLat, 0.0005)
        val lngSpan = max(maxLng - minLng, 0.0005)
        fun project(lat: Double, lng: Double) = Offset(
            x = (((lng - minLng) / lngSpan) * size.width * .82 + size.width * .09).toFloat(),
            y = (((maxLat - lat) / latSpan) * size.height * .76 + size.height * .12).toFloat()
        )
        fun drawRoute(points: List<RoutePoint>, color: Color, width: Float) {
            if (points.size < 2) return
            val path = Path().apply {
                val first = project(points.first().lat, points.first().lng)
                moveTo(first.x, first.y)
                points.drop(1).forEach { point ->
                    val offset = project(point.lat, point.lng)
                    lineTo(offset.x, offset.y)
                }
            }
            drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round))
        }
        historical.forEach { drawRoute(it, MotoHistoricalRoute.copy(alpha = 0.88f), 4f) }
        drawRoute(active, MotoActiveRoute, 7f)
        milestones.takeLast(8).forEach { milestone ->
            val point = project(milestone.lat, milestone.lng)
            drawCircle(MotoSurface, 7f, point)
            drawCircle(MotoActiveRoute, 4f, point)
        }
        active.lastOrNull()?.let { last ->
            val point = project(last.lat, last.lng)
            drawCircle(MotoActiveRoute.copy(alpha = .22f), 17f, point)
            drawCircle(Color.White, 7f, point)
            drawCircle(MotoActiveRoute, 4f, point)
        }
    }
}

@Composable
private fun MaintenanceCard(type: MaintenanceType, summary: MaintenanceSummary?, modifier: Modifier) {
    val color = when (summary?.status ?: MaintenanceStatus.GREEN) {
        MaintenanceStatus.GREEN -> MotoActiveRoute
        MaintenanceStatus.YELLOW -> MotoWarning
        MaintenanceStatus.ORANGE -> MotoOrange
        MaintenanceStatus.RED -> MotoDanger
    }
    val animatedProgress by animateFloatAsState(summary?.progressRemaining ?: 1f, label = "maintenance")
    V2Card(modifier.height(142.dp)) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(iconFor(type)), null, tint = color, modifier = Modifier.size(31.dp))
            Spacer(Modifier.height(7.dp))
            Text(type.label.removeSuffix(" Check"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                if (summary == null) "Siap" else "${summary.remainingKm.toInt()} km",
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = color,
                trackColor = Color(0xFF41515A),
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
            )
        }
    }
}

@DrawableRes
private fun iconFor(type: MaintenanceType): Int = when (type) {
    MaintenanceType.OIL -> R.drawable.ic_oil
    MaintenanceType.BRAKE -> R.drawable.ic_brake
    MaintenanceType.TIRE -> R.drawable.ic_tire
    MaintenanceType.SERVICE -> R.drawable.ic_service
}

@Composable
private fun DailyDistanceCard(statistics: RideStatistics, modifier: Modifier) {
    var selectedIndex by remember { mutableIntStateOf(6) }
    V2Card(modifier.height(205.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text("Jarak Berkendara (7 Hari)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${TelemetryFormatter.formatOdometer(statistics.dailyChartPoints.sumOf { it.distanceKm })} km", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            DailyLineChart(statistics.dailyChartPoints, selectedIndex, { selectedIndex = it }, Modifier.fillMaxWidth().weight(1f))
            val selected = statistics.dailyChartPoints.getOrNull(selectedIndex)
            Text(
                selected?.let { "${it.fullLabel}: ${TelemetryFormatter.formatOdometer(it.distanceKm)} km" } ?: "Belum ada perjalanan",
                style = MaterialTheme.typography.labelSmall,
                color = MotoPrimary
            )
        }
    }
}

@Composable
private fun DailyLineChart(points: List<ChartBarPoint>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val maxValue = max(points.maxOfOrNull { it.distanceKm } ?: 0.0, 1.0)
    Canvas(
        modifier.pointerInput(points) {
            detectTapGestures { offset ->
                if (points.isNotEmpty()) onSelect(((offset.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex))
            }
        }
    ) {
        if (points.isEmpty()) return@Canvas
        val step = size.width / max(points.lastIndex, 1)
        val path = Path()
        points.forEachIndexed { index, point ->
            val x = index * step
            val y = size.height - (point.distanceKm / maxValue * size.height * .78).toFloat() - 6f
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(if (index == selected) Color.White else MotoPrimary, if (index == selected) 5f else 3f, Offset(x, y))
        }
        drawPath(path, MotoPrimary, style = Stroke(4f, cap = StrokeCap.Round))
    }
}

@Composable
private fun FuelCard(statistics: RideStatistics, modifier: Modifier) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("id", "ID")).apply { maximumFractionDigits = 0 } }
    V2Card(modifier.height(205.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_fuel), null, tint = MotoPrimary, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(7.dp))
                Text("Bensin", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(9.dp))
            Text("${String.format(Locale("id", "ID"), "%.2f", statistics.estimatedFuelLitersThisMonth)} L", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(currency.format(statistics.estimatedFuelCostThisMonth), style = MaterialTheme.typography.titleMedium, color = MotoPrimary)
            Spacer(Modifier.weight(1f))
            Text("${statistics.fuelKmPerLiter.toInt()} km/L", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            Text("${currency.format(statistics.fuelPricePerLiter)}/L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text("Estimasi bulan ini", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
