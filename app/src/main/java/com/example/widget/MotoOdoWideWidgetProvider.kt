package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.MotoOdoApplication
import com.example.R
import com.example.data.ExplorationPointEntity
import com.example.model.MaintenanceStatus
import com.example.model.MaintenanceThresholds
import com.example.model.MaintenanceType
import com.example.model.MotionStatus
import com.example.model.RoutePoint
import com.example.model.RouteMilestone
import com.example.model.TelemetryFormatter
import com.example.model.calculateMaintenanceSummary
import com.example.service.TelemetryStateHolder
import com.example.ui.components.RouteGeometryOptimizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.max

class MotoOdoWideWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAllWidgets(context)
    }

    override fun onEnabled(context: Context) {
        updateAllWidgets(context)
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(ComponentName(appContext, MotoOdoWideWidgetProvider::class.java))
                if (ids.isEmpty()) return@launch
                val app = appContext as? MotoOdoApplication ?: return@launch
                val persisted = app.odometerPreferences.getSnapshot()
                val live = TelemetryStateHolder.telemetryState.value
                val totalKm = max(persisted.totalOdometerKm, live.totalOdometerKm)
                val tracking = persisted.settings.isAutoTrackingEnabled || live.isAutoTrackingEnabled
                val gpsOn = MotoOdoWidgetProvider.isGpsHardwareEnabled(appContext)
                val exploration = app.database.v2Dao().getExplorationPointsOnce()
                val storedMilestones = app.database.v2Dao().getMilestonesOnce()
                val maintenanceColors = app.database.v2Dao().getMaintenanceItemsOnce()
                    .sortedBy { MaintenanceType.valueOf(it.type).ordinal }
                    .map { item ->
                        val status = calculateMaintenanceSummary(
                            type = MaintenanceType.valueOf(item.type),
                            thresholds = MaintenanceThresholds(item.yellowThresholdKm, item.orangeThresholdKm, item.redThresholdKm),
                            lastServiceOdometerKm = item.lastServiceOdometerKm,
                            lastServiceAtMillis = item.lastServiceAtMillis,
                            optionalIntervalDays = item.optionalIntervalDays,
                            currentOdometerKm = totalKm
                        ).status
                        statusColor(status)
                    }
                val bitmap = renderWideBitmap(
                    totalKm = totalKm,
                    activeDistanceKm = live.activeRideDistanceKm,
                    tracking = tracking,
                    gpsOn = gpsOn,
                    moving = live.motionStatus == MotionStatus.MOVING,
                    exploration = exploration,
                    activeRoute = live.currentRoutePoints,
                    milestones = storedMilestones.map {
                        RouteMilestone(it.distanceMeters, it.latitude, it.longitude, it.timestampMillis)
                    } + live.currentMilestones,
                    maintenanceColors = maintenanceColors
                )
                val toggle = PendingIntent.getBroadcast(
                    appContext,
                    420,
                    Intent(appContext, MotoOdoWidgetProvider::class.java).apply { action = MotoOdoWidgetProvider.ACTION_WIDGET_TOGGLE_AUTO_TRACKING },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val open = PendingIntent.getActivity(
                    appContext,
                    421,
                    Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                ids.forEach { id ->
                    manager.updateAppWidget(id, RemoteViews(appContext.packageName, R.layout.widget_moto_odo_4x2).apply {
                        setImageViewBitmap(R.id.widget_wide_image, bitmap)
                        setOnClickPendingIntent(R.id.widget_wide_power, toggle)
                        setOnClickPendingIntent(R.id.widget_wide_map, open)
                    })
                }
            }
        }

        private fun renderWideBitmap(
            totalKm: Double,
            activeDistanceKm: Double,
            tracking: Boolean,
            gpsOn: Boolean,
            moving: Boolean,
            exploration: List<ExplorationPointEntity>,
            activeRoute: List<RoutePoint>,
            milestones: List<RouteMilestone>,
            maintenanceColors: List<Int>
        ): Bitmap {
            val width = 1_000
            val height = 430
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val card = RectF(6f, 6f, width - 6f, height - 6f)
            canvas.drawRoundRect(card, 64f, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#101820") })
            canvas.drawRoundRect(card, 64f, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.parseColor("#2A4552") })
            val dividerX = 410f
            canvas.drawLine(dividerX, 30f, dividerX, height - 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A4552"); strokeWidth = 2f })
            val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("MOTO ODO", 50f, 70f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#A5B7BD"); textSize = 26f; typeface = bold })
            canvas.drawText(TelemetryFormatter.formatOdometer(totalKm), 48f, 168f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 76f; typeface = bold })
            canvas.drawText("km", 318f, 168f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#A5B7BD"); textSize = 34f; typeface = bold })
            val statusColor = when {
                tracking && gpsOn -> Color.parseColor("#65DBA0")
                tracking -> Color.parseColor("#E8B85B")
                else -> Color.parseColor("#75838A")
            }
            val powerRect = RectF(48f, 205f, 365f, 292f)
            canvas.drawRoundRect(powerRect, 43f, 43f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, Color.red(statusColor), Color.green(statusColor), Color.blue(statusColor)) })
            canvas.drawRoundRect(powerRect, 43f, 43f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = statusColor })
            canvas.drawText(if (tracking) "AUTO TRACK ON" else "AUTO TRACK OFF", powerRect.centerX(), 258f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusColor; textSize = 28f; textAlign = Paint.Align.CENTER; typeface = bold })
            listOf("O", "R", "B", "S").forEachIndexed { index, label ->
                val x = 78f + index * 88f
                val color = maintenanceColors.getOrNull(index) ?: Color.parseColor("#65DBA0")
                canvas.drawCircle(x, 352f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(40, Color.red(color), Color.green(color), Color.blue(color)) })
                canvas.drawText(label, x, 362f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = 27f; textAlign = Paint.Align.CENTER; typeface = bold })
            }
            drawMap(canvas, RectF(432f, 24f, 976f, 406f), exploration, activeRoute, milestones)
            canvas.drawText("Trip ${TelemetryFormatter.formatOdometer(activeDistanceKm)} km", 748f, 386f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; textAlign = Paint.Align.CENTER; typeface = bold })
            canvas.drawCircle(385f, 54f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusColor })
            if (moving) canvas.drawCircle(385f, 54f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(35, 101, 219, 160) })
            return bitmap
        }

        private fun drawMap(canvas: Canvas, bounds: RectF, exploration: List<ExplorationPointEntity>, activeRoute: List<RoutePoint>, milestones: List<RouteMilestone>) {
            canvas.drawRoundRect(bounds, 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10212A") })
            val historicalSegments = exploration.groupBy { it.sessionStartMillis }.values.map { segment ->
                RouteGeometryOptimizer.simplify(
                    segment.sortedBy { it.sequence }.map { RoutePoint(it.latitude, it.longitude, it.speedKmh, it.timestampMillis) },
                    0.00006
                )
            }
            val active = RouteGeometryOptimizer.simplify(activeRoute, 0.000025)
            val all = historicalSegments.flatten() + active
            if (all.isEmpty()) {
                canvas.drawText("EXPLORATION MAP", bounds.centerX(), bounds.centerY(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#A5B7BD"); textSize = 25f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD })
                return
            }
            val minLat = all.minOf { it.lat }; val maxLat = all.maxOf { it.lat }
            val minLng = all.minOf { it.lng }; val maxLng = all.maxOf { it.lng }
            val latSpan = max(maxLat - minLat, 0.0005); val lngSpan = max(maxLng - minLng, 0.0005)
            fun point(routePoint: RoutePoint) = android.graphics.PointF(
                (bounds.left + 24f + ((routePoint.lng - minLng) / lngSpan * (bounds.width() - 48f))).toFloat(),
                (bounds.top + 24f + ((maxLat - routePoint.lat) / latSpan * (bounds.height() - 60f))).toFloat()
            )
            fun route(points: List<RoutePoint>, color: Int, stroke: Float) {
                if (points.size < 2) return
                val path = Path(); point(points.first()).let { path.moveTo(it.x, it.y) }
                points.drop(1).forEach { point(it).let { offset -> path.lineTo(offset.x, offset.y) } }
                canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
            }
            historicalSegments.forEach { route(it, Color.parseColor("#398FDF"), 5f) }
            route(active, Color.parseColor("#65DBA0"), 9f)
            milestones.takeLast(12).forEach { milestone ->
                val p = point(RoutePoint(milestone.lat, milestone.lng, 0f, milestone.timestamp))
                canvas.drawCircle(p.x, p.y, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                canvas.drawCircle(p.x, p.y, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#65DBA0") })
            }
        }

        private fun statusColor(status: MaintenanceStatus): Int = when (status) {
            MaintenanceStatus.GREEN -> Color.parseColor("#65DBA0")
            MaintenanceStatus.YELLOW -> Color.parseColor("#E8B85B")
            MaintenanceStatus.ORANGE -> Color.parseColor("#E58A4B")
            MaintenanceStatus.RED -> Color.parseColor("#ED7979")
        }
    }
}
