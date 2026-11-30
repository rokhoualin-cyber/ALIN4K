package com.alin4k.iptv

import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private suspend fun islamicJson(url: String): JSONObject = withContext(Dispatchers.IO) {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 12000; c.readTimeout = 15000
    try {
        if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
        JSONObject(c.inputStream.bufferedReader().use { it.readText() })
    } finally { c.disconnect() }
}

private data class IslamicSurah(val number: Int, val name: String, val english: String)
private data class IslamicAyah(val number: Int, val text: String, val audio: String)

@Composable
fun IslamicSection(onBack: () -> Unit) {
    val gold = Color(0xFFE8C878)
    val card = Color(0xFF0B382F)
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf("El Khroub") }
    var country by remember { mutableStateOf("Algeria") }
    var prayerTimes by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var surahs by remember { mutableStateOf<List<IslamicSurah>>(emptyList()) }
    var ayahs by remember { mutableStateOf<List<IslamicAyah>>(emptyList()) }
    var currentSurah by remember { mutableStateOf<IslamicSurah?>(null) }
    var showQuranFolder by remember { mutableStateOf(false) }
    var showAdhkar by remember { mutableStateOf(false) }
    var adhkarCategory by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }

    fun play(url: String) {
        runCatching {
            player?.release()
            val p = MediaPlayer()
            player = p
            playing = true
            p.setOnPreparedListener { it.start() }
            p.setOnCompletionListener { playing = false }
            p.setOnErrorListener { _, _, _ -> playing = false; true }
            p.setDataSource(url)
            p.prepareAsync()
        }.onFailure { playing = false; error = "تعذر تشغيل الصوت عبر الإنترنت" }
    }
    fun fetchTimes() {
        scope.launch {
            loading = true; error = ""
            try {
                val u = "https://api.aladhan.com/v1/timingsByCity?city=${Uri.encode(city)}&country=${Uri.encode(country)}&method=19"
                val t = islamicJson(u).getJSONObject("data").getJSONObject("timings")
                prayerTimes = listOf("الفجر" to "Fajr", "الشروق" to "Sunrise", "الظهر" to "Dhuhr", "العصر" to "Asr", "المغرب" to "Maghrib", "العشاء" to "Isha").map { it.first to t.getString(it.second) }
            } catch (_: Exception) { error = "تعذر جلب المواقيت. تحقق من المدينة والإنترنت." }
            loading = false
        }
    }
    fun fetchSurahs() {
        scope.launch {
            loading = true; error = ""
            try {
                val a = islamicJson("https://api.alquran.cloud/v1/surah").getJSONArray("data")
                surahs = (0 until a.length()).map { val x = a.getJSONObject(it); IslamicSurah(x.getInt("number"), x.getString("name"), x.getString("englishName")) }
            } catch (_: Exception) { error = "تعذر تحميل فهرس القرآن." }
            loading = false
        }
    }
    fun openSurah(s: IslamicSurah) {
        currentSurah = s
        scope.launch {
            loading = true; error = ""
            try {
                val a = islamicJson("https://api.alquran.cloud/v1/surah/${s.number}/ar.alafasy").getJSONObject("data").getJSONArray("ayahs")
                ayahs = (0 until a.length()).map { val x = a.getJSONObject(it); IslamicAyah(x.getInt("numberInSurah"), x.getString("text"), x.optString("audio")) }
            } catch (_: Exception) { error = "تعذر تحميل السورة." }
            loading = false
        }
    }
    LaunchedEffect(Unit) { fetchTimes(); fetchSurahs() }
    DisposableEffect(Unit) { onDispose { player?.release(); player = null } }
    BackHandler { if (currentSurah != null) { currentSurah = null; ayahs = emptyList() } else if (showQuranFolder) { showQuranFolder = false } else if (showAdhkar) { if (adhkarCategory.isNotEmpty()) adhkarCategory = "" else showAdhkar = false } else onBack() }

    val deepGreen = Color(0xFF062B27)
    val emerald = Color(0xFF0B473B)
    val panel = Color(0xFF0B4035)
    val softGold = Color(0xFFE8C878)
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF063A30), Color(0xFF05271F), Color(0xFF031711))))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().height(54.dp)
                .background(Brush.horizontalGradient(listOf(Color(0xFF0B4036), Color(0xFF092A27))), RoundedCornerShape(14.dp))
                .border(1.dp, softGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
        ) {
            ArabesquePattern(Modifier.fillMaxSize(), softGold.copy(alpha = 0.16f))
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (currentSurah != null) { currentSurah = null; ayahs = emptyList() } else if (showQuranFolder) { showQuranFolder = false } else if (showAdhkar) { if (adhkarCategory.isNotEmpty()) adhkarCategory = "" else showAdhkar = false } else onBack() }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("الإسلاميات", color = softGold, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("نورٌ وطمأنينة", color = Color.White.copy(alpha = 0.88f), fontSize = 10.sp)
                }
                Spacer(Modifier.weight(1f))
                if (loading) CircularProgressIndicator(Modifier.size(15.dp), color = softGold, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("۞", color = softGold, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.height(5.dp))
        if (currentSurah == null && !showQuranFolder && !showAdhkar) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A4939)),
                shape = RoundedCornerShape(15.dp),
                border = BorderStroke(1.dp, softGold.copy(alpha = 0.72f))
            ) {
                Box(Modifier.fillMaxWidth().height(66.dp)) {
                    ArabesquePattern(Modifier.fillMaxSize(), softGold.copy(alpha = 0.18f))
                    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("☾", color = softGold, fontSize = 28.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", color = softGold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("سكينة القلب ونور الإيمان", color = Color.White.copy(alpha = 0.9f), fontSize = 10.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("۞", color = softGold, fontSize = 25.sp)
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
        }

        if (currentSurah == null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    city, { city = it }, label = { Text("المدينة", fontSize = 11.sp) },
                    singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    modifier = Modifier.weight(1f).height(49.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = softGold, unfocusedBorderColor = softGold.copy(alpha = 0.45f),
                        focusedLabelColor = softGold, unfocusedLabelColor = Color.LightGray,
                        cursorColor = softGold
                    )
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    country, { country = it }, label = { Text("الدولة", fontSize = 11.sp) },
                    singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    modifier = Modifier.weight(1f).height(49.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = softGold, unfocusedBorderColor = softGold.copy(alpha = 0.45f),
                        focusedLabelColor = softGold, unfocusedLabelColor = Color.LightGray,
                        cursorColor = softGold
                    )
                )
                IconButton(onClick = { fetchTimes() }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Refresh, "تحديث", tint = softGold, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = panel),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, softGold.copy(alpha = 0.5f))
            ) {
                Column(Modifier.fillMaxWidth().padding(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("۞", color = softGold, fontSize = 20.sp)
                        Spacer(Modifier.width(7.dp))
                        Column(Modifier.weight(1f)) {
                            Text("مواقيت الصلاة", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(city + "، " + country, color = softGold, fontSize = 10.sp)
                        }
                        Text("الصلاة نور", color = Color.LightGray, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    prayerTimes.chunked(3).forEachIndexed { index, line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            line.forEach { (name, time) ->
                                Column(
                                    Modifier.weight(1f)
                                        .background(Brush.verticalGradient(listOf(Color(0xFF17634C), Color(0xFF0A382C))), RoundedCornerShape(12.dp))
                                        .border(1.dp, softGold.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(name, color = Color(0xFFE8D9B5), fontSize = 10.sp)
                                    Spacer(Modifier.height(3.dp))
                                    Text(time, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
                        }
                        if (index == 0) Spacer(Modifier.height(4.dp))
                    }
                    if (prayerTimes.isEmpty()) Text("جاري تحميل المواقيت…", color = Color.LightGray, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(6.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF104637)),
                shape = RoundedCornerShape(17.dp),
                border = BorderStroke(1.dp, softGold.copy(alpha = 0.5f))
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).background(Color(0xFF246B51), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text("۩", color = softGold, fontSize = 20.sp) }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("الأذان", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("استمع إلى نداء الصلاة", color = Color(0xFFD8D5C8), fontSize = 10.sp)
                    }
                    Button(
                        onClick = { if (playing) { player?.pause(); playing = false } else play("https://www.islamcan.com/audio/adhan/azan1.mp3") },
                        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = softGold, contentColor = deepGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(33.dp)
                    ) {
                        Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (playing) "إيقاف" else "استماع", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))

            if (!showQuranFolder && !showAdhkar) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth().weight(1f).clickable { showQuranFolder = true },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B4035)),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, softGold.copy(alpha = 0.5f))
                    ) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(32.dp).background(Color(0xFF1B674F), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Book, contentDescription = "القرآن الكريم", tint = softGold, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("القرآن الكريم", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("المصحف الشريف • ${surahs.size} سورة", color = softGold, fontSize = 10.sp)
                            }
                            Text("‹", color = softGold, fontSize = 21.sp)
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth().weight(1f).clickable { showAdhkar = true },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF10372F)),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, softGold.copy(alpha = 0.5f))
                    ) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(32.dp).background(Color(0xFF1B5544), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Refresh, contentDescription = "الأذكار", tint = softGold, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("الأذكار", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("الصباح • المساء • بعد الصلاة • النوم", color = softGold, fontSize = 10.sp)
                            }
                            Text("‹", color = softGold, fontSize = 21.sp)
                        }
                    }
                }
            } else if (showAdhkar) {
                val categories = listOf("أذكار الصباح", "أذكار المساء", "أذكار بعد الصلاة", "أذكار النوم")
                val phrases = when (adhkarCategory) {
                    "أذكار الصباح" -> listOf("أصبحنا وأصبح الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له." , "رضيت بالله رباً، وبالإسلام ديناً، وبمحمد ﷺ نبياً." , "سبحان الله وبحمده.")
                    "أذكار المساء" -> listOf("أمسينا وأمسى الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له." , "أعوذ بكلمات الله التامات من شر ما خلق." , "سبحان الله وبحمده.")
                    "أذكار بعد الصلاة" -> listOf("أستغفر الله (ثلاثاً)." , "اللهم أنت السلام ومنك السلام، تباركت يا ذا الجلال والإكرام." , "سبحان الله (33 مرة)، والحمد لله (33 مرة)، والله أكبر (33 مرة).")
                    else -> listOf("باسمك اللهم أموت وأحيا." , "اللهم قني عذابك يوم تبعث عبادك." , "سبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر.")
                }
                Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (adhkarCategory.isEmpty()) "الأذكار" else adhkarCategory, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    if (adhkarCategory.isNotEmpty()) TextButton(onClick = { adhkarCategory = "" }, contentPadding = PaddingValues(2.dp)) { Text("رجوع", color = softGold, fontSize = 11.sp) }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (adhkarCategory.isEmpty()) {
                        items(categories) { category ->
                            Row(
                                Modifier.fillMaxWidth().background(Color(0xFF10372F), RoundedCornerShape(12.dp))
                                    .border(1.dp, softGold.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                    .clickable { adhkarCategory = category }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Refresh, null, tint = softGold, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(9.dp))
                                Text(category, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text("‹", color = softGold, fontSize = 19.sp)
                            }
                        }
                    } else {
                        items(phrases) { phrase ->
                            Row(
                                Modifier.fillMaxWidth().background(Color(0xFF10372F), RoundedCornerShape(12.dp))
                                    .border(1.dp, softGold.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                    .padding(11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(phrase, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(28.dp)) {
                    Text("القرآن الكريم", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(surahs.size.toString() + " سورة", color = softGold, fontSize = 11.sp)
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(surahs) { s ->
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Color(0xFF10372F), RoundedCornerShape(12.dp))
                                .border(1.dp, softGold.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                .clickable { openSurah(s) }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(26.dp).background(Color(0xFF1B5544), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) { Text(s.number.toString(), color = softGold, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            Spacer(Modifier.width(11.dp))
                            Text(s.name, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text(s.english, color = Color(0xFFC9C6B9), fontSize = 9.sp)
                            Spacer(Modifier.width(5.dp))
                            Text("‹", color = softGold, fontSize = 18.sp)
                        }
                    }
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = panel),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, softGold.copy(alpha = 0.45f))
            ) {
                Column(Modifier.fillMaxWidth().padding(13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("۞", color = softGold, fontSize = 19.sp)
                    Text("سورة " + currentSurah?.name.orEmpty(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(ayahs.size.toString() + " آية", color = softGold, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(9.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(ayahs) { a ->
                    Row(
                        Modifier.fillMaxWidth().background(panel, RoundedCornerShape(13.dp))
                            .border(1.dp, softGold.copy(alpha = 0.25f), RoundedCornerShape(13.dp))
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(a.text, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { if (a.audio.isNotBlank()) play(a.audio) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.PlayArrow, "استماع", tint = softGold, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFAAAA), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
private fun ArabesquePattern(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier) {
        val spacing = 30.dp.toPx()
        val radius = 8.dp.toPx()
        var x = spacing / 2f
        while (x < size.width + spacing) {
            var y = spacing / 2f
            while (y < size.height + spacing) {
                val path = Path()
                for (point in 0 until 16) {
                    val angle = point * PI / 8.0
                    val r = if (point % 2 == 0) radius else radius * 0.48f
                    val px = x + cos(angle).toFloat() * r
                    val py = y + sin(angle).toFloat() * r
                    if (point == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color, style = Stroke(width = 1.dp.toPx()))
                drawCircle(color, radius = 1.3.dp.toPx(), center = Offset(x, y))
                y += spacing
            }
            x += spacing
        }
        drawLine(color.copy(alpha = 0.8f), Offset(0f, 5.dp.toPx()), Offset(size.width, 5.dp.toPx()), strokeWidth = 0.7.dp.toPx())
        drawLine(color.copy(alpha = 0.8f), Offset(0f, size.height - 5.dp.toPx()), Offset(size.width, size.height - 5.dp.toPx()), strokeWidth = 0.7.dp.toPx())
    }
}
