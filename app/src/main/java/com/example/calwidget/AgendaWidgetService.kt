package com.example.calwidget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class AgendaRowItem(
    val date: LocalDate,
    val dayNumber: Int,
    val weekdayShort: String,
    val minTemp: Int,
    val maxTemp: Int,
    val weatherCode: Int,
    val eventTitle: String?,
    val relativeLabel: String = ""
)

class AgendaWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return AgendaRemoteViewsFactory(applicationContext)
    }
}

class AgendaRemoteViewsFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<AgendaRowItem> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        val tr = Locale("tr")
        val today = LocalDate.now()
        val weather = WeatherRepository(context).getForecast()

        items = (0..6).map { offset ->
            val d = today.plusDays(offset.toLong())
            val daily = weather?.days?.get(d)
            AgendaRowItem(
                date = d,
                dayNumber = d.dayOfMonth,
                weekdayShort = d.dayOfWeek.getDisplayName(TextStyle.SHORT, tr),
                minTemp = daily?.minTemp ?: 0,
                maxTemp = daily?.maxTemp ?: 0,
                weatherCode = daily?.code ?: 0,
                eventTitle = null,
                relativeLabel = when (offset) {
                    0 -> "Bugün"
                    1 -> "Yarın"
                    else -> ""
                }
            )
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = items[position]
        val row = RemoteViews(context.packageName, R.layout.widget_agenda_row)
        val title = item.eventTitle?.takeIf { it.isNotBlank() } ?: "Etkinlik yok"

        row.setTextViewText(R.id.tv_day_num, item.dayNumber.toString())
        row.setTextViewText(R.id.tv_weekday, item.weekdayShort.uppercase(Locale("tr")))
        row.setTextViewText(R.id.tv_weather_minmax, "${item.minTemp}°/${item.maxTemp}°C")
        row.setImageViewResource(R.id.iv_weather_icon, CalendarWidgetBinder.weatherIconRes(item.weatherCode))
        row.setTextViewText(R.id.tv_event_title, title)
        row.setTextViewText(R.id.tv_relative_day, item.relativeLabel)
        row.setTextColor(
            R.id.tv_event_title,
            if (item.eventTitle.isNullOrBlank()) Color.parseColor("#99FFFFFF") else Color.WHITE
        )
        return row
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = true
}
