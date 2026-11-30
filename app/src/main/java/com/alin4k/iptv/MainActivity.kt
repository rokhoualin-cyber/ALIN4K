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

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val timeDateLabel = buildString {
                            if (uiPrefs.showClock && timeText.isNotEmpty()) append(timeText)
                            if (uiPrefs.showClock && uiPrefs.showDate && timeText.isNotEmpty() && dateText.isNotEmpty()) append(" | ")
                            if (uiPrefs.showDate && dateText.isNotEmpty()) append(dateText)
                        }
                        if (timeDateLabel.isNotEmpty()) {
                            Text(
                                text = timeDateLabel,
                                color = palette.secondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color.White.copy(alpha = 0.14f), CircleShape)
                                .border(1.dp, palette.accent.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "الإعدادات",
                                tint = palette.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = subscription?.let { "${it.name} (${it.type})" } ?: "Aucun abonnement",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    CircularMediaRow(
                        title = "Dernières Chaînes",
                        items = liveList.take(10),
                        titleColor = palette.primary,
                        itemTextColor = palette.secondary,
                        accentColor = palette.accent,
                        onItemClick = { playingItem = it }
                    )

                    if (uiPrefs.showFilmsRow) {
                        Spacer(modifier = Modifier.height(8.dp))
                        CircularMediaRow(
                            title = if (filmsWithSeriesActive) "Films + Séries" else "Derniers Films",
                            items = displayedFilmsItems,
                            titleColor = if (filmsWithSeriesActive) Color(0xFFFFD740) else palette.primary,
                            itemTextColor = palette.secondary,
                            accentColor = palette.accent,
                            highlightBorder = filmsWithSeriesActive,
                            onTitleClick = {
                                filmsWithSeriesActive = !filmsWithSeriesActive
                            },
                            onRowFocused = { focused ->
                                if (focused) {
                                    filmsWithSeriesActive = true
                                }
                            },
                            onItemClick = { playingItem = it }
                        )
                    }

                    if (uiPrefs.showSeriesRow && !filmsWithSeriesActive) {
                        Spacer(modifier = Modifier.height(8.dp))
                        CircularMediaRow(
                            title = "Dernières Séries",
                            items = seriesList.take(10),
                            titleColor = palette.primary,
                            itemTextColor = palette.secondary,
                            accentColor = palette.accent,
                            onItemClick = { playingItem = it }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                val menuItems = listOf(
                    Triple("LIVE TV", Icons.Default.LiveTv, Color(0xFFFF5252)),
                    Triple("FILMS", Icons.Default.Movie, Color(0xFFFFD740)),
                    Triple("SÉRIES", Icons.Default.Tv, Color(0xFF40C4FF)),
                    Triple("KIDS", Icons.Default.ChildCare, Color(0xFF69F0AE)),
                    Triple("SPORT", Icons.Default.SportsSoccer, Color(0xFFE040FB)),
                    Triple("RÉGLAGES", Icons.Default.Settings, palette.accent)
                )

                Column(
                    modifier = Modifier
                        .width(135.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    menuItems.forEach { (label, icon, tint) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (label == "RÉGLAGES") {
                                        showSettings = true
                                    } else if (label == "FILMS") {
                                        filmsWithSeriesActive = true
                                        selectedMenu = label
                                    } else {
                                        selectedMenu = label
                                    }
                                }
                                .padding(vertical = 6.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(tint.copy(alpha = 0.18f), CircleShape)
                                    .border(1.dp, tint.copy(alpha = 0.6f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = tint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                color = palette.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (selectedMenu != null) {
            val filtered = when (selectedMenu) {
                "LIVE TV" -> liveList
                "FILMS" -> if (filmsWithSeriesActive) filmsList + seriesList else filmsList
                "SÉRIES" -> seriesList
                "KIDS" -> (liveList + filmsList).filter { it.category == "KIDS" }
                "SPORT" -> liveList.filter { it.category == "SPORT" }
                else -> liveList
            }
            CategoryOverlay(
                title = selectedMenu!!,
                items = filtered,
                palette = palette,
                onSelect = { playingItem = it },
                onDismiss = { selectedMenu = null }
            )
        }

        if (showSettings) {
            SettingsDialog(
                currentSub = subscription,
                currentTheme = themeIndex,
                currentUiPrefs = uiPrefs,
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

    val activeDialogPalette = textPalettes[colorPreset % textPalettes.size]

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1726),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الإعدادات (البلاي ليست، الشعار، الوقت، التغيير)",
                    color = activeDialogPalette.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val pasted = clipboard.getText()?.text ?: ""
                        if (pasted.isNotBlank()) {
                            val parsed = SubscriptionManager(context).parsePastedText(pasted, subName)
                            selectedType = parsed.type
                            subName = parsed.name
                            serverUrl = parsed.serverUrl
                            username = parsed.username
                            password = parsed.password
                            macAddr = parsed.macAddress
                            Toast.makeText(context, "تم اللصق (${parsed.type})", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = activeDialogPalette.accent)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentPaste,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("لصق", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "1. البلاي ليست (M3U / Xtream)",
                    color = activeDialogPalette.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Xtream", "M3U", "Stalker", "QR Code").forEach { type ->
                        val isSelected = selectedType == type
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedType = type },
                            label = {
                                Text(
                                    text = type,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.Black else activeDialogPalette.primary
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = activeDialogPalette.accent,
                                containerColor = Color(0xFF1A2639)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (selectedType == "QR Code") {
                    val qrBitmap = remember(serverUrl) {
                        generateQrBitmap(serverUrl.ifBlank { "https://alin4k.app/activate" })
                    }
                    if (qrBitmap != null) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "QR Code",
                                modifier = Modifier.size(130.dp)
                            )
                        }
                    }
                } else {
                    ClearInputField(
                        value = subName,
                        onValueChange = { subName = it },
                        label = "اسم البلاي ليست / الاشتراك",
                        palette = activeDialogPalette
                    )
                    ClearInputField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = if (selectedType == "M3U") "رابط M3U (URL)" else "رابط السيرفر (URL)",
                        palette = activeDialogPalette
                    )
                    if (selectedType == "Xtream") {
                        ClearInputField(
                            value = username,
                            onValueChange = { username = it },
                            label = "اسم المستخدم (Username)",
                            palette = activeDialogPalette
                        )
                        ClearInputField(
                            value = password,
                            onValueChange = { password = it },
                            label = "كلمة المرور (Password)",
                            palette = activeDialogPalette
                        )
                    } else if (selectedType == "Stalker") {
                        ClearInputField(
                            value = macAddr,
                            onValueChange = { macAddr = it },
                            label = "عنوان MAC (00:1A:79:...)",
                            palette = activeDialogPalette
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "2. الشعار",
                    color = activeDialogPalette.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                ClearInputField(
                    value = brandTitle,
                    onValueChange = { brandTitle = it },
                    label = "نص الشعار (مثال: ALIN4K)",
                    palette = activeDialogPalette
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "3. الوقت والتاريخ",
                    color = activeDialogPalette.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    FilterChip(
                        selected = use24Hour,
                        onClick = { use24Hour = true },
                        label = {
                            Text(
                                "24 ساعة",
                                fontSize = 11.sp,
                                color = if (use24Hour) Color.Black else activeDialogPalette.primary
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeDialogPalette.accent,
                            containerColor = Color(0xFF1A2639)
                        )
                    )
                    FilterChip(
                        selected = !use24Hour,
                        onClick = { use24Hour = false },
                        label = {
                            Text(
                                "12 ساعة",
                                fontSize = 11.sp,
                                color = if (!use24Hour) Color.Black else activeDialogPalette.primary
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeDialogPalette.accent,
                            containerColor = Color(0xFF1A2639)
                        )
                    )
                    FilterChip(
                        selected = showClock,
                        onClick = { showClock = !showClock },
                        label = {
                            Text(
                                "الساعة",
                                fontSize = 11.sp,
                                color = if (showClock) Color.Black else activeDialogPalette.primary
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeDialogPalette.accent,
                            containerColor = Color(0xFF1A2639)
                        )
                    )
                    FilterChip(
                        selected = showDate,
                        onClick = { showDate = !showDate },
                        label = {
                            Text(
                                "التاريخ",
                                fontSize = 11.sp,
                                color = if (showDate) Color.Black else activeDialogPalette.primary
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeDialogPalette.accent,
                            containerColor = Color(0xFF1A2639)
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "4. التغيير (الثيم، ألوان الكتابة، والصفوف)",
                    color = activeDialogPalette.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    listOf("Émeraude", "Cinéma", "Royal", "Carbone").forEachIndexed { idx, name ->
                        val sel = themeChoice == idx
                        FilterChip(
                            selected = sel,
                            onClick = { themeChoice = idx },
                            label = {
                                Text(
                                    name,
                                    fontSize = 11.sp,
                                    color = if (sel) Color.Black else activeDialogPalette.primary
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = activeDialogPalette.accent,
                                containerColor = Color(0xFF1A2639)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "لون الكتابة (واضح عند الكتابة في M3U وXtream):",
                    color = activeDialogPalette.secondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    textPalettes.forEachIndexed { idx, p ->
                        val sel = colorPreset == idx
                        FilterChip(
                            selected = sel,
                            onClick = { colorPreset = idx },
                            label = {
                                Text(
                                    p.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sel) Color.Black else p.accent
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.accent,
                                containerColor = Color(0xFF1A2639)
                            )
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    FilterChip(
                        selected = showFilmsRow,
                        onClick = { showFilmsRow = !showFilmsRow },
                        label = {
                            Text(
                                "صف الأفلام",
                                fontSize = 11.sp,
                                color = if (showFilmsRow) Color.Black else activeDialogPalette.primary
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeDialogPalette.accent,
                            containerColor = Color(0xFF1A2639)
                        )
                    )
                    FilterChip(
                        selected = showSeriesRow,
                        onClick = { showSeriesRow = !showSeriesRow },
                        label = {
                            Text(
                                "صف المسلسلات",
                                fontSize = 11.sp,
                                color = if (showSeriesRow) Color.Black else activeDialogPalette.primary
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeDialogPalette.accent,
                            containerColor = Color(0xFF1A2639)
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val savedPrefs = AppUiPrefs(
                        brandTitle = brandTitle.trim().ifBlank { "ALIN4K" },
                        use24HourFormat = use24Hour,
                        showClock = showClock,
                        showDate = showDate,
                        showFilmsRow = showFilmsRow,
                        showSeriesRow = showSeriesRow,
                        textColorPreset = colorPreset
                    )
                    onSaveSubAndPrefs(
                        SubscriptionProfile(
                            name = subName.ifBlank { "ALIN4K" },
                            type = if (selectedType == "QR Code") "M3U" else selectedType,
                            serverUrl = serverUrl,
                            username = username,
                            password = password,
                            macAddress = macAddr
                        ),
                        savedPrefs,
                        themeChoice
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = activeDialogPalette.accent)
            ) {
                Text("حفظ", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = activeDialogPalette.primary)
            }
        }
    )
}

fun generateQrBitmap(content: String): Bitmap? {
    return try {
        val writer = QRCodeWriter()
        val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, 400, 400)
        val bmp = Bitmap.createBitmap(400, 400, Bitmap.Config.RGB_565)
        for (x in 0 until 400) {
            for (y in 0 until 400) {
                bmp.setPixel(x, y, if (bitMatrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bmp
    } catch (e: Exception) {
        null
    }
}
```[cite: 6]

انسخ هذا الكود وضعه في `app/src/main/java/com/alin4k/iptv/MainActivity.kt` ثم اضغط **Commit changes**.
