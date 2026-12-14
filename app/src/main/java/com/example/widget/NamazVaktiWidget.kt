package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.data.fallback.OfflineAdhanCalculator
import com.example.data.local.NamazVaktiDatabase
import com.example.data.local.TurkeyCityCatalog
import com.example.ui.theme.NamazVaktiDarkColors
import com.example.ui.theme.NamazVaktiLightColors
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class NamazVaktiWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, WIDE_SIZE),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = withContext(Dispatchers.IO) {
            loadWidgetStateFromLocalCache(context)
        }
        provideContent {
            GlanceTheme(
                colors = ColorProviders(
                    light = NamazVaktiLightColors,
                    dark = NamazVaktiDarkColors,
                ),
            ) {
                NamazVaktiWidgetContent(state = state)
            }
        }
    }

    private suspend fun loadWidgetStateFromLocalCache(context: Context): WidgetPrayerState {
        val db = NamazVaktiDatabase.getInstance(context)
        val city = db.cityDao().getSelectedCitySnapshot()
            ?: TurkeyCityCatalog.seedEntities().firstOrNull { it.cityId == TurkeyCityCatalog.DEFAULT_CITY_ID }
            ?: TurkeyCityCatalog.seedEntities().first()

        val now = LocalDateTime.now()
        val todayDate = now.toLocalDate()
        val tomorrowDate = todayDate.plusDays(1)

        var todayEntity = db.prayerTimeDao().getDaySnapshot(city.cityId, todayDate.toString())
        var tomorrowEntity = db.prayerTimeDao().getDaySnapshot(city.cityId, tomorrowDate.toString())

        // Zero-network fallback: if widget is added before the user ever opened the app,
        // compute today/tomorrow on-device using Adhan and mark clearly as Tahmini.
        if (todayEntity == null) {
            val yearEntities = OfflineAdhanCalculator.calculateYearEntities(
                cityId = city.cityId,
                cityName = city.cityName,
                stateName = city.stateName,
                latitude = city.latitude ?: 41.0082,
                longitude = city.longitude ?: 28.9784,
                year = todayDate.year,
            )
            todayEntity = yearEntities.firstOrNull { it.date == todayDate.toString() }
            tomorrowEntity = yearEntities.firstOrNull { it.date == tomorrowDate.toString() }
        }

        val resolvedToday = todayEntity ?: return WidgetPrayerState(
            cityName = city.cityName,
            nextPrayerLabel = "Namaz Vakti",
            nextPrayerTime = "--:--",
            remainingShortTr = "Açmak için dokunun",
            isEstimated = true,
            hijriDate = "",
            slots = emptyList(),
        )

        return WidgetSnapshotBuilder.build(
            cityName = city.cityName,
            today = resolvedToday,
            tomorrow = tomorrowEntity,
            now = now,
        )
    }

    companion object {
        private val COMPACT_SIZE = DpSize(180.dp, 110.dp)
        private val WIDE_SIZE = DpSize(270.dp, 120.dp)
    }
}

@Composable
private fun NamazVaktiWidgetContent(state: WidgetPrayerState) {
    val size = LocalSize.current
    val showAllSlots = size.width >= 260.dp && state.slots.isNotEmpty()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(GlanceTheme.colors.surface)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Header row: City + Estimated badge + Refresh action
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.cityName,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
            if (state.isEstimated) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = "Tahmini",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(GlanceTheme.colors.primaryContainer)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "↻",
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier
                    .cornerRadius(10.dp)
                    .clickable(actionRunCallback<RefreshWidgetAction>())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Main focal block: Next prayer & remaining duration
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "Sıradaki: ${state.nextPrayerLabel}",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = state.nextPrayerTime,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Kalan",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 10.sp,
                    ),
                )
                Text(
                    text = state.remainingShortTr,
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = GlanceModifier
                        .cornerRadius(10.dp)
                        .background(GlanceTheme.colors.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        if (showAllSlots) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(12.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.slots.forEach { slot ->
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = slot.labelShort,
                            style = TextStyle(
                                color = if (slot.isNext) {
                                    GlanceTheme.colors.primary
                                } else {
                                    GlanceTheme.colors.onSurfaceVariant
                                },
                                fontSize = 10.sp,
                                fontWeight = if (slot.isNext) FontWeight.Bold else FontWeight.Normal,
                            ),
                        )
                        Text(
                            text = slot.time,
                            style = TextStyle(
                                color = if (slot.isNext) {
                                    GlanceTheme.colors.primary
                                } else {
                                    GlanceTheme.colors.onSurface
                                },
                                fontSize = 11.sp,
                                fontWeight = if (slot.isNext) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        NamazVaktiWidgetUpdater.updateAll(context)
    }
}

class NamazVaktiWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NamazVaktiWidget()
}

object NamazVaktiWidgetUpdater {
    suspend fun updateAll(context: Context) {
        runCatching {
            NamazVaktiWidget().updateAll(context.applicationContext)
        }
    }
}
