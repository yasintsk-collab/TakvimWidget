package com.example.calwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.RemoteViews
import java.util.Calendar
import java.util.concurrent.Executors

class CalendarWidgetReceiver : AppWidgetProvider() {

    companion object {
        const val ACTION_PREV_MONTH = "com.example.calwidget.ACTION_PREV_MONTH"
        const val ACTION_NEXT_MONTH = "com.example.calwidget.ACTION_NEXT_MONTH"
        const val ACTION_REFRESH = "com.example.calwidget.ACTION_REFRESH"
        const val ACTION_PRAYER_TICK = "com.example.calwidget.ACTION_PRAYER_TICK"
        private const val PREFS_NAME = "widget_state"
        private const val KEY_MONTH_OFFSET = "month_offset"

        private val ioExecutor = Executors.newSingleThreadExecutor()

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, CalendarWidgetReceiver::class.java))
            if (ids.isNotEmpty()) {
                CalendarWidgetReceiver().onUpdate(context, mgr, ids)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            val views = buildBaseViews(context, appWidgetId)
            appWidgetManager.updateAppWidget(appWidgetId, views)

            ioExecutor.execute {
                val monthCal = getMonthCalendar(context)
                val prayer = PrayerTimesRepository(context).getTodayTimes()
                val weather = WeatherRepository(context).getForecast()
                val eventDays = emptySet<Int>()

                val updated = buildBaseViews(context, appWidgetId)
                CalendarWidgetBinder.bind(
                    context = context,
                    views = updated,
                    monthCalendar = monthCal,
                    eventDaysInMonth = eventDays,
                    prayerTimes = prayer,
                    weather = weather
                )
                appWidgetManager.updateAppWidget(appWidgetId, updated)
                appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.lv_agenda)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV_MONTH -> {
                shiftMonthOffset(context, -1)
                refreshAll(context)
            }
            ACTION_NEXT_MONTH -> {
                shiftMonthOffset(context, +1)
                refreshAll(context)
            }
            ACTION_REFRESH, ACTION_PRAYER_TICK -> {
                refreshAll(context)
            }
        }
    }

    private fun buildBaseViews(context: Context, appWidgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_calendar)

        val serviceIntent = Intent(context, AgendaWidgetService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        views.setRemoteAdapter(R.id.lv_agenda, serviceIntent)

        views.setOnClickPendingIntent(
            R.id.btn_prev,
            actionPendingIntent(context, 101, ACTION_PREV_MONTH)
        )
        views.setOnClickPendingIntent(
            R.id.btn_next,
            actionPendingIntent(context, 102, ACTION_NEXT_MONTH)
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            actionPendingIntent(context, 103, ACTION_REFRESH)
        )

        val addIntent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
        }
        views.setOnClickPendingIntent(
            R.id.btn_add_event,
            PendingIntent.getActivity(context, 104, addIntent, PendingIntent.FLAG_IMMUTABLE)
        )

        val settingsIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        if (settingsIntent != null) {
            views.setOnClickPendingIntent(
                R.id.btn_settings,
                PendingIntent.getActivity(context, 105, settingsIntent, PendingIntent.FLAG_IMMUTABLE)
            )
        }
        return views
    }

    private fun actionPendingIntent(context: Context, reqCode: Int, action: String): PendingIntent {
        val intent = Intent(context, CalendarWidgetReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun getMonthCalendar(context: Context): Calendar {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val offset = prefs.getInt(KEY_MONTH_OFFSET, 0)
        return Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, offset)
        }
    }

    private fun shiftMonthOffset(context: Context, delta: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = prefs.getInt(KEY_MONTH_OFFSET, 0) + delta
        prefs.edit().putInt(KEY_MONTH_OFFSET, next).apply()
    }
}
