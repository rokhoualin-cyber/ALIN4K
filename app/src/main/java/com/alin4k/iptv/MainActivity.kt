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
            brandTitle = brandTitle
