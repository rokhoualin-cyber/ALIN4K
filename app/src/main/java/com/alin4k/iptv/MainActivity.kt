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

    var filmsWithSeriesActive by remember { mutableStateOf(false) }
    var filmShiftOffset by remember { mutableStateOf(0) }

    LaunchedEffect(subscription) {
        subscription?.let { sub ->
            val (live, films, series) = manager.fetchContent(sub)
            liveList = live
            filmsList = films
            seriesList = series
            filmShiftOffset = 0
            filmsWithSeriesActive = false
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
    var bgIndex by remember { mutableStateOf(themeIndex % backgrounds.size) }

    LaunchedEffect(themeIndex) {
        bgIndex = themeIndex % backgrounds.size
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
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                if (filmsWithSeriesActive) filmsWithSeriesActive = false
            }
    ) {
        Crossfade(targetState = bgIndex, animationSpec = tween(1500), label = "bg") { idx ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(backgrounds[idx]))
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.25f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
              BrandLogo(
                    brandTitle = uiPrefs.brandTitle,
                    accentColor = palette.accent,
                    primaryColor = palette.primary,
                    fontSizeSp = 26,
                    iconSizeDp = 24
                ) 
