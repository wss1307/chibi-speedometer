package com.rider.chibispeed

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class RideRecord(
    val date: String,
    val distanceKm: Float,
    val durationSec: Long,
    val maxSpeed: Float,
    val avgSpeed: Float
)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tts = TextToSpeech(this, this)

        setContent {
            SpeedometerApp(
                onSpeak = { text ->
                    if (ttsReady) {
                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ride_tts")
                    }
                }
            )
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.KOREAN
            ttsReady = true
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@SuppressLint("MissingPermission")
@Composable
fun SpeedometerApp(onSpeak: (String) -> Unit) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    var isNightMode by remember { mutableStateOf(true) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var selectedCharIndex by remember { mutableIntStateOf(0) }
    val characters = RiderCharacter.entries
    val currentCharacter = characters[selectedCharIndex]

    var currentSpeedKmh by remember { mutableFloatStateOf(0f) }
    var maxSpeedKmh by remember { mutableFloatStateOf(0f) }
    var totalDistanceMeters by remember { mutableFloatStateOf(0f) }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var gpsAccurate by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var savedRecords by remember { mutableStateOf(loadRideRecords(context)) }

    var currentTimeText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.KOREA)
        while (true) {
            currentTimeText = fmt.format(Date())
            if (currentSpeedKmh >= 1.5f) {
                elapsedSeconds += 1
            }
            delay(1000L)
        }
    }

    DisposableEffect(hasPermission) {
        if (!hasPermission) return@DisposableEffect onDispose {}
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .build()

        var lastValidLocation: Location? = null
        var smoothedSpeed = 0f

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                if (loc.hasAccuracy() && loc.accuracy > 18f) {
                    gpsAccurate = false
                    return
                }
                gpsAccurate = true

                val rawKmh = if (loc.hasSpeed()) loc.speed * 3.6f else 0f
                val filteredKmh = if (rawKmh < 1.5f) 0f else rawKmh

                smoothedSpeed = if (filteredKmh == 0f) 0f else (smoothedSpeed * 0.35f + filteredKmh * 0.65f)
                currentSpeedKmh = smoothedSpeed

                if (smoothedSpeed > maxSpeedKmh) {
                    maxSpeedKmh = smoothedSpeed
                }

                lastValidLocation?.let { prev ->
                    val dist = prev.distanceTo(loc)
                    if (smoothedSpeed >= 1.5f && dist in 0.8f..45f) {
                        totalDistanceMeters += dist
                    }
                }
                lastValidLocation = loc
            }
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        onDispose { client.removeLocationUpdates(callback) }
    }

    val speedState = when {
        currentSpeedKmh < 1.5f -> SpeedState.STOPPED
        currentSpeedKmh < 22.0f -> SpeedState.CRUISING
        else -> SpeedState.FAST
    }

    var lastSpokenState by remember { mutableStateOf(SpeedState.STOPPED) }
    var lastSpokenTime by remember { mutableLongStateOf(0L) }

    LaunchedEffect(speedState) {
        val now = System.currentTimeMillis()
        if (speedState != lastSpokenState && now - lastSpokenTime > 12_000L) {
            lastSpokenState = speedState
            lastSpokenTime = now
            if (voiceEnabled) {
                val msg = when (speedState) {
                    SpeedState.STOPPED -> "잠시 정지했어요."
                    SpeedState.CRUISING -> "신나게 달려볼까요!"
                    SpeedState.FAST -> "속도가 아주 좋아요!"
                }
                onSpeak(msg)
            }
        }
    }

    val bgColor = if (isNightMode) Color(0xFF07090D) else Color(0xFFF8FAFC)
    val speedTextColor = if (isNightMode) Color(0xFFFFD580) else Color(0xFF0F172A)
    val subTextColor = if (isNightMode) Color(0xFF94A3B8) else Color(0xFF475569)
    val cardColor = if (isNightMode) Color(0xFF131822) else Color(0xFFE2E8F0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (gpsAccurate) Color(0xFF34D399) else Color(0xFFF87171))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (gpsAccurate) "GPS 정밀" else "신호 탐색",
                    color = subTextColor,
                    fontSize = 13.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { isNightMode = !isNightMode }) {
                    Text(if (isNightMode) "새벽/야간" else "주간", color = speedTextColor, fontSize = 13.sp)
                }
                TextButton(onClick = { voiceEnabled = !voiceEnabled }) {
                    Text(if (voiceEnabled) "음성 ON" else "음성 OFF", color = speedTextColor, fontSize = 13.sp)
                }
            }

            Text(
                text = currentTimeText,
                color = speedTextColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format(Locale.US, "%.1f", currentSpeedKmh),
                color = speedTextColor,
                fontSize = 112.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 112.sp
            )
            Text(
                text = "km/h",
                color = subTextColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.clickable {
                selectedCharIndex = (selectedCharIndex + 1) % characters.size
            }
        ) {
            RiderCharacterView(
                character = currentCharacter,
                speedState = speedState,
                isNightMode = isNightMode
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = cardColor,
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    text = "${currentCharacter.displayName} (터치해 변경)",
                    color = subTextColor,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        Button(
            onClick = { showStatsSheet = true },
            colors = ButtonDefaults.buttonColors(containerColor = cardColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("주행 기록 확인 · 저장", color = speedTextColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showStatsSheet) {
        val distanceKm = totalDistanceMeters / 1000f
        val avgSpeed = if (elapsedSeconds > 0) distanceKm / (elapsedSeconds / 3600f) else 0f

        AlertDialog(
            onDismissRequest = { showStatsSheet = false },
            containerColor = if (isNightMode) Color(0xFF151B26) else Color.White,
            title = { Text("현재 주행 및 저장된 기록", color = speedTextColor, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("• 주행 거리: ${String.format(Locale.US, "%.2f", distanceKm)} km", color = speedTextColor)
                    Text("• 주행 시간: ${elapsedSeconds / 60}분 ${elapsedSeconds % 60}초", color = speedTextColor)
                    Text("• 평균 속도: ${String.format(Locale.US, "%.1f", avgSpeed)} km/h", color = speedTextColor)
                    Text("• 최고 속도: ${String.format(Locale.US, "%.1f", maxSpeedKmh)} km/h", color = speedTextColor)

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("저장된 이전 기록 (${savedRecords.size}건)", color = subTextColor, fontSize = 13.sp)
                    LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                        items(savedRecords) { rec ->
                            Text(
                                text = "${rec.date} | ${String.format(Locale.US, "%.2f", rec.distanceKm)}km | 최고 ${String.format(Locale.US, "%.1f", rec.maxSpeed)}km/h",
                                color = subTextColor,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 3.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val dateStr = SimpleDateFormat("MM/dd HH:mm", Locale.KOREA).format(Date())
                    val newRec = RideRecord(dateStr, distanceKm, elapsedSeconds, maxSpeedKmh, avgSpeed)
                    savedRecords = listOf(newRec) + savedRecords
                    saveRideRecords(context, savedRecords)
                    totalDistanceMeters = 0f
                    elapsedSeconds = 0L
                    maxSpeedKmh = 0f
                    showStatsSheet = false
                }) {
                    Text("기록 저장 후 초기화", color = Color(0xFF34D399), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStatsSheet = false }) {
                    Text("닫기", color = subTextColor)
                }
            }
        )
    }
}

private fun saveRideRecords(context: Context, list: List<RideRecord>) {
    val arr = JSONArray()
    list.forEach {
        arr.put(JSONObject().apply {
            put("date", it.date)
            put("distanceKm", it.distanceKm)
            put("durationSec", it.durationSec)
            put("maxSpeed", it.maxSpeed)
            put("avgSpeed", it.avgSpeed)
        })
    }
    context.getSharedPreferences("ride_prefs", Context.MODE_PRIVATE)
        .edit().putString("records", arr.toString()).apply()
}

private fun loadRideRecords(context: Context): List<RideRecord> {
    val raw = context.getSharedPreferences("ride_prefs", Context.MODE_PRIVATE)
        .getString("records", null) ?: return emptyList()
    val arr = JSONArray(raw)
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        RideRecord(
            date = o.getString("date"),
            distanceKm = o.getDouble("distanceKm").toFloat(),
            durationSec = o.getLong("durationSec"),
            maxSpeed = o.getDouble("maxSpeed").toFloat(),
            avgSpeed = o.getDouble("avgSpeed").toFloat()
        )
    }
}
