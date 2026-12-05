package com.example.kilotakip

import android.content.Context
import androidx.work.*
import com.example.kilotakip.data.HealthConnectImporter
import java.util.concurrent.TimeUnit

class ImportWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        runCatching { HealthConnectImporter(applicationContext).import() }
        onDataChanged(applicationContext)
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<ImportWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("hc-import", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
