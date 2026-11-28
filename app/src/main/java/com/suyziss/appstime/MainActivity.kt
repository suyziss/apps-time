package com.suyziss.appstime

import android.app.AppOpsManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val PREFS = "apps_time_preferences"
private const val THEME_KEY = "theme_mode"
private const val DYNAMIC_KEY = "dynamic_colors"

data class AppUsage(val packageName: String, val appName: String, val duration: Long)
data class DayUsage(val label: String, val duration: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppsTimeApp() }
    }
}

@Composable
private fun AppsTimeApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var themeMode by remember { mutableStateOf(prefs.getString(THEME_KEY, "system") ?: "system") }
    var dynamic by remember { mutableStateOf(prefs.getBoolean(DYNAMIC_KEY, true)) }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (themeMode) { "light" -> false; "dark" -> true; else -> systemDark }
    val primary = Color(0xFF8060D8)
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(context)
        dynamic && Build.VERSION.SDK_INT >= 31 && !dark -> dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = Color(0xFFB9A2FF),
            onPrimary = Color(0xFF24134D),
            secondary = Color(0xFFD0BCFF),
            background = Color(0xFF101014),
            surface = Color(0xFF1C1B22),
            surfaceVariant = Color(0xFF302D38),
            onSurface = Color(0xFFF4F0FA),
            onSurfaceVariant = Color(0xFFCAC4D4)
        )
        else -> lightColorScheme(primary = primary, background = Color(0xFFF7F5FC), surface = Color.White)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var hasAccess by remember { mutableStateOf(hasUsageAccess(context)) }
    var usage by remember { mutableStateOf(emptyList<AppUsage>()) }
    var search by remember { mutableStateOf("") }
    var sortByTime by remember { mutableStateOf(true) }
    var selectedApp by remember { mutableStateOf<AppUsage?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
    var goalMinutes by remember { mutableIntStateOf(prefs.getInt("daily_goal", 240)) }
    var weekly by remember { mutableStateOf(emptyList<DayUsage>()) }

    fun refresh() {
        hasAccess = hasUsageAccess(context)
        usage = if (hasAccess) loadTodayUsage(context) else emptyList()
        weekly = if (hasAccess) loadWeeklyUsage(context) else emptyList()
        refreshing = false
    }
    LaunchedEffect(Unit) { refresh() }

    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            containerColor = scheme.background,
            bottomBar = {
                NavigationBar(containerColor = scheme.surface, tonalElevation = 4.dp) {
                    NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.BarChart, null) }, label = { Text("Обзор") })
                    NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Apps, null) }, label = { Text("Приложения") })
                    NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Настройки") })
                }
            }
        ) { padding ->
            Crossfade(targetState = selectedTab, animationSpec = tween(280), label = "page") { page ->
                when (page) {
                    0 -> OverviewScreen(
                        usage, hasAccess, refreshing, onRefresh = { refreshing = true; refresh() },
                        onGrant = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                        onOpenApps = { selectedTab = 1 }, weekly = weekly, goalMinutes = goalMinutes, modifier = Modifier.padding(padding)
                    )
                    1 -> AppsScreen(
                        usage, hasAccess, search, { search = it }, sortByTime, { sortByTime = it },
                        onGrant = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                        onSelect = { selectedApp = it }, favorites = favorites,
                        onFavorite = { pkg -> favorites = if (pkg in favorites) favorites - pkg else favorites + pkg; prefs.edit().putStringSet("favorites", favorites).apply() },
                        modifier = Modifier.padding(padding)
                    )
                    else -> SettingsScreen(
                        themeMode, { themeMode = it; prefs.edit().putString(THEME_KEY, it).apply() },
                        dynamic, { dynamic = it; prefs.edit().putBoolean(DYNAMIC_KEY, it).apply() },
                        goalMinutes = goalMinutes, onGoal = { goalMinutes = it; prefs.edit().putInt("daily_goal", it).apply() },
                        modifier = Modifier.padding(padding)
                    )
                }
            }
        }
        selectedApp?.let { app ->
            AppDetailsDialog(app = app, onDismiss = { selectedApp = null })
        }
    }
}

@Composable
private fun PageHeader(title: String, subtitle: String? = null, action: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        action?.invoke()
    }
}

@Composable
private fun OverviewScreen(
    usage: List<AppUsage>, hasAccess: Boolean, refreshing: Boolean,
    onRefresh: () -> Unit, onGrant: () -> Unit, onOpenApps: () -> Unit,
    weekly: List<DayUsage>, goalMinutes: Int, modifier: Modifier = Modifier
) {
    val total = usage.sumOf { it.duration }
    val top = usage.take(5)
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item { PageHeader("Apps Time", SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())) }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    Modifier.background(Brush.linearGradient(listOf(Color(0xFF9C7CF0), Color(0xFF6244C2))))
                        .fillMaxWidth().padding(24.dp)
                ) {
                    Text("ЭКРАННОЕ ВРЕМЯ СЕГОДНЯ", color = Color.White.copy(alpha = .86f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(if (hasAccess) formatDuration(total) else "—", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (hasAccess) "Суммарное время в приложениях" else "Разрешите доступ к статистике", color = Color.White.copy(alpha = .9f), fontSize = 13.sp)
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MiniMetric("ПРИЛОЖЕНИЯ", usage.size.toString())
                        MiniMetric("ТОП-1", top.firstOrNull()?.appName ?: "—")
                    }
                }
            }
        }
        if (!hasAccess) {
            item { AccessCard(onGrant) }
        } else {
            item { WeeklyChart(weekly) }
            item { GoalCard(total, goalMinutes) }
            item { CategorySummary(usage) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Чаще всего сегодня", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    TextButton(onClick = onOpenApps) { Text("Все") }
                }
            }
            if (top.isEmpty()) item { EmptyState("Пока нет статистики за сегодня") }
            items(top, key = { it.packageName }) { app ->
                AppUsageRow(app, total, onClick = onOpenApps)
            }
            item {
                OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth(), enabled = !refreshing) {
                    Icon(Icons.Default.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (refreshing) "Обновление…" else "Обновить данные")
                }
            }
        }
    }
}

@Composable
private fun RowScope.MiniMetric(label: String, value: String) {
    Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .16f)).padding(horizontal = 12.dp, vertical = 9.dp).weight(1f)) {
        Text(label, color = Color.White.copy(alpha = .75f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun AppsScreen(
    usage: List<AppUsage>, hasAccess: Boolean, search: String, onSearch: (String) -> Unit,
    sortByTime: Boolean, onSort: (Boolean) -> Unit, onGrant: () -> Unit,
    onSelect: (AppUsage) -> Unit, favorites: Set<String>, onFavorite: (String) -> Unit, modifier: Modifier = Modifier
) {
    var favoritesOnly by remember { mutableStateOf(false) }
    val filtered = usage.filter { it.appName.contains(search, true) || it.packageName.contains(search, true) }
        .filter { !favoritesOnly || it.packageName in favorites }
        .let { if (sortByTime) it.sortedByDescending(AppUsage::duration) else it.sortedBy { a -> a.appName.lowercase() } }
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { PageHeader("Приложения", if (hasAccess) "${usage.size} приложений сегодня" else "Требуется разрешение") }
        if (!hasAccess) item { AccessCard(onGrant) }
        else {
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(value = search, onValueChange = onSearch, modifier = Modifier.weight(1f),
                        singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        decorationBox = { inner -> if (search.isEmpty()) Text("Поиск приложений", color = MaterialTheme.colorScheme.onSurfaceVariant); inner() })
                }
            }
            item {
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Избранное") }, leadingIcon = { Icon(Icons.Default.Favorite, null) })
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Сортировка", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    FilterChip(selected = sortByTime, onClick = { onSort(true) }, label = { Text("По времени") })
                    Spacer(Modifier.width(6.dp))
                    FilterChip(selected = !sortByTime, onClick = { onSort(false) }, label = { Text("По имени") })
                }
            }
            if (filtered.isEmpty()) item { EmptyState("Ничего не найдено") }
            items(filtered, key = { it.packageName }) { app ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AppUsageRow(app, usage.sumOf { it.duration }, onClick = { onSelect(app) })
                    TextButton(onClick = { onFavorite(app.packageName) }) {
                        Icon(if (app.packageName in favorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null)
                        Spacer(Modifier.width(6.dp)); Text(if (app.packageName in favorites) "Убрать из избранного" else "В избранное")
                    }
                }
            }
            item { ExportButton(usage) }
        }
    }
}

@Composable
private fun AppUsageRow(app: AppUsage, total: Long, onClick: () -> Unit) {
    val context = LocalContext.current
    val progress by animateFloatAsState(
        targetValue = if (total > 0) (app.duration.toFloat() / total).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(700), label = "usage-progress"
    )
    val icon = remember(app.packageName) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(app.packageName)
            val w = drawable.intrinsicWidth.coerceIn(1, 128)
            val h = drawable.intrinsicHeight.coerceIn(1, 128)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).animateContentSize(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    androidx.compose.foundation.Image(icon, contentDescription = app.appName, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)))
                } else {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        Text(app.appName.take(1).uppercase(), color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(app.appName, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    Text(app.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
                }
                Text(formatDuration(app.duration), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(13.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFB49AFF), MaterialTheme.colorScheme.primary))))
            }
        }
    }
}


@Composable
private fun ExportButton(usage: List<AppUsage>) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        val csv = buildString {
            appendLine("App,Package,DurationMinutes")
            usage.forEach { app ->
                val safeName = app.appName.replace(",", " ")
                appendLine(safeName + "," + app.packageName + "," + (app.duration / 60000))
            }
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Apps Time statistics")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        context.startActivity(Intent.createChooser(send, "Export CSV"))
    }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.FileDownload, null)
        Spacer(Modifier.width(8.dp))
        Text("Экспортировать CSV")
    }
}

@Composable
private fun SettingsScreen(
    themeMode: String, onTheme: (String) -> Unit, dynamic: Boolean, onDynamic: (Boolean) -> Unit,
    goalMinutes: Int, onGoal: (Int) -> Unit, modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(22.dp))
        PageHeader("Настройки", "Персонализация Apps Time")
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Внешний вид", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
                Text("Тема приложения", color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("system" to "Система", "light" to "Светлая", "dark" to "Тёмная").forEachIndexed { index, pair ->
                        SegmentedButton(selected = themeMode == pair.first, onClick = { onTheme(pair.first) }, shape = SegmentedButtonDefaults.itemShape(index, 3)) {
                            Text(pair.second, fontSize = 11.sp)
                        }
                    }
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Material You", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Цвета из обоев устройства (Android 12+)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Switch(checked = dynamic, onCheckedChange = onDynamic, enabled = Build.VERSION.SDK_INT >= 31)
                }
                if (Build.VERSION.SDK_INT < 31) Text("Динамические цвета доступны на Android 12 и новее.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Дневная цель", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text((goalMinutes / 60).toString() + " ч " + (goalMinutes % 60) + " мин", color = MaterialTheme.colorScheme.primary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Slider(value = goalMinutes.toFloat(), onValueChange = { onGoal(it.toInt()) }, valueRange = 30f..720f, steps = 22)
                Text("Цель хранится на устройстве.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("О приложении", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("Apps Time · 1.1.0", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Статистика использования берётся из системной службы Android Usage Access.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun AccessCard(onGrant: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Нужен доступ к статистике", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text("Android требует отдельное разрешение, чтобы Apps Time мог показывать время использования приложений.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onGrant) { Text("Открыть настройки") }
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AppDetailsDialog(app: AppUsage, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.appName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatDuration(app.duration), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Использование сегодня", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(app.packageName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}


@Composable
private fun WeeklyChart(days: List<DayUsage>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Последние 7 дней", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            if (days.isEmpty()) Text("История появится, когда Android предоставит дневные записи.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            else {
                val max = (days.maxOfOrNull { it.duration } ?: 1L).coerceAtLeast(1L)
                Row(Modifier.fillMaxWidth().height(116.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    days.forEach { day ->
                        val fraction = (day.duration.toFloat() / max).coerceIn(0f, 1f)
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text(if (day.duration > 0) formatDuration(day.duration).take(5) else "—", fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth().fillMaxHeight(fraction).heightIn(min = if (day.duration > 0) 5.dp else 0.dp).clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp)).background(Brush.verticalGradient(listOf(Color(0xFFB49AFF), MaterialTheme.colorScheme.primary))))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(day.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalCard(total: Long, goalMinutes: Int) {
    val progress = (total.toFloat() / (goalMinutes * 60_000f)).coerceIn(0f, 1f)
    val animated by animateFloatAsState(progress, tween(900), label = "goal-progress")
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Дневная цель", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text("\${(progress * 100).toInt()}%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth(animated).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFB49AFF), MaterialTheme.colorScheme.primary))))
            }
            Text("\${formatDuration(total)} из \${goalMinutes / 60} ч \${goalMinutes % 60} мин", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

@Composable
private fun CategorySummary(usage: List<AppUsage>) {
    val groups = usage.groupBy { categoryFor(it) }.mapValues { entry -> entry.value.sumOf { it.duration } }.toList().sortedByDescending { it.second }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Категории", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            if (groups.isEmpty()) Text("Нет данных для распределения.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            groups.forEach { (name, duration) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Text(formatDuration(duration), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("Категории определяются приблизительно по названию приложения.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}

private fun categoryFor(app: AppUsage): String {
    val value = (app.appName + " " + app.packageName).lowercase()
    return when {
        listOf("game", "игр", "roblox", "minecraft", "pubg", "supercell", "clash").any { it in value } -> "Игры"
        listOf("youtube", "tiktok", "video", "netflix", "media", "кино").any { it in value } -> "Видео и медиа"
        listOf("telegram", "whatsapp", "messenger", "discord", "чат", "message").any { it in value } -> "Общение"
        listOf("instagram", "facebook", "vk", "social", "snapchat", "reddit").any { it in value } -> "Социальные сети"
        listOf("chrome", "browser", "firefox", "opera", "web").any { it in value } -> "Браузеры"
        else -> "Другие"
    }
}

private fun loadWeeklyUsage(context: Context): List<DayUsage> {
    val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val end = System.currentTimeMillis()
    val startCalendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -6)
    }
    val raw = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startCalendar.timeInMillis, end)
        .filter { it.totalTimeInForeground > 0L && it.packageName != context.packageName }
    val byDay = raw.groupBy {
        Calendar.getInstance().apply { timeInMillis = it.firstTimeStamp }.get(Calendar.DAY_OF_YEAR)
    }.mapValues { (_, entries) -> entries.sumOf { it.totalTimeInForeground } }
    return (0..6).map { offset ->
        val day = (startCalendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
        DayUsage(SimpleDateFormat("EE", Locale.getDefault()).format(day.time), byDay[day.get(Calendar.DAY_OF_YEAR)] ?: 0L)
    }
}

private fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    return appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
}

private fun loadTodayUsage(context: Context): List<AppUsage> {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val stats: List<UsageStats> = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, calendar.timeInMillis, System.currentTimeMillis())
    return stats.filter { it.totalTimeInForeground > 0L && it.packageName != context.packageName }
        .groupBy { it.packageName }
        .map { (pkg, entries) ->
            val label = runCatching {
                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg.substringAfterLast('.'))
            AppUsage(pkg, label, entries.sumOf { it.totalTimeInForeground })
        }.sortedByDescending { it.duration }
}

private fun formatDuration(milliseconds: Long): String {
    val minutes = milliseconds / 60_000
    val hours = minutes / 60
    val remainder = minutes % 60
    return if (hours > 0) "${hours} ч ${remainder} мин" else "${remainder} мин"
}
