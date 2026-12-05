package com.example.kilotakip

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.example.kilotakip.data.*
import com.example.kilotakip.widget.refreshWidgets
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {

    private var onPermissionResult: () -> Unit = {}

    private val requestPermissions = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { onPermissionResult() }

    private val requestNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ImportWorker.schedule(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { MaterialTheme { Screen() } }
    }

    @Composable
    private fun Progress(label: String, value: Double, goal: Double, text: String) {
        Column {
            Text("$label: $text")
            LinearProgressIndicator(
                progress = { (value / goal).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    @Composable
    private fun Screen() {
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        val importer = remember { HealthConnectImporter(ctx) }
        val db = remember { AppDb.get(ctx) }
        val weights by db.weightDao().observe().collectAsState(initial = emptyList())
        val milestones by db.milestoneDao().observeAll().collectAsState(initial = emptyList())
        val today by db.intakeDao().observeTotals(todayStart())
            .collectAsState(initial = DayTotals(0.0, 0.0, 0.0))

        var manual by remember { mutableStateOf("") }
        var newTarget by remember { mutableStateOf("") }
        var newReward by remember { mutableStateOf("") }
        var formError by remember { mutableStateOf("") }
        var status by remember { mutableStateOf("") }

        suspend fun runImport() {
            status = when (val n = importer.import()) {
                -1 -> "Health Connect bulunamadı veya güncellenmesi gerekiyor."
                -2 -> "Health Connect izni verilmedi."
                else -> "$n kayıt okundu."
            }
            onDataChanged(ctx)
        }

        val dayFmt = DateFormat.getDateInstance(DateFormat.MEDIUM)
        val dateTimeFmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        val latestKg = weights.firstOrNull()?.kg

        Column(
            Modifier.systemBarsPadding().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Kilo Takip", style = MaterialTheme.typography.headlineSmall)

            Text("Bugün (Samsung Health)", style = MaterialTheme.typography.titleMedium)
            Progress("Kalori", today.kcal, Goals.KCAL, "%.0f / %.0f kcal".format(today.kcal, Goals.KCAL))
            Progress("Protein", today.proteinG, Goals.PROTEIN_G, "%.0f / %.0f g".format(today.proteinG, Goals.PROTEIN_G))
            Progress(
                "Su", today.waterMl, Goals.WATER_ML,
                "%.2f / %.0f L".format(today.waterMl / 1000, Goals.WATER_ML / 1000)
            )

            HorizontalDivider()

            Text("Kilo hedeflerim ve ödüllerim", style = MaterialTheme.typography.titleMedium)
            if (milestones.isEmpty()) Text("Henüz hedef yok. Aşağıdan ekleyin.")
            milestones.forEach { m ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("%.1f kg → %s".format(m.targetKg, m.reward), style = MaterialTheme.typography.titleSmall)
                        val done = m.achievedAt
                        Text(
                            when {
                                done != null -> "✅ Kazanıldı: " + dayFmt.format(Date(done))
                                latestKg != null -> "Kalan: %.1f kg".format(maxOf(0.0, latestKg - m.targetKg))
                                else -> "Henüz kilo verisi yok"
                            }
                        )
                        TextButton(onClick = {
                            scope.launch { db.milestoneDao().delete(m.id); refreshWidgets(ctx) }
                        }) { Text("Sil") }
                    }
                }
            }
            OutlinedTextField(
                value = newTarget, onValueChange = { newTarget = it; formError = "" },
                label = { Text("Hedef kilo (kg)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = newReward, onValueChange = { newReward = it; formError = "" },
                label = { Text("Ödülüm (ör. yeni spor ayakkabısı)") },
                modifier = Modifier.fillMaxWidth()
            )
            if (formError.isNotEmpty()) Text(formError, color = MaterialTheme.colorScheme.error)
            Button(onClick = {
                val kg = newTarget.replace(',', '.').toDoubleOrNull()
                when {
                    kg == null || kg <= 0 -> formError = "Geçerli bir hedef kilo girin."
                    newReward.isBlank() -> formError = "Ödülünüzü yazın."
                    else -> scope.launch {
                        db.milestoneDao().insert(Milestone(targetKg = kg, reward = newReward.trim()))
                        newTarget = ""; newReward = ""
                        onDataChanged(ctx)
                    }
                }
            }) { Text("Hedef ekle") }

            HorizontalDivider()

            Button(onClick = {
                if (!importer.isAvailable()) {
                    status = "Health Connect bulunamadı veya güncellenmesi gerekiyor."
                } else {
                    onPermissionResult = { scope.launch { runImport() } }
                    requestPermissions.launch(HealthConnectImporter.PERMISSIONS)
                }
            }) { Text("Health Connect izni ver") }
            OutlinedButton(onClick = { scope.launch { runImport() } }) { Text("Şimdi içe aktar") }
            if (status.isNotEmpty()) Text(status)

            OutlinedTextField(
                value = manual, onValueChange = { manual = it },
                label = { Text("Bugünkü kilo (manuel)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = {
                manual.replace(',', '.').toDoubleOrNull()?.let { kg ->
                    val now = System.currentTimeMillis()
                    scope.launch {
                        db.weightDao().upsert(listOf(WeightEntry("manual-$now", now, kg, "manual")))
                        onDataChanged(ctx)
                        manual = ""
                    }
                }
            }) { Text("Ekle") }

            weights.forEach {
                Text("%.1f kg · %s · %s".format(it.kg, dateTimeFmt.format(Date(it.timeMillis)), it.source))
            }
        }
    }
}
