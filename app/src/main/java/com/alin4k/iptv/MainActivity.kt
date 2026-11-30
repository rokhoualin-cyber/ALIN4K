package com.alin4k.iptv

import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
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
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(2200)
        showSplash = false
    }

    if (showSplash) {
        SplashScreen()
    } else {
        HomeScreen(manager)
    }
}

@Composable
fun SplashScreen() {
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "ALIN",
                color = Color.White,
                fontSize = 48.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "4K",
                color = Color(0xFF00E5FF),
                fontSize = 48.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Default.Tv,
                contentDescription = null,
                tint = Color(0xFF00E5FF),
                modifier = Modifier.size(46.dp)
            )
        }
    }
}

@Composable
fun HomeScreen(manager: SubscriptionManager) {
    val context = LocalContext.current

    var subscription by remember { mutableStateOf(manager.getSubscription()) }
    var themeIndex by remember { mutableStateOf(manager.getThemeIndex()) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedMenu by remember { mutableStateOf<String?>(null) }
    var playingItem by remember { mutableStateOf<MediaItem?>(null) }

    var liveList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var filmsList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var seriesList by remember { mutableStateOf<List<MediaItem>>(emptyList()) }

    // تفعيل وضع إضافة/إظهار المسلسلات عند الذهاب إلى صف الأفلام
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

    // تغيير/تدوير صور الأفلام تلقائياً كل 8 ثوانٍ حتى تبقى متجددة في الواجهة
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

    // عند الذهاب إلى صف الأفلام، يتغير العرض ليزيد يعطيك صور المسلسلات مع الأفلام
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
    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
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
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            ) {
                // العودة للوضع الطبيعي للأفلام عند النقر خارج صف الأفلام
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "ALIN",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "4K",
                        color = Color(0xFF00E5FF),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "$timeText | $dateText",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color.White.copy(alpha = 0.12f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Paramètres",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = subscription?.let { "${it.name} (${it.type})" } ?: "Aucun abonnement",
                            color = Color(0xFF00E5FF),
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
                        onItemClick = { playingItem = it }
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // صف الأفلام: يعرض صور الأفلام المتجددة وعند التوجه إليه يزيد صور المسلسلات
                    CircularMediaRow(
                        title = if (filmsWithSeriesActive) "Films + Séries" else "Derniers Films",
                        items = displayedFilmsItems,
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

                    if (!filmsWithSeriesActive) {
                        Spacer(modifier = Modifier.height(8.dp))
                        CircularMediaRow(
                            title = "Dernières Séries",
                            items = seriesList.take(10),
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
                    Triple("PLAYLIST", Icons.Default.PlaylistPlay, Color(0xFFFFAB40))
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
                                    if (label == "PLAYLIST") {
                                        showSettings = true
                                    } else if (label == "FILMS") {
                                        // عند الذهاب إلى FILMS يُفعّل دمج صور المسلسلات ثم يفتح القائمة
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
                                color = Color.White,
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
                // عند فتح FILMS بعد الذهاب إليها يعرض الأفلام مدمجة مع المسلسلات
                "FILMS" -> if (filmsWithSeriesActive) filmsList + seriesList else filmsList
                "SÉRIES" -> seriesList
                "KIDS" -> (liveList + filmsList).filter { it.category == "KIDS" }
                "SPORT" -> liveList.filter { it.category == "SPORT" }
                else -> liveList
            }
            CategoryOverlay(
                title = selectedMenu!!,
                items = filtered,
                onSelect = { playingItem = it },
                onDismiss = { selectedMenu = null }
            )
        }

        if (showSettings) {
            SettingsDialog(
                currentSub = subscription,
                currentTheme = themeIndex,
                onSaveSub = { newSub ->
                    manager.saveSubscription(newSub)
                    subscription = newSub
                    showSettings = false
                    Toast.makeText(context, "Abonnement enregistré", Toast.LENGTH_SHORT).show()
                },
                onSelectTheme = { idx ->
                    manager.saveThemeIndex(idx)
                    themeIndex = idx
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
            color = if (highlightBorder) Color(0xFFFFD740) else Color.White,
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
                                tint = Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Item ${idx + 1}",
                            color = Color.White.copy(alpha = 0.6f),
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
                        else -> Color(0xFF00E5FF).copy(alpha = 0.6f)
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
                            color = Color.White,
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
fun CategoryOverlay(
    title: String,
    items: List<MediaItem>,
    onSelect: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .padding(24.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, color = Color(0xFF00E5FF), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Fermer", tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (items.isEmpty()) {
                Text(
                    text = "Aucun contenu. Ajoutez votre abonnement dans Paramètres (⚙️).",
                    color = Color.White.copy(alpha = 0.7f),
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
                            Text(text = item.title, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    currentSub: SubscriptionProfile?,
    currentTheme: Int,
    onSaveSub: (SubscriptionProfile) -> Unit,
    onSelectTheme: (Int) -> Unit,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1726),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Paramètres ALIN4K", color = Color.White, fontWeight = FontWeight.Bold)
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
                            Toast.makeText(context, "Collé (${parsed.type})", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Coller", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Xtream", "M3U", "Stalker", "QR Code").forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (selectedType == "QR Code") {
                    val qrBitmap = remember(serverUrl) {
                        generateQrBitmap(serverUrl.ifBlank { "https://alin4k.app/activate" })
                    }
                    if (qrBitmap != null) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "QR Code",
                                modifier = Modifier.size(140.dp)
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = subName,
                        onValueChange = { subName = it },
                        label = { Text("Nom de l'abonnement") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("URL / Serveur") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (selectedType == "Xtream") {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Utilisateur") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Mot de passe") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (selectedType == "Stalker") {
                        OutlinedTextField(
                            value = macAddr,
                            onValueChange = { macAddr = it },
                            label = { Text("Adresse MAC (00:1A:79:...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Thèmes", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf("Émeraude", "Cinéma", "Royal", "Carbone").forEachIndexed { idx, name ->
                        FilterChip(
                            selected = currentTheme == idx,
                            onClick = { onSelectTheme(idx) },
                            label = { Text(name, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveSub(
                        SubscriptionProfile(
                            name = subName.ifBlank { "ALIN4K" },
                            type = if (selectedType == "QR Code") "M3U" else selectedType,
                            serverUrl = serverUrl,
                            username = username,
                            password = password,
                            macAddress = macAddr
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
            ) {
                Text("Enregistrer", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer", color = Color.White)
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
