package com.example.kilotakip

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.kilotakip.data.AppDb
import com.example.kilotakip.data.Milestone
import com.example.kilotakip.widget.refreshWidgets

/**
 * Veri değiştikten sonra çağrılır (içe aktarma, manuel kilo, yeni hedef).
 * En son kilo hedefin altına/eşitine indiyse hedefi "kazanıldı" işaretler ve bildirim gönderir.
 * Varsayım: kilo verme programı, yani kilo <= hedef olunca ulaşılmış sayılır.
 */
suspend fun onDataChanged(ctx: Context) {
    val db = AppDb.get(ctx)
    val latest = db.weightDao().latest()
    if (latest != null) {
        db.milestoneDao().pending().filter { latest.kg <= it.targetKg }.forEach { m ->
            db.milestoneDao().markAchieved(m.id, latest.timeMillis)
            Notifier.reward(ctx, m)
        }
    }
    refreshWidgets(ctx)
}

object Notifier {
    private const val CHANNEL = "rewards"

    fun reward(ctx: Context, m: Milestone) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Ödüller", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val pi = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.star_on)
            .setContentTitle("Hedefe ulaştın! 🎉")
            .setContentText("%.1f kg hedefi tamam. Ödülün: %s".format(m.targetKg, m.reward))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(1000 + m.id.toInt(), n)
    }
}
