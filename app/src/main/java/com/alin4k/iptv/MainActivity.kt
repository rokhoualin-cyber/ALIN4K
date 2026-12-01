package com.alin4k.iptv

// ALIN4K cinematic home refresh v2

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.json.JSONObject
import android.content.pm.PackageManager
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.os.Handler
import android.os.Looper
import java.text.SimpleDateFormat
import java.util.*

data class AppUiPrefs(
    val brandTitle: String = "ALIN4K",
    val use24HourFormat: Boolean = true,
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showFilmsRow: Boolean = true,
    val showSeriesRow: Boolean = true,
    val textColorPreset: Int = 0,
    val wallpaperUrl: String = ""
)

private fun loadUiPrefs(context: Context): AppUiPrefs {
    val sp = context.getSharedPreferences("alin4k_ui_prefs", Context.MODE_PRIVATE)
    if (!sp.getBoolean("home_design_v2_wallpaper_migrated", false)) {
        sp.edit()
            .remove("wallpaper_url")
            .putBoolean("home_design_v2_wallpaper_migrated", true)
            .apply()
    }
    return AppUiPrefs(
        brandTitle = sp.getString("brand_title", "ALIN4K") ?: "ALIN4K",
        use24HourFormat = sp.getBoolean("use_24h", true),
        showClock = sp.getBoolean("show_clock", true),
        showDate = sp.getBoolean("show_date", true),
        showFilmsRow = sp.getBoolean("show_films_row", true),
        showSeriesRow = sp.getBoolean("show_series_row", true),
        textColorPreset = sp.getInt("text_color_preset", 0),
        wallpaperUrl = sp.getString("wallpaper_url", "") ?: ""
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
        .putString("wallpaper_url", prefs.wallpaperUrl)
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


private fun createSubscriptionQr(payload: String): Bitmap? = runCatching {
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 420, 420)
    Bitmap.createBitmap(420, 420, Bitmap.Config.ARGB_8888).also { bitmap ->
        for (x in 0 until 420) for (y in 0 until 420) {
            bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
}.getOrNull()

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
    val markSize = if (iconSizeDp > 0) iconSizeDp.dp else 38.dp
    val markIconSize = if (iconSizeDp >= 42) 27.dp else 22.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(markSize)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.linearGradient(
                        listOf(accentColor, Color(0xFF176ED1), Color(0xFF0A294A))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Tv,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(markIconSize)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = prefix,
                    color = primaryColor,
                    fontSize = fontSizeSp.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (suffix.isNotEmpty()) {
                    Text(
                        text = suffix,
                        color = accentColor,
                        fontSize = fontSizeSp.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp
                    )
                }
            }
            Text(
                text = "ULTRA HD  •  IPTV",
                color = primaryColor.copy(alpha = 0.72f),
                fontSize = if (fontSizeSp >= 40) 10.sp else 7.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.15.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SplashScreen(brandTitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF21180D), Color(0xFF050403))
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
    val compactHome = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    var subscription by remember { mutableStateOf(manager.getSubscription()) }
    var themeIndex by remember { mutableStateOf(manager.getThemeIndex()) }
    val palette = textPalettes[uiPrefs.textColorPreset.coerceIn(0, textPalettes.lastIndex)]
    var showSettings by remember { mutableStateOf(false) }
    var initialSettingsSection by remember { mutableStateOf<String?>(null) }
    var showRadio by remember { mutableStateOf(false) }
    var selectedMenu by remember { mutableStateOf<String?>(null) }
    var playingItem by remember { mutableStateOf<MediaItem?>(null) }
    val homeMenuFocusRequester = remember { FocusRequester() }

    LaunchedEffect(showSettings, showRadio, selectedMenu) {
        if (!showSettings && !showRadio && selectedMenu == null) {
            delay(120)
            runCatching { homeMenuFocusRequester.requestFocus() }
        }
    }

    var liveList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var filmsList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var seriesList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var isLoadingContent by remember { mutableStateOf(false) }

    var filmsWithSeriesActive by remember { mutableStateOf(false) }
    var filmShiftOffset by remember { mutableStateOf(0) }

    LaunchedEffect(subscription) {
        val sub = subscription
        if (sub == null) {
            liveList = emptyList()
            filmsList = emptyList()
            seriesList = emptyList()
            isLoadingContent = false
        } else {
            isLoadingContent = true
            try {
                val result = manager.fetchContent(sub)
                liveList = result.live
                filmsList = result.films
                seriesList = result.series
                filmShiftOffset = 0
                filmsWithSeriesActive = false
                if (result.warnings.isNotEmpty()) {
                    Toast.makeText(
                        context,
                        "تم تحميل جزء من المحتوى:\n" + result.warnings.joinToString("\n"),
                        Toast.LENGTH_LONG
                    ).show()
                }
                if (result.live.isEmpty() && result.films.isEmpty() && result.series.isEmpty()) {
                    Toast.makeText(context, "لم يتم العثور على محتوى في الاشتراك", Toast.LENGTH_LONG).show()
                }
            } catch (error: Exception) {
                liveList = emptyList()
                filmsList = emptyList()
                seriesList = emptyList()
                Toast.makeText(
                    context,
                    error.message ?: "تعذر تحميل الاشتراك. تحقق من الرابط وبيانات الدخول.",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                isLoadingContent = false
            }
        }
    }

    LaunchedEffect(filmsList.size) {
        if (filmsList.isNotEmpty()) {
            while (true) {
                delay(8000L)
                filmShiftOffset = (filmShiftOffset + 1) % filmsList.size
            }
        }
    }

    val rotatedFilms = remember(filmsList, filmShiftOffset) {
        if (filmsList.isEmpty()) emptyList()
        else {
            val safeOffset = filmShiftOffset % filmsList.size
            filmsList.drop(safeOffset) + filmsList.take(safeOffset)
        }
    }

    val displayedFilmsItems = remember(rotatedFilms, seriesList, filmsWithSeriesActive) {
        if (filmsWithSeriesActive && seriesList.isNotEmpty()) {
            val mixed = mutableListOf<MediaItem>()
            val filmsTake = rotatedFilms.take(6)
            val seriesTake = seriesList.take(8)
            val maxLen = maxOf(filmsTake.size, seriesTake.size)
            for (i in 0 until maxLen) {
                if (i < filmsTake.size) mixed.add(filmsTake[i])
                if (i < seriesTake.size) mixed.add(seriesTake[i])
            }
            mixed.take(12)
        } else {
            rotatedFilms.take(8)
        }
    }

    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(uiPrefs.use24HourFormat) {
        val pattern = if (uiPrefs.use24HourFormat) "HH:mm" else "hh:mm a"
        val timeFmt = SimpleDateFormat(pattern, Locale.getDefault())
        val dateFmt = SimpleDateFormat("dd MMM", Locale.FRENCH)
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            delay(1000)
        }
    }

    val backgrounds = listOf(
        listOf(Color(0xFF0B2E2B), Color(0xFF06151C), Color(0xFF03080D)),
        listOf(Color(0xFF102542), Color(0xFF0B132B), Color(0xFF050811)),
        listOf(Color(0xFF2B1331), Color(0xFF160B24), Color(0xFF07040D)),
        listOf(Color(0xFF1F2421), Color(0xFF11181C), Color(0xFF06090B))
    )
    var bgIndex by remember { mutableStateOf(Math.floorMod(themeIndex, backgrounds.size)) }

    // Cinematic wallpapers: movies, stadiums, nature and modern technology.
    val wallpaperUrls = remember {
        listOf(
            // Cinema and film atmosphere.
            "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1478720568477-152d9b164e26?auto=format&fit=crop&w=1920&h=1080&q=90",
            // Stadiums and sport.
            "https://images.unsplash.com/photo-1522778119026-d647f0596c20?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1461896836934-ffe607ba8211?auto=format&fit=crop&w=1920&h=1080&q=90",
            // Nature and landscapes.
            "https://images.unsplash.com/photo-1501785888041-af3ef2852f70?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1470770841072-f978cf4d019e?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1470252649378-9c29740c9fa8?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1441974231531-c6227db76b6e?auto=format&fit=crop&w=1920&h=1080&q=90",
            // Technology and digital worlds.
            "https://images.unsplash.com/photo-1518770660439-4636190af475?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1519389950473-47ba0277781c?auto=format&fit=crop&w=1920&h=1080&q=90"
        )
    }
    var wallpaperIndex by remember { mutableStateOf(0) }

    LaunchedEffect(uiPrefs.wallpaperUrl) {
        if (uiPrefs.wallpaperUrl.isBlank()) {
            while (true) {
                delay(120_000L)
                wallpaperIndex = (wallpaperIndex + 1) % wallpaperUrls.size
            }
        }
    }

    LaunchedEffect(themeIndex) {
        bgIndex = Math.floorMod(themeIndex, backgrounds.size)
        while (true) {
            delay(15 * 60 * 1000L)
            bgIndex = (bgIndex + 1) % backgrounds.size
        }
    }

    if (playingItem != null) {
        PlayerScreen(item = playingItem!!, onClose = { playingItem = null })
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080706))
            .pointerInput(filmsWithSeriesActive) {
                detectTapGestures {
                    if (filmsWithSeriesActive) filmsWithSeriesActive = false
                }
            }
    ) {
        Crossfade(
            targetState = uiPrefs.wallpaperUrl.ifBlank { wallpaperUrls[wallpaperIndex] },
            animationSpec = tween(durationMillis = 2400),
            label = "alin4k-cinematic-wallpaper"
        ) { wallpaper ->
            AsyncImage(
                model = if (uiPrefs.wallpaperUrl.isBlank() && compactHome) {
                    wallpaper.replace("w=1920&h=1080", "w=1080&h=1920")
                } else {
                    wallpaper
                },
                contentDescription = "Fond naturel ALIN4K",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0x66070402),
                        0.30f to Color(0x88070402),
                        0.66f to Color(0xE6080706),
                        1.0f to Color(0xFF080706)
                    )
                )
            )
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xCC080604),
                        0.42f to Color(0x44080604),
                        0.72f to Color(0x66080604),
                        1.0f to Color(0xDD080706)
                    )
                )
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandLogo(
                    brandTitle = uiPrefs.brandTitle,
                    accentColor = Color(0xFFD6AD62),
                    primaryColor = Color(0xFFF7F0E3),
                    fontSizeSp = if (compactHome) 20 else 27,
                    iconSizeDp = if (compactHome) 32 else 42
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Default.Wifi,
                    contentDescription = "Wi-Fi",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
                Spacer(Modifier.width(14.dp))
                if (uiPrefs.showClock && timeText.isNotEmpty()) {
                    Text(
                        text = timeText,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(18.dp))
                }
                if (isLoadingContent) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color(0xFFFFC94A),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(12.dp))
                }
                IconButton(
                    onClick = { showSettings = true },
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color.White.copy(alpha = 0.10f), CircleShape)
                        .border(1.dp, Color(0xFFD6AD62).copy(alpha = 0.85f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "الإعدادات",
                        tint = Color(0xFFE5C27D),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.Top,
                    horizontalAlignment = Alignment.Start
                ) {
                    Spacer(Modifier.weight(0.28f))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
                    ) {
                        Text(
                            text = uiPrefs.brandTitle.uppercase(Locale.ROOT),
                            color = Color(0xFFE7C47E),
                            fontSize = if (compactHome) 27.sp else 48.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = if (compactHome) 2.2.sp else 4.5.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "IPTV  •  PREMIUM",
                            color = Color(0xFFF3E8D2).copy(alpha = 0.9f),
                            fontSize = if (compactHome) 10.sp else 15.sp,
                            letterSpacing = if (compactHome) 2.5.sp else 5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Box(
                            Modifier.width(if (compactHome) 95.dp else 180.dp)
                                .height(1.dp)
                                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFD6AD62), Color.Transparent)))
                        )
                        Text(
                            text = "Votre expérience TV, à son meilleur.",
                            color = Color(0xFFE9DFCE),
                            fontSize = if (compactHome) 10.sp else 14.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                    Spacer(Modifier.weight(0.16f))
                    if (uiPrefs.showFilmsRow) {
                        CircularMediaRow(
                            title = "À LA UNE",
                            items = displayedFilmsItems.take(2),
                            titleColor = Color.White,
                            itemTextColor = Color(0xFFEAF2FF),
                            accentColor = Color(0xFFFFC94A),
                            showImages = true,
                            onItemClick = { playingItem = it }
                        )
                    }
                }

                Spacer(Modifier.width(28.dp))

                val menuItems = listOf(
                    "LIVE TV" to Color(0xFFD6AD62),
                    "FILMS" to Color(0xFFD6AD62),
                    "SÉRIES" to Color(0xFFD6AD62),
                    "SPORT" to Color(0xFFD6AD62),
                    "KIDS" to Color(0xFFD6AD62),
                    "ISLAM" to Color(0xFFD6AD62),
                    "RÉGLAGES" to Color(0xFFD6AD62)
                )

                Column(
                    modifier = Modifier
                        .width(if (compactHome) 146.dp else 226.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.End
                ) {
                    menuItems.forEach { (label, tint) ->
                        var focused by remember(label) { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .then(if (label == "LIVE TV") Modifier.focusRequester(homeMenuFocusRequester) else Modifier)
                                .fillMaxWidth()
                                .height(if (compactHome) 41.dp else 52.dp)
                                .onFocusChanged { focused = it.isFocused }
                                .clip(RoundedCornerShape(13.dp))
                                .background(if (focused || selectedMenu == label) Color(0xFF342817).copy(alpha = 0.94f) else Color(0xCC100E0B))
                                .border(
                                    width = if (focused || selectedMenu == label) 2.dp else 0.8.dp,
                                    color = tint.copy(alpha = if (focused || selectedMenu == label) 1f else 0.48f),
                                    shape = RoundedCornerShape(13.dp)
                                )
                                .clickable {
                                    if (label == "RÉGLAGES") {
                                        showSettings = true
                                    } else if (label == "FILMS") {
                                        filmsWithSeriesActive = false
                                        selectedMenu = label
                                    } else {
                                        selectedMenu = label
                                    }
                                }
                                .focusable()
                                .padding(horizontal = if (compactHome) 8.dp else 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (label) {
                                    "LIVE TV" -> Icons.Default.LiveTv
                                    "FILMS" -> Icons.Default.LocalMovies
                                    "SÉRIES" -> Icons.Default.Theaters
                                    "SPORT" -> Icons.Default.SportsSoccer
                                    "KIDS" -> Icons.Default.ChildCare
                                    "ISLAM" -> Icons.Default.Mosque
                                    else -> Icons.Default.Settings
                                },
                                contentDescription = null,
                                tint = if (focused) Color(0xFFFFE3A6) else Color(0xFFD6AD62),
                                modifier = Modifier.size(if (compactHome) 18.dp else 22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = label,
                                color = if (focused) Color(0xFFFFE3A6) else Color(0xFFF4EBDD),
                                fontSize = if (compactHome) 12.sp else 15.sp,
                                fontWeight = if (focused) FontWeight.ExtraBold else FontWeight.SemiBold,
                                letterSpacing = if (focused) 0.7.sp else 0.35.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(if (compactHome) 5.dp else 8.dp))
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val lowerSections = listOf(
                    Triple("RADIO", Icons.Default.Radio, Color(0xFF38C8D8)),
                    Triple("THÈMES", Icons.Default.Palette, Color(0xFFFFC94A)),
                    Triple("REPLAY", Icons.Default.Replay, Color(0xFF8A9BFF)),
                    Triple("HISTORIQUE", Icons.Default.History, Color(0xFF65D6A2))
                )
                lowerSections.forEach { (label, icon, tint) ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (compactHome) 38.dp else 48.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color(0xE6110F0C))
                            .border(1.dp, Color(0xFFD6AD62).copy(alpha = 0.68f), RoundedCornerShape(13.dp))
                            .clickable {
                                when (label) {
                                    "THÈMES" -> {
                                        initialSettingsSection = "APPARENCE"
                                        showSettings = true
                                    }
                                    "RADIO" -> showRadio = true
                                    "REPLAY" -> Toast.makeText(context, "إعادة البث غير متوفرة في بيانات الاشتراك الحالية", Toast.LENGTH_SHORT).show()
                                    "HISTORIQUE" -> Toast.makeText(context, "سجل المشاهدة سيُستكمل في تحديث لاحق", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = if (compactHome) 7.dp else 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = Color(0xFFD6AD62),
                            modifier = Modifier.size(if (compactHome) 17.dp else 21.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = label,
                            color = Color(0xFFF4EBDD),
                            fontSize = if (compactHome) 9.sp else 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (showRadio) {
            RadioScreen(
                onBack = { showRadio = false },
                onSelect = { station ->
                    showRadio = false
                    playingItem = station
                }
            )
        }

        if (selectedMenu == "ISLAM") {
            IslamicSection(onBack = { selectedMenu = null })
        } else if (selectedMenu != null) {
            val filtered = when (selectedMenu) {
                "LIVE TV" -> liveList
                "FILMS" -> if (filmsWithSeriesActive) filmsList + seriesList else filmsList
                "SÉRIES" -> seriesList
                "KIDS" -> (liveList + filmsList).filter { it.category == "KIDS" }
                "SPORT" -> (liveList + filmsList).filter { it.category == "SPORT" }
                else -> liveList
            }
            CategoryOverlay(
                title = selectedMenu!!,
                items = filtered,
                palette = palette,
                isLoading = isLoadingContent,
                onSelect = { playingItem = it },
                onDismiss = { selectedMenu = null }
            )
        }

        if (showSettings) {
            SettingsDialog(
                manager = manager,
                currentSub = subscription,
                currentTheme = themeIndex,
                currentUiPrefs = uiPrefs,
                palette = palette,
                initialSection = initialSettingsSection,
                onSaveSubAndPrefs = { newSub, newPrefs, newTheme, previousSub ->
                    if (newSub?.isOfficial == true) {
                        manager.saveSubscription(newSub)
                        manager.setActiveSubscription(newSub)
                    } else if (previousSub != null && newSub != null) manager.updateSubscription(previousSub, newSub)
                    else if (newSub != null) manager.saveSubscription(newSub)
                    subscription = newSub ?: manager.getSubscription()
                    manager.saveThemeIndex(newTheme)
                    themeIndex = newTheme
                    onUpdateUiPrefs(newPrefs)
                    showSettings = false
                    initialSettingsSection = null
                    Toast.makeText(context, "تم حفظ الإعدادات", Toast.LENGTH_SHORT).show()
                },
                onDismiss = {
                    showSettings = false
                    initialSettingsSection = null
                }
            )
        }
    }
}@Composable
private fun Alin4kBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF020817), Color(0xFF061638), Color(0xFF020612))
            )
        )
        val topWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            cubicTo(size.width * 0.78f, size.height * 0.20f, size.width * 0.52f, size.height * 0.28f, size.width * 0.30f, size.height * 0.17f)
            cubicTo(size.width * 0.16f, size.height * 0.10f, size.width * 0.08f, size.height * 0.12f, 0f, size.height * 0.28f)
            close()
        }
        drawPath(topWave, Brush.linearGradient(listOf(Color(0xFF064DBB), Color(0xFF071B46), Color(0xFF020817))))
        val lowerWave = Path().apply {
            moveTo(0f, size.height * 0.76f)
            cubicTo(size.width * 0.22f, size.height * 0.62f, size.width * 0.38f, size.height * 0.91f, size.width * 0.60f, size.height * 0.83f)
            cubicTo(size.width * 0.79f, size.height * 0.77f, size.width * 0.90f, size.height * 0.66f, size.width, size.height * 0.60f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(lowerWave, Brush.linearGradient(listOf(Color(0xFF032B79), Color(0xFF087BEE), Color(0xFF06102B))))
        val goldWave = Path().apply {
            moveTo(0f, size.height * 0.79f)
            cubicTo(size.width * 0.25f, size.height * 0.68f, size.width * 0.39f, size.height * 0.94f, size.width * 0.62f, size.height * 0.86f)
            cubicTo(size.width * 0.82f, size.height * 0.79f, size.width * 0.92f, size.height * 0.69f, size.width, size.height * 0.64f)
        }
        drawPath(
            path = goldWave,
            color = Color(0xFFFFC94A).copy(alpha = 0.78f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
        )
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
    showImages: Boolean = true,
    onTitleClick: (() -> Unit)? = null,
    onRowFocused: ((Boolean) -> Unit)? = null,
    onItemClick: (MediaItem) -> Unit
) {
    val compactPosters = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    val posterWidth = if (compactPosters) 82.dp else 96.dp
    val posterHeight = if (compactPosters) 116.dp else 136.dp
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
        LazyRow(horizontalArrangement = Arrangement.spacedBy(if (compactPosters) 7.dp else 10.dp)) {
            if (items.isEmpty()) {
                items(2) { idx ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(if (compactPosters) 88.dp else 104.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(posterWidth, posterHeight)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.White.copy(alpha = 0.1f))
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(9.dp)),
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
                            .width(if (compactPosters) 64.dp else 88.dp)
                            .clickable { onItemClick(item) }
                    ) {
                        if (showImages) {
                            AsyncImage(
                                model = item.iconUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(posterWidth, posterHeight)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color.DarkGray)
                                    .border(1.5.dp, ringColor, RoundedCornerShape(9.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(posterWidth, posterHeight)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .border(1.5.dp, ringColor, RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = ringColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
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
    isLoading: Boolean,
    onSelect: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    val compactCategory = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    var selectedGroup by remember(title) { mutableStateOf("Tous") }
    var searchQuery by remember(title) { mutableStateOf("") }
    val groups = remember(items) {
        listOf("Tous") + items.map { it.groupName.trim().ifBlank { "Autres" } }
            .distinct().sortedBy { it.lowercase(Locale.ROOT) }
    }
    val visibleItems = remember(items, selectedGroup, searchQuery) {
        val selected = if (selectedGroup == "Tous") items else
            items.filter { it.groupName.trim().ifBlank { "Autres" } == selectedGroup }
        selected.filter { item ->
            searchQuery.isBlank() || item.title.contains(searchQuery.trim(), ignoreCase = true) ||
                item.groupName.contains(searchQuery.trim(), ignoreCase = true)
        }.sortedBy { it.title.trim().lowercase(Locale.ROOT) }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .padding(if (compactCategory) 10.dp else 22.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = if (title == "LIVE TV") "$title  •  ${items.size} chaînes" else title, color = palette.accent, fontSize = if (compactCategory) 17.sp else 22.sp, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(palette.accent.copy(alpha = 0.28f), Color(0xFF102744))))
                        .border(1.dp, palette.accent.copy(alpha = 0.82f), CircleShape)
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Retour", tint = palette.accent, modifier = Modifier.size(23.dp))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(if (title == "LIVE TV") "Rechercher une chaîne..." else "Rechercher un film...", color = palette.secondary.copy(alpha = 0.65f)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.accent) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.primary,
                    unfocusedTextColor = palette.primary,
                    focusedContainerColor = Color.White.copy(alpha = 0.06f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.secondary.copy(alpha = 0.25f),
                    cursorColor = palette.accent
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (items.isEmpty() && isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = palette.accent, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Chargement du contenu...", color = palette.secondary, fontSize = 14.sp)
                }
            } else if (items.isEmpty()) {
                Text("Aucun contenu. Ajoutez votre abonnement dans Paramètres (⚙️).", color = palette.secondary, fontSize = 14.sp)
            } else {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LazyColumn(
                        modifier = Modifier.width(if (compactCategory) 112.dp else 190.dp).fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.045f), RoundedCornerShape(14.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(groups, key = { it }) { group ->
                            val count = if (group == "Tous") items.size else items.count {
                                it.groupName.trim().ifBlank { "Autres" } == group
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .background(if (selectedGroup == group) palette.accent.copy(alpha = 0.20f) else Color.Transparent, RoundedCornerShape(9.dp))
                                    .border(if (selectedGroup == group) 1.dp else 0.dp, palette.accent.copy(alpha = if (selectedGroup == group) 0.7f else 0f), RoundedCornerShape(9.dp))
                                    .clickable { selectedGroup = group }
                                    .padding(horizontal = 10.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(group, color = if (selectedGroup == group) palette.accent else palette.primary,
                                    fontSize = 12.sp, fontWeight = if (selectedGroup == group) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(count.toString(), color = palette.secondary.copy(alpha = 0.7f), fontSize = 10.sp)
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (visibleItems.isEmpty()) {
                            item {
                                Text(
                                    if (searchQuery.isBlank()) "Aucun contenu dans cette catégorie" else "Aucun résultat pour cette recherche",
                                    color = palette.secondary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                        items(visibleItems, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                    .border(1.dp, palette.accent.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                                    .clickable { onSelect(item) }
                                    .padding(horizontal = 12.dp, vertical = if (title == "FILMS") 8.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (title == "FILMS") {
                                    AsyncImage(
                                        model = item.iconUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(width = 54.dp, height = 76.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF17243A))
                                    )
                                } else {
                                    Box(Modifier.size(42.dp).background(palette.accent.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                                        if (!item.iconUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = item.iconUrl,
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                                            )
                                        } else {
                                            Icon(Icons.Default.LiveTv, contentDescription = "Chaîne", tint = palette.accent, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, color = palette.primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(item.groupName.ifBlank { item.category }, color = palette.secondary.copy(alpha = 0.72f), fontSize = 10.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (title == "LIVE TV") {
                                    Text(
                                        text = String.format(Locale.ROOT, "%02d", visibleItems.indexOf(item) + 1),
                                        color = palette.accent.copy(alpha = 0.8f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Icon(Icons.Default.PlayCircle, contentDescription = "Lire le film", tint = palette.accent, modifier = Modifier.size(24.dp))
                                }
                            }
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
    palette: TextPalette,
    isPassword: Boolean = false
) {
    var passwordVisible by remember { mutableStateOf(false) }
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
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (passwordVisible) "Masquer le mot de passe" else "Afficher le mot de passe",
                        tint = palette.accent
                    )
                }
            }
        } else null,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsDialog(
    manager: SubscriptionManager,
    currentSub: SubscriptionProfile?,
    currentTheme: Int,
    currentUiPrefs: AppUiPrefs,
    palette: TextPalette,
    initialSection: String? = null,
    onSaveSubAndPrefs: (SubscriptionProfile?, AppUiPrefs, Int, SubscriptionProfile?) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isTesting by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<String?>(null) }
    var selectedType by remember { mutableStateOf(currentSub?.type?.takeIf { it == "M3U" || it == "Xtream" } ?: "Xtream") }
    var savedProfiles by remember { mutableStateOf(manager.getSubscriptions()) }
    var editingProfile by remember { mutableStateOf(currentSub) }
    var profileToDelete by remember { mutableStateOf<SubscriptionProfile?>(null) }
    var expiryPreview by remember { mutableStateOf("—") }
    var isNewProfile by remember { mutableStateOf(false) }
    val pairingClient = remember { PairingClient() }
    var receiverPin by remember { mutableStateOf("") }
    var receiverToken by remember { mutableStateOf("") }
    var senderPin by remember { mutableStateOf("") }
    var pairingBusy by remember { mutableStateOf(false) }
    var pairingMessage by remember { mutableStateOf<String?>(null) }
    var incomingPending by remember { mutableStateOf(false) }
    var transferProfile by remember { mutableStateOf(currentSub ?: savedProfiles.firstOrNull()) }

    var subName by remember { mutableStateOf(currentSub?.name ?: "ALIN4K") }
    var serverUrl by remember { mutableStateOf(currentSub?.takeUnless { it.isOfficial }?.serverUrl.orEmpty()) }
    var username by remember { mutableStateOf(currentSub?.takeUnless { it.isOfficial }?.username.orEmpty()) }
    var password by remember { mutableStateOf(currentSub?.takeUnless { it.isOfficial }?.password.orEmpty()) }

    val hasCamera = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val raw = result.contents?.trim().orEmpty()
        if (raw.isNotBlank()) {
            runCatching {
                if (raw.startsWith("{")) {
                    val data = JSONObject(raw)
                    selectedType = data.optString("type", "Xtream").takeIf { it in setOf("M3U", "Xtream") } ?: "Xtream"
                    serverUrl = data.optString("serverUrl")
                    username = data.optString("username")
                    password = data.optString("password")
                    subName = data.optString("name", "ALIN4K").ifBlank { "ALIN4K" }
                } else {
                    val parsed = android.net.Uri.parse(raw)
                    val qrUser = parsed.getQueryParameter("username").orEmpty()
                    val qrPass = parsed.getQueryParameter("password").orEmpty()
                    if (qrUser.isNotBlank() && qrPass.isNotBlank()) {
                        selectedType = "Xtream"
                        username = qrUser
                        password = qrPass
                        serverUrl = buildString {
                            append(parsed.scheme ?: "http").append("://").append(parsed.host ?: "")
                            if (parsed.port != -1) append(":").append(parsed.port)
                            val parent = parsed.path.orEmpty().substringBeforeLast('/', "").trimEnd('/')
                            if (parent.isNotBlank()) append(parent)
                        }
                    } else {
                        selectedType = "M3U"
                        serverUrl = raw
                        username = ""
                        password = ""
                    }
                }
                testMessage = null
                Toast.makeText(context, "تمت قراءة QR. راجع البيانات ثم احفظ الاشتراك.", Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, "رمز QR غير معروف. استعمل QR خاصاً باشتراك ALIN4K أو رابط M3U/Xtream.", Toast.LENGTH_LONG).show()
            }
        }
    }
    val qrPayload = remember(selectedType, serverUrl, username, password, subName) {
        if (serverUrl.isBlank() || (selectedType == "Xtream" && (username.isBlank() || password.isBlank()))) ""
        else JSONObject().apply {
            put("app", "ALIN4K")
            put("type", selectedType)
            put("serverUrl", serverUrl.trim())
            put("username", username.trim())
            put("password", password)
            put("name", subName.trim().ifBlank { "ALIN4K" })
        }.toString()
    }
    val qrBitmap = remember(qrPayload) { qrPayload.takeIf { it.isNotBlank() }?.let(::createSubscriptionQr) }
    LaunchedEffect(selectedType, serverUrl, username, password, editingProfile?.isOfficial) {
        expiryPreview = when {
            editingProfile?.isOfficial == true -> "اشتراك ALIN4K الرسمي"
            selectedType == "M3U" -> "غير متاح في M3U"
            else -> "جاري جلب تاريخ الانتهاء…"
        }
        if (selectedType == "Xtream" && serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
            expiryPreview = runCatching {
                manager.getSubscriptionExpiry(SubscriptionProfile(
                    name = subName, type = selectedType, serverUrl = serverUrl,
                    username = username, password = password
                ))
            }.getOrElse { "تعذر جلب التاريخ" }
        }
    }
    var themeChoice by remember { mutableStateOf(currentTheme) }
    var brandTitle by remember { mutableStateOf(currentUiPrefs.brandTitle) }
    var use24Hour by remember { mutableStateOf(currentUiPrefs.use24HourFormat) }
    var showClock by remember { mutableStateOf(currentUiPrefs.showClock) }
    var showDate by remember { mutableStateOf(currentUiPrefs.showDate) }
    var showFilmsRow by remember { mutableStateOf(currentUiPrefs.showFilmsRow) }
    var showSeriesRow by remember { mutableStateOf(currentUiPrefs.showSeriesRow) }
    var colorPreset by remember { mutableStateOf(currentUiPrefs.textColorPreset.coerceIn(0, textPalettes.lastIndex)) }
    var selectedSection by remember(initialSection) { mutableStateOf(initialSection) }
    var selectedWallpaper by remember { mutableStateOf(currentUiPrefs.wallpaperUrl) }
    var wallpaperCategory by remember { mutableStateOf("Mosquées") }
    val activeDialogPalette = textPalettes[colorPreset]
    var clockPreview by remember { mutableStateOf("") }
    var datePreview by remember { mutableStateOf("") }

    LaunchedEffect(use24Hour) {
        val timePattern = if (use24Hour) "HH:mm:ss" else "hh:mm:ss a"
        val timeFormatter = SimpleDateFormat(timePattern, Locale.getDefault())
        val dateFormatter = SimpleDateFormat("EEEE dd MMMM yyyy", Locale.FRENCH)
        while (true) {
            val now = Date()
            clockPreview = timeFormatter.format(now)
            datePreview = dateFormatter.format(now)
            delay(1000L)
        }
    }

    val navy = Color(0xFF07152B)
    val cardBlue = Color(0xFF102744)
    val gold = Color(0xFFFFC94A)
    val sections = listOf(
        Triple("PLAYLIST", "Abonnement M3U / Xtream", Icons.Default.PlaylistPlay),
        Triple("TRANSFERT", "ربط الهاتف بالتلفاز برقم", Icons.Default.Smartphone),
        Triple("APPARENCE", "Couleurs et thème", Icons.Default.Palette),
        Triple("HEURE", "Horloge et date", Icons.Default.Schedule),
        Triple("ACCUEIL", "Éléments de l'écran principal", Icons.Default.Home),
        Triple("FONDS D'ÉCRAN", "Mosquées, histoire et voyages", Icons.Default.Wallpaper),
        Triple("À PROPOS", "Informations ALIN4K", Icons.Default.Info)
    )

    fun saveSettings() {
        if (isTesting) return
        if (editingProfile?.isOfficial == true) {
            val prefs = AppUiPrefs(
                brandTitle = brandTitle.trim().ifBlank { "ALIN4K" },
                use24HourFormat = use24Hour,
                showClock = showClock,
                showDate = showDate,
                showFilmsRow = showFilmsRow,
                showSeriesRow = showSeriesRow,
                textColorPreset = colorPreset,
                wallpaperUrl = selectedWallpaper
            )
            onSaveSubAndPrefs(editingProfile, prefs, themeChoice, editingProfile)
            return
        }
        val parsedUrl = runCatching { android.net.Uri.parse(serverUrl.trim()) }.getOrNull()
        if (parsedUrl == null || parsedUrl.scheme !in setOf("http", "https") || parsedUrl.host.isNullOrBlank()) {
            Toast.makeText(context, "أدخل رابط HTTP أو HTTPS صحيح", Toast.LENGTH_SHORT).show()
            selectedSection = "PLAYLIST"
            return
        }
        if (selectedType == "Xtream" && (username.isBlank() || password.isBlank())) {
            Toast.makeText(context, "أدخل اسم المستخدم وكلمة المرور", Toast.LENGTH_SHORT).show()
            selectedSection = "PLAYLIST"
            return
        }
        val profile = SubscriptionProfile(
            name = subName.trim().ifBlank { "ALIN4K" },
            type = selectedType,
            serverUrl = serverUrl.trim(),
            username = username.trim(),
            password = password
        )
        val prefs = AppUiPrefs(
            brandTitle = brandTitle.trim().ifBlank { "ALIN4K" },
            use24HourFormat = use24Hour,
            showClock = showClock,
            showDate = showDate,
            showFilmsRow = showFilmsRow,
            showSeriesRow = showSeriesRow,
            textColorPreset = colorPreset,
            wallpaperUrl = selectedWallpaper
        )
        scope.launch {
            isTesting = true
            testMessage = null
            val connectionCheck = runCatching { manager.testConnection(profile) }
            isTesting = false
            connectionCheck.onSuccess {
                testMessage = "OK — $it"
                onSaveSubAndPrefs(profile, prefs, themeChoice, editingProfile)
            }.onFailure {
                testMessage = "Échec — " + (it.message ?: "Connexion impossible")
                selectedSection = "PLAYLIST"
                Toast.makeText(context, "لم يتم حفظ الاشتراك: فشل اختبار الاتصال", Toast.LENGTH_LONG).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = navy,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedSection != null) {
                        IconButton(onClick = { selectedSection = null }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Retour", tint = gold)
                        }
                    }
                    Column {
                        Text(
                            selectedSection ?: "Paramètres ALIN4K",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            if (selectedSection == null) "Choisissez une rubrique" else "Réglages de l'application",
                            color = Color(0xFF9CB6D2),
                            fontSize = 11.sp
                        )
                    }
                }
                if (selectedSection == "PLAYLIST") {
                    TextButton(onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) {
                            val parsed = SubscriptionManager(context).parsePastedText(pasted, subName)
                            selectedType = parsed.type
                            subName = parsed.name
                            serverUrl = parsed.serverUrl
                            username = parsed.username
                            password = parsed.password
                            testMessage = null
                            Toast.makeText(context, "Playlist détectée : ${parsed.type}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Le presse-papiers est vide", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, tint = gold)
                        Spacer(Modifier.width(4.dp))
                        Text("Coller", color = gold)
                    }
                } else {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = gold, modifier = Modifier.size(25.dp))
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 510.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedSection == null) {
                    sections.forEach { (name, description, icon) ->
                        var focused by remember(name) { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .onFocusChanged { focused = it.isFocused }
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF17385D), cardBlue, Color(0xFF0B1C33))
                                    )
                                )
                                .border(
                                    if (focused) 2.dp else 1.dp,
                                    if (focused) gold else Color(0xFF37618B),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { selectedSection = name }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(44.dp)
                                    .background(gold.copy(alpha = 0.14f), CircleShape)
                                    .border(1.dp, gold.copy(alpha = 0.75f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = name, tint = gold, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(description, color = Color(0xFFB5C9DE), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = gold, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(
                        "Les rubriques ouvrent leurs propres commandes. Les modifications sont appliquées après Enregistrer.",
                        color = Color(0xFF9CB6D2),
                        fontSize = 10.sp
                    )
                } else when (selectedSection) {
                    "TRANSFERT" -> {
                        Text("ربط الأجهزة عبر الإنترنت برقم PIN", color = gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("يعمل بين هاتف وتلفاز أو هاتفين، حتى لو كان كل جهاز على شبكة إنترنت مختلفة.", color = Color(0xFFB5C9DE), fontSize = 11.sp)

                        Column(
                            Modifier.fillMaxWidth().background(cardBlue, RoundedCornerShape(16.dp))
                                .border(1.dp, gold.copy(alpha = 0.55f), RoundedCornerShape(16.dp)).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Phonelink, contentDescription = null, tint = gold, modifier = Modifier.size(30.dp))
                            Text("الجهاز المستقبل — أنشئ كوداً", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("افتح هذا القسم على التلفاز أو الهاتف الذي سيستقبل الاشتراك.", color = Color(0xFFB5C9DE), fontSize = 11.sp)
                            OutlinedButton(
                                enabled = !pairingBusy,
                                onClick = {
                                    // Give immediate visible feedback even on TV devices.
                                    pairingBusy = true
                                    pairingMessage = "جارٍ الاتصال بخادم الربط لإنشاء الكود..."
                                    Toast.makeText(context, "جارٍ إنشاء كود الربط...", Toast.LENGTH_SHORT).show()
                                    scope.launch {
                                        try {
                                            val session = pairingClient.createSession()
                                            receiverPin = session.pin
                                            receiverToken = session.receiverToken
                                            incomingPending = false
                                            pairingMessage = "تم إنشاء الكود بنجاح. صالح لمدة دقيقتين ويُستخدم مرة واحدة."
                                            Toast.makeText(context, "تم إنشاء كود الربط.", Toast.LENGTH_LONG).show()
                                        } catch (error: Exception) {
                                            val reason = error.message?.takeIf { it.isNotBlank() } ?: "خطأ غير معروف"
                                            pairingMessage = "تعذر إنشاء الكود: $reason"
                                            Toast.makeText(context, "تعذر إنشاء الكود: $reason", Toast.LENGTH_LONG).show()
                                        } finally {
                                            pairingBusy = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = gold)
                            ) {
                                if (pairingBusy) CircularProgressIndicator(Modifier.size(16.dp), color = gold, strokeWidth = 2.dp)
                                else Icon(Icons.Default.VpnKey, contentDescription = null)
                                Spacer(Modifier.width(7.dp))
                                Text("إنشاء كود الربط")
                            }
                            if (receiverPin.isNotBlank()) {
                                Text(receiverPin.chunked(3).joinToString(" "), color = gold, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                                Text("أدخل هذا الرقم في الجهاز المرسل قبل انتهاء الدقيقتين.", color = Color.White, fontSize = 11.sp)
                                OutlinedButton(
                                    enabled = !pairingBusy,
                                    onClick = {
                                        scope.launch {
                                            pairingBusy = true
                                            runCatching { pairingClient.status(receiverPin, receiverToken) }
                                                .onSuccess {
                                                    incomingPending = it.pending
                                                    pairingMessage = if (it.pending) "وصل اشتراك. راجع طلب النقل ثم اضغط قبول واستلام."
                                                        else "لا يوجد طلب نقل حتى الآن."
                                                }
                                                .onFailure { pairingMessage = it.message ?: "تعذر فحص الطلب." }
                                            pairingBusy = false
                                        }
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = gold)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("التحقق من وصول الاشتراك")
                                }
                                if (incomingPending) {
                                    Button(
                                        enabled = !pairingBusy,
                                        onClick = {
                                            scope.launch {
                                                pairingBusy = true
                                                runCatching { pairingClient.acceptAndReceive(receiverPin, receiverToken) }
                                                    .onSuccess { received ->
                                                        val newPrefs = AppUiPrefs(
                                                            brandTitle = brandTitle,
                                                            use24HourFormat = use24Hour,
                                                            showClock = showClock,
                                                            showDate = showDate,
                                                            showFilmsRow = showFilmsRow,
                                                            showSeriesRow = showSeriesRow,
                                                            textColorPreset = colorPreset,
                                                            wallpaperUrl = selectedWallpaper
                                                        )
                                                        onSaveSubAndPrefs(received, newPrefs, themeChoice, null)
                                                    }
                                                    .onFailure { pairingMessage = it.message ?: "تعذر استلام الاشتراك." }
                                                pairingBusy = false
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = navy)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("أوافق — استلام الاشتراك")
                                    }
                                }
                            }
                        }

                        Column(
                            Modifier.fillMaxWidth().background(cardBlue, RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0xFF37618B), RoundedCornerShape(16.dp)).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("الجهاز المرسل — أرسل اشتراكاً", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("اختر اشتراكاً محفوظاً ثم أدخل كود الجهاز المستقبل.", color = Color(0xFFB5C9DE), fontSize = 11.sp)
                            if (savedProfiles.isEmpty()) {
                                Text("لا يوجد اشتراك محفوظ لإرساله. أضف اشتراكاً أولاً من قسم PLAYLIST.", color = Color(0xFFFFCC80), fontSize = 11.sp)
                            } else {
                                savedProfiles.forEach { profile ->
                                    val selected = transferProfile?.let { it.serverUrl == profile.serverUrl && it.username == profile.username && it.type == profile.type } == true
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) gold.copy(alpha = 0.14f) else Color(0xFF0A1B30))
                                            .border(1.dp, if (selected) gold else Color(0xFF37618B), RoundedCornerShape(10.dp))
                                            .clickable { transferProfile = profile }.padding(9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PlaylistPlay, null, tint = if (selected) gold else Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text(profile.name, color = Color.White, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                        if (selected) Icon(Icons.Default.CheckCircle, null, tint = gold)
                                    }
                                }
                                ClearInputField(senderPin, { senderPin = it.filter { char -> char.isDigit() }.take(6) }, "كود الجهاز المستقبل — 6 أرقام", activeDialogPalette)
                                OutlinedButton(
                                    enabled = !pairingBusy && senderPin.length == 6 && transferProfile != null,
                                    onClick = {
                                        val selectedProfile = transferProfile
                                        if (selectedProfile != null) scope.launch {
                                            pairingBusy = true
                                            pairingMessage = null
                                            runCatching { pairingClient.send(senderPin, selectedProfile) }
                                                .onSuccess { pairingMessage = "تم إرسال الاشتراك. ينتظر موافقة الجهاز المستقبل." }
                                                .onFailure { pairingMessage = it.message ?: "فشل إرسال الاشتراك." }
                                            pairingBusy = false
                                        }
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = gold)
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = null)
                                    Spacer(Modifier.width(7.dp))
                                    Text("إرسال الاشتراك")
                                }
                            }
                        }
                        pairingMessage?.let {
                            Text(it, color = if (it.startsWith("تم")) Color(0xFF69F0AE) else Color(0xFFFFCC80), fontSize = 11.sp)
                        }
                        Text(
                            "النقل يتم عبر HTTPS. بيانات الاشتراك تبقى مؤقتاً في خادم الربط لمدة لا تتجاوز دقيقتين حتى يستلمها الجهاز المستقبل؛ ليست هذه ميزة تشفير طرف إلى طرف.",
                            color = Color(0xFF9CB6D2), fontSize = 10.sp
                        )
                    }
                    "PLAYLIST" -> {
                        Text("MES ABONNEMENTS  •  ${savedProfiles.size}", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        if (savedProfiles.isEmpty()) {
                            Text("Aucun abonnement enregistré", color = Color(0xFFB5C9DE), fontSize = 11.sp)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                savedProfiles.forEach { profile ->
                                    val active = (profile.isOfficial && editingProfile?.isOfficial == true) ||
                                        (profile.serverUrl == serverUrl && profile.username == username && profile.type == selectedType)
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                            .background(if (active) gold.copy(alpha = 0.16f) else Color(0xFF102744))
                                            .border(1.dp, if (active) gold else Color(0xFF37618B), RoundedCornerShape(12.dp))
                                            .clickable {
                                                subName = profile.name
                                                selectedType = profile.type
                                                serverUrl = profile.serverUrl.takeUnless { profile.isOfficial }.orEmpty()
                                                username = profile.username.takeUnless { profile.isOfficial }.orEmpty()
                                                password = profile.password.takeUnless { profile.isOfficial }.orEmpty()
                                                isNewProfile = false
                                                editingProfile = profile
                                                testMessage = null
                                            }.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PlaylistPlay, null, tint = if (active) gold else Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(profile.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                            Text(profile.type, color = Color(0xFFB5C9DE), fontSize = 10.sp)
                                        }
                                        if (profile.isOfficial) {
                                            Text("OFFICIEL • PROTÉGÉ", color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        } else {
                                            if (active) Text("CHOISI", color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            IconButton(onClick = { profileToDelete = profile }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Supprimer ${profile.name}", tint = Color(0xFFFF8A80))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                isNewProfile = true
                                editingProfile = null
                                subName = "Nouvel abonnement"
                                selectedType = "Xtream"
                                serverUrl = ""
                                username = ""
                                password = ""
                                testMessage = null
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = gold)
                        ) {
                            Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Ajouter un abonnement")
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(cardBlue).padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("AJOUT RAPIDE PAR QR", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "QR de l'abonnement ALIN4K",
                                    modifier = Modifier.size(176.dp).clip(RoundedCornerShape(8.dp))
                                )
                                Text("صوّر الرمز بهاتف آخر لإدخال الاشتراك في ALIN4K.", color = Color.White, fontSize = 11.sp)
                                Text("تنبيه: الرمز يحتوي بيانات الدخول. لا تشاركه مع الآخرين.", color = Color(0xFFFFCC80), fontSize = 10.sp)
                            } else {
                                Text("أدخل بيانات الاشتراك أولاً لإنشاء رمز QR.", color = Color(0xFFB5C9DE), fontSize = 11.sp)
                            }
                            if (hasCamera) {
                                OutlinedButton(
                                    onClick = {
                                        val options = ScanOptions().apply {
                                            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                            setPrompt("وجّه الكاميرا نحو رمز اشتراك ALIN4K")
                                            setBeepEnabled(false)
                                            setOrientationLocked(false)
                                        }
                                        qrScanner.launch(options)
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = gold)
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                                    Spacer(Modifier.width(7.dp))
                                    Text("مسح QR بالكاميرا")
                                }
                            }
                        }
                        Text("TYPE DE CONNEXION", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Xtream", "M3U").forEach { type ->
                                FilterChip(
                                    selected = selectedType == type,
                                    onClick = { selectedType = type; testMessage = null },
                                    label = { Text(type) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = gold,
                                        selectedLabelColor = Color(0xFF07152B),
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }
                        if (editingProfile?.isOfficial == true) {
                            Text(
                                "الاشتراك الرسمي مدمج ومحمي. بيانات الخادم مخفية ولا يمكن تعديلها أو حذفها من هنا.",
                                color = gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            ClearInputField(subName, { subName = it }, "Nom de la playlist", activeDialogPalette)
                            ClearInputField(
                                serverUrl, { serverUrl = it; testMessage = null },
                                if (selectedType == "M3U") "URL M3U / M3U8" else "URL du serveur Xtream",
                                activeDialogPalette
                            )
                        }
                        if (selectedType == "Xtream" && editingProfile?.isOfficial != true) {
                            ClearInputField(username, { username = it }, "Username", activeDialogPalette)
                            ClearInputField(password, { password = it; testMessage = null }, "Password", activeDialogPalette, isPassword = true)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Event, contentDescription = null, tint = gold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Date d'expiration : $expiryPreview", color = Color(0xFFB5C9DE), fontSize = 11.sp)
                        }
                        if (testMessage != null) {
                            Text(testMessage!!, color = if (testMessage!!.startsWith("OK")) Color(0xFF69F0AE) else Color(0xFFFF8A80), fontSize = 12.sp)
                        }
                        OutlinedButton(
                            enabled = !isTesting && editingProfile?.isOfficial != true,
                            onClick = {
                                val candidate = SubscriptionProfile(
                                    name = subName.trim().ifBlank { "ALIN4K" },
                                    type = selectedType,
                                    serverUrl = serverUrl.trim(),
                                    username = username.trim(),
                                    password = password
                                )
                                scope.launch {
                                    isTesting = true
                                    testMessage = null
                                    testMessage = runCatching { "OK — " + manager.testConnection(candidate) }
                                        .getOrElse { "Échec — " + (it.message ?: "Connexion impossible") }
                                    isTesting = false
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = gold)
                        ) {
                            if (isTesting) CircularProgressIndicator(Modifier.size(16.dp), color = gold, strokeWidth = 2.dp)
                            else Icon(Icons.Default.WifiTethering, contentDescription = null)
                            Spacer(Modifier.width(7.dp))
                            Text("Tester la connexion")
                        }
                    }
                    "APPARENCE" -> {
                        ClearInputField(brandTitle, { brandTitle = it }, "Nom affiché", activeDialogPalette)
                        Text("THÈME DE L'APPLICATION", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Émeraude", "Cinéma", "Royal", "Carbone").forEachIndexed { index, name ->
                                FilterChip(
                                    selected = themeChoice == index,
                                    onClick = { themeChoice = index },
                                    label = { Text(name, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = gold, selectedLabelColor = navy, labelColor = Color.White)
                                )
                            }
                        }
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(cardBlue)
                                .border(1.dp, activeDialogPalette.accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text("APERÇU EN DIRECT", color = activeDialogPalette.accent, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            Text("ALIN4K  •  LIVE TV  •  FILMS  •  SPORT", color = Color.White, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(8.dp)).background(activeDialogPalette.accent))
                                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(8.dp)).background(activeDialogPalette.accent.copy(alpha = 0.42f)))
                                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(8.dp)).background(activeDialogPalette.accent.copy(alpha = 0.18f)))
                            }
                        }
                        Text("COULEUR DU TEXTE ET DES ACCENTS", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        textPalettes.forEachIndexed { index, item ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .background(cardBlue).clickable { colorPreset = index }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(22.dp).background(item.accent, CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Text(item.name, color = Color.White, modifier = Modifier.weight(1f))
                                RadioButton(selected = colorPreset == index, onClick = { colorPreset = index }, colors = RadioButtonDefaults.colors(selectedColor = gold, unselectedColor = Color.LightGray))
                            }
                        }
                    }
                    "HEURE" -> {
                        Column(
                            Modifier.fillMaxWidth().background(cardBlue, RoundedCornerShape(16.dp))
                                .border(1.dp, gold.copy(alpha = 0.5f), RoundedCornerShape(16.dp)).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(clockPreview, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Text(datePreview, color = Color(0xFFB5C9DE), fontSize = 13.sp)
                            Text("Fuseau horaire automatique", color = gold, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Format 24 heures", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = use24Hour, onCheckedChange = { use24Hour = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Afficher l'heure", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = showClock, onCheckedChange = { showClock = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Afficher la date", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = showDate, onCheckedChange = { showDate = it })
                        }
                    }
                    "ACCUEIL" -> {
                        Text("ÉLÉMENTS DE L'ÉCRAN PRINCIPAL", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Afficher la rangée Films", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = showFilmsRow, onCheckedChange = { showFilmsRow = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Afficher la rangée Séries", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = showSeriesRow, onCheckedChange = { showSeriesRow = it })
                        }
                        Text("Ces options contrôlent les rangées de contenu sur l'accueil.", color = Color(0xFFB5C9DE), fontSize = 11.sp)
                    }
                    "FONDS D'ÉCRAN" -> {
                        val categories = listOf("Mosquées", "Historiques", "Touristiques", "Nature", "Mer", "رياضة", "ملاعب وفرق", "سينما وتقنية")
                        val wallpapers = listOf(
                            Triple("Grande Mosquée d'Alger", "Mosquées", "https://images.unsplash.com/photo-1564769625905-50e93615e769?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Mosquée Cheikh Zayed", "Mosquées", "https://images.unsplash.com/photo-1519817650390-64a93db51149?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Mosquée au coucher du soleil", "Mosquées", "https://images.unsplash.com/photo-1542816417-0983c9c9ad53?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Architecture de mosquée", "Mosquées", "https://images.unsplash.com/photo-1591604129939-f1efa4d9f7fa?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Cour intérieure islamique", "Mosquées", "https://images.unsplash.com/photo-1584551246679-0daf3d275d0f?auto=format&fit=crop&w=1200&q=88"),
                            Triple("قصر الحمراء – غرناطة", "Historiques", "https://images.unsplash.com/photo-1555993539-1732b0258235?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Taj Mahal – Inde", "Historiques", "https://images.unsplash.com/photo-1564507592333-c60657eea523?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Petra – Jordanie", "Historiques", "https://images.unsplash.com/photo-1579606032821-4e6161c81bd3?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Colisée de Rome", "Historiques", "https://images.unsplash.com/photo-1552832230-c0197dd311b5?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Pyramides d'Égypte", "Historiques", "https://images.unsplash.com/photo-1503177119275-0aa32b3a9368?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Village méditerranéen", "Touristiques", "https://images.unsplash.com/photo-1516483638261-f4dbaf036963?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Ville bleue", "Touristiques", "https://images.unsplash.com/photo-1533105079780-92b9be482077?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Rue historique", "Touristiques", "https://images.unsplash.com/photo-1519608487953-e999c86e7455?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Montagnes des Alpes", "Nature", "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Forêt émeraude", "Nature", "https://images.unsplash.com/photo-1441974231531-c6227db76b6e?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Lac turquoise", "Nature", "https://images.unsplash.com/photo-1501785888041-af3ef2852f70?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Cascade en forêt", "Nature", "https://images.unsplash.com/photo-1433086966358-54859d0ed716?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Désert et dunes", "Nature", "https://images.unsplash.com/photo-1509316785289-025f5b846b35?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Plage paradisiaque", "Mer", "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Côte rocheuse", "Mer", "https://images.unsplash.com/photo-1518837695005-2083093ee35b?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Eau cristalline", "Mer", "https://images.unsplash.com/photo-1500375592092-40eb2168fd21?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Stade illuminé", "رياضة", "https://images.unsplash.com/photo-1522778119026-d647f0596c20?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Athlétisme et compétition", "رياضة", "https://images.unsplash.com/photo-1461896836934-ffe607ba8211?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Football et supporters", "ملاعب وفرق", "https://images.unsplash.com/photo-1521412644187-c49fa049e84d?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Match de football", "ملاعب وفرق", "https://images.unsplash.com/photo-1574629810360-7efbbe195018?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Ambiance cinéma", "سينما وتقنية", "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Projecteur de cinéma", "سينما وتقنية", "https://images.unsplash.com/photo-1478720568477-152d9b164e26?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Technologie numérique", "سينما وتقنية", "https://images.unsplash.com/photo-1518770660439-4636190af475?auto=format&fit=crop&w=1200&q=88"),
                            Triple("Équipe technologique", "سينما وتقنية", "https://images.unsplash.com/photo-1519389950473-47ba0277781c?auto=format&fit=crop&w=1200&q=88")
                        )
                        Text("اختَر الفئة", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categories.forEach { category ->
                                FilterChip(
                                    selected = wallpaperCategory == category,
                                    onClick = { wallpaperCategory = category },
                                    label = { Text(category, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = gold,
                                        selectedLabelColor = navy,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(cardBlue).clickable { selectedWallpaper = "" }
                                .border(if (selectedWallpaper.isBlank()) 2.dp else 1.dp, if (selectedWallpaper.isBlank()) gold else Color(0xFF37618B), RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(76.dp, 48.dp).clip(RoundedCornerShape(8.dp)).background(
                                Brush.verticalGradient(listOf(Color(0xFF061638), Color(0xFF087BEE)))
                            ))
                            Spacer(Modifier.width(12.dp))
                            Text("الخلفية الأصلية ALIN4K", color = Color.White, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            if (selectedWallpaper.isBlank()) Icon(Icons.Default.CheckCircle, contentDescription = "مختارة", tint = gold)
                        }
                        wallpapers.filter { it.second == wallpaperCategory }.forEach { (name, _, imageUrl) ->
                            val selected = selectedWallpaper == imageUrl
                            Row(
                                Modifier.fillMaxWidth().height(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardBlue)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) gold else Color(0xFF37618B), RoundedCornerShape(14.dp))
                                    .clickable { selectedWallpaper = imageUrl }
                                    .padding(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = imageUrl,
                                    contentDescription = name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(116.dp).fillMaxHeight().clip(RoundedCornerShape(9.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "مختارة", tint = gold)
                            }
                        }
                        Text(
                            "تظهر الخلفية المختارة في الشاشة الرئيسية. يلزم اتصال بالإنترنت لتحميل صور المعرض.",
                            color = Color(0xFFB5C9DE),
                            fontSize = 10.sp
                        )
                    }
                    "À PROPOS" -> {
                        val packageInfo = remember {
                            runCatching {
                                if (android.os.Build.VERSION.SDK_INT >= 33) {
                                    context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
                                } else {
                                    @Suppress("DEPRECATION")
                                    context.packageManager.getPackageInfo(context.packageName, 0)
                                }
                            }.getOrNull()
                        }
                        Column(Modifier.fillMaxWidth().background(cardBlue, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("ALIN4K", color = gold, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Lecteur IPTV pour Android TV", color = Color.White, fontSize = 13.sp)
                            Text("Version : ${packageInfo?.versionName ?: "indisponible"}", color = Color(0xFFB5C9DE), fontSize = 12.sp)
                            Text("Package : ${context.packageName}", color = Color(0xFFB5C9DE), fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (selectedSection == null) onDismiss() else saveSettings() },
                colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = navy)
            ) {
                Text(if (selectedSection == null) "Fermer" else "Enregistrer", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (selectedSection != null) {
                TextButton(onClick = { selectedSection = null }) {
                    Text("Retour", color = Color(0xFFB5C9DE))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Annuler", color = Color(0xFFB5C9DE))
                }
            }
        }
    )

    if (profileToDelete != null) {
        val deleting = profileToDelete!!
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            containerColor = navy,
            title = { Text("حذف الاشتراك؟", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف «${deleting.name}» من هذا الجهاز فقط. يمكنك إضافته من جديد لاحقاً.", color = Color(0xFFB5C9DE)) },
            confirmButton = {
                TextButton(onClick = {
                    manager.removeSubscription(deleting)
                    savedProfiles = manager.getSubscriptions()
                    val activeAfterDelete = manager.getSubscription()
                    if (editingProfile?.let { it.serverUrl == deleting.serverUrl && it.username == deleting.username && it.type == deleting.type } == true) {
                        editingProfile = activeAfterDelete
                        subName = activeAfterDelete?.name ?: "ALIN4K"
                        selectedType = activeAfterDelete?.type ?: "Xtream"
                        serverUrl = activeAfterDelete?.serverUrl.orEmpty()
                        username = activeAfterDelete?.username.orEmpty()
                        password = activeAfterDelete?.password.orEmpty()
                    }
                    profileToDelete = null
                    val prefs = AppUiPrefs(
                        brandTitle = brandTitle.trim().ifBlank { "ALIN4K" },
                        use24HourFormat = use24Hour,
                        showClock = showClock,
                        showDate = showDate,
                        showFilmsRow = showFilmsRow,
                        showSeriesRow = showSeriesRow,
                        textColorPreset = colorPreset,
                        wallpaperUrl = selectedWallpaper
                    )
                    onSaveSubAndPrefs(activeAfterDelete, prefs, themeChoice, null)
                }) { Text("حذف", color = Color(0xFFFF8A80)) }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) {
                    Text("إلغاء", color = Color.White)
                }
            }
        )
    }
}
