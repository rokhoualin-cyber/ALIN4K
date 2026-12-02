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
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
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
import androidx.compose.ui.text.style.TextAlign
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
        // Mark the migration without clearing a wallpaper selected by the user.
        sp.edit().putBoolean("home_design_v2_wallpaper_migrated", true).apply()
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
        manager.seedConfiguredSubscriptionOnce()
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
        delay(12_000)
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

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(markSize)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF174F91), Color(0xFF07172F), Color(0xFF020814))
                    )
                )
                .border(1.dp, Color(0xFFFFD36A).copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension * 0.29f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF69C7FF), Color(0xFF1260B5), Color(0xFF04152F)),
                        center = Offset(center.x - radius * 0.28f, center.y - radius * 0.3f),
                        radius = radius * 1.8f
                    ),
                    radius = radius,
                    center = center
                )
                rotate(-24f, pivot = center) {
                    drawOval(
                        color = Color(0xFFFFD36A),
                        topLeft = Offset(center.x - radius * 1.65f, center.y - radius * 0.48f),
                        size = androidx.compose.ui.geometry.Size(radius * 3.3f, radius * 0.96f),
                        style = Stroke(width = (size.minDimension * 0.055f).coerceAtLeast(1.2f))
                    )
                }
                drawCircle(Color.White, radius = (size.minDimension * 0.035f).coerceAtLeast(1f),
                    center = Offset(size.width * 0.22f, size.height * 0.25f))
                drawCircle(Color(0xFFFFD36A), radius = (size.minDimension * 0.045f).coerceAtLeast(1f),
                    center = Offset(size.width * 0.78f, size.height * 0.72f))
            }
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
    val orbit = rememberInfiniteTransition(label = "golden-star-orbit")
    val orbitAngle by orbit.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_000, easing = LinearEasing)
        ),
        label = "orbit-angle"
    )
    val twinkle by orbit.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_300, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "star-twinkle"
    )

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Color(0xFF020611)),
        contentAlignment = Alignment.Center
    ) {
        val gold = Color(0xFFFFD36A)
        val width = maxWidth
        val height = maxHeight

        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.43f
            val planetRadius = minOf(size.width * 0.285f, size.height * 0.255f)

            // Deep-space nebula glows and distant stars.
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF124D9B).copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = planetRadius * 2.7f
                ),
                radius = planetRadius * 2.7f,
                center = Offset(cx, cy)
            )
            for (i in 0 until 72) {
                val x = ((i * 137.5f) % size.width)
                val y = ((i * 79.3f) % size.height)
                val r = if (i % 7 == 0) 2.1f else 1.0f
                drawCircle(Color(0xFFB8D9FF).copy(alpha = if (i % 3 == 0) twinkle else 0.45f), r, Offset(x, y))
            }

            // Glowing planet.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF3E9BFF), Color(0xFF0750A5), Color(0xFF03152F), Color(0xFF010713)),
                    center = Offset(cx - planetRadius * 0.34f, cy - planetRadius * 0.38f),
                    radius = planetRadius * 1.55f
                ),
                radius = planetRadius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color(0xFF72C8FF).copy(alpha = 0.72f),
                radius = planetRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 3.5f)
            )
            // Stylized illuminated continents.
            drawOval(
                color = Color(0xFF68C99A).copy(alpha = 0.30f),
                topLeft = Offset(cx - planetRadius * 0.62f, cy - planetRadius * 0.46f),
                size = androidx.compose.ui.geometry.Size(planetRadius * 0.72f, planetRadius * 0.46f)
            )
            drawOval(
                color = Color(0xFFFFD27A).copy(alpha = 0.22f),
                topLeft = Offset(cx + planetRadius * 0.03f, cy + planetRadius * 0.02f),
                size = androidx.compose.ui.geometry.Size(planetRadius * 0.52f, planetRadius * 0.35f)
            )

            // Golden orbital rings and stars circling the planet.
            rotate(orbitAngle, pivot = Offset(cx, cy)) {
                drawOval(
                    color = gold.copy(alpha = 0.82f),
                    topLeft = Offset(cx - planetRadius * 1.72f, cy - planetRadius * 0.56f),
                    size = androidx.compose.ui.geometry.Size(planetRadius * 3.44f, planetRadius * 1.12f),
                    style = Stroke(width = 2.2f)
                )
                for (i in 0 until 12) {
                    val a = (i * 30f) * (Math.PI.toFloat() / 180f)
                    val rx = planetRadius * 1.72f
                    val ry = planetRadius * 0.56f
                    val x = cx + cos(a) * rx
                    val y = cy + sin(a) * ry
                    val radius = if (i % 3 == 0) 5.5f else 3.2f
                    drawCircle(Color(0xFFFFE7A3).copy(alpha = twinkle), radius * 2.2f, Offset(x, y))
                    drawCircle(gold, radius, Offset(x, y))
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(height * 0.23f))
            Text(
                text = "ألين كاتكا",
                fontSize = if (width < 400.dp) 34.sp else 43.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp,
                color = gold,
                style = androidx.compose.ui.text.TextStyle(
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFF0B0), Color(0xFFFFC12E), Color(0xFFB87512)))
                ),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = "ALIN KATKA",
                color = Color(0xFFFFD36A),
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "4K  •  عالم الترفيه بين يديك",
                color = Color(0xFFFFE8AE),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.width(190.dp).height(4.dp).clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF9B5A0B), Color(0xFFFFE7A0), Color(0xFFFFB51D))))
            )
            Spacer(Modifier.height(10.dp))
            Text("جاري التحميل ...", color = Color(0xFFFFD36A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
        listOf(Color(0xFF0B2E2B), Color(0xFF06151C), Color(0xFF03080D)),
        listOf(Color(0xFF102542), Color(0xFF0B132B), Color(0xFF050811)),
        listOf(Color(0xFF2B1331), Color(0xFF160B24), Color(0xFF07040D)),
        listOf(Color(0xFF1F2421), Color(0xFF11181C), Color(0xFF06090B))
    )
    val bgIndex = Math.floorMod(themeIndex, backgrounds.size)
    val themeAccent = when (Math.floorMod(themeIndex, 4)) {
        0 -> Color(0xFF69F0AE) // Émeraude
        1 -> Color(0xFFFFC94A) // Cinéma
        2 -> Color(0xFF8EA7FF) // Royal
        else -> Color(0xFFB0BEC5) // Carbone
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
                        1.0f to Color(0xFF03060C)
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
                .padding(horizontal = if (compactHome) 16.dp else 42.dp, vertical = if (compactHome) 12.dp else 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandLogo(
                    brandTitle = uiPrefs.brandTitle,
                    accentColor = themeAccent,
                    primaryColor = Color.White,
                    fontSizeSp = if (compactHome) 21 else 29,
                    iconSizeDp = if (compactHome) 31 else 42
                )
                Spacer(Modifier.weight(1f))
                if (uiPrefs.showDate && dateText.isNotEmpty()) {
                    Text(dateText, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                    Spacer(Modifier.width(16.dp))
                }
                if (uiPrefs.showClock && timeText.isNotEmpty()) {
                    Text(timeText, color = Color.White, fontSize = if (compactHome) 15.sp else 19.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(16.dp))
                }
                if (isLoadingContent) {
                    CircularProgressIndicator(Modifier.size(17.dp), color = Color(0xFF48D8E8), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                }
                IconButton(
                    onClick = { showSettings = true },
                    modifier = Modifier.size(if (compactHome) 36.dp else 42.dp)
                       .border(1.dp, themeAccent, CircleShape)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = themeAccent)
                }
            }

            Row(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = if (compactHome) 7.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compactHome) 16.dp else 28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Featured cinematic poster panel, matching the supplied ALIN4K reference.
                Box(
                    Modifier.weight(1.15f).fillMaxHeight(if (compactHome) 0.84f else 0.88f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF071A31))
                        .border(2.dp, Color(0xFFFFD166), RoundedCornerShape(22.dp))
                        .clickable { selectedMenu = "FILMS" }
                ) {
                    AsyncImage(
                        model = uiPrefs.wallpaperUrl.ifBlank { wallpaperUrls[wallpaperIndex] },
                        contentDescription = "ALIN4K cinéma",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD030A17)))))
                    Row(Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(20.dp))
                        .background(Color(0xDD020914)).padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF00D7E9)))
                        Spacer(Modifier.width(7.dp))
                        Text("ALIN4K • LIVE", color = Color.White, fontSize = if (compactHome) 9.sp else 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.align(Alignment.BottomStart).padding(if (compactHome) 13.dp else 22.dp)) {
                        Text("أفلام عالمية", color = Color.White, fontSize = if (compactHome) 19.sp else 29.sp, fontWeight = FontWeight.ExtraBold)
                        Text("مشاهدة ممتعة بجودة عالية", color = Color(0xFFE0EAF5), fontSize = if (compactHome) 10.sp else 15.sp)
                    }
                }
                Column(
                    Modifier.weight(0.95f).fillMaxHeight(if (compactHome) 0.84f else 0.88f),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.End
                ) {
                    Text("عالم الترفيه", color = Color.White, fontSize = if (compactHome) 31.sp else 48.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.End, lineHeight = if (compactHome) 38.sp else 56.sp)
                    Text("بين يديك", color = Color.White, fontSize = if (compactHome) 31.sp else 48.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.End, lineHeight = if (compactHome) 38.sp else 56.sp)
                    Spacer(Modifier.height(if (compactHome) 8.dp else 14.dp))
                    Box(Modifier.fillMaxWidth(0.92f).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF00C9F2), Color.Transparent))))
                    Spacer(Modifier.height(if (compactHome) 9.dp else 16.dp))
                    Text("قنوات مباشرة، أفلام، مسلسلات\nورياضة بجودة عالية", color = Color(0xFFE3ECF6), fontSize = if (compactHome) 12.sp else 20.sp, textAlign = TextAlign.End, lineHeight = if (compactHome) 17.sp else 28.sp)
                    Spacer(Modifier.height(if (compactHome) 14.dp else 24.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.clip(RoundedCornerShape(30.dp)).background(Color(0xFF00BDEB)).clickable { selectedMenu = "LIVE TV" }.padding(horizontal = if (compactHome) 13.dp else 22.dp, vertical = if (compactHome) 8.dp else 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("شاهد الآن", color = Color(0xFF06172C), fontSize = if (compactHome) 12.sp else 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(7.dp))
                            Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF06172C), modifier = Modifier.size(if (compactHome) 16.dp else 22.dp))
                        }
                        Row(Modifier.clip(RoundedCornerShape(30.dp)).border(2.dp, Color(0xFFFFD166), RoundedCornerShape(30.dp)).clickable { selectedMenu = "FILMS" }.padding(horizontal = if (compactHome) 12.dp else 20.dp, vertical = if (compactHome) 7.dp else 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("اكتشف الأفلام", color = Color.White, fontSize = if (compactHome) 11.sp else 16.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Default.Movie, null, tint = Color.White, modifier = Modifier.size(if (compactHome) 15.dp else 20.dp))
                        }
                    }
                }
            }

            val navItems = buildList {
                add(Triple("HOME", Icons.Default.Home, "الرئيسية"))
                add(Triple("LIVE TV", Icons.Default.Tv, "بث مباشر"))
                if (uiPrefs.showFilmsRow) add(Triple("FILMS", Icons.Default.Movie, "أفلام"))
                if (uiPrefs.showSeriesRow) add(Triple("SÉRIES", Icons.Default.VideoLibrary, "مسلسلات"))
                add(Triple("SPORT", Icons.Default.Explore, "رياضة"))
                add(Triple("RADIO", Icons.Default.Radio, "راديو"))
                add(Triple("PARAMÈTRES", Icons.Default.Settings, "الإعدادات"))
            }
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(Color(0xEAF5F8FC))
                    .padding(horizontal = if (compactHome) 4.dp else 12.dp, vertical = if (compactHome) 5.dp else 9.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                navItems.forEach { (key, icon, label) ->
                    var focused by remember(key) { mutableStateOf(false) }
                    Column(
                        modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (focused) themeAccent.copy(alpha = 0.28f) else Color.Transparent)
                            .clickable {
                                when (key) {
                                    "HOME" -> { selectedMenu = null; showRadio = false }
                                    "PARAMÈTRES" -> { initialSettingsSection = null; showSettings = true }
                                    "RADIO" -> showRadio = true
                                    "FILMS" -> { filmsWithSeriesActive = false; selectedMenu = key }
                                    else -> selectedMenu = key
                                }
                            }.padding(vertical = if (compactHome) 4.dp else 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(icon, contentDescription = label, tint = if (focused) themeAccent else Color(0xFF23435A),
                            modifier = Modifier.size(if (compactHome) 17.dp else 21.dp))
                        Text(label, color = if (focused) Color.White else Color(0xFF17354A),
                            fontSize = if (compactHome) 8.sp else 11.sp,
                            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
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
                        highlightBorder && isSeriesItem -> Color(0xFF40C4FF)
                        highlightBorder -> Color(0xFFFFD740)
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
                // A scanned QR imports a new profile. Always take the user to
                // PLAYLIST so the Save action validates and persists the decoded data.
                isNewProfile = true
                editingProfile = null
                selectedSection = "PLAYLIST"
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

    val navy = Color(0xFF07152B)
    val cardBlue = Color(0xFF102744)
    val gold = Color(0xFFFFC94A)
    val sections = listOf(
        Triple("PLAYLIST", "إضافة الاشتراكات وتعديلها وحذفها", Icons.Default.PlaylistPlay),
        Triple("FONDS D'ÉCRAN", "خلفيات سينمائية ومساجد وطبيعة وملاعب", Icons.Default.Wallpaper),
        Triple("TRANSFERT", "نقل الاشتراك إلى جهاز آخر عبر QR أو PIN", Icons.Default.SwapHoriz),
        Triple("APPARENCE", "الألوان والمظهر السينمائي", Icons.Default.Palette),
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
                wallpaperUrl = selectedWallpaper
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
        val profile = manager.normalizeProfile(SubscriptionProfile(
            name = subName.trim().ifBlank { "ALIN4K" },
            type = selectedType,
            serverUrl = serverUrl.trim(),
            username = username.trim(),
            password = password
        ))
        if (profile.type == "Xtream" && (profile.username.isBlank() || profile.password.isBlank())) {
            Toast.makeText(context, "بيانات Xtream ناقصة: أدخل اسم المستخدم وكلمة المرور أو الصق رابط get.php الكامل", Toast.LENGTH_LONG).show()
            selectedSection = "PLAYLIST"
            return
        }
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
        // Saving a valid profile must not depend on the provider being reachable
        // at this exact moment. Connection testing remains available separately.
        testMessage = null
        onSaveSubAndPrefs(profile, prefs, themeChoice, editingProfile)
        Toast.makeText(context, "تم حفظ الاشتراك بنجاح. يمكنك اختبار الاتصال بشكل منفصل.", Toast.LENGTH_LONG).show()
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
                .background(Brush.verticalGradient(listOf(Color(0xFF08182C), Color(0xFF061226), Color(0xFF050E1C))))
                .border(1.dp, Color(0xFF315675), RoundedCornerShape(27.dp))
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(45.dp).clip(RoundedCornerShape(15.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF2C8EAB), Color(0xFF17436A), Color(0xFF10243F)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("ALIN4K  •  CONTROL CENTER", color = Color(0xFF64DCE8), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.15.sp)
                    Text(if (selectedSection == null) "مركز إعدادات التطبيق" else "إعدادات ALIN4K", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (selectedSection == null) "تحكم كامل في تجربة المشاهدة" else "تعديل الخيارات وحفظ التغييرات", color = Color(0xFF9EB4CB), fontSize = 10.sp)
                }
                if (selectedSection == "PLAYLIST") {
                    IconButton(onClick = {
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
                        Icon(Icons.Default.ContentPaste, contentDescription = "Coller", tint = Color(0xFFFFC94A))
                    }
                }
                if (selectedSection != null) {
                    IconButton(onClick = { selectedSection = null }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color(0xFFB7D4EA))
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق الإعدادات", tint = Color(0xFFB7D4EA))
                }
            }
            Divider(color = Color(0xFF29445F))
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
                                    listOf(Color(0xFF173B61), Color(0xFF102744), Color(0xFF09182D))
                                )
                            )
                            .border(1.dp, Color(0xFF39C8D8).copy(alpha = 0.52f), RoundedCornerShape(22.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text("ALIN4K  /  CONTROL CENTER", color = Color(0xFF64DCE8), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                        Text("كل إعداداتك في مكان واحد", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Text("تحكّم في الاشتراكات والخلفيات والمظهر وتجربة المشاهدة من واجهة واحدة.", color = Color(0xFFC0D2E5), fontSize = 12.sp, lineHeight = 19.sp)
                    }

                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF10243C))
                            .border(1.dp, Color(0xFF294B6A), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape)
                                .background(Color(0xFF1D4565)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = Color(0xFF64DCE8), modifier = Modifier.size(23.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (currentSub != null) "الاشتراك النشط" else "لا يوجد اشتراك نشط", color = Color(0xFF9DB6CF), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Text(currentSub?.name ?: "أضف اشتراكك للبدء", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (currentSub != null) "متصل" else "إعداد", color = if (currentSub != null) Color(0xFF69F0AE) else Color(0xFFFFD166), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إدارة التطبيق", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.weight(1f))
                        Text("7 أقسام", color = Color(0xFF8DA8C5), fontSize = 10.sp)
                    }

                    sections.chunked(2).forEach { sectionRow ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            sectionRow.forEach { (name, _, icon) ->
                                var focused by remember(name) { mutableStateOf(false) }
                                val title = when (name) {
                                    "PLAYLIST" -> "الاشتراكات"
                                    "FONDS D'ÉCRAN" -> "الخلفيات"
                                    "TRANSFERT" -> "نقل الاشتراك و QR"
                                    "APPARENCE" -> "المظهر والألوان"
                                    "HEURE" -> "الساعة والتاريخ"
                                    "ACCUEIL" -> "الشاشة الرئيسية"
                                    else -> "حول التطبيق"
                                }
                                val detail = when (name) {
                                    "PLAYLIST" -> "إضافة وتعديل وحذف الاشتراكات"
                                    "FONDS D'ÉCRAN" -> "مساجد وطبيعة وسينما وملاعب"
                                    "TRANSFERT" -> "نقل بين الأجهزة عبر QR أو PIN"
                                    "APPARENCE" -> "ألوان ووضوح النصوص"
                                    "HEURE" -> "ضبط الساعة والتاريخ"
                                    "ACCUEIL" -> "تنظيم أقسام الشاشة الرئيسية"
                                    else -> "معلومات وإصدار ALIN4K"
                                }
                                Row(
                                    Modifier.weight(1f).heightIn(min = 70.dp)
                                        .onFocusChanged { focused = it.isFocused }
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (focused) Brush.linearGradient(listOf(Color(0xFF183C68), Color(0xFF0D2344))) else Brush.linearGradient(listOf(Color(0xFF0E2342), Color(0xFF091A34))))
                                        .border(if (focused) 2.dp else 1.dp, if (focused) gold else Color(0xFF294B75), RoundedCornerShape(14.dp))
                                        .clickable { selectedSection = name }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(icon, contentDescription = null, tint = if (focused) gold else Color(0xFFFFD166), modifier = Modifier.size(25.dp))
                                    Spacer(Modifier.width(9.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(detail, color = Color(0xFFB5C9DE), fontSize = 9.sp, maxLines = 2, lineHeight = 12.sp, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Default.ChevronRight, null, tint = gold, modifier = Modifier.size(19.dp))
                                }
                            }
                            if (sectionRow.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    Text("اختر أي قسم للمتابعة. استخدم OK في الريموت أو اضغط على القسم.", color = Color(0xFF8FA9C3), fontSize = 10.sp)
                } else {
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(17.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF173B5D), Color(0xFF10243B), Color(0xFF0C1A2D)))
                            )
                            .border(1.dp, Color(0xFF355B79), RoundedCornerShape(17.dp))
                            .padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("ALIN4K  /  SETTINGS MODULE", color = Color(0xFF64DCE8), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.25.sp)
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
                            color = Color(0xFFB8CBE0), fontSize = 10.sp
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    when (selectedSection) {
                    "TRANSFERT" -> {
                        Text("نقل الاشتراك برمز QR", color = gold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "استعمل أسهم الريموت لاختيار الاشتراك. سيظهر الرمز على التلفاز، وامسحه بهاتف الجهاز الآخر.",
                            color = Color(0xFFB5C9DE), fontSize = 11.sp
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
                                            if (focused || selected) gold else Color(0xFF37618B),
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
                                        Text(profile.type, color = Color(0xFFB5C9DE), fontSize = 10.sp)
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
                                    Text("تعذر إنشاء رمز QR لهذا الاشتراك.", color = Color(0xFFFF8A80), fontSize = 11.sp)
                                }
                                Text(
                                    "تنبيه أمني: رمز QR يحتوي بيانات الدخول كاملة. اعرضه فقط أمام جهاز تثق به.",
                                    color = Color(0xFFFFCC80), fontSize = 10.sp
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

                        Divider(color = Color(0xFF35577D))
                        Text("النقل عبر PIN — بديل عند تعذر مسح QR", color = gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Column(
                            Modifier.fillMaxWidth().background(cardBlue, RoundedCornerShape(14.dp))
                                .border(1.dp, Color(0xFF35577D), RoundedCornerShape(14.dp)).padding(12.dp),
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
                                Text("وصل طلب نقل وينتظر موافقتك.", color = Color(0xFF69F0AE), fontWeight = FontWeight.SemiBold)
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
                                    unfocusedBorderColor = Color(0xFF55718F),
                                    focusedLabelColor = gold,
                                    unfocusedLabelColor = Color(0xFFB5C9DE),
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
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1C4772), contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null)
                                Spacer(Modifier.width(7.dp))
                                Text("إرسال الاشتراك عبر PIN")
                            }
                            pairingMessage?.let {
                                Text(it, color = if (incomingPending) Color(0xFF69F0AE) else Color(0xFFFFD98A), fontSize = 11.sp)
                            }
                        }
                    }
                    "PLAYLIST" -> {
                        Text("MES ABONNEMENTS  •  ${savedProfiles.size}", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        if (savedProfiles.isEmpty()) {
                            Text("Aucun abonnement enregistré", color = Color(0xFFB5C9DE), fontSize = 11.sp)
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
                                            .background(if (active || profileFocused) gold.copy(alpha = 0.16f) else Color(0xFF102744))
                                            .border(
                                                if (active || profileFocused) 2.dp else 1.dp,
                                                if (active || profileFocused) gold else Color(0xFF37618B),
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
                            Text("إظهار قسم الأفلام في القائمة الرئيسية", color = Color.White, modifier = Modifier.weight(1f))
                            Switch(checked = showFilmsRow, onCheckedChange = { showFilmsRow = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("إظهار قسم المسلسلات في القائمة الرئيسية", color = Color.White, modifier = Modifier.weight(1f))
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
                                        if (selected || wallpaperFocused) gold else Color(0xFF37618B),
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

            }
            Divider(color = Color(0xFF29445F))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedSection != null) {
                    TextButton(onClick = { selectedSection = null }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color(0xFF9FBBD3))
                        Spacer(Modifier.width(5.dp))
                        Text("رجوع", color = Color(0xFFB9D0E3), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { saveSettings() },
                        enabled = !isTesting,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC94A), contentColor = Color(0xFF07152B)),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = Color(0xFF07152B), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(7.dp))
                        }
                        Text("حفظ التغييرات", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("تجربة مشاهدة أكثر تنظيماً", color = Color(0xFF829CB7), fontSize = 10.sp)
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC94A), contentColor = Color(0xFF07152B)),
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
