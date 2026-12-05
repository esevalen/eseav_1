package com.example.kilotakip.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

/** Günlük hedefler. İleride ayarlardan değiştirilebilir hale getirilebilir. */
object Goals {
    const val KCAL = 2500.0
    const val PROTEIN_G = 150.0
    const val WATER_ML = 4000.0
}

fun todayStart(): Long =
    LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

@Entity(tableName = "weight")
data class WeightEntry(
    @PrimaryKey val id: String,
    val timeMillis: Long,
    val kg: Double,
    val source: String
)

@Entity(tableName = "intake")
data class IntakeEntry(
    @PrimaryKey val id: String,
    val timeMillis: Long,
    val kcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val waterMl: Double = 0.0,
    val source: String
)

data class DayTotals(val kcal: Double, val proteinG: Double, val waterMl: Double)

@Dao
interface WeightDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rows: List<WeightEntry>)

    @Query("SELECT * FROM weight ORDER BY timeMillis DESC LIMIT 1")
    suspend fun latest(): WeightEntry?

    @Query("SELECT * FROM weight ORDER BY timeMillis DESC LIMIT 30")
    fun observe(): Flow<List<WeightEntry>>
}

@Dao
abstract class IntakeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(rows: List<IntakeEntry>)

    @Query("DELETE FROM intake WHERE timeMillis >= :from")
    abstract suspend fun deleteImported(from: Long)

    @Transaction
    open suspend fun replaceImported(from: Long, rows: List<IntakeEntry>) {
        deleteImported(from)
        upsert(rows)
    }

    @Query(
        "SELECT COALESCE(SUM(kcal),0.0) AS kcal, COALESCE(SUM(proteinG),0.0) AS proteinG, " +
            "COALESCE(SUM(waterMl),0.0) AS waterMl FROM intake WHERE timeMillis >= :from"
    )
    abstract suspend fun totals(from: Long): DayTotals

    @Query(
        "SELECT COALESCE(SUM(kcal),0.0) AS kcal, COALESCE(SUM(proteinG),0.0) AS proteinG, " +
            "COALESCE(SUM(waterMl),0.0) AS waterMl FROM intake WHERE timeMillis >= :from"
    )
    abstract fun observeTotals(from: Long): Flow<DayTotals>
}

@Entity(tableName = "milestone")
data class Milestone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetKg: Double,
    val reward: String,
    val achievedAt: Long? = null
)

@Dao
interface MilestoneDao {
    @Insert
    suspend fun insert(m: Milestone): Long

    @Query("DELETE FROM milestone WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM milestone ORDER BY targetKg DESC")
    fun observeAll(): Flow<List<Milestone>>

    @Query("SELECT * FROM milestone WHERE achievedAt IS NULL")
    suspend fun pending(): List<Milestone>

    @Query("SELECT * FROM milestone WHERE achievedAt IS NULL ORDER BY targetKg DESC LIMIT 1")
    suspend fun next(): Milestone?

    @Query("UPDATE milestone SET achievedAt = :t WHERE id = :id")
    suspend fun markAchieved(id: Long, t: Long)
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `milestone` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`targetKg` REAL NOT NULL, `reward` TEXT NOT NULL, `achievedAt` INTEGER)"
        )
    }
}

@Database(entities = [WeightEntry::class, IntakeEntry::class, Milestone::class], version = 3, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun weightDao(): WeightDao
    abstract fun intakeDao(): IntakeDao
    abstract fun milestoneDao(): MilestoneDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "kilo.db")
                .addMigrations(MIGRATION_2_3)
                .fallbackToDestructiveMigration()
                .build().also { inst = it }
        }
    }
}

object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    fun goal(ctx: Context): Float? = sp(ctx).getFloat("goal", -1f).takeIf { it > 0 }
    fun setGoal(ctx: Context, kg: Float) = sp(ctx).edit().putFloat("goal", kg).apply()
}
