package com.suyziss.appstime

import android.app.AppOpsManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AppUsage(
    val packageName: String,
    val appName: String,
    val duration: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppsTimeApp() }
    }

    override fun onResume() {
        super.onResume()
        // Usage access is checked again when the screen resumes.
    }
}

@androidx.compose.runtime.Composable
private fun AppsTimeApp() {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF101014) else Color(0xFFF7F5FC)
    val surface = if (dark) Color(0xFF1B1A22) else Color.White
    val primary = Color(0xFF8060D8)
    var hasAccess by remember { mutableStateOf(hasUsageAccess(context)) }
    var usage by remember { mutableStateOf(emptyList<AppUsage>()) }

    fun refresh() {
        hasAccess = hasUsageAccess(context)
        usage = if (hasAccess) loadTodayUsage(context) else emptyList()
    }

    LaunchedEffect(Unit) { refresh() }

    MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = primary) else lightColorScheme(primary = primary)) {
        Surface(modifier = Modifier.fillMaxSize(), color = background) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Apps Time", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                            Text(
                                SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                        Text("◷", color = primary, fontSize = 30.sp)
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.linearGradient(listOf(Color(0xFF9878EB), Color(0xFF6546C4))))
                                .padding(22.dp)
                        ) {
                            Column {
                                Text("ЭКРАННОЕ ВРЕМЯ СЕГОДНЯ", color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (hasAccess) formatDuration(usage.sumOf { it.duration }) else "—",
                                    color = Color.White,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (hasAccess) "Суммарное использование приложений" else "Разрешите доступ для просмотра статистики",
                                    color = Color.White.copy(alpha = 0.86f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Приложения", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(if (hasAccess) "${usage.size} приложений" else "Нет доступа", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }

                if (!hasAccess) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = surface),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Нужен специальный доступ", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                Text(
                                    "Android не передаёт статистику приложений без разрешения. Откройте настройки и включите доступ для Apps Time.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                                Button(
                                    onClick = {
                                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = primary)
                                ) {
                                    Text("Открыть настройки")
                                }
                            }
                        }
                    }
                } else if (usage.isEmpty()) {
                    item {
                        Text("Сегодня пока нет данных об использовании.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    }
                } else {
                    items(usage, key = { it.packageName }) { app ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = surface),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFFEDE6FF), RoundedCornerShape(14.dp))
                                        .padding(12.dp)
                                ) {
                                    Text(app.appName.take(1).uppercase(), color = Color(0xFF6546C4), fontWeight = FontWeight.Bold)
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(app.appName, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Text(app.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                }
                                Text(formatDuration(app.duration), fontWeight = FontWeight.SemiBold, color = primary, fontSize = 13.sp)
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { refresh() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = primary)
                    ) { Text("Обновить статистику") }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

private fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        android.os.Process.myUid(),
        context.packageName
    )
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun loadTodayUsage(context: Context): List<AppUsage> {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val start = calendar.timeInMillis
    val end = System.currentTimeMillis()
    val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val stats: List<UsageStats> = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
    return stats
        .filter { it.totalTimeInForeground > 0L && it.packageName != context.packageName }
        .groupBy { it.packageName }
        .mapNotNull { (packageName, entries) ->
            val duration = entries.sumOf { it.totalTimeInForeground }
            val label = runCatching {
                context.packageManager.getApplicationLabel(
                    context.packageManager.getApplicationInfo(packageName, 0)
                ).toString()
            }.getOrNull() ?: packageName.substringAfterLast('.')
            AppUsage(packageName, label, duration)
        }
        .sortedByDescending { it.duration }
}

private fun formatDuration(milliseconds: Long): String {
    val totalMinutes = milliseconds / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours} ч ${minutes} мин" else "${minutes} мин"
}
