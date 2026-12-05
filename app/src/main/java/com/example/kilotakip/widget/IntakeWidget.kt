package com.example.kilotakip.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.kilotakip.MainActivity
import com.example.kilotakip.data.AppDb
import com.example.kilotakip.data.Goals
import com.example.kilotakip.data.todayStart

suspend fun refreshWidgets(ctx: Context) {
    WeightWidget().updateAll(ctx)
    IntakeWidget().updateAll(ctx)
}

class IntakeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val t = AppDb.get(context).intakeDao().totals(todayStart())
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
                        "Bugün",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.padding(bottom = 4.dp)
                    )
                    Metric("Kalori", "%.0f / %.0f kcal".format(t.kcal, Goals.KCAL), t.kcal / Goals.KCAL)
                    Metric("Protein", "%.0f / %.0f g".format(t.proteinG, Goals.PROTEIN_G), t.proteinG / Goals.PROTEIN_G)
                    Metric(
                        "Su", "%.2f / %.0f L".format(t.waterMl / 1000, Goals.WATER_ML / 1000),
                        t.waterMl / Goals.WATER_ML
                    )
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, text: String, fraction: Double) {
    Column(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            "$label  $text",
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp)
        )
        LinearProgressIndicator(
            progress = fraction.toFloat().coerceIn(0f, 1f),
            modifier = GlanceModifier.fillMaxWidth(),
            color = GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.secondaryContainer
        )
    }
}

class IntakeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = IntakeWidget()
}
