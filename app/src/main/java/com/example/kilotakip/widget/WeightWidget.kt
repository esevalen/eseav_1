package com.example.kilotakip.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.kilotakip.MainActivity
import com.example.kilotakip.data.AppDb

class WeightWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = AppDb.get(context)
        val latest = db.weightDao().latest()
        val next = db.milestoneDao().next()

        val weightText = latest?.let { "%.1f kg".format(it.kg) } ?: "—"
        val remaining = when {
            latest == null -> "Veri bekleniyor"
            next == null -> "Hedef ekle"
            else -> "Hedefe %.1f kg".format(maxOf(0.0, latest.kg - next.targetKg))
        }
        val reward = next?.let { "Ödül: ${it.reward}" }

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.widgetBackground)
                        .padding(12.dp)
                        .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Güncel kilo",
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp)
                    )
                    Text(
                        weightText,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        remaining,
                        style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 14.sp)
                    )
                    if (reward != null) {
                        Text(
                            reward,
                            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp),
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

class WeightWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeightWidget()
}
