package com.alin4k.iptv

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

data class AppUiPrefs(
    val brandTitle: String = "ALIN4K",
    val use24HourFormat: Boolean = true,
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showFilmsRow: Boolean = true,
    val showSeriesRow: Boolean = true,
    val textColorPreset: Int = 0
)

private fun loadUiPrefs(context: Context): AppUiPrefs {
    val sp = context.getSharedPreferences("alin4k_ui_prefs", Context.MODE_PRIVATE)
    return AppUiPrefs(
        brandTitle = sp.getString("brand_title", "ALIN4K") ?: "ALIN4K",
        use24HourFormat = sp.getBoolean("use_24h", true),
        showClock = sp.getBoolean("show_clock", true),
        showDate = sp.getBoolean("show_date", true),
        showFilmsRow = sp.getBoolean("show_films_row", true),
        showSeriesRow = sp.getBoolean("show_series_row", true),
        textColorPreset = sp.getInt("text_color_preset", 0)
    )
}

private fun saveUiPrefs(context: Context, prefs: AppUiPrefs) {
    val sp = context.getSharedPreferences("alin4k_ui_prefs", Context.MODE_PRIVATE)
    sp.edit()
        .putString("brand_title", prefs.brandTitle.trim().ifBlank { "ALIN4K" })
        .putBoolean("use_24h", prefs.use24HourFormat)
        .putBoolean("show_clock", prefs.showClock)
        .putBoolean("show_date", prefs.showDate)
        .putBoolean("show_films_row", prefs.showFilmsRow)
        .putBoolean("show_series_row", prefs.showSeriesRow)
        .putInt("text_color_preset", prefs.textColorPreset)
        .apply()
}

private data class TextPalette(
    val name: String,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val fieldText: Color,
    val fieldLabel: Color,
    val fieldBorder: Color,
    val fieldBg: Color
)

private val textPalettes = listOf(
    TextPalette(
        name = "سماوي واضح",
        primary = Color(0xFFFFFFFF),
        secondary = Color(0xFFE2F1F8),
        accent = Color(0xFF00E5FF),
        fieldText = Color(0xFFFFFFFF),
        fieldLabel = Color(0xFF80DEEA),
        fieldBorder = Color(0xFF00E5FF),
        fieldBg = Color(0xFF162236)
    ),
    TextPalette(
        name = "أبيض ناصع",
        primary = Color(0xFFFFFFFF),
        secondary = Color(0xFFF5F5F5),
        accent = Color(0xFFFFD740),
        fieldText = Color(0xFFFFFFFF),
        fieldLabel = Color(0xFFFFE082),
        fieldBorder = Color(0xFFFFD740),
        fieldBg = Color(0xFF1A1E29)
    ),
    TextPalette(
        name = "زمردي مضيء",
        primary = Color(0xFFFFFFFF),
        secondary = Color(0xFFD8F3DC),
        accent = Color(0xFF69F0AE),
        fieldText = Color(0xFFFFFFFF),
        fieldLabel = Color(0xFFA5D6A7),
        fieldBorder = Color(0xFF69F0AE),
        fieldBg = Color(0xFF122620)
    ),
    TextPalette(
        name = "وردي نيون",
        primary = Color(0xFFFFFFFF),
        secondary = Color(0xFFFCE4EC),
        accent = Color(0xFFFF80AB),
        fieldText = Color(0xFFFFFFFF),
        fieldLabel = Color(0xFFF48FB1),
        fieldBorder = Color(0xFFFF80AB),
        fieldBg = Color(0xFF241529)
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = SubscriptionManager(this)
        setContent {
            Alin4kApp(manager)
        }
    }
}

@Composable
fun Alin4kApp(manager: SubscriptionManager) {
    val context = LocalContext.current
    val uiPrefs = remember { mutableStateOf(loadUiPrefs(context)) }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(2200)
        showSplash = false
    }

    if (showSplash) {
        SplashScreen(brandTitle = uiPrefs.value.brandTitle)
    } else {
        HomeScreen(
            manager = manager,
            uiPrefs = uiPrefs.value,
            onUpdateUiPrefs = { updated ->
                saveUiPrefs(context, updated)
                uiPrefs.value = updated
            }
        )
    }
}

@Composable
fun BrandLogo(
    brandTitle: String,
    accentColor: Color,
    primaryColor: Color,
    fontSizeSp: Int,
    iconSizeDp: Int
) {
    val clean = brandTitle.trim().ifBlank { "ALIN4K" }
    val has4K = clean.endsWith("4K", ignoreCase = true) && clean.length > 2
    val prefix = if (has4K) clean.dropLast(2) else clean
    val suffix = if (has4K) clean.takeLast(2) else ""

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = prefix,
            color = primaryColor,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (suffix.isNotEmpty()) {
            Text(
                text = suffix,
                color = accentColor,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Default.Tv,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(iconSizeDp.dp)
        )
    }
}

@Composable
fun SplashScreen(brandTitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0A2A43), Color(0xFF040B14))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        BrandLogo(
            brandTitle = brandTitle,
            accentColor = Color(0xFF00E5FF),
            primaryColor = Color.White,
            fontSizeSp = 48,
            iconSizeDp = 46
        )
    }
}

@Composable
fun HomeScreen(
    manager: SubscriptionManager,
    uiPrefs: AppUiPrefs,
    onUpdateUiPrefs: (AppUiPrefs) -> Unit
) {
    val context = LocalContext.current
    val palette = textPalettes[uiPrefs.textColorPreset % textPalettes.size]
    var subscription by remember { mutableStateOf(manager.getSubscription()) }
    var themeIndex by remember { mutableStateOf(manager.getThemeIndex()) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedMenu by remember { mutableStateOf<String?>(null) }
    var playingItem by remember { mutableStateOf<MediaItem?>(null) }
    var liveList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var filmsList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var seriesList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(subscription) {
        subscription?.let { sub ->
            val (live, films, series) = manager.fetchContent(sub)
            liveList = live
            filmsList = films
            seriesList = series
        }
    }
    LaunchedEffect(uiPrefs.use24HourFormat) {
        val timeFmt = SimpleDateFormat(if (uiPrefs.use24HourFormat) "HH:mm" else "hh:mm a", Locale.getDefault())
        val dateFmt = SimpleDateFormat("dd MMM", Locale.FRENCH)
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            delay(1000)
        }
    }

    val accent = Color(0xFFFFC83D)
    val navy = Color(0xFF0B1A31)
    val panel = Color(0xFF102544)
    val categories = listOf(
        Triple("القنوات المباشرة", "TV LIVE", Icons.Default.LiveTv),
        Triple("الأفلام", "FILMS", Icons.Default.Movie),
        Triple("المسلسلات", "SÉRIES", Icons.Default.Tv),
        Triple("الرياضة", "SPORT", Icons.Default.SportsSoccer),
        Triple("الأطفال", "KIDS", Icons.Default.ChildCare),
        Triple("الراديو", "RADIO", Icons.Default.Radio)
    )
    val quickActions = listOf(
        Triple("إدارة الاشتراكات", "SUBSCRIPTIONS", Icons.Default.PlaylistAdd),
        Triple("نقل الاشتراك", "QR • PIN", Icons.Default.QrCode2),
        Triple("الإعدادات", "SETTINGS", Icons.Default.Settings),
        Triple("حول التطبيق", "ABOUT", Icons.Default.Info)
    )
    val featured = filmsList.firstOrNull() ?: seriesList.firstOrNull() ?: liveList.firstOrNull()

    if (playingItem != null) {
        PlayerScreen(item = playingItem!!, onClose = { playingItem = null })
        return
    }

    Box(
        modifier = Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF07111F), Color(0xFF03070D))))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Brand header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(accent, Color(0xFF1457A5))))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = Color.White, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        BrandLogo(uiPrefs.brandTitle, accent, Color.White, 27, 0)
                        Text("ULTRA HD  •  IPTV", color = Color(0xFFAAB8CC), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        if (uiPrefs.showDate) Text(dateText, color = Color(0xFFB7C4D8), fontSize = 11.sp)
                        if (uiPrefs.showClock) Text(timeText, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(14.dp))
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier.size(44.dp).background(navy, CircleShape)
                            .border(2.dp, accent, CircleShape)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = accent)
                    }
                }
            }

            // Six geometric category cards
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(categories) { item ->
                    val (arabic, key, icon) = item
                    Column(
                        modifier = Modifier.width(142.dp).height(132.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF17365E), Color(0xFF081326))))
                            .border(1.5.dp, accent.copy(alpha = 0.62f), RoundedCornerShape(22.dp))
                            .clickable { selectedMenu = key }
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.size(54.dp).background(accent.copy(alpha = 0.12f), CircleShape)
                                .border(1.5.dp, accent.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = arabic, tint = accent, modifier = Modifier.size(27.dp))
                        }
                        Spacer(Modifier.height(9.dp))
                        Text(arabic, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(key, color = Color(0xFFB7C5D8), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Featured content and utility cards
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    modifier = Modifier.weight(2.25f).fillMaxHeight()
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF030B1B), Color(0xFF142B4D), Color(0xFF071326))))
                        .border(2.dp, accent, RoundedCornerShape(28.dp))
                        .padding(22.dp)
                ) {
                    if (featured?.iconUrl?.isNotBlank() == true) {
                        AsyncImage(
                            model = featured.iconUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxHeight().fillMaxWidth(0.48f).align(Alignment.CenterEnd)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xFF030B1B), Color(0xDD030B1B), Color.Transparent))))
                    }
                    Column(
                        modifier = Modifier.fillMaxHeight().fillMaxWidth(0.68f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("عالم الترفيه بين يديك", color = accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            featured?.title ?: "استمتع بمحتوى ALIN4K",
                            color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (subscription == null) "أضف اشتراكك للبدء بمشاهدة المحتوى"
                            else "قنوات مباشرة وأفلام ومسلسلات بجودة عالية",
                            color = Color(0xFFB8C5D8), fontSize = 12.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                val item = liveList.firstOrNull() ?: filmsList.firstOrNull() ?: seriesList.firstOrNull()
                                if (item != null) playingItem = item else showSettings = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF07111F))
                            Spacer(Modifier.width(5.dp))
                            Text("شاهد الآن", color = Color(0xFF07111F), fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(
                        modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape)
                            .background(Color(0xFF071326).copy(alpha = 0.9f))
                            .border(1.dp, accent, CircleShape).padding(horizontal = 13.dp, vertical = 8.dp)
                    ) {
                        Text("★  ALIN4K PREMIUM", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Column(
                    modifier = Modifier.weight(0.82f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    quickActions.forEach { action ->
                        val (title, key, icon) = action
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFF122744), Color(0xFF081426))))
                                .border(1.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(18.dp))
                                .clickable {
                                    when (key) {
                                        "SETTINGS", "SUBSCRIPTIONS", "QR • PIN" -> showSettings = true
                                        else -> Toast.makeText(context, "ALIN4K", Toast.LENGTH_SHORT).show()
                                    }
                                }.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(42.dp).background(accent.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp)) }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(key, color = Color(0xFF9FB0C7), fontSize = 9.sp)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = accent)
                        }
                    }
                }
            }

            // Shortcut strip
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("M3U • XTREAM", Icons.Default.PlaylistPlay, "SETTINGS"),
                    Triple("QR • PIN", Icons.Default.QrCode2, "SETTINGS"),
                    Triple("REMOTE TV", Icons.Default.SettingsRemote, "SETTINGS"),
                    Triple("HD PLAYER", Icons.Default.PlayCircle, "PLAYER")
                ).forEach { shortcut ->
                    val (label, icon, action) = shortcut
                    Row(
                        modifier = Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(13.dp))
                            .background(Color(0xFF0C1C32)).border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(13.dp))
                            .clickable {
                                if (action == "PLAYER") {
                                    (liveList.firstOrNull() ?: filmsList.firstOrNull() ?: seriesList.firstOrNull())?.let { playingItem = it }
                                        ?: run { showSettings = true }
                                } else showSettings = true
                            }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            // Bottom navigation
            Row(
                modifier = Modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0C1D35)).border(1.5.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    Triple("الرئيسية", "HOME", Icons.Default.Home),
                    Triple("مباشر", "LIVE TV", Icons.Default.LiveTv),
                    Triple("أفلام", "FILMS", Icons.Default.Movie),
                    Triple("مسلسلات", "SÉRIES", Icons.Default.Tv),
                    Triple("رياضة", "SPORT", Icons.Default.SportsSoccer),
                    Triple("راديو", "RADIO", Icons.Default.Radio),
                    Triple("الإعدادات", "SETTINGS", Icons.Default.Settings)
                ).forEach { nav ->
                    val (label, key, icon) = nav
                    Column(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                            when (key) {
                                "HOME" -> selectedMenu = null
                                "SETTINGS" -> showSettings = true
                                else -> selectedMenu = key
                            }
                        }.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(icon, contentDescription = label, tint = if (key == "HOME") accent else Color(0xFFB7C6D9), modifier = Modifier.size(20.dp))
                        Text(label, color = Color(0xFFDCE5F2), fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
        }

        if (selectedMenu != null) {
            val filtered = when (selectedMenu) {
                "LIVE TV" -> liveList
                "FILMS" -> filmsList
                "SÉRIES" -> seriesList
                "KIDS" -> (liveList + filmsList + seriesList).filter { it.category == "KIDS" }
                "SPORT" -> liveList.filter { it.category == "SPORT" }
                "RADIO" -> liveList.filter { it.category == "RADIO" }
                else -> liveList
            }
            CategoryOverlay(
                title = selectedMenu!!, items = filtered, palette = palette,
                onSelect = { playingItem = it }, onDismiss = { selectedMenu = null }
            )
        }

        if (showSettings) {
            SettingsDialog(
                currentSub = subscription, currentTheme = themeIndex, currentUiPrefs = uiPrefs,
                palette = palette,
                onSaveSubAndPrefs = { newSub, newPrefs, newTheme ->
                    manager.saveSubscription(newSub)
                    subscription = newSub
                    manager.saveThemeIndex(newTheme)
                    themeIndex = newTheme
                    onUpdateUiPrefs(newPrefs)
                    showSettings = false
                    Toast.makeText(context, "تم حفظ الإعدادات", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
fun CircularMediaRow(
    title: String,
    items: List<MediaItem>,
    titleColor: Color = Color.White,
    itemTextColor: Color = Color.White,
    accentColor: Color = Color(0xFF00E5FF),
    highlightBorder: Boolean = false,
    onTitleClick: (() -> Unit)? = null,
    onRowFocused: ((Boolean) -> Unit)? = null,
    onItemClick: (MediaItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                onRowFocused?.invoke(focusState.hasFocus)
            }
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(bottom = 4.dp)
                .then(
                    if (onTitleClick != null) {
                        Modifier.clickable { onTitleClick() }
                    } else {
                        Modifier
                    }
                )
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (items.isEmpty()) {
                items(6) { idx ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(56.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = itemTextColor.copy(alpha = 0.65f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Item ${idx + 1}",
                            color = itemTextColor.copy(alpha = 0.8f),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                items(items) { item ->
                    val isSeriesItem = item.category == "SERIES"
                    val ringColor = when {
                        highlightBorder && isSeriesItem -> Color(0xFF40C4FF)
                        highlightBorder -> Color(0xFFFFD740)
                        else -> accentColor.copy(alpha = 0.7f)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(56.dp)
                            .clickable { onItemClick(item) }
                    ) {
                        AsyncImage(
                            model = item.iconUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.DarkGray)
                                .border(1.5.dp, ringColor, CircleShape)
                        )
                        Text(
                            text = item.title,
                            color = itemTextColor,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryOverlay(
    title: String,
    items: List<MediaItem>,
    palette: TextPalette,
    onSelect: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.9f))
            .padding(24.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, color = palette.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Fermer", tint = palette.primary)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (items.isEmpty()) {
                Text(
                    text = "Aucun contenu. Ajoutez votre abonnement dans Paramètres (⚙️).",
                    color = palette.secondary,
                    fontSize = 14.sp
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                .clickable { onSelect(item) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = item.iconUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Gray)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = item.title, color = palette.primary, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    palette: TextPalette
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(
                text = label,
                color = palette.fieldLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(
            color = palette.fieldText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.fieldText,
            unfocusedTextColor = palette.fieldText,
            focusedContainerColor = palette.fieldBg,
            unfocusedContainerColor = palette.fieldBg,
            focusedBorderColor = palette.fieldBorder,
            unfocusedBorderColor = palette.fieldBorder.copy(alpha = 0.65f),
            focusedLabelColor = palette.fieldLabel,
            unfocusedLabelColor = palette.fieldLabel,
            cursorColor = palette.accent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    )
}

@Composable
private fun SettingsDialog(
    currentSub: SubscriptionProfile?,
    currentTheme: Int,
    currentUiPrefs: AppUiPrefs,
    palette: TextPalette,
    onSaveSubAndPrefs: (SubscriptionProfile, AppUiPrefs, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var selectedType by remember { mutableStateOf(currentSub?.type ?: "Xtream") }
    var subName by remember { mutableStateOf(currentSub?.name ?: "ALIN4K") }
    var serverUrl by remember { mutableStateOf(currentSub?.serverUrl ?: "") }
    var username by remember { mutableStateOf(currentSub?.username ?: "") }
    var password by remember { mutableStateOf(currentSub?.password ?: "") }
    var macAddr by remember { mutableStateOf(currentSub?.macAddress ?: "") }
    var themeChoice by remember { mutableStateOf(currentTheme) }
    var brandTitle by remember { mutableStateOf(currentUiPrefs.brandTitle) }
    var use24Hour by remember { mutableStateOf(currentUiPrefs.use24HourFormat) }
    var showClock by remember { mutableStateOf(currentUiPrefs.showClock) }
    var showDate by remember { mutableStateOf(currentUiPrefs.showDate) }
    var showFilmsRow by remember { mutableStateOf(currentUiPrefs.showFilmsRow) }
    var showSeriesRow by remember { mutableStateOf(currentUiPrefs.showSeriesRow) }
    var colorPreset by remember { mutableStateOf(currentUiPrefs.textColorPreset) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1726),
        title = { Text("إعدادات ALIN4K", color = palette.primary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("إعداد الاشتراك", color = palette.accent, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Xtream", "M3U", "Stalker").forEach { type ->
                        Button(
                            onClick = { selectedType = type },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedType == type) palette.accent else Color(0xFF243247)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text(type, color = Color.White, fontSize = 11.sp) }
                    }
                    TextButton(onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) {
                            val parsed = SubscriptionManager(context).parsePastedText(pasted, subName)
                            selectedType = parsed.type
                            subName = parsed.name
                            serverUrl = parsed.serverUrl
                            username = parsed.username
                            password = parsed.password
                            macAddr = parsed.macAddress
                            Toast.makeText(context, "تم التعرف على الاشتراك: ${parsed.type}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "انسخ رابط الاشتراك أولاً", Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("لصق الرابط", color = palette.accent) }
                }
                OutlinedTextField(value = subName, onValueChange = { subName = it }, label = { Text("اسم الاشتراك") }, singleLine = true)
                OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text(if (selectedType == "M3U") "رابط M3U" else "رابط السيرفر") }, singleLine = true)
                if (selectedType == "Xtream") {
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("اسم المستخدم") }, singleLine = true)
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("كلمة المرور") }, singleLine = true)
                }
                if (selectedType == "Stalker") {
                    OutlinedTextField(value = macAddr, onValueChange = { macAddr = it }, label = { Text("MAC Address") }, singleLine = true)
                }

                Divider(color = Color(0xFF34445A))
                Text("المظهر", color = palette.accent, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = brandTitle, onValueChange = { brandTitle = it }, label = { Text("اسم التطبيق على الواجهة") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = use24Hour, onCheckedChange = { use24Hour = it })
                    Text("توقيت 24 ساعة", color = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showClock, onCheckedChange = { showClock = it })
                    Text("إظهار الساعة", color = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showDate, onCheckedChange = { showDate = it })
                    Text("إظهار التاريخ", color = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showFilmsRow, onCheckedChange = { showFilmsRow = it })
                    Text("إظهار صف الأفلام", color = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showSeriesRow, onCheckedChange = { showSeriesRow = it })
                    Text("إظهار صف المسلسلات", color = Color.White)
                }
                Text("نمط الألوان: ${colorPreset + 1}", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { colorPreset = (colorPreset + 1) % textPalettes.size }) { Text("تغيير اللون") }
                    Button(onClick = { themeChoice = (themeChoice + 1) % 4 }) { Text("الثيم ${themeChoice + 1}") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanedUrl = serverUrl.trim()
                    if (cleanedUrl.isBlank()) {
                        Toast.makeText(context, "أدخل رابط الاشتراك أولاً", Toast.LENGTH_SHORT).show()
                    } else if (selectedType == "Xtream" && (username.isBlank() || password.isBlank())) {
                        Toast.makeText(context, "أدخل اسم المستخدم وكلمة المرور", Toast.LENGTH_SHORT).show()
                    } else {
                        val profile = SubscriptionProfile(
                            name = subName.trim().ifBlank { "ALIN4K" },
                            type = selectedType,
                            serverUrl = cleanedUrl,
                            username = username.trim(),
                            password = password,
                            macAddress = macAddr.trim()
                        )
                        val prefs = AppUiPrefs(
                            brandTitle = brandTitle.trim().ifBlank { "ALIN4K" },
                            use24HourFormat = use24Hour,
                            showClock = showClock,
                            showDate = showDate,
                            showFilmsRow = showFilmsRow,
                            showSeriesRow = showSeriesRow,
                            textColorPreset = colorPreset
                        )
                        onSaveSubAndPrefs(profile, prefs, themeChoice)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) { Text("حفظ", color = Color.Black, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = Color.White) } }
    )
}
