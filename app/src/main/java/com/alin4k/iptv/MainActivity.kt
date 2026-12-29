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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    val wallpaperUrl: String = "",
    val appDesign: Int = 0
)

private fun loadUiPrefs(context: Context): AppUiPrefs {
    val sp = context.getSharedPreferences("alin4k_ui_prefs", Context.MODE_PRIVATE)
    if (!sp.getBoolean("home_design_v2_wallpaper_migrated", false)) {
        // Mark the migration without clearing a wallpaper selected by the user.
        sp.edit().putBoolean("home_design_v2_wallpaper_migrated", true).apply()
    }
    return AppUiPrefs(
        brandTitle = "ALIN4K",
        use24HourFormat = sp.getBoolean("use_24h", true),
        showClock = sp.getBoolean("show_clock", true),
        showDate = sp.getBoolean("show_date", true),
        showFilmsRow = sp.getBoolean("show_films_row", true),
        showSeriesRow = sp.getBoolean("show_series_row", true),
        textColorPreset = sp.getInt("text_color_preset", 0),
        wallpaperUrl = sp.getString("wallpaper_url", "") ?: "",
        appDesign = sp.getInt("app_design", 0).coerceIn(0, 3)
    )
}

private fun saveUiPrefs(context: Context, prefs: AppUiPrefs) {
    val sp = context.getSharedPreferences("alin4k_ui_prefs", Context.MODE_PRIVATE)
    sp.edit()
        .putString("brand_title", "ALIN4K")
        .putBoolean("use_24h", prefs.use24HourFormat)
        .putBoolean("show_clock", prefs.showClock)
        .putBoolean("show_date", prefs.showDate)
        .putBoolean("show_films_row", prefs.showFilmsRow)
        .putBoolean("show_series_row", prefs.showSeriesRow)
        .putInt("text_color_preset", prefs.textColorPreset)
        .putString("wallpaper_url", prefs.wallpaperUrl)
        .putInt("app_design", prefs.appDesign.coerceIn(0, 3))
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
        secondary = Color(0xFFD7F3F4),
        accent = Color(0xFF0FF2EC),
        fieldText = Color(0xFFFFFFFF),
        fieldLabel = Color(0xFF83E4E2),
        fieldBorder = Color(0xFF0FF2EC),
        fieldBg = Color(0xFF1D193B)
    ),
    TextPalette(
        name = "أبيض ناصع",
        primary = Color(0xFFFFFFFF),
        secondary = Color(0xFFF5F5F5),
        accent = Color(0xFFE5AE6C),
        fieldText = Color(0xFFFFFFFF),
        fieldLabel = Color(0xFFEFCCA3),
        fieldBorder = Color(0xFFE5AE6C),
        fieldBg = Color(0xFF1C1838)
    ),
    TextPalette(
        name = "زمردي مضيء",
        primary = Color(0xFFFFFFFF),
        secondary = Color(0xFFC2EBE2),
        accent = Color(0xFF5BEAD0),
        fieldText = Color(0xFFFFFFFF),
        fieldLabel = Color(0xFF93D1C3),
        fieldBorder = Color(0xFF5BEAD0),
        fieldBg = Color(0xFF142E2A)
    ),
    TextPalette(
        name = "وردي نيون",
        primary = Color(0xFFFFFFFF),
        secondary = Color(0xFFFADBE6),
        accent = Color(0xFFF682AA),
        fieldText = Color(0xFFFFFFFF),
        fieldLabel = Color(0xFFF18BAE),
        fieldBorder = Color(0xFFF682AA),
        fieldBg = Color(0xFF1E122C)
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
        SplashScreen(brandTitle = "ALIN4K")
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
private fun AuroraFalconMark(
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFFF2C58C),
    primary: Color = Color(0xFFF7F1E8)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val u = minOf(w, h) / 100f
        val ink = Color(0xFF0B0E26)
        val teal = Color(0xFF2FE3D8)
        val magenta = Color(0xFFF0508C)
        val lilac = Color(0xFFA99BFF)

        val prism = Path().apply {
            moveTo(cx, cy - 46f * u)
            lineTo(cx + 36f * u, cy - 10f * u)
            lineTo(cx + 22f * u, cy + 38f * u)
            lineTo(cx - 22f * u, cy + 38f * u)
            lineTo(cx - 36f * u, cy - 10f * u)
            close()
        }
        drawPath(prism, Brush.verticalGradient(listOf(Color(0xFF232A66), Color(0xFF0B0E26)), startY = cy - 46f * u, endY = cy + 38f * u))
        drawPath(prism, Brush.linearGradient(listOf(accent, teal, magenta), start = Offset(cx - 36f * u, cy - 46f * u), end = Offset(cx + 36f * u, cy + 38f * u)), style = Stroke(width = 2.4f * u))
        val innerPrism = Path().apply {
            moveTo(cx, cy - 36f * u)
            lineTo(cx + 27f * u, cy - 9f * u)
            lineTo(cx + 16f * u, cy + 29f * u)
            lineTo(cx - 16f * u, cy + 29f * u)
            lineTo(cx - 27f * u, cy - 9f * u)
            close()
        }
        drawPath(innerPrism, Brush.linearGradient(listOf(teal, lilac, magenta)), alpha = 0.55f, style = Stroke(width = 1.1f * u))

        // Falcon brow wings
        val browL = Path().apply { moveTo(cx - 44f * u, cy - 16f * u); cubicTo(cx - 36f * u, cy - 34f * u, cx - 20f * u, cy - 38f * u, cx - 6f * u, cy - 31f * u) }
        drawPath(browL, accent, style = Stroke(width = 2.6f * u, cap = StrokeCap.Round))
        val browR = Path().apply { moveTo(cx + 44f * u, cy - 16f * u); cubicTo(cx + 36f * u, cy - 34f * u, cx + 20f * u, cy - 38f * u, cx + 6f * u, cy - 31f * u) }
        drawPath(browR, accent, style = Stroke(width = 2.6f * u, cap = StrokeCap.Round))
        val browL2 = Path().apply { moveTo(cx - 38f * u, cy - 4f * u); cubicTo(cx - 30f * u, cy - 19f * u, cx - 18f * u, cy - 22f * u, cx - 6f * u, cy - 17f * u) }
        drawPath(browL2, teal, alpha = 0.95f, style = Stroke(width = 1.9f * u, cap = StrokeCap.Round))
        val browR2 = Path().apply { moveTo(cx + 38f * u, cy - 4f * u); cubicTo(cx + 30f * u, cy - 19f * u, cx + 18f * u, cy - 22f * u, cx + 6f * u, cy - 17f * u) }
        drawPath(browR2, magenta, alpha = 0.95f, style = Stroke(width = 1.9f * u, cap = StrokeCap.Round))

        // Falcon eye almond
        val eye = Path().apply {
            moveTo(cx - 30f * u, cy - 1f * u)
            quadraticBezierTo(cx, cy - 25f * u, cx + 30f * u, cy - 1f * u)
            quadraticBezierTo(cx, cy + 21f * u, cx - 30f * u, cy - 1f * u)
            close()
        }
        drawPath(eye, Brush.horizontalGradient(listOf(teal, lilac, magenta), startX = cx - 30f * u, endX = cx + 30f * u))
        drawPath(eye, ink, style = Stroke(width = 2.2f * u, cap = StrokeCap.Round))

        // Iris with prism-diamond pupil
        drawCircle(color = Color(0xFFFFE1B8), radius = 9f * u, center = Offset(cx, cy - 2f * u))
        drawCircle(color = ink, radius = 9f * u, center = Offset(cx, cy - 2f * u), style = Stroke(width = 1.4f * u))
        val pupil = Path().apply {
            moveTo(cx, cy - 10f * u)
            lineTo(cx + 5f * u, cy - 2f * u)
            lineTo(cx, cy + 6f * u)
            lineTo(cx - 5f * u, cy - 2f * u)
            close()
        }
        drawPath(pupil, ink)
        drawCircle(color = Color.White, radius = 1.9f * u, center = Offset(cx - 3f * u, cy - 5f * u))

        // 4K prism badge
        val bx = cx + 11f * u
        val by = cy + 25f * u
        drawRoundRect(color = ink, topLeft = Offset(bx - 13f * u, by - 7f * u), size = Size(26f * u, 14f * u), cornerRadius = CornerRadius(4f * u, 4f * u))
        drawRoundRect(color = accent, topLeft = Offset(bx - 13f * u, by - 7f * u), size = Size(26f * u, 14f * u), cornerRadius = CornerRadius(4f * u, 4f * u), style = Stroke(width = 1.2f * u))
        val k = 1.4f * u
        val sx = bx - 7.5f * u
        val sy = by - 3.5f * u
        drawLine(accent, Offset(sx + 2f * k, sy), Offset(sx - 0.5f * k, sy + 4f * k), strokeWidth = k, cap = StrokeCap.Round)
        drawLine(accent, Offset(sx - 0.5f * k, sy + 4f * k), Offset(sx + 4.5f * k, sy + 4f * k), strokeWidth = k, cap = StrokeCap.Round)
        drawLine(accent, Offset(sx + 2.5f * k, sy + 0.5f * k), Offset(sx + 2.5f * k, sy + 6.5f * k), strokeWidth = k, cap = StrokeCap.Round)
        val kx = sx + 7.2f * k
        drawLine(accent, Offset(kx, sy), Offset(kx, sy + 6.5f * k), strokeWidth = k, cap = StrokeCap.Round)
        drawLine(accent, Offset(kx + 4.5f * k, sy), Offset(kx, sy + 3.6f * k), strokeWidth = k, cap = StrokeCap.Round)
        drawLine(accent, Offset(kx, sy + 3.6f * k), Offset(kx + 4.8f * k, sy + 6.5f * k), strokeWidth = k, cap = StrokeCap.Round)

        drawCircle(teal, radius = 1.8f * u, center = Offset(cx - 40f * u, cy + 26f * u))
        drawCircle(magenta, radius = 1.6f * u, center = Offset(cx + 34f * u, cy - 32f * u))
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

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AuroraFalconMark(modifier = Modifier.size(markSize), accent = accentColor, primary = primaryColor)
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = prefix,
                    color = primaryColor,
                    fontSize = fontSizeSp.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (suffix.isNotEmpty()) {
                    Text(
                        text = suffix,
                        color = accentColor,
                        fontSize = fontSizeSp.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.2.sp
                    )
                }
            }
            Text(
                text = "AURORA DUNES  •  4K IPTV",
                color = accentColor.copy(alpha = 0.78f),
                fontSize = if (fontSizeSp >= 40) 10.sp else 7.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.35.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SplashScreen(brandTitle: String) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF070A1C)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.redesign_splash),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x26070A1C), Color(0x14070A1C), Color(0xD9070A1C)))
            )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(196.dp)) {
                Box(Modifier.size(196.dp).clip(CircleShape).border(1.dp, Color(0xFF2FE3D8).copy(alpha = 0.35f), CircleShape))
                Box(Modifier.size(156.dp).clip(CircleShape).border(1.dp, Color(0xFFF2C58C).copy(alpha = 0.45f), CircleShape))
                AuroraFalconMark(modifier = Modifier.size(122.dp), accent = Color(0xFFF2C58C), primary = Color(0xFFF7F1E8))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text("ALIN", color = Color(0xFFF7F1E8), fontSize = 52.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("4K", color = Color(0xFFF2C58C), fontSize = 52.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }
            Text(
                text = "AURORA DUNES  •  ULTRA HD IPTV",
                color = Color(0xFF8FF2E2),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.6.sp
            )
            Box(
                Modifier.width(210.dp).height(3.dp).clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF2FE3D8), Color(0xFFA99BFF), Color(0xFFF0508C), Color(0xFFF2C58C))))
            )
            Text("عالم الترفيه بين يديك", color = Color(0xFFFFE1B8), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("أفق الترفيه بلا حدود", color = Color(0xFFDAD5F3).copy(alpha = 0.84f), fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp)
        }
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
        listOf(Color(0xFF141A4A), Color(0xFF1A1038), Color(0xFF070A1C)),
        listOf(Color(0xFF1E1B55), Color(0xFF121033), Color(0xFF070A1C)),
        listOf(Color(0xFF3A1B4A), Color(0xFF221033), Color(0xFF0A0818)),
        listOf(Color(0xFF0E3044), Color(0xFF0A1A30), Color(0xFF060B18))
    )
    val bgIndex = Math.floorMod(themeIndex, backgrounds.size)
    val themeAccent = when (Math.floorMod(themeIndex, 4)) {
        0 -> Color(0xFF4FE3CF) // Aurora teal
        1 -> Color(0xFFF2C58C) // Dune sand
        2 -> Color(0xFFB0A2FF) // Aurora violet
        else -> Color(0xFFF06AA0) // Aurora magenta
    }

    // Cinematic wallpapers: movies, stadiums, nature and modern technology.
    val wallpaperUrls = remember {
        listOf(
            // Mosques and Islamic architecture.
            "https://images.unsplash.com/photo-1564769625905-50e93615e769?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1519817650390-64a93db51149?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1542816417-0983c9c9ad53?auto=format&fit=crop&w=1920&h=1080&q=90",
            // Historic landmarks and tourist destinations.
            "https://images.unsplash.com/photo-1555993539-1732b0258235?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1564507592333-c60657eea523?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1579606032821-4e6161c81bd3?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1516483638261-f4dbaf036963?auto=format&fit=crop&w=1920&h=1080&q=90",
            // Cinema and film atmosphere.
            "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1478720568477-152d9b164e26?auto=format&fit=crop&w=1920&h=1080&q=90",
            // Stadiums and sport.
            "https://images.unsplash.com/photo-1522778119026-d647f0596c20?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1461896836934-ffe607ba8211?auto=format&fit=crop&w=1920&h=1080&q=90",
            // Sea and beaches.
            "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1518837695005-2083093ee35b?auto=format&fit=crop&w=1920&h=1080&q=90",
            "https://images.unsplash.com/photo-1500375592092-40eb2168fd21?auto=format&fit=crop&w=1920&h=1080&q=90",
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

    if (playingItem != null) {
        PlayerScreen(item = playingItem!!, onClose = { playingItem = null })
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgrounds[bgIndex][2])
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
                        0.0f to backgrounds[bgIndex][0].copy(alpha = 0.52f),
                        0.30f to backgrounds[bgIndex][1].copy(alpha = 0.58f),
                        0.66f to backgrounds[bgIndex][2].copy(alpha = 0.91f),
                        1.0f to Color(0xFF0C0B17)
                    )
                )
            )
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xCC0B0A16),
                        0.42f to Color(0x440B0A16),
                        0.72f to Color(0x660B0A16),
                        1.0f to Color(0xDD0C0B17)
                    )
                )
            )
        )

        if (uiPrefs.appDesign.coerceIn(0, 3) == 0) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compactHome) 12.dp else 34.dp, vertical = if (compactHome) 10.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (compactHome) 9.dp else 13.dp)
        ) {
            // Premium header: keep the configured brand name, clock and settings entry.
            Row(
                modifier = Modifier.fillMaxWidth().height(if (compactHome) 46.dp else 62.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandLogo(
                    brandTitle = uiPrefs.brandTitle,
                    accentColor = Color(0xFFE7B175),
                    primaryColor = Color.White,
                    fontSizeSp = if (compactHome) 22 else 31,
                    iconSizeDp = if (compactHome) 33 else 48
                )
                Spacer(Modifier.weight(1f))
                if (uiPrefs.showDate && dateText.isNotEmpty()) {
                    Text(dateText, color = Color(0xFFC2BAEB), fontSize = if (compactHome) 9.sp else 12.sp)
                    Spacer(Modifier.width(if (compactHome) 8.dp else 16.dp))
                }
                if (uiPrefs.showClock && timeText.isNotEmpty()) {
                    Text(timeText, color = Color.White, fontSize = if (compactHome) 15.sp else 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(if (compactHome) 8.dp else 16.dp))
                }
                if (isLoadingContent) {
                    CircularProgressIndicator(Modifier.size(17.dp), color = Color(0xFFE7B175), strokeWidth = 2.dp)
                    Spacer(Modifier.width(9.dp))
                }
                IconButton(
                    onClick = { initialSettingsSection = null; showSettings = true },
                    modifier = Modifier.size(if (compactHome) 38.dp else 46.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1D193B))
                        .border(1.5.dp, Color(0xFFE7B175), CircleShape)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = Color(0xFFEBBE8C))
                }
            }

            // Six large, remote-friendly category cards.
            val homeCategories = listOf(
                Triple("LIVE TV", Icons.Default.Tv, "القنوات المباشرة" to "TV LIVE"),
                Triple("FILMS", Icons.Default.Movie, "الأفلام" to "FILMS"),
                Triple("SÉRIES", Icons.Default.VideoLibrary, "المسلسلات" to "SÉRIES"),
                Triple("SPORT", Icons.Default.Explore, "الرياضة" to "SPORT"),
                Triple("KIDS", Icons.Default.Face, "الأطفال" to "KIDS"),
                Triple("RADIO", Icons.Default.Radio, "الراديو" to "RADIO")
            )
            if (compactHome) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(homeCategories, key = { it.first }) { item ->
                        HomeCategoryTile(
                            modifier = Modifier.width(116.dp),
                            key = item.first,
                            title = item.third.first,
                            subtitle = item.third.second,
                            icon = item.second,
                            compact = true,
                            onClick = {
                                when (item.first) {
                                    "RADIO" -> showRadio = true
                                    else -> { if (item.first == "FILMS") filmsWithSeriesActive = false; selectedMenu = item.first }
                                }
                            }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    homeCategories.forEach { item ->
                        HomeCategoryTile(
                            modifier = Modifier.weight(1f),
                            key = item.first,
                            title = item.third.first,
                            subtitle = item.third.second,
                            icon = item.second,
                            compact = false,
                            onClick = {
                                when (item.first) {
                                    "RADIO" -> showRadio = true
                                    else -> { if (item.first == "FILMS") filmsWithSeriesActive = false; selectedMenu = item.first }
                                }
                            }
                        )
                    }
                }
            }

            // Main cinematic feature panel and functional shortcuts.
            if (compactHome) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomeHeroPanel(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        imageUrl = uiPrefs.wallpaperUrl.ifBlank { wallpaperUrls[wallpaperIndex] },
                        headline = when {
                            filmsList.isNotEmpty() -> filmsList.first().title
                            liveList.isNotEmpty() -> "LIVE TV"
                            else -> "عالم الترفيه بين يديك"
                        },
                        loading = isLoadingContent,
                        compact = true,
                        onWatch = { selectedMenu = "LIVE TV" }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        HomeQuickAction(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            title = "الاشتراكات",
                            subtitle = "إضافة وإدارة",
                            icon = Icons.Default.PlaylistPlay,
                            onClick = { initialSettingsSection = "PLAYLIST"; showSettings = true }
                        )
                        HomeQuickAction(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            title = "نقل الاشتراك",
                            subtitle = "QR / PIN",
                            icon = Icons.Default.QrCode2,
                            onClick = { initialSettingsSection = "TRANSFERT"; showSettings = true }
                        )
                        HomeQuickAction(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            title = "الإعدادات",
                            subtitle = "تخصيص",
                            icon = Icons.Default.Settings,
                            onClick = { initialSettingsSection = null; showSettings = true }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeHeroPanel(
                        modifier = Modifier.weight(0.73f).fillMaxHeight(),
                        imageUrl = uiPrefs.wallpaperUrl.ifBlank { wallpaperUrls[wallpaperIndex] },
                        headline = when {
                            filmsList.isNotEmpty() -> filmsList.first().title
                            liveList.isNotEmpty() -> "LIVE TV"
                            else -> "عالم الترفيه بين يديك"
                        },
                        loading = isLoadingContent,
                        compact = false,
                        onWatch = { selectedMenu = "LIVE TV" }
                    )
                    Column(
                        modifier = Modifier.weight(0.27f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeQuickAction(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            title = "إدارة الاشتراكات",
                            subtitle = "إضافة • تعديل • حذف",
                            icon = Icons.Default.PlaylistPlay,
                            onClick = { initialSettingsSection = "PLAYLIST"; showSettings = true }
                        )
                        HomeQuickAction(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            title = "نقل الاشتراك",
                            subtitle = "QR • PIN",
                            icon = Icons.Default.QrCode2,
                            onClick = { initialSettingsSection = "TRANSFERT"; showSettings = true }
                        )
                        HomeQuickAction(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            title = "الإعدادات",
                            subtitle = "المظهر والخلفيات والساعة",
                            icon = Icons.Default.Settings,
                            onClick = { initialSettingsSection = null; showSettings = true }
                        )
                        HomeQuickAction(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            title = "حول التطبيق",
                            subtitle = "ALIN KATKÁ 4K",
                            icon = Icons.Default.Info,
                            onClick = { initialSettingsSection = "À PROPOS"; showSettings = true }
                        )
                    }
                }
            }

            // Compact feature badges describe actual app capabilities.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeFeatureChip(Modifier.weight(1f), "M3U • XTREAM", Icons.Default.PlaylistPlay)
                HomeFeatureChip(Modifier.weight(1f), "QR • PIN", Icons.Default.QrCode2)
                HomeFeatureChip(Modifier.weight(1f), "REMOTE TV", Icons.Default.SettingsRemote)
                if (!compactHome) HomeFeatureChip(Modifier.weight(1f), "HD PLAYER", Icons.Default.PlayCircle)
            }

            // Keep navigation available for users who prefer the original bottom menu.
            val navItems = buildList {
                add(Triple("HOME", Icons.Default.Home, "الرئيسية"))
                add(Triple("LIVE TV", Icons.Default.Tv, "مباشر"))
                if (uiPrefs.showFilmsRow) add(Triple("FILMS", Icons.Default.Movie, "أفلام"))
                if (uiPrefs.showSeriesRow) add(Triple("SÉRIES", Icons.Default.VideoLibrary, "مسلسلات"))
                add(Triple("SPORT", Icons.Default.Explore, "رياضة"))
                add(Triple("RADIO", Icons.Default.Radio, "راديو"))
                add(Triple("PARAMÈTRES", Icons.Default.Settings, "الإعدادات"))
            }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xF2191633), Color(0xF21D193B), Color(0xF2141328))))
                    .border(1.dp, Color(0x99E7B175), RoundedCornerShape(14.dp))
                    .padding(horizontal = if (compactHome) 3.dp else 10.dp, vertical = if (compactHome) 4.dp else 7.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                navItems.forEach { (key, icon, label) ->
                    var focused by remember(key) { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.weight(1f)
                            .onFocusChanged { focused = it.isFocused }
                            .focusable()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (focused) Color(0xFFE7B175).copy(alpha = 0.22f) else Color.Transparent)
                            .clickable {
                                when (key) {
                                    "HOME" -> { selectedMenu = null; showRadio = false }
                                    "PARAMÈTRES" -> { initialSettingsSection = null; showSettings = true }
                                    "RADIO" -> showRadio = true
                                    "FILMS" -> { filmsWithSeriesActive = false; selectedMenu = key }
                                    else -> selectedMenu = key
                                }
                            }
                            .padding(vertical = if (compactHome) 3.dp else 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (focused) Color(0xFFEBBE8C) else Color(0xFFACA6C9),
                            modifier = Modifier.size(if (compactHome) 16.dp else 21.dp)
                        )
                        Text(
                            label,
                            color = if (focused) Color(0xFFEBBE8C) else Color.White,
                            fontSize = if (compactHome) 8.sp else 11.sp,
                            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        } else {
            AlternativeHomeDesign(
                design = uiPrefs.appDesign.coerceIn(1, 3), compact = compactHome,
                brandTitle = uiPrefs.brandTitle, timeText = timeText, dateText = dateText,
                showClock = uiPrefs.showClock, showDate = uiPrefs.showDate,
                imageUrl = uiPrefs.wallpaperUrl.ifBlank { wallpaperUrls[wallpaperIndex] },
                headline = when { filmsList.isNotEmpty() -> filmsList.first().title; liveList.isNotEmpty() -> "LIVE TV"; else -> "عالم الترفيه بين يديك" },
                liveList = liveList, filmsList = filmsList, seriesList = seriesList,
                showFilmsRow = uiPrefs.showFilmsRow, showSeriesRow = uiPrefs.showSeriesRow,
                onSettings = { initialSettingsSection = null; showSettings = true },
                onPlaylist = { initialSettingsSection = "PLAYLIST"; showSettings = true },
                onTransfer = { initialSettingsSection = "TRANSFERT"; showSettings = true },
                onCategory = { key -> when (key) { "RADIO" -> showRadio = true; else -> { if (key == "FILMS") filmsWithSeriesActive = false; selectedMenu = key } } },
                onPlay = { playingItem = it }
            )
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
}


@Composable
private fun DesignCategoryCard(key: String, title: String, icon: ImageVector, design: Int, compact: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember(key, design) { mutableStateOf(false) }
    val accent = when (design) { 1 -> Color(0xFF2FE3D8); 2 -> Color(0xFFF2C58C); else -> Color(0xFFA99BFF) }
    val shape = when (design) { 1 -> RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 4.dp); 2 -> RoundedCornerShape(20.dp); else -> RoundedCornerShape(8.dp) }
    val brush = when (design) {
        1 -> Brush.verticalGradient(listOf(Color(0xFF144A4A), Color(0xFF0B1730)))
        2 -> Brush.linearGradient(listOf(Color(0xFF5A3A1E), Color(0xFF1A1430), Color(0xFF0C0B18)))
        else -> Brush.linearGradient(listOf(Color(0xFF35216A), Color(0xFF1B1438), Color(0xFF0E0D1C)))
    }
    Column(modifier.height(if (compact) 62.dp else 92.dp).onFocusChanged { focused = it.isFocused }.focusable()
        .clip(shape).background(brush).border(if (focused) 2.dp else 1.dp, accent.copy(alpha = if (focused) 1f else 0.55f), shape)
        .clickable(onClick = onClick).padding(horizontal = 5.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = title, tint = if (focused) Color(0xFFFFE1B8) else accent, modifier = Modifier.size(if (compact) 20.dp else 27.dp))
        Spacer(Modifier.height(4.dp))
        Text(title, color = Color(0xFFF7F1E8), fontSize = if (compact) 9.sp else 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun DesignHeroPanel(modifier: Modifier = Modifier, imageUrl: String, headline: String, design: Int, compact: Boolean, onWatch: () -> Unit) {
    val accent = when (design) { 1 -> Color(0xFF2FE3D8); 2 -> Color(0xFFF2C58C); else -> Color(0xFFA99BFF) }
    val shape = when (design) { 1 -> RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomEnd = 20.dp, bottomStart = 6.dp); 2 -> RoundedCornerShape(24.dp); else -> RoundedCornerShape(14.dp) }
    Box(modifier.clip(shape).background(Color(0xFF0B0E26)).border(1.5.dp, accent.copy(alpha = 0.85f), shape)) {
        AsyncImage(model = imageUrl, contentDescription = "ALIN4K featured", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x11000000), Color(0xDD0B0E26)))))
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Brush.horizontalGradient(listOf(accent, Color(0xFFF0508C), Color(0xFF2FE3D8)))))
        Column(Modifier.align(Alignment.BottomStart).padding(if (compact) 10.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("ALIN4K  •  AURORA DUNES", color = accent, fontSize = if (compact) 8.sp else 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
            Text(headline, color = Color(0xFFF7F1E8), fontSize = if (compact) 15.sp else 23.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Button(onClick = onWatch, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0B0E26)),
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 5.dp), shape = RoundedCornerShape(if (design == 2) 50.dp else 10.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp)); Text("REGARDER", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun AlternativeHomeDesign(
    design: Int, compact: Boolean, brandTitle: String, timeText: String, dateText: String,
    showClock: Boolean, showDate: Boolean, imageUrl: String, headline: String,
    liveList: List<MediaItem>, filmsList: List<MediaItem>, seriesList: List<MediaItem>,
    showFilmsRow: Boolean, showSeriesRow: Boolean,
    onSettings: () -> Unit, onPlaylist: () -> Unit, onTransfer: () -> Unit,
    onCategory: (String) -> Unit, onPlay: (MediaItem) -> Unit
) {
    val categories = listOf(
        Triple("LIVE TV", Icons.Default.Tv, "مباشر"), Triple("FILMS", Icons.Default.Movie, "أفلام"),
        Triple("SÉRIES", Icons.Default.VideoLibrary, "مسلسلات"), Triple("SPORT", Icons.Default.SportsSoccer, "رياضة"),
        Triple("KIDS", Icons.Default.ChildCare, "أطفال"), Triple("RADIO", Icons.Default.Radio, "راديو")
    )
    val accent = when (design) { 1 -> Color(0xFF4DD0BA); 2 -> Color(0xFFE7B175); else -> Color(0xFFC0A3F8) }
    val pad = if (compact) 9.dp else 22.dp
    val headingSize = if (compact) 18.sp else 26.sp
    when (design) {
        1 -> {
            // TV GUIDE: persistent vertical rail and a wide viewing area.
            Row(Modifier.fillMaxSize().padding(pad), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.width(if (compact) 92.dp else 158.dp).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                    .background(Color(0xE9131125)).border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)).padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("ALIN4K", color = accent, fontSize = if (compact) 13.sp else 21.sp, fontWeight = FontWeight.Black)
                    Text("TV GUIDE", color = Color.White.copy(alpha = 0.7f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    categories.forEach { item -> DesignCategoryCard(item.first, item.third, item.second, design, true, Modifier.fillMaxWidth()) { onCategory(item.first) } }
                    Spacer(Modifier.weight(1f))
                    HomeQuickAction(Modifier.fillMaxWidth(), "الاشتراكات", "إدارة", Icons.Default.PlaylistPlay, onPlaylist)
                    HomeQuickAction(Modifier.fillMaxWidth(), "الإعدادات", "تصميم", Icons.Default.Settings, onSettings)
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("دليل المشاهدة", color = Color.White, fontSize = headingSize, fontWeight = FontWeight.ExtraBold)
                            Text(listOfNotNull(dateText.takeIf { showDate }, timeText.takeIf { showClock }).joinToString("  •  "), color = accent, fontSize = 10.sp)
                        }
                        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = accent) }
                    }
                    DesignHeroPanel(Modifier.weight(0.55f).fillMaxWidth(), imageUrl, headline, design, compact) { onCategory("LIVE TV") }
                    Column(Modifier.weight(0.45f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        CircularMediaRow("القنوات المباشرة", liveList.take(12), accentColor = accent, onItemClick = onPlay)
                        if (showFilmsRow) CircularMediaRow("أحدث الأفلام", filmsList.take(10), accentColor = accent, onItemClick = onPlay)
                    }
                }
            }
        }
        2 -> {
            // POSTER WALL: feature banner above a six-tile poster grid.
            Column(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BrandLogo(brandTitle, accent, Color.White, if (compact) 21 else 29, if (compact) 25 else 34)
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("POSTER WALL", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
                        Text(listOfNotNull(dateText.takeIf { showDate }, timeText.takeIf { showClock }).joinToString("  •  "), color = Color.White, fontSize = 10.sp)
                    }
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = accent) }
                }
                DesignHeroPanel(Modifier.fillMaxWidth().weight(0.42f), imageUrl, headline, design, compact) { onCategory("FILMS") }
                Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (row in 0..1) {
                        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            categories.subList(row * 3, row * 3 + 3).forEach { item ->
                                DesignCategoryCard(item.first, item.third, item.second, design, compact, Modifier.weight(1f)) { onCategory(item.first) }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        HomeQuickAction(Modifier.weight(1f), "الاشتراكات", "إدارة", Icons.Default.PlaylistPlay, onPlaylist)
                        HomeQuickAction(Modifier.weight(1f), "نقل الاشتراك", "QR / PIN", Icons.Default.QrCode2, onTransfer)
                    }
                }
            }
        }
        else -> {
            // SPLIT STREAM: asymmetric editorial layout with feature panel and content rails.
            Row(Modifier.fillMaxSize().padding(pad), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(0.54f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        BrandLogo(brandTitle, accent, Color.White, if (compact) 18 else 25, if (compact) 22 else 30)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = accent) }
                    }
                    DesignHeroPanel(Modifier.weight(0.66f).fillMaxWidth(), imageUrl, headline, design, compact) { onCategory("LIVE TV") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        HomeQuickAction(Modifier.weight(1f), "اشتراكات", "Playlist", Icons.Default.PlaylistPlay, onPlaylist)
                        HomeQuickAction(Modifier.weight(1f), "نقل", "QR / PIN", Icons.Default.QrCode2, onTransfer)
                    }
                }
                Column(Modifier.weight(0.46f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("اكتشف ALIN4K", color = Color.White, fontSize = headingSize, fontWeight = FontWeight.ExtraBold)
                    Text(listOfNotNull(dateText.takeIf { showDate }, timeText.takeIf { showClock }).joinToString("  •  "), color = accent, fontSize = 10.sp)
                    for (row in 0..1) {
                        Row(Modifier.fillMaxWidth().weight(0.68f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            categories.subList(row * 3, row * 3 + 3).forEach { item ->
                                DesignCategoryCard(item.first, item.third, item.second, design, compact, Modifier.weight(1f)) { onCategory(item.first) }
                            }
                        }
                    }
                    CircularMediaRow("القنوات", liveList.take(8), accentColor = accent, onItemClick = onPlay)
                    if (showFilmsRow) CircularMediaRow("الأفلام", filmsList.take(8), accentColor = accent, onItemClick = onPlay)
                    if (showSeriesRow) CircularMediaRow("المسلسلات", seriesList.take(8), accentColor = accent, onItemClick = onPlay)
                }
            }
        }
    }
}

@Composable
private fun HomeCategoryTile(
    modifier: Modifier = Modifier,
    key: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    compact: Boolean,
    onClick: () -> Unit
) {
    var focused by remember(key) { mutableStateOf(false) }
    val accent = when (key) {
        "LIVE TV" -> Color(0xFF2FE3D8)
        "FILMS" -> Color(0xFFF0508C)
        "SÉRIES" -> Color(0xFFA99BFF)
        "SPORT" -> Color(0xFFF2C58C)
        "KIDS" -> Color(0xFFFFB86B)
        else -> Color(0xFF8FF2E2)
    }
    val shape = if (compact) RoundedCornerShape(14.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomEnd = 24.dp, bottomStart = 8.dp)
    Column(
        modifier = modifier
            .height(if (compact) 106.dp else 132.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (focused) listOf(accent.copy(alpha = 0.42f), Color(0xFF2D2654), Color(0xFF121124))
                    else listOf(accent.copy(alpha = 0.20f), Color(0xFF1B1736), Color(0xFF0E0D1C))
                )
            )
            .border(if (focused) 2.5.dp else 1.dp, if (focused) Color(0xFFFFE1B8) else accent.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = if (compact) 8.dp else 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 37.dp else 49.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (focused) 0.30f else 0.15f))
                .border(1.2.dp, accent.copy(alpha = if (focused) 0.95f else 0.60f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = if (focused) Color(0xFFFFE1B8) else accent, modifier = Modifier.size(if (compact) 23.dp else 30.dp))
        }
        Spacer(Modifier.height(if (compact) 5.dp else 8.dp))
        Text(title, color = Color(0xFFF7F1E8), fontSize = if (compact) 11.sp else 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(subtitle, color = if (focused) accent else Color(0xFFB9B3DA), fontSize = if (compact) 8.sp else 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, maxLines = 1)
    }
}

@Composable
private fun HomeHeroPanel(
    modifier: Modifier = Modifier,
    imageUrl: String,
    headline: String,
    loading: Boolean,
    compact: Boolean,
    onWatch: () -> Unit
) {
    val accent = Color(0xFFF2C58C)
    val teal = Color(0xFF2FE3D8)
    val shape = RoundedCornerShape(
        topStart = if (compact) 20.dp else 30.dp,
        topEnd = if (compact) 8.dp else 12.dp,
        bottomEnd = if (compact) 20.dp else 30.dp,
        bottomStart = if (compact) 8.dp else 12.dp
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0B0E26))
            .border(1.4.dp, Brush.linearGradient(listOf(teal, accent, Color(0xFFF0508C))), shape)
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = "خلفية ALIN KATKÁ 4K",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xE60B0E26), Color(0xA60B0E26), Color(0x260B0E26)))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x1A0B0E26), Color(0x330B0E26), Color(0xF00B0E26)))))
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp)
                .background(Brush.horizontalGradient(listOf(teal, Color(0xFFA99BFF), Color(0xFFF0508C), accent)))
        )
        Row(
            modifier = Modifier.align(Alignment.TopStart).padding(if (compact) 9.dp else 15.dp)
                .clip(RoundedCornerShape(50)).background(Color(0xCC0B0E26))
                .border(1.dp, teal.copy(alpha = 0.65f), RoundedCornerShape(50))
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(if (compact) 6.dp else 8.dp).clip(CircleShape).background(teal))
            Spacer(Modifier.width(6.dp))
            Text("AURORA DUNES", color = Color(0xFF8FF2E2), fontSize = if (compact) 8.sp else 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
        }
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(if (compact) 9.dp else 15.dp)
                .clip(RoundedCornerShape(50)).background(Color(0xCC0B0E26))
                .border(1.dp, accent, RoundedCornerShape(50))
                .padding(horizontal = if (compact) 9.dp else 14.dp, vertical = if (compact) 5.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Star, contentDescription = null, tint = accent, modifier = Modifier.size(if (compact) 13.dp else 18.dp))
            Spacer(Modifier.width(5.dp))
            Text("ALIN KATKÁ 4K", color = Color(0xFFF7F1E8), fontSize = if (compact) 9.sp else 12.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(if (compact) 13.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
        ) {
            Text("عالم الترفيه بين يديك", color = accent, fontSize = if (compact) 13.sp else 19.sp, fontWeight = FontWeight.Bold)
            Text(
                headline,
                color = Color(0xFFF7F1E8),
                fontSize = if (compact) 19.sp else 31.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (loading) "جاري تحميل محتوى اشتراكك..." else "قنوات مباشرة  •  أفلام  •  مسلسلات  •  رياضة",
                color = Color(0xFFDAD5F3),
                fontSize = if (compact) 9.sp else 13.sp,
                maxLines = 1
            )
            Button(
                onClick = onWatch,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0B0E26)),
                contentPadding = PaddingValues(horizontal = if (compact) 14.dp else 20.dp, vertical = if (compact) 4.dp else 8.dp),
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(if (compact) 15.dp else 20.dp))
                Spacer(Modifier.width(5.dp))
                Text("شاهد الآن", fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 10.sp else 13.sp)
            }
        }
    }
}

@Composable
private fun HomeQuickAction(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    var focused by remember(title) { mutableStateOf(false) }
    val accent = Color(0xFFF2C58C)
    val teal = Color(0xFF2FE3D8)
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomEnd = 16.dp, bottomStart = 6.dp)
    Row(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    if (focused) listOf(Color(0xFF5A3E2A), Color(0xFF2A2458))
                    else listOf(Color(0xE61B1940), Color(0xE7111024))
                )
            )
            .border(if (focused) 2.dp else 1.dp, if (focused) Color(0xFFFFE1B8) else accent.copy(alpha = 0.38f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(3.dp).height(26.dp).clip(RoundedCornerShape(50)).background(if (focused) teal else accent.copy(alpha = 0.75f)))
        Spacer(Modifier.width(7.dp))
        Box(
            Modifier.size(if (title == "الإعدادات" && subtitle == "تخصيص") 30.dp else 37.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = if (focused) teal else accent, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = if (focused) Color(0xFFFFE1B8) else Color(0xFFF7F1E8), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Color(0xFFB9B3DA), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = accent.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun HomeFeatureChip(
    modifier: Modifier = Modifier,
    text: String,
    icon: ImageVector
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC0B0E26))
            .border(1.dp, Color(0xFF2FE3D8).copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color(0xFF8FF2E2), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = Color(0xFFF7F1E8), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun DrawScope.drawAuroraDunes() {
    val w = size.width
    val h = size.height
    val unit = w / 100f
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF05071A),
                0.30f to Color(0xFF0D1136),
                0.54f to Color(0xFF271B56),
                0.64f to Color(0xFF5B2A58),
                0.74f to Color(0xFF9A4F58),
                0.84f to Color(0xFF3A2350),
                1.00f to Color(0xFF070A1C)
            )
        )
    )
    // Deterministic star field
    for (i in 0 until 34) {
        val fx = ((i * 37 + 11) % 100) / 100f
        val fy = ((i * 23 + 7) % 52) / 100f
        val starColor = when (i % 5) { 0 -> Color(0xFFF2C58C); 1 -> Color(0xFF8FF2E2); else -> Color(0xFFFFFFFF) }
        drawCircle(
            color = starColor,
            radius = (0.9f + (i % 3) * 0.55f) * unit,
            center = Offset(fx * w, fy * h),
            alpha = 0.30f + (i % 4) * 0.12f
        )
    }
    // Aurora ribbon A — teal to lilac
    val ribbonA = Path().apply {
        moveTo(-0.05f * w, 0.30f * h)
        cubicTo(0.18f * w, 0.12f * h, 0.38f * w, 0.42f * h, 0.62f * w, 0.27f * h)
        cubicTo(0.80f * w, 0.16f * h, 0.93f * w, 0.34f * h, 1.05f * w, 0.29f * h)
        lineTo(1.05f * w, 0.41f * h)
        cubicTo(0.92f * w, 0.46f * h, 0.80f * w, 0.30f * h, 0.62f * w, 0.38f * h)
        cubicTo(0.38f * w, 0.50f * h, 0.18f * w, 0.28f * h, -0.05f * w, 0.42f * h)
        close()
    }
    drawPath(
        ribbonA,
        Brush.horizontalGradient(
            listOf(Color(0x002FE3D8), Color(0xB32FE3D8), Color(0x998FF2E2), Color(0x887B6BFF), Color(0x002FE3D8)),
            startX = 0f, endX = w
        ),
        alpha = 0.72f
    )
    // Aurora ribbon B — violet to magenta
    val ribbonB = Path().apply {
        moveTo(-0.05f * w, 0.42f * h)
        cubicTo(0.22f * w, 0.30f * h, 0.40f * w, 0.52f * h, 0.66f * w, 0.36f * h)
        cubicTo(0.82f * w, 0.26f * h, 0.94f * w, 0.44f * h, 1.05f * w, 0.38f * h)
        lineTo(1.05f * w, 0.50f * h)
        cubicTo(0.92f * w, 0.55f * h, 0.80f * w, 0.40f * h, 0.62f * w, 0.47f * h)
        cubicTo(0.40f * w, 0.60f * h, 0.20f * w, 0.40f * h, -0.05f * w, 0.52f * h)
        close()
    }
    drawPath(
        ribbonB,
        Brush.horizontalGradient(
            listOf(Color(0x006E5BFF), Color(0xAA6E5BFF), Color(0xAAF0508C), Color(0x88F2C58C), Color(0x00F0508C)),
            startX = 0f, endX = w
        ),
        alpha = 0.55f
    )
    // Crisp aurora vein
    val vein = Path().apply {
        moveTo(-0.05f * w, 0.30f * h)
        cubicTo(0.18f * w, 0.12f * h, 0.38f * w, 0.42f * h, 0.62f * w, 0.27f * h)
        cubicTo(0.80f * w, 0.16f * h, 0.93f * w, 0.34f * h, 1.05f * w, 0.29f * h)
    }
    drawPath(
        vein,
        Brush.horizontalGradient(
            listOf(Color(0x002FE3D8), Color(0xCC8FF2E2), Color(0xCCF0508C), Color(0x00F2C58C)),
            startX = 0f, endX = w
        ),
        style = Stroke(width = 1.6f * unit, cap = StrokeCap.Round)
    )
    // Low sun over the dunes
    val sunX = w * 0.78f
    val sunY = h * 0.635f
    val sunR = (minOf(w, h) * 0.052f).coerceAtLeast(10f)
    drawCircle(Color(0xFFF2C58C), radius = sunR * 3.2f, center = Offset(sunX, sunY), alpha = 0.10f)
    drawCircle(Color(0xFFF2C58C), radius = sunR * 1.9f, center = Offset(sunX, sunY), alpha = 0.16f)
    drawCircle(Color(0xFFFFE1B8), radius = sunR, center = Offset(sunX, sunY), alpha = 0.92f)

    // Layered dunes
    val duneBack = Path().apply {
        moveTo(0f, 0.68f * h)
        cubicTo(0.16f * w, 0.60f * h, 0.30f * w, 0.71f * h, 0.47f * w, 0.665f * h)
        cubicTo(0.64f * w, 0.62f * h, 0.79f * w, 0.70f * h, w, 0.67f * h)
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(duneBack, Brush.verticalGradient(listOf(Color(0xFF3F2768), Color(0xFF160F33)), startY = 0.60f * h, endY = h))
    val rimBack = Path().apply {
        moveTo(0f, 0.68f * h)
        cubicTo(0.16f * w, 0.60f * h, 0.30f * w, 0.71f * h, 0.47f * w, 0.665f * h)
        cubicTo(0.64f * w, 0.62f * h, 0.79f * w, 0.70f * h, w, 0.67f * h)
    }
    drawPath(
        rimBack,
        Brush.horizontalGradient(listOf(Color(0x00F2C58C), Color(0xCCFFE1B8), Color(0x99D9834E), Color(0x00F2C58C)), startX = 0f, endX = w),
        style = Stroke(width = 1.6f * unit, cap = StrokeCap.Round),
        alpha = 0.85f
    )
    val duneMid = Path().apply {
        moveTo(0f, 0.76f * h)
        cubicTo(0.18f * w, 0.70f * h, 0.34f * w, 0.82f * h, 0.56f * w, 0.755f * h)
        cubicTo(0.74f * w, 0.70f * h, 0.88f * w, 0.80f * h, w, 0.74f * h)
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(duneMid, Brush.verticalGradient(listOf(Color(0xFF261B52), Color(0xFF0D0A24)), startY = 0.70f * h, endY = h))
    val duneFront = Path().apply {
        moveTo(0f, 0.86f * h)
        cubicTo(0.20f * w, 0.80f * h, 0.42f * w, 0.92f * h, 0.68f * w, 0.855f * h)
        cubicTo(0.82f * w, 0.82f * h, 0.92f * w, 0.87f * h, w, 0.845f * h)
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(duneFront, Brush.verticalGradient(listOf(Color(0xFF130E30), Color(0xFF070A1C)), startY = 0.80f * h, endY = h))
    val rimFront = Path().apply {
        moveTo(0f, 0.86f * h)
        cubicTo(0.20f * w, 0.80f * h, 0.42f * w, 0.92f * h, 0.68f * w, 0.855f * h)
        cubicTo(0.82f * w, 0.82f * h, 0.92f * w, 0.87f * h, w, 0.845f * h)
    }
    drawPath(rimFront, Color(0xFFF2C58C), style = Stroke(width = 1.4f * unit, cap = StrokeCap.Round), alpha = 0.38f)
}

@Composable
private fun Alin4kBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) { drawAuroraDunes() }
}

@Composable
fun CircularMediaRow(
    title: String,
    items: List<MediaItem>,
    titleColor: Color = Color.White,
    itemTextColor: Color = Color.White,
    accentColor: Color = Color(0xFF0FF2EC),
    highlightBorder: Boolean = false,
    showImages: Boolean = true,
    onTitleClick: (() -> Unit)? = null,
    onRowFocused: ((Boolean) -> Unit)? = null,
    onItemClick: (MediaItem) -> Unit
) {
    val compactPosters = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    val posterWidth = if (compactPosters) 76.dp else 84.dp
    val posterHeight = if (compactPosters) 106.dp else 118.dp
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
        LazyRow(horizontalArrangement = Arrangement.spacedBy(if (compactPosters) 9.dp else 14.dp, Alignment.CenterHorizontally)) {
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
                        highlightBorder && isSeriesItem -> Color(0xFF49F1F5)
                        highlightBorder -> Color(0xFFE5AE6C)
                        else -> accentColor.copy(alpha = 0.7f)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(posterWidth + 8.dp)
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
                        .background(Brush.linearGradient(listOf(palette.accent.copy(alpha = 0.28f), Color(0xFF1D193B))))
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
                                            .background(Color(0xFF1D193B))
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
    var receiverExpiresAt by remember { mutableLongStateOf(0L) }
    var senderPin by remember { mutableStateOf("") }
    var pairingBusy by remember { mutableStateOf(false) }
    var pairingMessage by remember { mutableStateOf<String?>(null) }
    var incomingPending by remember { mutableStateOf(false) }
    var transferProfile by remember { mutableStateOf(currentSub?.takeUnless { it.isOfficial } ?: savedProfiles.firstOrNull { !it.isOfficial }) }
    // Declared before the QR activity callback so the callback can navigate safely.
    var selectedSection by remember(initialSection) { mutableStateOf(initialSection) }

    var subName by remember { mutableStateOf(currentSub?.name ?: "ALIN4K") }
    var serverUrl by remember { mutableStateOf(currentSub?.takeUnless { it.isOfficial }?.serverUrl.orEmpty()) }
    var username by remember { mutableStateOf(currentSub?.takeUnless { it.isOfficial }?.username.orEmpty()) }
    var password by remember { mutableStateOf(currentSub?.takeUnless { it.isOfficial }?.password.orEmpty()) }

    fun applySmartSubscription(raw: String, explicit: Boolean): Boolean {
        val manager = SubscriptionManager(context)
        val parsed = manager.parsePastedText(raw, "", allowFreeText = explicit)
        if (parsed == null) {
            if (explicit) {
                val message = if (manager.isStalkerPaste(raw)) {
                    "هذا الرابط خاص ببوابة Stalker/MAC، وALIN4K يدعم حالياً Xtream و M3U فقط."
                } else {
                    "لم يتم التعرف على اشتراك في هذا النص. تأكد من الرابط أو البيانات."
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
            return false
        }
        selectedType = parsed.type
        if (parsed.serverUrl.isNotBlank()) serverUrl = parsed.serverUrl
        if (parsed.username.isNotBlank()) username = parsed.username
        if (parsed.password.isNotBlank()) password = parsed.password
        if (subName.isBlank() || subName == "ALIN4K") subName = parsed.name
        testMessage = null
        isNewProfile = true
        editingProfile = null
        Toast.makeText(
            context,
            if (parsed.type == "Xtream") "تم اكتشاف اشتراك Xtream وملء الخانات." else "تم اكتشاف رابط M3U وملء الخانات.",
            Toast.LENGTH_SHORT
        ).show()
        return true
    }

    val hasCamera = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val raw = result.contents?.trim().orEmpty()
        if (raw.isNotBlank()) {
            val parsed = SubscriptionManager(context).parsePastedText(raw, "", allowFreeText = true)
            if (parsed != null) {
                selectedType = parsed.type
                serverUrl = parsed.serverUrl
                username = parsed.username
                password = parsed.password
                if (parsed.name.isNotBlank()) subName = parsed.name.removeSuffix(" Xtream").removeSuffix(" M3U").ifBlank { "ALIN4K" }
                // A scanned QR imports a new profile. Always take the user to
                // PLAYLIST so the Save action validates and persists the decoded data.
                isNewProfile = true
                editingProfile = null
                selectedSection = "PLAYLIST"
                testMessage = null
                Toast.makeText(context, "تمت قراءة QR. راجع البيانات ثم احفظ الاشتراك.", Toast.LENGTH_LONG).show()
            } else {
                val message = if (SubscriptionManager(context).isStalkerPaste(raw)) {
                    "رمز QR خاص ببوابة Stalker/MAC، وALIN4K يدعم حالياً Xtream و M3U فقط."
                } else {
                    "رمز QR غير معروف. استعمل QR خاصاً باشتراك ALIN4K أو رابط M3U/Xtream."
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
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
    val brandTitle = "ALIN4K"
    var use24Hour by remember { mutableStateOf(currentUiPrefs.use24HourFormat) }
    var showClock by remember { mutableStateOf(currentUiPrefs.showClock) }
    var showDate by remember { mutableStateOf(currentUiPrefs.showDate) }
    var showFilmsRow by remember { mutableStateOf(currentUiPrefs.showFilmsRow) }
    var showSeriesRow by remember { mutableStateOf(currentUiPrefs.showSeriesRow) }
    var colorPreset by remember { mutableStateOf(currentUiPrefs.textColorPreset.coerceIn(0, textPalettes.lastIndex)) }
    var selectedWallpaper by remember { mutableStateOf(currentUiPrefs.wallpaperUrl) }
    var selectedDesign by remember { mutableIntStateOf(currentUiPrefs.appDesign.coerceIn(0, 3)) }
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

    LaunchedEffect(receiverPin, receiverToken, receiverExpiresAt) {
        if (receiverPin.isNotBlank() && receiverToken.isNotBlank() && receiverExpiresAt > 0L) {
            incomingPending = false
            while (System.currentTimeMillis() < receiverExpiresAt && !incomingPending) {
                val result = runCatching { pairingClient.status(receiverPin, receiverToken) }
                if (result.isSuccess && result.getOrNull()?.pending == true) {
                    incomingPending = true
                    pairingMessage = "وصل طلب النقل. راجع الجهاز المرسل ثم وافق على الاستيراد."
                    break
                }
                if (result.isFailure) {
                    pairingMessage = "تعذر متابعة حالة الرمز: " +
                        (result.exceptionOrNull()?.message ?: "تحقق من الإنترنت.")
                    break
                }
                delay(1500L)
            }
            if (!incomingPending && System.currentTimeMillis() >= receiverExpiresAt) {
                pairingMessage = "انتهت صلاحية الرمز. أنشئ رمز استقبال جديداً."
                receiverPin = ""
                receiverToken = ""
                receiverExpiresAt = 0L
            }
        }
    }

    val navy = Color(0xFF141328)
    val cardBlue = Color(0xFF1D193B)
    val gold = Color(0xFFE7B175)
    val sections = listOf(
        Triple("PLAYLIST", "إضافة الاشتراكات وتعديلها وحذفها", Icons.Default.PlaylistPlay),
        Triple("FONDS D'ÉCRAN", "خلفيات سينمائية ومساجد وطبيعة وملاعب", Icons.Default.Wallpaper),
        Triple("TRANSFERT", "نقل الاشتراك إلى جهاز آخر عبر QR أو PIN", Icons.Default.SwapHoriz),
        Triple("APPARENCE", "الألوان والمظهر السينمائي", Icons.Default.Palette),
        Triple("DESIGN", "أربعة تصاميم كاملة للشاشة الرئيسية", Icons.Default.DashboardCustomize),
        Triple("HEURE", "الساعة والتاريخ", Icons.Default.Schedule),
        Triple("ACCUEIL", "تنظيم عناصر الشاشة الرئيسية", Icons.Default.Home),
        Triple("À PROPOS", "معلومات وإصدار تطبيق ALIN4K", Icons.Default.Info)
    )

    fun saveSettings() {
        if (isTesting) return
        // Appearance, clock, home and wallpaper settings must be saveable
        // even when the user has not configured a playlist yet.
        if (selectedSection != "PLAYLIST") {
            val prefs = AppUiPrefs(
                brandTitle = brandTitle.trim().ifBlank { "ALIN4K" },
                use24HourFormat = use24Hour,
                showClock = showClock,
                showDate = showDate,
                showFilmsRow = showFilmsRow,
                showSeriesRow = showSeriesRow,
                textColorPreset = colorPreset,
                wallpaperUrl = selectedWallpaper,
            appDesign = selectedDesign
            )
            onSaveSubAndPrefs(null, prefs, themeChoice, null)
            return
        }
        if (editingProfile?.isOfficial == true) {
            val prefs = AppUiPrefs(
                brandTitle = brandTitle.trim().ifBlank { "ALIN4K" },
                use24HourFormat = use24Hour,
                showClock = showClock,
                showDate = showDate,
                showFilmsRow = showFilmsRow,
                showSeriesRow = showSeriesRow,
                textColorPreset = colorPreset,
                wallpaperUrl = selectedWallpaper,
            appDesign = selectedDesign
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
            wallpaperUrl = selectedWallpaper,
        appDesign = selectedDesign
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


    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth(0.97f)
                .fillMaxHeight(0.93f)
                .widthIn(max = 1000.dp)
                .clip(RoundedCornerShape(27.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF17142F), Color(0xFF131226), Color(0xFF100F20))))
                .border(1.dp, Color(0xFF5A5185), RoundedCornerShape(27.dp))
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(45.dp).clip(RoundedCornerShape(15.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF31AAAA), Color(0xFF382F68), Color(0xFF1D193B)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("ALIN4K  •  CONTROL CENTER", color = Color(0xFF6AE1DD), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.15.sp)
                    Text(if (selectedSection == null) "مركز إعدادات التطبيق" else "إعدادات ALIN4K", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (selectedSection == null) "تحكم كامل في تجربة المشاهدة" else "تعديل الخيارات وحفظ التغييرات", color = Color(0xFFAAA4C7), fontSize = 10.sp)
                }
                if (selectedSection == "PLAYLIST") {
                    IconButton(onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) {
                            applySmartSubscription(pasted, true)
                        } else {
                            Toast.makeText(context, "Le presse-papiers est vide", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.ContentPaste, contentDescription = "Coller", tint = Color(0xFFE7B175))
                    }
                }
                if (selectedSection != null) {
                    IconButton(onClick = { selectedSection = null }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color(0xFFB9B0E8))
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق الإعدادات", tint = Color(0xFFB9B0E8))
                }
            }
            Divider(color = Color(0xFF3B316D))
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 17.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {

                if (selectedSection == null) {
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF352C62), Color(0xFF1D193B), Color(0xFF181530))
                                )
                            )
                            .border(1.dp, Color(0xFF42D0CC).copy(alpha = 0.52f), RoundedCornerShape(22.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text("ALIN4K  /  CONTROL CENTER", color = Color(0xFF6AE1DD), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                        Text("كل إعداداتك في مكان واحد", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Text("تحكّم في الاشتراكات والخلفيات والمظهر وتجربة المشاهدة من واجهة واحدة.", color = Color(0xFFACA6C9), fontSize = 12.sp, lineHeight = 19.sp)
                    }

                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1D193B))
                            .border(1.dp, Color(0xFF3F3474), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape)
                                .background(Color(0xFF392F69)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = Color(0xFF6AE1DD), modifier = Modifier.size(23.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (currentSub != null) "الاشتراك النشط" else "لا يوجد اشتراك نشط", color = Color(0xFFACA6C8), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Text(currentSub?.name ?: "أضف اشتراكك للبدء", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (currentSub != null) "متصل" else "إعداد", color = if (currentSub != null) Color(0xFF5BEAD0) else Color(0xFFEBBE8C), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إدارة التطبيق", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.weight(1f))
                        Text("7 أقسام", color = Color(0xFF9D97BF), fontSize = 10.sp)
                    }

                    sections.forEach { (name, _, icon) ->
                        var focused by remember(name) { mutableStateOf(false) }
                        val title = when (name) {
                            "PLAYLIST" -> "الاشتراكات"
                            "FONDS D'ÉCRAN" -> "الخلفيات"
                            "TRANSFERT" -> "نقل الاشتراك"
                            "APPARENCE" -> "المظهر والألوان"
                            "HEURE" -> "الساعة والتاريخ"
                            "ACCUEIL" -> "الشاشة الرئيسية"
                            else -> "حول التطبيق"
                        }
                        val detail = when (name) {
                            "PLAYLIST" -> "إضافة اشتراك أو تعديله أو حذفه"
                            "FONDS D'ÉCRAN" -> "صور سينمائية ومساجد وطبيعة وملاعب"
                            "TRANSFERT" -> "نقل الاشتراك إلى جهاز آخر عبر QR أو PIN"
                            "APPARENCE" -> "تخصيص الألوان وطابع الواجهة"
                            "HEURE" -> "الساعة والتاريخ وطريقة العرض"
                            "ACCUEIL" -> "إظهار أو إخفاء أقسام الشاشة الرئيسية"
                            else -> "معلومات التطبيق ورقم الإصدار"
                        }
                        Row(
                            Modifier.fillMaxWidth()
                                .heightIn(min = 76.dp)
                                .onFocusChanged { focused = it.isFocused }
                                .clip(RoundedCornerShape(17.dp))
                                .background(
                                    if (focused) Brush.linearGradient(listOf(Color(0xFF3B316D), Color(0xFF2F2756)))
                                    else Brush.linearGradient(listOf(Color(0xFF1D193B), Color(0xFF1C1838)))
                                )
                                .border(
                                    if (focused) 2.dp else 1.dp,
                                    if (focused) Color(0xFFE7B175) else Color(0xFF3D3370),
                                    RoundedCornerShape(17.dp)
                                )
                                .clickable { selectedSection = name }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(43.dp).clip(CircleShape)
                                    .background(if (focused) Color(0xFFE7B175).copy(alpha = 0.18f) else Color(0xFF342B61)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = if (focused) Color(0xFFEBBE8C) else Color(0xFFACA6C9), modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(title, color = if (focused) Color(0xFFEBBE8C) else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(detail, color = Color(0xFFACA6C9), fontSize = 10.sp, maxLines = 2, lineHeight = 14.sp, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = "فتح القسم", tint = if (focused) Color(0xFFEBBE8C) else Color(0xFF887FB2), modifier = Modifier.size(23.dp))
                        }
                    }
                    Text("اختر أي قسم للمتابعة. استخدم OK في الريموت أو اضغط على القسم.", color = Color(0xFF9D97BF), fontSize = 10.sp)
                } else {
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(17.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF342B5F), Color(0xFF1D193B), Color(0xFF191532)))
                            )
                            .border(1.dp, Color(0xFF5A5185), RoundedCornerShape(17.dp))
                            .padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("ALIN4K  /  SETTINGS MODULE", color = Color(0xFF6AE1DD), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.25.sp)
                        Text(
                            when (selectedSection) {
                                "PLAYLIST" -> "إدارة الاشتراكات"
                                "FONDS D'ÉCRAN" -> "الخلفيات السينمائية"
                                "TRANSFERT" -> "نقل الاشتراك"
                                "APPARENCE" -> "المظهر والألوان"
                                "HEURE" -> "الساعة والتاريخ"
                                "ACCUEIL" -> "تخصيص الشاشة الرئيسية"
                                else -> "حول ALIN4K"
                            },
                            color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            when (selectedSection) {
                                "PLAYLIST" -> "أدر اشتراكاتك من مكان واحد."
                                "FONDS D'ÉCRAN" -> "اختر خلفية تناسب ذوقك."
                                "TRANSFERT" -> "انقل اشتراكك بأمان إلى جهازك الآخر."
                                "APPARENCE" -> "اضبط الألوان ووضوح النصوص."
                                "HEURE" -> "تحكم في الساعة والتاريخ."
                                "ACCUEIL" -> "اختر العناصر التي تظهر في الرئيسية."
                                else -> "معلومات التطبيق والإصدار المثبت."
                            },
                            color = Color(0xFFACA6C9), fontSize = 10.sp
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    when (selectedSection) {
                    "TRANSFERT" -> {
                        Text("نقل الاشتراك برمز QR", color = gold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "استعمل أسهم الريموت لاختيار الاشتراك. سيظهر الرمز على التلفاز، وامسحه بهاتف الجهاز الآخر.",
                            color = Color(0xFFACA6C9), fontSize = 11.sp
                        )
                        val transferProfiles = savedProfiles.filterNot { it.isOfficial }
                        if (transferProfiles.isEmpty()) {
                            Text("لا يوجد اشتراك شخصي محفوظ. أضف اشتراكاً من قسم PLAYLIST أولاً.", color = Color.White)
                        } else {
                            transferProfiles.forEach { profile ->
                                var focused by remember(profile.type, profile.serverUrl, profile.username) { mutableStateOf(false) }
                                val selected = transferProfile?.let {
                                    it.type == profile.type && it.serverUrl == profile.serverUrl && it.username == profile.username
                                } == true
                                Row(
                                    Modifier.fillMaxWidth()
                                        .onFocusChanged { focused = it.isFocused }
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (focused || selected) gold.copy(alpha = 0.16f) else cardBlue)
                                        .border(
                                            if (focused || selected) 2.dp else 1.dp,
                                            if (focused || selected) gold else Color(0xFF5A5185),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { transferProfile = profile }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlaylistPlay, null, tint = if (focused || selected) gold else Color.White)
                                    Spacer(Modifier.width(9.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(profile.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                        Text(profile.type, color = Color(0xFFACA6C9), fontSize = 10.sp)
                                    }
                                    if (selected) Icon(Icons.Default.CheckCircle, null, tint = gold)
                                }
                            }
                            val chosen = transferProfile?.takeUnless { it.isOfficial } ?: transferProfiles.first()
                            val payload = remember(chosen) {
                                JSONObject().apply {
                                    put("app", "ALIN4K")
                                    put("type", chosen.type)
                                    put("serverUrl", chosen.serverUrl)
                                    put("username", chosen.username)
                                    put("password", chosen.password)
                                    put("name", chosen.name)
                                }.toString()
                            }
                            val transferQr = remember(payload) { createSubscriptionQr(payload) }
                            Column(
                                Modifier.fillMaxWidth().background(cardBlue, RoundedCornerShape(14.dp))
                                    .border(1.dp, gold.copy(alpha = 0.65f), RoundedCornerShape(14.dp)).padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("امسح هذا الرمز من الجهاز الآخر", color = gold, fontWeight = FontWeight.Bold)
                                if (transferQr != null) {
                                    Image(
                                        bitmap = transferQr.asImageBitmap(),
                                        contentDescription = "رمز QR لنقل اشتراك ALIN4K",
                                        modifier = Modifier.size(250.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Text("خلي الشاشة مفتوحة حتى يكمل الجهاز الآخر قراءة الرمز.", color = Color.White, fontSize = 11.sp)
                                } else {
                                    Text("تعذر إنشاء رمز QR لهذا الاشتراك.", color = Color(0xFFF682A8), fontSize = 11.sp)
                                }
                                Text(
                                    "تنبيه أمني: رمز QR يحتوي بيانات الدخول كاملة. اعرضه فقط أمام جهاز تثق به.",
                                    color = Color(0xFFEEC8A1), fontSize = 10.sp
                                )
                            }
                        }
                        if (hasCamera) {
                            OutlinedButton(
                                onClick = {
                                    val options = ScanOptions().apply {
                                        setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                        setPrompt("امسح رمز اشتراك ALIN4K")
                                        setBeepEnabled(false)
                                        setOrientationLocked(false)
                                    }
                                    qrScanner.launch(options)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = gold)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, null)
                                Spacer(Modifier.width(7.dp))
                                Text("مسح QR بالكاميرا")
                            }
                        }

                        Divider(color = Color(0xFF5A5185))
                        Text("النقل عبر PIN — بديل عند تعذر مسح QR", color = gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Column(
                            Modifier.fillMaxWidth().background(cardBlue, RoundedCornerShape(14.dp))
                                .border(1.dp, Color(0xFF5A5185), RoundedCornerShape(14.dp)).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("الجهاز المستقبل", color = gold, fontWeight = FontWeight.Bold)
                            Button(
                                enabled = !pairingBusy,
                                onClick = {
                                    scope.launch {
                                        pairingBusy = true
                                        pairingMessage = null
                                        incomingPending = false
                                        receiverPin = ""
                                        receiverToken = ""
                                        receiverExpiresAt = 0L
                                        try {
                                            val session = pairingClient.createSession()
                                            receiverPin = session.pin
                                            receiverToken = session.receiverToken
                                            receiverExpiresAt = session.expiresAt
                                            pairingMessage = "الرمز صالح لمدة 120 ثانية. اترك هذه الشاشة مفتوحة."
                                        } catch (error: Exception) {
                                            pairingMessage = error.message ?: "تعذر إنشاء رمز الاستقبال."
                                        } finally {
                                            pairingBusy = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = navy)
                            ) {
                                if (pairingBusy) CircularProgressIndicator(Modifier.size(16.dp), color = navy, strokeWidth = 2.dp)
                                else Icon(Icons.Default.QrCode2, contentDescription = null)
                                Spacer(Modifier.width(7.dp))
                                Text("إنشاء رمز استقبال")
                            }
                            if (receiverPin.isNotBlank()) {
                                Text(
                                    receiverPin.chunked(3).joinToString(" "),
                                    color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 5.sp
                                )
                            }
                            if (incomingPending && receiverToken.isNotBlank()) {
                                Text("وصل طلب نقل وينتظر موافقتك.", color = Color(0xFF5BEAD0), fontWeight = FontWeight.SemiBold)
                                OutlinedButton(
                                    enabled = !pairingBusy,
                                    onClick = {
                                        scope.launch {
                                            pairingBusy = true
                                            try {
                                                val received = pairingClient.acceptAndReceive(receiverPin, receiverToken)
                                                manager.saveSubscription(received)
                                                savedProfiles = manager.getSubscriptions()
                                                Toast.makeText(context, "تمت الموافقة واستيراد الاشتراك.", Toast.LENGTH_LONG).show()
                                                onSaveSubAndPrefs(received, currentUiPrefs, themeChoice, null)
                                            } catch (error: Exception) {
                                                pairingMessage = error.message ?: "تعذر استيراد الاشتراك."
                                            } finally {
                                                pairingBusy = false
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = gold)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(7.dp))
                                    Text("موافقة واستيراد الاشتراك")
                                }
                            }
                            Text("الجهاز المرسل", color = gold, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = senderPin,
                                onValueChange = { value -> senderPin = value.filter { it.isDigit() }.take(6) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("رمز PIN من 6 أرقام") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = gold,
                                    unfocusedBorderColor = Color(0xFF645A93),
                                    focusedLabelColor = gold,
                                    unfocusedLabelColor = Color(0xFFACA6C9),
                                    cursorColor = gold
                                )
                            )
                            Button(
                                enabled = !pairingBusy && senderPin.length == 6 && savedProfiles.any { !it.isOfficial },
                                onClick = {
                                    val chosen = transferProfile?.takeUnless { it.isOfficial }
                                        ?: savedProfiles.firstOrNull { !it.isOfficial }
                                    if (chosen == null) {
                                        pairingMessage = "أضف اشتراكاً أولاً من قسم PLAYLIST."
                                    } else {
                                        scope.launch {
                                            pairingBusy = true
                                            pairingMessage = null
                                            try {
                                                pairingClient.send(senderPin, chosen)
                                                pairingMessage = "تم إرسال طلب النقل. وافق على الجهاز المستقبل لإكمال العملية."
                                                senderPin = ""
                                            } catch (error: Exception) {
                                                pairingMessage = error.message ?: "فشل إرسال الاشتراك."
                                            } finally {
                                                pairingBusy = false
                                            }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3D3370), contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null)
                                Spacer(Modifier.width(7.dp))
                                Text("إرسال الاشتراك عبر PIN")
                            }
                            pairingMessage?.let {
                                Text(it, color = if (incomingPending) Color(0xFF5BEAD0) else Color(0xFFF0CEA9), fontSize = 11.sp)
                            }
                        }
                    }
                    "PLAYLIST" -> {
                        Text("MES ABONNEMENTS  •  ${savedProfiles.size}", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        if (savedProfiles.isEmpty()) {
                            Text("Aucun abonnement enregistré", color = Color(0xFFACA6C9), fontSize = 11.sp)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                savedProfiles.forEach { profile ->
                                    var profileFocused by remember(profile.type, profile.serverUrl, profile.username) { mutableStateOf(false) }
                                    val active = (profile.isOfficial && editingProfile?.isOfficial == true) ||
                                        (profile.serverUrl == serverUrl && profile.username == username && profile.type == selectedType)
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .onFocusChanged { profileFocused = it.isFocused }
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active || profileFocused) gold.copy(alpha = 0.16f) else Color(0xFF1D193B))
                                            .border(
                                                if (active || profileFocused) 2.dp else 1.dp,
                                                if (active || profileFocused) gold else Color(0xFF5A5185),
                                                RoundedCornerShape(12.dp)
                                            )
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
                                        Icon(Icons.Default.PlaylistPlay, null, tint = if (active || profileFocused) gold else Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(profile.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                            Text(profile.type, color = Color(0xFFACA6C9), fontSize = 10.sp)
                                        }
                                        if (profile.isOfficial) {
                                            Text("OFFICIEL • PROTÉGÉ", color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        } else {
                                            if (active) Text("CHOISI", color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            IconButton(onClick = { profileToDelete = profile }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Supprimer ${profile.name}", tint = Color(0xFFF682A8))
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
                                Text("تنبيه: الرمز يحتوي بيانات الدخول. لا تشاركه مع الآخرين.", color = Color(0xFFEEC8A1), fontSize = 10.sp)
                            } else {
                                Text("أدخل بيانات الاشتراك أولاً لإنشاء رمز QR.", color = Color(0xFFACA6C9), fontSize = 11.sp)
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
                                        selectedLabelColor = Color(0xFF141328),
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
                                serverUrl, { value ->
                                    val pastedBlock = value.length - serverUrl.length > 20
                                    serverUrl = value
                                    testMessage = null
                                    if (pastedBlock) applySmartSubscription(value, false)
                                },
                                "URL M3U / M3U8 ou lien Xtream (get.php, player_api.php, xtream://) — collez le message complet",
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
                            Text("Date d'expiration : $expiryPreview", color = Color(0xFFACA6C9), fontSize = 11.sp)
                        }
                        if (testMessage != null) {
                            Text(testMessage!!, color = if (testMessage!!.startsWith("OK")) Color(0xFF5BEAD0) else Color(0xFFF682A8), fontSize = 12.sp)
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
                        Text("ALIN4K", color = activeDialogPalette.primary, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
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

                    "DESIGN" -> {
                        Text("اختر شكل التطبيق بالكامل", color = gold, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        Text("هذه اختيارات لتخطيط الشاشة الرئيسية وطريقة عرض القوائم والبطاقات، وليست مجرد ألوان.", color = Color(0xFFACA6C9), fontSize = 11.sp)
                        val designNames = listOf(
                            Triple("CINEMA PREMIUM", "بانر سينمائي عريض وبطاقات أقسام وشريط تنقل سفلي", Color(0xFFE7B175)),
                            Triple("TV GUIDE", "قائمة جانبية ثابتة ومساحة مشاهدة كبيرة", Color(0xFF4DD0BA)),
                            Triple("POSTER WALL", "بانر رئيسي وشبكة من ست بطاقات كبيرة", Color(0xFFE7B175)),
                            Triple("SPLIT STREAM", "تقسيم الشاشة بين المشاهدة والأقسام وصفوف المحتوى", Color(0xFFC0A3F8))
                        )
                        designNames.forEachIndexed { index, item ->
                            val selected = selectedDesign == index
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(if (index == 2) 22.dp else 13.dp))
                                .background(when (index) {
                                    0 -> Brush.horizontalGradient(listOf(Color(0xFF57391B), Color(0xFF121124)))
                                    1 -> Brush.horizontalGradient(listOf(Color(0xFF1D193B), Color(0xFF100F20)))
                                    2 -> Brush.linearGradient(listOf(Color(0xFF5F3D1B), Color(0xFF100F1F), Color(0xFF0C0B17)))
                                    else -> Brush.horizontalGradient(listOf(Color(0xFF35215B), Color(0xFF121123)))
                                })
                                .border(if (selected) 2.dp else 1.dp, if (selected) item.third else Color(0xFF5A5185), RoundedCornerShape(if (index == 2) 22.dp else 13.dp))
                                .clickable { selectedDesign = index }.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.first, color = item.third, fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "التصميم المختار", tint = item.third)
                                    else RadioButton(selected = false, onClick = { selectedDesign = index }, colors = RadioButtonDefaults.colors(selectedColor = item.third, unselectedColor = Color.LightGray))
                                }
                                when (index) {
                                    0 -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { repeat(6) { Box(Modifier.weight(1f).height(25.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF7A542D))) } }
                                    1 -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Column(Modifier.width(28.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { repeat(4) { Box(Modifier.fillMaxWidth().height(10.dp).background(Color(0xFF3F3474), RoundedCornerShape(3.dp))) } }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Box(Modifier.fillMaxWidth().height(20.dp).background(Color(0xFF32295C), RoundedCornerShape(4.dp)))
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(3) { Box(Modifier.weight(1f).height(14.dp).background(Color(0xFF3F3474), RoundedCornerShape(3.dp))) } }
                                        }
                                    }
                                    2 -> Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(Modifier.fillMaxWidth().height(20.dp).background(Color(0xFF7A542D), RoundedCornerShape(5.dp)))
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(3) { Box(Modifier.weight(1f).height(14.dp).background(Color(0xFF7A542D), RoundedCornerShape(5.dp))) } }
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(3) { Box(Modifier.weight(1f).height(14.dp).background(Color(0xFF7A542D), RoundedCornerShape(5.dp))) } }
                                    }
                                    else -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(Modifier.weight(0.55f).height(48.dp).background(Color(0xFF4E337E), RoundedCornerShape(5.dp)))
                                        Column(Modifier.weight(0.45f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(3) { Box(Modifier.weight(1f).height(22.dp).background(Color(0xFF4E337E), RoundedCornerShape(3.dp))) } }
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(3) { Box(Modifier.weight(1f).height(22.dp).background(Color(0xFF4E337E), RoundedCornerShape(3.dp))) } }
                                        }
                                    }
                                }
                                Text(item.second, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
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
                            Text(datePreview, color = Color(0xFFACA6C9), fontSize = 13.sp)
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
                            Text("إظهار قسم الأفلام في القائمة الرئيسية", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = showFilmsRow, onCheckedChange = { showFilmsRow = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("إظهار قسم المسلسلات في القائمة الرئيسية", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = showSeriesRow, onCheckedChange = { showSeriesRow = it })
                        }
                        Text("Ces options contrôlent les rangées de contenu sur l'accueil.", color = Color(0xFFACA6C9), fontSize = 11.sp)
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
                                .border(if (selectedWallpaper.isBlank()) 2.dp else 1.dp, if (selectedWallpaper.isBlank()) gold else Color(0xFF5A5185), RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(76.dp, 48.dp).clip(RoundedCornerShape(8.dp)).background(
                                Brush.verticalGradient(listOf(Color(0xFF1A1735), Color(0xFF4514ED)))
                            ))
                            Spacer(Modifier.width(12.dp))
                            Text("خلفيات متغيرة تلقائياً كل دقيقتين", color = Color.White, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            if (selectedWallpaper.isBlank()) Icon(Icons.Default.CheckCircle, contentDescription = "مختارة", tint = gold)
                        }
                        wallpapers.filter { it.second == wallpaperCategory }.forEach { (name, _, imageUrl) ->
                            val selected = selectedWallpaper == imageUrl
                            var wallpaperFocused by remember(imageUrl) { mutableStateOf(false) }
                            Row(
                                Modifier.fillMaxWidth().height(92.dp)
                                    .onFocusChanged { wallpaperFocused = it.isFocused }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected || wallpaperFocused) gold.copy(alpha = 0.14f) else cardBlue)
                                    .border(
                                        if (selected || wallpaperFocused) 2.dp else 1.dp,
                                        if (selected || wallpaperFocused) gold else Color(0xFF5A5185),
                                        RoundedCornerShape(14.dp)
                                    )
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
                            "عند اختيار الخلفيات المتغيرة تلقائياً تتبدل الصور العصرية كل دقيقتين. اختيار صورة منفردة يثبتها كخلفية. يلزم اتصال بالإنترنت لتحميل الصور.",
                            color = Color(0xFFACA6C9),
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
                            Text("Version : ${packageInfo?.versionName ?: "indisponible"}", color = Color(0xFFACA6C9), fontSize = 12.sp)
                            Text("Package : ${context.packageName}", color = Color(0xFFACA6C9), fontSize = 10.sp)
                        }
                    }
                }
                }

            }
            Divider(color = Color(0xFF3B316D))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedSection != null) {
                    TextButton(onClick = { selectedSection = null }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color(0xFFACA6C9))
                        Spacer(Modifier.width(5.dp))
                        Text("رجوع", color = Color(0xFFACA6C9), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { saveSettings() },
                        enabled = !isTesting,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE7B175), contentColor = Color(0xFF141328)),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = Color(0xFF141328), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(7.dp))
                        }
                        Text("حفظ التغييرات", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("تجربة مشاهدة أكثر تنظيماً", color = Color(0xFF8B82B4), fontSize = 10.sp)
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE7B175), contentColor = Color(0xFF141328)),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 25.dp, vertical = 11.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(Modifier.width(7.dp))
                        Text("تم", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }


    if (profileToDelete != null) {
        val deleting = profileToDelete!!
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            containerColor = navy,
            title = { Text("حذف الاشتراك؟", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف «${deleting.name}» من هذا الجهاز فقط. يمكنك إضافته من جديد لاحقاً.", color = Color(0xFFACA6C9)) },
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
                        wallpaperUrl = selectedWallpaper,
                    appDesign = selectedDesign
                    )
                    onSaveSubAndPrefs(activeAfterDelete, prefs, themeChoice, null)
                }) { Text("حذف", color = Color(0xFFF682A8)) }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) {
                    Text("إلغاء", color = Color.White)
                }
            }
        )
    }
}
