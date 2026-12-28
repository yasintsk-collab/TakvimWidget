package com.ornek.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.padding
import androidx.glance.text.Text
import java.io.File

class MyWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Gizli klasör (.widget) yerine görünür klasör (widget_data)
        val widgetDir = File(context.filesDir, "widget_data")
        if (!widgetDir.exists()) {
            widgetDir.mkdirs()
        }
        val stateFile = File(widgetDir, "state.txt")
        val textContent = if (stateFile.exists()) {
            stateFile.readText()
        } else {
            "Widget hazır"
        }

        provideContent {
            WidgetContent(textContent)
        }
    }

    @Composable
    private fun WidgetContent(label: String) {
        Column(modifier = GlanceModifier.padding(12.dp)) {
            Text(text = label)
        }
    }
}
