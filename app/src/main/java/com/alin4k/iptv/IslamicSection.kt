package com.alin4k.iptv

import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val gold = Color(0xFFFFC94A)
    val card = Color(0xFF102744)
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf("El Khroub") }
    var country by remember { mutableStateOf("Algeria") }
    var prayerTimes by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var surahs by remember { mutableStateOf<List<IslamicSurah>>(emptyList()) }
    var ayahs by remember { mutableStateOf<List<IslamicAyah>>(emptyList()) }
    var currentSurah by remember { mutableStateOf<IslamicSurah?>(null) }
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
                val a = islamicJson("https://api.alquran.cloud/v1/surah").getJSONObject("data").getJSONArray("data")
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
    BackHandler { if (currentSurah != null) { currentSurah = null; ayahs = emptyList() } else onBack() }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF06152D), Color(0xFF020711)))).padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (currentSurah != null) { currentSurah = null; ayahs = emptyList() } else onBack() }) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White) }
            Icon(Icons.Default.Mosque, null, tint = gold, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Text("الفضاء الإسلامي", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("ALIN4K", color = gold, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(12.dp))
        if (currentSurah == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(city, { city = it }, label = { Text("المدينة") }, singleLine = true, modifier = Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = gold, unfocusedLabelColor = Color.LightGray))
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(country, { country = it }, label = { Text("الدولة") }, singleLine = true, modifier = Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = gold, unfocusedLabelColor = Color.LightGray))
                IconButton(onClick = { fetchTimes() }) { Icon(Icons.Default.Refresh, "تحديث", tint = gold) }
            }
            Spacer(Modifier.height(10.dp))
            Card(colors = CardDefaults.cardColors(containerColor = card), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text("مواقيت الصلاة • $city", color = gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        prayerTimes.forEach { (name, time) -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(name, color = Color.LightGray, fontSize = 12.sp); Text(time, color = Color.White, fontWeight = FontWeight.Bold) } }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Card(colors = CardDefaults.cardColors(containerColor = card), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("الأذان", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp); Text("استماع للأذان عبر الإنترنت", color = Color.LightGray, fontSize = 12.sp) }
                    Button(onClick = { if (playing) { player?.pause(); playing = false } else play("https://www.islamcan.com/audio/adhan/azan1.mp3") }, colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color(0xFF07152B))) {
                        Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null); Text(if (playing) "إيقاف" else "تشغيل الأذان")
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Book, null, tint = gold); Spacer(Modifier.width(8.dp)); Text("القرآن الكريم", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f)); if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = gold) }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(surahs) { s ->
                    Row(Modifier.fillMaxWidth().background(card, RoundedCornerShape(10.dp)).clickable { openSurah(s) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.number.toString(), color = gold, modifier = Modifier.width(35.dp)); Text(s.name, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f)); Text(s.english, color = Color.LightGray, fontSize = 12.sp)
                    }
                }
            }
        } else {
            Text("سورة ${currentSurah?.name.orEmpty()}", color = gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(ayahs) { a ->
                    Row(Modifier.fillMaxWidth().background(card, RoundedCornerShape(10.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(a.text, color = Color.White, fontSize = 19.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { if (a.audio.isNotBlank()) play(a.audio) }) { Icon(Icons.Default.PlayArrow, "استماع", tint = gold) }
                    }
                }
            }
        }
        if (loading) Text("جاري التحميل من الإنترنت…", color = Color.LightGray, fontSize = 12.sp)
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF9999), fontSize = 13.sp)
    }
}
