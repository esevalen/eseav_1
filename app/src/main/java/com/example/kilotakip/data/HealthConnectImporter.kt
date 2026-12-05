package com.example.kilotakip.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.reflect.KClass

class HealthConnectImporter(private val context: Context) {

    companion object {
        val READ_WEIGHT = HealthPermission.getReadPermission(WeightRecord::class)
        val READ_NUTRITION = HealthPermission.getReadPermission(NutritionRecord::class)
        val READ_HYDRATION = HealthPermission.getReadPermission(HydrationRecord::class)
        val PERMISSIONS = setOf(
            READ_WEIGHT, READ_NUTRITION, READ_HYDRATION,
            HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND,
            HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
        )
    }

    fun isAvailable() =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    private suspend fun <T : Record> readAll(
        client: HealthConnectClient, type: KClass<T>, start: Instant, end: Instant
    ): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val resp = client.readRecords(
                ReadRecordsRequest(type, TimeRangeFilter.between(start, end), pageToken = token)
            )
            out += resp.records
            token = resp.pageToken
        } while (token != null)
        return out
    }

    /** Okunan kayıt sayısı; -1 = Health Connect yok, -2 = hiçbir izin yok. */
    suspend fun import(): Int {
        if (!isAvailable()) return -1
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        if (READ_WEIGHT !in granted && READ_NUTRITION !in granted && READ_HYDRATION !in granted) return -2

        val now = Instant.now()
        var count = 0

        if (READ_WEIGHT in granted) {
            val rows = readAll(client, WeightRecord::class, now.minus(90, ChronoUnit.DAYS), now).map {
                WeightEntry(
                    it.metadata.id, it.time.toEpochMilli(),
                    it.weight.inKilograms, it.metadata.dataOrigin.packageName
                )
            }
            AppDb.get(context).weightDao().upsert(rows)
            count += rows.size
        }

        val dayStart = todayStart()
        val dayStartInstant = Instant.ofEpochMilli(dayStart)
        val intake = mutableListOf<IntakeEntry>()

        if (READ_NUTRITION in granted) {
            readAll(client, NutritionRecord::class, dayStartInstant, now).forEach {
                intake += IntakeEntry(
                    id = "n-" + it.metadata.id,
                    timeMillis = it.startTime.toEpochMilli(),
                    kcal = it.energy?.inKilocalories ?: 0.0,
                    proteinG = it.protein?.inGrams ?: 0.0,
                    source = it.metadata.dataOrigin.packageName
                )
            }
        }
        if (READ_HYDRATION in granted) {
            readAll(client, HydrationRecord::class, dayStartInstant, now).forEach {
                intake += IntakeEntry(
                    id = "h-" + it.metadata.id,
                    timeMillis = it.startTime.toEpochMilli(),
                    waterMl = it.volume.inMilliliters,
                    source = it.metadata.dataOrigin.packageName
                )
            }
        }
        AppDb.get(context).intakeDao().replaceImported(dayStart, intake)
        return count + intake.size
    }
}
