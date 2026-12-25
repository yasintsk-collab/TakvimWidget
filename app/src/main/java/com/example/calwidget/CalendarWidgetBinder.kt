package com.example.calwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

object CalendarWidgetBinder {

    private val weekRowIds = intArrayOf(
        R.id.week_0, R.id.week_1, R.id.week_2,
        R.id.week_3, R.id.week_4, R.id.week_5
    )
    private val dayCellIds = intArrayOf(
        R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5, R.id.d6
    )

    fun bind(
        context: Context,
        views: RemoteViews,
        monthCalendar: Calendar,
        eventDaysInMonth: Set<Int>,
        prayerTimes: PrayerTimes?,
        weather: WeatherBundle?
    ) {
        val tr = Locale("tr")
        val today = LocalDate.now()
        val calToday = Calendar.getInstance()

        views.setTextViewText(
            R.id.tv_month_title,
            monthCalendar.getDisplayName(Calendar.MONTH, Calendar.LONG, tr)
                ?.replaceFirstChar { it.titlecase(tr) } ?: ""
        )
        views.setTextViewText(R.id.tv_today_big, calToday.get(Calendar.DAY_OF_MONTH).toString())
        views.setTextViewText(
            R.id.tv_today_weekday,
            calToday.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, tr)?.uppercase(tr) ?: ""
        )

        weather?.let { bundle ->
            val todayWeather = bundle.days[today]
            views.setTextViewText(R.id.tv_today_temp_now, "${bundle.currentTemp}°C")
            if (todayWeather != null) {
                views.setTextViewText(
                    R.id.tv_today_temp_minmax,
                    "${todayWeather.minTemp}°/${todayWeather.maxTemp}°C"
                )
            }
            views.setImageViewResource(R.id.iv_today_weather, weatherIconRes(bundle.currentCode))
        }

        prayerTimes?.let { p ->
            bindNextPrayerCountdown(context, views, p)
        }

        val firstOfMonth = (monthCalendar.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            firstDayOfWeek = Calendar.MONDAY
        }
        val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        val startOffset = (firstOfMonth.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val isCurrentMonth =
            calToday.get(Calendar.YEAR) == firstOfMonth.get(Calendar.YEAR) &&
                calToday.get(Calendar.MONTH) == firstOfMonth.get(Calendar.MONTH)
        val todayDay = calToday.get(Calendar.DAY_OF_MONTH)

        for (week in 0 until 6) {
            val rowViews = RemoteViews(context.packageName, R.layout.widget_month_week_row)
            for (col in 0 until 7) {
                val cellIndex = week * 7 + col
                val dayNum = cellIndex - startOffset + 1
                val cellId = dayCellIds[col]

                if (dayNum in 1..daysInMonth) {
                    val label = if (eventDaysInMonth.contains(dayNum)) "$dayNum•" else dayNum.toString()
                    rowViews.setTextViewText(cellId, label)
                    val isToday = isCurrentMonth && dayNum == todayDay
                    rowViews.setTextColor(
                        cellId,
                        if (isToday) Color.parseColor("#FFD54F") else Color.WHITE
                    )
                } else {
                    rowViews.setTextViewText(cellId, "")
                }
            }
            views.removeAllViews(weekRowIds[week])
            views.addView(weekRowIds[week], rowViews)
        }
    }

    private fun bindNextPrayerCountdown(
        context: Context,
        views: RemoteViews,
        p: PrayerTimes
    ) {
        val fmt = DateTimeFormatter.ofPattern("H:mm")
        val today = LocalDate.now()
        val now = LocalDateTime.now()

        fun at(date: LocalDate, raw: String): LocalDateTime? = runCatching {
            LocalDateTime.of(date, LocalTime.parse(raw.trim().padStart(5, '0'), fmt))
        }.getOrNull()

        val candidates = listOfNotNull(
            at(today, p.fajr)?.let { "İmsak'a " to it },
            at(today, p.sunrise)?.let { "Güneş'e " to it },
            at(today, p.dhuhr)?.let { "Öğle'ye " to it },
            at(today, p.asr)?.let { "İkindi'ye " to it },
            at(today, p.maghrib)?.let { "Akşam'a " to it },
            at(today, p.isha)?.let { "Yatsı'ya " to it },
            at(today.plusDays(1), p.fajr)?.let { "İmsak'a " to it }
        )

        val (label, target) = candidates.firstOrNull { it.second.isAfter(now) } ?: return
        val targetMillis = target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val remaining = (targetMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val baseTime = SystemClock.elapsedRealtime() + remaining

        views.setTextViewText(R.id.tv_next_prayer_label, label)
        views.setChronometerCountDown(R.id.chr_prayer_countdown, true)
        views.setChronometer(R.id.chr_prayer_countdown, baseTime, null, true)

        scheduleNextPrayerTick(context, targetMillis)
    }

    private fun scheduleNextPrayerTick(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, CalendarWidgetReceiver::class.java).apply {
            action = CalendarWidgetReceiver.ACTION_PRAYER_TICK
        }
        val pi = PendingIntent.getBroadcast(
            context,
            9001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun weatherIconRes(code: Int): Int = when (code) {
        0 -> android.R.drawable.ic_menu_day
        1, 2, 3 -> android.R.drawable.ic_menu_gallery
        in 51..67, in 80..82 -> android.R.drawable.ic_menu_compass
        else -> android.R.drawable.ic_menu_info_details
    }
}
