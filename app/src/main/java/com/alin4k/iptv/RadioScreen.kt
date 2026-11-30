package com.alin4k.iptv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

private data class RadioStation(val name: String, val stream: String, val country: String, val codec: String)

private suspend fun loadRadioStations(query: String): List<RadioStation> = withContext(Dispatchers.IO) {
    val encoded = java.net.URLEncoder.encode(query, "UTF-8")
    val endpoint = "https://de1.api.radio-browser.info/json/stations/search?countrycode= DZ&name=$encoded&limit=100&hidebroken=true&order=votes&reverse=true"
        .replace("countrycode= DZ", "countrycode=DZ")
    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("User-Agent", "ALIN4K/1.0 (Android)")
        setRequestProperty("Accept", "application/json")
    }
    try {
        if (connection.responseCode !in 200..299) error("خدمة الراديو غير متاحة حالياً")
        val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val array = JSONArray(text)
        val stations = (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val stream = item.optString("url_resolved").ifBlank { item.optString("url") }
            val name = item.optString("name").trim()
            if (name.isBlank() || !stream.startsWith("http")) null
            else RadioStation(name, stream, item.optString("country", "Algérie"), item.optString("codec"))
        }
        if (stations.isNotEmpty()) stations else loadArabicStationsFallback()
    } finally {
        connection.disconnect()
    }
}

private suspend fun loadArabicStationsFallback(): List<RadioStation> = withContext(Dispatchers.IO) {
    val endpoint = "https://de1.api.radio-browser.info/json/stations/search?language=Arabic&limit=100&hidebroken=true&order=votes&reverse=true"
    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("User-Agent", "ALIN4K/1.0 (Android)")
    }
    try {
        val array = JSONArray(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val stream = item.optString("url_resolved").ifBlank { item.optString("url") }
            val name = item.optString("name").trim()
            if (name.isBlank() || !stream.startsWith("http")) null
            else RadioStation(name, stream, item.optString("country", "عربي"), item.optString("codec"))
        }
    } finally {
        connection.disconnect()
    }
}

@Composable
fun RadioScreen(onBack: () -> Unit, onSelect: (MediaItem) -> Unit) {
    val navy = Color(0xFF061326)
    val gold = Color(0xFFD9B45F)
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var stations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun refresh(search: String) {
        loading = true
        error = null
        try {
            stations = loadRadioStations(search)
            if (stations.isEmpty()) error = "لم يتم العثور على محطات. جرّب البحث باسم محطة أخرى."
        } catch (e: Exception) {
            error = e.message ?: "تعذر تحميل محطات الراديو. تحقق من الإنترنت."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh("") }
    BackHandler { onBack() }

    Column(
        Modifier.fillMaxSize().background(navy).padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Retour", tint = gold)
            }
            Icon(Icons.Default.Radio, contentDescription = null, tint = gold, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text("RADIO ALIN4K", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp)
                Text("Stations en direct • Algérie et monde arabe", color = Color.LightGray, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Rechercher une station", color = gold) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = gold) },
            trailingIcon = {
                TextButton(onClick = { scope.launch { refresh(query) } }) {
                    Text("بحث", color = gold)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = gold, unfocusedBorderColor = Color(0xFF53647A),
                cursorColor = gold
            )
        )
        Spacer(Modifier.height(10.dp))
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = gold)
            }
            error != null -> Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(error!!, color = Color.White)
                Button(onClick = { kotlinx.coroutines.MainScope().launch { refresh(query) } }) {
                    Text("Réessayer")
                }
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stations) { station ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF10243D))
                            .border(1.dp, Color(0x665C7899), RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(MediaItem(
                                    id = "radio:" + station.stream,
                                    title = station.name,
                                    streamUrl = station.stream,
                                    iconUrl = "",
                                    category = "RADIO"
                                ))
                            }
                            .padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Radio, contentDescription = null, tint = gold, modifier = Modifier.size(25.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(station.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(listOf(station.country, station.codec).filter { it.isNotBlank() }.joinToString(" • "),
                                color = Color.LightGray, fontSize = 11.sp)
                        }
                        Text("ÉCOUTER", color = gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
