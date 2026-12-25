package com.drazon.game

import android.os.Bundle
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private val ink = Color(0xFF26345A)
private val bg = Color(0xFFF4F8FF)
private val palette = listOf(Color(0xFF42C9F5), Color(0xFF9475FF), Color(0xFF38E2C2), Color(0xFFFFA64D), Color(0xFFFF79B7))

private val lessons = GameContent.lessons
private val scenarios = GameContent.scenarios

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DrazonGame() }
    }
}

@Composable
fun DrazonGame() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var appInForeground by remember {
        mutableStateOf(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> appInForeground = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> appInForeground = false
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    val prefs = remember { context.getSharedPreferences("drazon_game", 0) }
    var xp by remember { mutableIntStateOf(prefs.getInt("xp", 0)) }
    var wins by remember { mutableIntStateOf(prefs.getInt("wins", 0)) }
    var english by remember { mutableStateOf(prefs.getBoolean("english", false)) }
    var monochrome by remember { mutableStateOf(prefs.getBoolean("monochrome", false)) }
    var musicEnabled by remember { mutableStateOf(prefs.getBoolean("music_enabled", true)) }
    var playerName by remember { mutableStateOf(prefs.getString("player_name", "") ?: "") }
    var avatarType by remember { mutableIntStateOf(prefs.getInt("avatar_type", 0)) }
    var page by remember { mutableStateOf(if (prefs.getBoolean("onboarding_done", false)) "home" else "onboarding") }
    var lessonIndex by remember { mutableIntStateOf(prefs.getInt("quiz_index", 0).coerceIn(0, lessons.size)) }
    var selected by remember { mutableIntStateOf(prefs.getInt("quiz_selected", -1)) }
    var answered by remember { mutableStateOf(prefs.getBoolean("quiz_answered", false)) }
    val pageHistory = remember { mutableStateListOf<String>() }
    fun goTo(next: String) {
        if (next != page) {
            pageHistory.add(page)
            page = next
        }
    }
    fun goBack() {
        if (pageHistory.isNotEmpty()) page = pageHistory.removeAt(pageHistory.lastIndex)
        else page = "home"
    }
    val savedAnswers = remember {
        mutableStateMapOf<Int, Int>().also { map ->
            (prefs.getStringSet("quiz_answers", emptySet()) ?: emptySet()).forEach { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val q = parts[0].toIntOrNull()
                    val a = parts[1].toIntOrNull()
                    if (q != null && a != null) map[q] = a
                }
            }
        }
    }
    var scenarioIndex by remember { mutableIntStateOf(prefs.getInt("scenario", 0) % scenarios.size) }
    var scenarioChoice by remember { mutableStateOf("") }
    var scenarioAnswered by remember { mutableStateOf(false) }
    val questionBankVersion = prefs.getInt("question_bank_version", 3)
    if (questionBankVersion != 3) {
        prefs.edit().remove("completed").putInt("question_bank_version", 3).apply()
    }
    val completed = remember {
        mutableStateListOf<Int>().also { list ->
            list.addAll((prefs.getStringSet("completed", emptySet()) ?: emptySet()).mapNotNull { it.toIntOrNull() })
        }
    }

    fun award(amount: Int) {
        xp += amount
        prefs.edit().putInt("xp", xp).apply()
    }

    val pageBg = if (monochrome) Color(0xFF101010) else bg
    val cardBg = if (monochrome) Color(0xFF252525) else Color.White
    val textColor = if (monochrome) Color(0xFFF5F5F5) else ink
    val uiPalette = if (monochrome) listOf(Color(0xFFBDBDBD), Color(0xFF8E8E8E), Color(0xFFE0E0E0), Color(0xFF9E9E9E), Color(0xFF686868)) else palette

    DisposableEffect(musicEnabled, appInForeground) {
        var musicTrack: AudioTrack? = null
        if (musicEnabled && appInForeground) {
            val sampleRate = 22050
            val seconds = 8
            val sampleCount = sampleRate * seconds
            val pcm = ShortArray(sampleCount)
            // Original mature adventure soundtrack: warm cinematic chords,
            // restrained electronic pulse, rounded bass and a confident motif.
            // Designed to feel focused and premium, never ominous or childish.
            val chordRoots = doubleArrayOf(146.83, 116.54, 174.61, 130.81) // D3, Bb2, F3, C3
            val chordTones = arrayOf(
                doubleArrayOf(146.83, 174.61, 220.00, 261.63), // Dm(add9)
                doubleArrayOf(116.54, 146.83, 174.61, 220.00), // Bbmaj7
                doubleArrayOf(174.61, 220.00, 261.63, 329.63), // F(add9)
                doubleArrayOf(130.81, 164.81, 196.00, 293.66)  // Csus2
            )
            val motif = doubleArrayOf(587.33, 698.46, 783.99, 698.46, 659.25, 587.33, 523.25, 587.33)
            val beatSeconds = 0.5 // 120 BPM; four seamless 2-second bars
            for (i in 0 until sampleCount) {
                val t = i.toDouble() / sampleRate
                val beatPhase = (t % beatSeconds) / beatSeconds
                val beatIndex = (t / beatSeconds).toInt()
                val barIndex = ((t / 2.0).toInt() % 4)
                val barPhase = t % 2.0

                // Deep but soft kick; restrained backbeat instead of arcade snare.
                val kickEnv = if (beatPhase < 0.24) kotlin.math.exp(-beatPhase * 19.0) else 0.0
                val kickFreq = 43.0 + 48.0 * kotlin.math.exp(-beatPhase * 16.0)
                val kick = kotlin.math.sin(2.0 * Math.PI * kickFreq * t) * kickEnv * 0.48
                val backbeatPhase = (t % 1.0)
                val backbeatEnv = if (backbeatPhase < 0.13) kotlin.math.exp(-backbeatPhase * 28.0) else 0.0
                val noise = kotlin.math.sin(i * 12.9898) * kotlin.math.sin(i * 0.173 + 1.7)
                val backbeat = noise * backbeatEnv * 0.095
                val hatPhase = (t % 0.25)
                val hats = kotlin.math.sin(i * 0.731) * kotlin.math.exp(-hatPhase * 95.0) * 0.026

                // Warm low-end follows the chord roots, with a gentle octave harmonic.
                val bassNote = chordRoots[barIndex] / 2.0
                val bass = kotlin.math.sin(2.0 * Math.PI * bassNote * t) * 0.22 +
                    kotlin.math.sin(2.0 * Math.PI * bassNote * 2.0 * t) * 0.045

                // Soft cinematic pad with slow attack/release, no sharp game-like bleeps.
                val chordPhase = barPhase / 2.0
                val padEnv = (minOf(1.0, chordPhase / 0.16, (1.0 - chordPhase) / 0.18)).coerceAtLeast(0.0)
                val chord = chordTones[barIndex]
                val pad = (
                    kotlin.math.sin(2.0 * Math.PI * chord[0] * t) * 0.095 +
                    kotlin.math.sin(2.0 * Math.PI * chord[1] * t) * 0.065 +
                    kotlin.math.sin(2.0 * Math.PI * chord[2] * t) * 0.055 +
                    kotlin.math.sin(2.0 * Math.PI * chord[3] * t) * 0.035
                ) * padEnv

                // A measured, memorable motif with rounded pluck tone.
                val step = ((t / 0.5).toInt() % motif.size)
                val stepLocal = t % 0.5
                val pluckEnv = kotlin.math.exp(-stepLocal * 5.2) *
                    minOf(1.0, stepLocal / 0.012)
                val pluckFundamental = kotlin.math.sin(2.0 * Math.PI * motif[step] * t)
                val pluckHarmonic = kotlin.math.sin(2.0 * Math.PI * motif[step] * 2.0 * t)
                val pluck = (pluckFundamental * 0.105 + pluckHarmonic * 0.018) * pluckEnv

                // Subtle bar marker, kept tonal rather than a sharp impact.
                val accent = kotlin.math.sin(2.0 * Math.PI * 392.0 * t) *
                    kotlin.math.exp(-barPhase * 7.0) * if (barPhase < 0.035) 0.018 else 0.0
                val mix = (kick + backbeat + hats + bass + pad + pluck + accent).coerceIn(-0.88, 0.88)
                pcm[i] = (mix * 23000.0).toInt().toShort()
            }
            try {
                musicTrack = AudioTrack(
                    AudioManager.STREAM_MUSIC, sampleRate, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, pcm.size * 2, AudioTrack.MODE_STATIC
                )
                musicTrack?.write(pcm, 0, pcm.size)
                musicTrack?.setLoopPoints(0, pcm.size, -1)
                musicTrack?.setVolume(1.0f)
                musicTrack?.play()
            } catch (_: Exception) {
                musicTrack?.release()
                musicTrack = null
            }
        }
        onDispose {
            musicTrack?.let { track ->
                try { if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop() } catch (_: Exception) {}
                track.release()
            }
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = uiPalette[1], background = pageBg, surface = cardBg,
        onSurface = textColor, onBackground = textColor
    )) {
        CompositionLocalProvider(LocalLayoutDirection provides if (english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
            Scaffold(containerColor = pageBg, bottomBar = {
                if (page != "onboarding") {
                NavigationBar(containerColor = cardBg) {
                    NavigationBarItem(selected = page == "home" || page == "trade", onClick = { goTo("home") }, icon = { Text("🏠") }, label = { Text(if (english) "Home" else "خانه") })
                    NavigationBarItem(selected = page == "academy" || page == "lesson", onClick = { goTo("academy") }, icon = { Text("🎓") }, label = { Text(if (english) "Academy" else "آکادمی") })
                }
                }
            }) { padding ->
                LazyColumn(
                    Modifier.fillMaxSize().background(pageBg).padding(padding).padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp)
                ) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (page != "home" && page != "onboarding") {
                                    IconButton(onClick = { goBack() }) {
                                        Text(if (english) "‹" else "›", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Column {
                                    Text(if (playerName.isBlank()) (if (english) "DRAZON GAME" else "گیم درازون") else playerName, color = textColor, fontSize = 24.sp, fontWeight = FontWeight.Black)
                                    Text("LEARN • PLAY • LEVEL UP", color = uiPalette[1], fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            IconButton(onClick = { goTo("settings") }) {
                                Text("⚙️", fontSize = 25.sp)
                            }
                        }
                    }
                    when (page) {
                        "onboarding" -> {
                            item {
                                Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("✨", fontSize = 42.sp)
                                    Text(if (english) "CHOOSE YOUR HERO" else "قهرمانت رو انتخاب کن", color = textColor, fontSize = 25.sp, fontWeight = FontWeight.Black)
                                    Text(if (english) "Pick one character and give them your name." else "یکی از دو شخصیت رو انتخاب کن و اسم خودت رو براش بذار.", color = textColor.copy(alpha = 0.72f))
                                }
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    listOf(0, 1).forEach { avatar ->
                                        val isChosen = avatarType == avatar
                                        Surface(onClick = { avatarType = avatar }, modifier = Modifier.weight(1f),
                                            color = if (isChosen) uiPalette[avatar].copy(alpha = 0.20f) else Color.White,
                                            shape = RoundedCornerShape(24.dp),
                                            border = BorderStroke(if (isChosen) 3.dp else 1.dp, if (isChosen) uiPalette[avatar] else Color(0xFFE7EAF5)),
                                            shadowElevation = if (isChosen) 4.dp else 1.dp) {
                                            Column(Modifier.padding(vertical = 22.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                CharacterPortrait(avatarType = avatar, modifier = Modifier.size(104.dp))
                                                Text(if (english) { if (avatar == 0) "BOY HERO" else "GIRL HERO" } else { if (avatar == 0) "قهرمان پسر" else "قهرمان دختر" }, color = textColor, fontWeight = FontWeight.Black)
                                                Text(if (isChosen) (if (english) "SELECTED ✓" else "انتخاب شد ✓") else (if (english) "TAP TO SELECT" else "برای انتخاب بزن"), color = uiPalette[avatar], fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Column(Modifier.fillMaxWidth().background(cardBg, RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (english) "YOUR CHARACTER'S NAME" else "اسم شخصیتت", color = textColor, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(value = playerName, onValueChange = { playerName = it.take(18) },
                                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                                        placeholder = { Text(if (english) "Enter your name" else "اسم خودت رو وارد کن") },
                                        shape = RoundedCornerShape(14.dp))
                                    Text(if (english) "You can use up to 18 characters." else "حداکثر ۱۸ کاراکتر.", color = textColor.copy(alpha = 0.55f), fontSize = 11.sp)
                                }
                            }
                            item {
                                Button(onClick = {
                                    val cleanName = playerName.trim()
                                    if (cleanName.isNotEmpty()) {
                                        playerName = cleanName
                                        prefs.edit().putString("player_name", cleanName).putInt("avatar_type", avatarType).putBoolean("onboarding_done", true).apply()
                                        goTo("home")
                                    }
                                }, enabled = playerName.trim().isNotEmpty(), modifier = Modifier.fillMaxWidth().height(54.dp),
                                    shape = RoundedCornerShape(18.dp)) {
                                    Text(if (english) "ENTER THE ADVENTURE 🚀" else "ورود به ماجراجویی 🚀", fontWeight = FontWeight.Black)
                                }
                            }
                        }
                        "home" -> {
                            item {
                                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(uiPalette[0], uiPalette[1], uiPalette[4])), RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(if (english) "Ready, " + (playerName.ifBlank { "Explorer" }) + "?" else (playerName.ifBlank { "ماجراجو" }) + "، آماده‌ای استاد بازار طلا بشی؟", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                    Text(if (english) "Practice with virtual XAUUSD scenarios." else "با سناریوهای مجازی طلا مهارتت رو بالا ببر.", color = Color.White)
                                    Text("⭐ " + xp + " XP     🏅 " + wins, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                            item { GameCard(2, "🧠", if (english) "TRADER TEST • 100 QUESTIONS" else "آزمون تریدر • ۱۰۰ سؤال", if (english) "One question at a time • progress saved" else "سؤال‌ها پشت‌سرهم • ذخیره خودکار پاسخ‌ها", monochrome) {
                                lessonIndex = prefs.getInt("quiz_index", 0).coerceIn(0, lessons.size)
                                selected = if (prefs.getBoolean("quiz_answered", false)) prefs.getInt("quiz_selected", -1) else -1
                                answered = prefs.getBoolean("quiz_answered", false)
                                goTo("academy")
                            } }
                            item { GameCard(3, "📈", if (english) "MARKET PREDICTION • 40 SCENARIOS" else "چالش پیش‌بینی بازار • ۴۰ سناریو", if (english) "40 virtual scenarios • 4 difficulty tiers" else "۴۰ سناریوی مجازی • ۴ سطح دشواری", monochrome) { goTo("trade"); scenarioAnswered = false; scenarioChoice = "" } }
                            item { GameCard(4, "🎮", if (english) "TRADER MISSIONS • 40 MISSIONS" else "مأموریت معامله‌گر • ۴۰ مأموریت", if (english) "Mission content is being built" else "مراحل مأموریت هنوز در حال ساخت است", monochrome) { goTo("map") } }
                            item { GameCard(1, "🗺️", if (english) "3D adventure world" else "جهان ماجراجویی سه‌بعدی", if (english) "Explore the five golden regions" else "کشف پنج منطقه جزایر طلایی", monochrome) { goTo("map") } }
                        }
                        "academy", "lesson" -> {
                            if (lessonIndex >= lessons.size) {
                                item {
                                    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Text("🏆", fontSize = 58.sp)
                                        Text(if (english) "100 QUESTIONS COMPLETED!" else "هر ۱۰۰ سؤال رو به پایان رسوندی!", color = textColor, fontSize = 23.sp, fontWeight = FontWeight.Black)
                                        Text(if (english) "Your progress is saved on this device." else "تمام پاسخ‌ها و پیشرفتت روی همین گوشی ذخیره شده.", color = textColor)
                                        Button(onClick = { goTo("home") }, modifier = Modifier.fillMaxWidth()) { Text(if (english) "Back to home" else "بازگشت به خانه") }
                                    }
                                }
                            } else {
                                val lesson = lessons[lessonIndex]
                                item {
                                    Text(if (english) "TRADER TEST • QUESTION ${lessonIndex + 1} / 100" else "آزمون تریدر • سؤال ${lessonIndex + 1} از ۱۰۰", color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Black)
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(progress = (lessonIndex.toFloat() / lessons.size).coerceIn(0f,1f), modifier = Modifier.fillMaxWidth(), color = uiPalette[1])
                                    Text(if (english) "${completed.size} correct answers saved" else "${completed.size} پاسخ صحیح ثبت‌شده", color = uiPalette[1], fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                item { Text(if (english) lesson.en else lesson.fa, color = textColor, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                                item { InfoPanel(monochrome, if (english) lesson.bodyEn else lesson.bodyFa) }
                                item { Text(if (english) lesson.questionEn else lesson.questionFa, color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                                val options = if (english) lesson.optionsEn else lesson.optionsFa
                                items(options.size) { optionIndex ->
                                    Surface(onClick = {
                                        if (!answered) selected = optionIndex
                                    }, color = if (selected == optionIndex) uiPalette[0].copy(alpha = 0.22f) else cardBg,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, if (selected == optionIndex) uiPalette[1] else Color(0xFFE7EAF5))) {
                                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(if (selected == optionIndex) "🔘" else "⚪", modifier = Modifier.padding(end = 10.dp))
                                            Text(options[optionIndex], color = textColor, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                item {
                                    Button(onClick = {
                                        if (!answered && selected >= 0) {
                                            answered = true
                                            savedAnswers[lessonIndex] = selected
                                            val answerSet = savedAnswers.map { "${it.key}:${it.value}" }.toSet()
                                            prefs.edit().putStringSet("quiz_answers", answerSet)
                                                .putInt("quiz_index", lessonIndex)
                                                .putInt("quiz_selected", selected)
                                                .putBoolean("quiz_answered", true).apply()
                                            if (selected == lesson.answer && !completed.contains(lessonIndex)) {
                                                completed.add(lessonIndex)
                                                prefs.edit().putStringSet("completed", completed.map { it.toString() }.toSet()).apply()
                                                award(25)
                                                wins += 1
                                                prefs.edit().putInt("wins", wins).apply()
                                            }
                                        }
                                    }, enabled = selected >= 0 && !answered, modifier = Modifier.fillMaxWidth()) {
                                        Text(if (english) "Save answer" else "ثبت پاسخ")
                                    }
                                }
                                if (answered) {
                                    item {
                                        val right = selected == lesson.answer
                                        InfoPanel(monochrome, (if (english) { if (right) "Correct! " else "Not quite. " } else { if (right) "آفرین، پاسخ درست است! " else "این پاسخ درست نبود. " }) +
                                            (if (english) lesson.explainEn else lesson.explainFa))
                                    }
                                    item {
                                        Button(onClick = {
                                            lessonIndex = (lessonIndex + 1).coerceAtMost(lessons.size)
                                            selected = savedAnswers[lessonIndex] ?: -1
                                            answered = savedAnswers.containsKey(lessonIndex)
                                            prefs.edit().putInt("quiz_index", lessonIndex)
                                                .putInt("quiz_selected", selected)
                                                .putBoolean("quiz_answered", answered).apply()
                                        }, modifier = Modifier.fillMaxWidth()) {
                                            Text(if (english) { if (lessonIndex == lessons.lastIndex) "Finish test" else "Next question →" } else { if (lessonIndex == lessons.lastIndex) "پایان آزمون" else "سؤال بعدی ←" })
                                        }
                                    }
                                }
                            }
                        }
                        "map" -> {
                            item { Text(if (english) "THE GOLDEN ISLANDS" else "جزایر طلایی درازون", color = textColor, fontSize = 21.sp, fontWeight = FontWeight.Black) }
                            item { Text(if (english) "Your adventure begins here. Complete each region to unlock the next." else "ماجراجویی از اینجا شروع می‌شود؛ هر منطقه را کامل کن تا مسیر بعدی باز شود.", color = textColor.copy(alpha = 0.72f)) }
                            item {
                                AndroidView(
                                    factory = { ctx -> DrazonWorldView(ctx, avatarType, monochrome) },
                                    modifier = Modifier.fillMaxWidth().height(300.dp)
                                )
                            }
                            item {
                                Column(Modifier.fillMaxWidth().background(cardBg, RoundedCornerShape(20.dp)).padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(if (english) "ADVENTURE ROUTE" else "مسیر ماجراجویی", color = textColor, fontWeight = FontWeight.Black, fontSize = 17.sp)
                                    val regions = listOf(
                                        Triple("🌴", if (english) "Candle Cove" else "جزیره کندل‌ها", if (english) "Candlestick basics" else "آموزش کندل‌شناسی"),
                                        Triple("🌊", if (english) "Trend Valley" else "دره روندها", if (english) "Read market structure" else "تشخیص روند بازار"),
                                        Triple("💎", if (english) "Crystal Caves" else "غار کریستالی", if (english) "Support & resistance" else "حمایت و مقاومت"),
                                        Triple("🌋", if (english) "Risk Volcano" else "آتشفشان مدیریت ریسک", if (english) "Protect your capital" else "محافظت از سرمایه"),
                                        Triple("🏰", if (english) "Gold Master Castle" else "قلعه استاد طلا", if (english) "Final market challenge" else "چالش نهایی بازار")
                                    )
                                    regions.forEachIndexed { index, region ->
                                        val unlocked = completed.size >= index
                                        Surface(
                                            onClick = {
                                                if (unlocked) {
                                                    if (index < 4) {
                                                        lessonIndex = index; selected = -1; answered = false; goTo("lesson")
                                                    } else {
                                                        scenarioIndex = 2; scenarioAnswered = false; scenarioChoice = ""; goTo("trade")
                                                    }
                                                }
                                            },
                                            enabled = unlocked,
                                            color = if (unlocked) uiPalette[index].copy(alpha = 0.13f) else Color(0xFFF0F1F6),
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(1.dp, if (unlocked) uiPalette[index] else Color(0xFFE2E4EC))
                                        ) {
                                            Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(if (unlocked) region.first else "🔒", fontSize = 25.sp, modifier = Modifier.padding(end = 12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(region.second, color = textColor, fontWeight = FontWeight.Bold)
                                                    Text(region.third, color = textColor.copy(alpha = 0.65f), fontSize = 12.sp)
                                                }
                                                Text(if (completed.contains(index) && index < 5) "✓" else if (unlocked) "➜" else "🔒", color = uiPalette[index], fontWeight = FontWeight.Black)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "settings" -> {
                            item { Text(if (english) "SETTINGS" else "تنظیمات", color = textColor, fontSize = 23.sp, fontWeight = FontWeight.Black) }
                            item {
                                Column(Modifier.fillMaxWidth().background(cardBg, RoundedCornerShape(24.dp)).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    CharacterPortrait(avatarType = avatarType, modifier = Modifier.size(104.dp))
                                    Text(playerName.ifBlank { if (english) "Your hero" else "قهرمان تو" }, color = textColor, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                    Text(if (english) "YOUR MEDALS" else "مدال‌های من", color = textColor, fontWeight = FontWeight.Bold)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("🏅", fontSize = 30.sp); Text(if (english) "Trader Test" else "آزمون تریدر", fontSize = 10.sp, color = textColor) }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("🥇", fontSize = 30.sp); Text(if (english) "Market" else "بازار", fontSize = 10.sp, color = textColor) }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("🏆", fontSize = 30.sp); Text(if (english) "Mission" else "مأموریت", fontSize = 10.sp, color = textColor) }
                                    }
                                }
                            }
                            item {
                                Column(Modifier.fillMaxWidth().background(cardBg, RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text(if (english) "GAME SETTINGS" else "تنظیمات بازی", color = textColor, fontWeight = FontWeight.Black, fontSize = 18.sp)
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f)) {
                                            Text(if (english) "Background music" else "موسیقی پس‌زمینه", color = textColor, fontWeight = FontWeight.Bold)
                                            Text(if (english) "Upbeat arcade beat • plays across the game" else "موسیقی الکترونیک پرانرژی با ضرب گیمینگ • پخش پیوسته در بازی", color = textColor.copy(alpha = 0.65f), fontSize = 11.sp)
                                        }
                                        Switch(checked = musicEnabled, onCheckedChange = { musicEnabled = it; prefs.edit().putBoolean("music_enabled", it).apply() })
                                    }
                                    Divider()
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f)) {
                                            Text(if (english) "Black & white theme" else "تم سیاه‌وسفید", color = textColor, fontWeight = FontWeight.Bold)
                                            Text(if (english) "Switch the game appearance" else "تغییر ظاهر بازی به حالت تک‌رنگ", color = textColor.copy(alpha = 0.65f), fontSize = 11.sp)
                                        }
                                        Switch(checked = monochrome, onCheckedChange = { monochrome = it; prefs.edit().putBoolean("monochrome", it).apply() })
                                    }
                                    Divider()
                                    Text(if (english) "LANGUAGE / زبان" else "زبان بازی", color = textColor, fontWeight = FontWeight.Bold)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(onClick = { english = false; prefs.edit().putBoolean("english", false).apply() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (!english) uiPalette[1] else Color.LightGray)) { Text("فارسی") }
                                        Button(onClick = { english = true; prefs.edit().putBoolean("english", true).apply() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (english) uiPalette[1] else Color.LightGray)) { Text("ENGLISH") }
                                    }
                                }
                            }
                        }
                        "trade" -> {
                            val scenario = scenarios[scenarioIndex]
                            item { Text(if (english) "MARKET SCENARIO ${scenarioIndex + 1} / 40 • XAUUSD" else "سناریوی بازار ${scenarioIndex + 1} از ۴۰ • طلا", color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Black) }
                            item {
                                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFFB8F3FF), Color(0xFFE7DFFF))), RoundedCornerShape(24.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (english) "Gold / US Dollar" else "طلا / دلار آمریکا", color = textColor, fontWeight = FontWeight.Bold)
                                    Text("$2,650.40", color = textColor, fontSize = 32.sp, fontWeight = FontWeight.Black)
                                    Text(if (english) "Illustrative sample price • not live" else "قیمت نمونه و غیرزنده", color = textColor, fontSize = 12.sp)
                                    Text(if (english) scenario.enTitle else scenario.faTitle, color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(if (english) scenario.en else scenario.fa, color = textColor)
                                }
                            }
                            item { Text(if (english) "Choose your action" else "تصمیمت چیه؟", color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("BUY", "SELL", "WAIT").forEach { choice ->
                                        Button(onClick = {
                                            if (!scenarioAnswered) {
                                                scenarioChoice = choice
                                                scenarioAnswered = true
                                                if (choice == scenario.answer) {
                                                    award(20); wins += 1
                                                    prefs.edit().putInt("wins", wins).apply()
                                                }
                                            }
                                        }, enabled = !scenarioAnswered, modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = when (choice) { "BUY" -> uiPalette[2]; "SELL" -> uiPalette[4]; else -> uiPalette[1] })) {
                                            Text(if (english) choice else when (choice) { "BUY" -> "خرید"; "SELL" -> "فروش"; else -> "صبر" }, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            if (scenarioAnswered) item {
                                InfoPanel(monochrome, (if (scenarioChoice == scenario.answer) (if (english) "Correct! +20 XP. " else "آفرین! ۲۰ XP گرفتی. ") else (if (english) "Good try. " else "تلاش خوبی بود. ")) +
                                    (if (english) scenario.whyEn else scenario.whyFa))
                            }
                            if (scenarioAnswered) item {
                                Button(onClick = {
                                    scenarioIndex = (scenarioIndex + 1) % scenarios.size
                                    prefs.edit().putInt("scenario", scenarioIndex).apply()
                                    scenarioAnswered = false; scenarioChoice = ""
                                }, modifier = Modifier.fillMaxWidth()) { Text(if (english) "Next scenario" else "سناریوی بعدی") }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun CharacterPortrait(avatarType: Int, modifier: Modifier = Modifier) {
    val female = avatarType == 1
    val backdrop = if (female) listOf(Color(0xFFFFE1F0), Color(0xFFE3D9FF))
        else listOf(Color(0xFFDDF5FF), Color(0xFFE5E9FF))
    Box(modifier.background(Brush.linearGradient(backdrop), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun p(x: Float, y: Float) = Offset(w * x, h * y)
            val skin = Color(0xFFF2C9AD)
            val shade = Color(0xFFD99F82)
            val hair = if (female) Color(0xFF59334E) else Color(0xFF49352F)
            val shine = if (female) Color(0xFFB978A0) else Color(0xFF96705D)
            val eye = Color(0xFF49312D)

            if (female) {
                // Long, flowing hair framing the face and falling well below the chin.
                val longHair = Path().apply {
                    moveTo(w*.22f,h*.43f)
                    cubicTo(w*.12f,h*.18f,w*.27f,h*.06f,w*.49f,h*.07f)
                    cubicTo(w*.77f,h*.04f,w*.90f,h*.20f,w*.81f,h*.47f)
                    cubicTo(w*.91f,h*.67f,w*.82f,h*.91f,w*.70f,h*.96f)
                    cubicTo(w*.65f,h*.88f,w*.70f,h*.70f,w*.65f,h*.60f)
                    lineTo(w*.35f,h*.60f)
                    cubicTo(w*.31f,h*.76f,w*.36f,h*.91f,w*.27f,h*.97f)
                    cubicTo(w*.12f,h*.86f,w*.12f,h*.62f,w*.22f,h*.43f)
                    close()
                }
                drawPath(longHair,hair)
                // Face is intentionally ear-free for the girl character.
                drawOval(skin, topLeft=p(.25f,.20f), size=androidx.compose.ui.geometry.Size(w*.50f,h*.62f))
                drawOval(Color(0xFFFFE0CA).copy(alpha=.5f), topLeft=p(.32f,.25f), size=androidx.compose.ui.geometry.Size(w*.36f,h*.46f))
                val fringe=Path().apply {
                    moveTo(w*.22f,h*.40f)
                    cubicTo(w*.18f,h*.17f,w*.32f,h*.08f,w*.50f,h*.10f)
                    cubicTo(w*.72f,h*.08f,w*.84f,h*.23f,w*.78f,h*.42f)
                    cubicTo(w*.69f,h*.34f,w*.66f,h*.27f,w*.57f,h*.27f)
                    cubicTo(w*.48f,h*.37f,w*.36f,h*.34f,w*.22f,h*.40f)
                    close()
                }
                drawPath(fringe,hair)
                // Glossy curved strands make the long hairstyle read clearly.
                drawPath(Path().apply { moveTo(w*.25f,h*.38f); cubicTo(w*.18f,h*.56f,w*.22f,h*.82f,w*.28f,h*.91f) },
                    shine, style=Stroke(width=w*.025f,cap=androidx.compose.ui.graphics.StrokeCap.Round))
                drawPath(Path().apply { moveTo(w*.76f,h*.37f); cubicTo(w*.84f,h*.56f,w*.79f,h*.82f,w*.71f,h*.92f) },
                    shine, style=Stroke(width=w*.025f,cap=androidx.compose.ui.graphics.StrokeCap.Round))
                drawPath(Path().apply { moveTo(w*.33f,h*.20f); cubicTo(w*.43f,h*.11f,w*.62f,h*.12f,w*.72f,h*.27f) },
                    shine, style=Stroke(width=w*.027f,cap=androidx.compose.ui.graphics.StrokeCap.Round))
            } else {
                drawOval(shade, topLeft=p(.18f,.39f), size=androidx.compose.ui.geometry.Size(w*.16f,h*.22f))
                drawOval(shade, topLeft=p(.66f,.39f), size=androidx.compose.ui.geometry.Size(w*.16f,h*.22f))
                drawOval(hair, topLeft=p(.19f,.12f), size=androidx.compose.ui.geometry.Size(w*.62f,h*.54f))
                drawOval(skin, topLeft=p(.24f,.20f), size=androidx.compose.ui.geometry.Size(w*.52f,h*.65f))
                val fringe=Path().apply {
                    moveTo(w*.22f,h*.43f); cubicTo(w*.19f,h*.18f,w*.32f,h*.09f,w*.51f,h*.12f)
                    cubicTo(w*.73f,h*.10f,w*.84f,h*.27f,w*.77f,h*.44f)
                    cubicTo(w*.68f,h*.34f,w*.61f,h*.23f,w*.53f,h*.24f)
                    cubicTo(w*.43f,h*.20f,w*.34f,h*.31f,w*.22f,h*.43f); close()
                }
                drawPath(fringe,hair)
                drawPath(Path().apply { moveTo(w*.28f,h*.27f); cubicTo(w*.39f,h*.13f,w*.59f,h*.13f,w*.73f,h*.23f) },
                    shine, style=Stroke(width=w*.03f,cap=androidx.compose.ui.graphics.StrokeCap.Round))
            }

            val browY=if(female) .405f else .40f
            drawLine(hair,p(.34f,browY),p(.45f,browY-.012f),w*.025f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(hair,p(.55f,browY-.012f),p(.66f,browY),w*.025f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
            for(x in listOf(.395f,.605f)) {
                drawOval(Color.White,topLeft=p(x-.067f,.435f),size=androidx.compose.ui.geometry.Size(w*.134f,h*.075f))
                drawCircle(if(female) Color(0xFF6B8C9D) else Color(0xFF6C8D9A),radius=w*.032f,center=p(x,.473f))
                drawCircle(eye,radius=w*.019f,center=p(x,.476f))
                drawCircle(Color.White,radius=w*.009f,center=p(x-.009f,.463f))
            }
            drawLine(shade.copy(alpha=.75f),p(.50f,.49f),p(.485f,.57f),w*.012f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
            drawPath(Path().apply { moveTo(w*.435f,h*.665f); quadraticTo(w*.50f,h*.715f,w*.565f,h*.665f) },
                Color(0xFFB96870),style=Stroke(width=w*.021f,cap=androidx.compose.ui.graphics.StrokeCap.Round))
            drawCircle(Color(0xFFE89C9C).copy(alpha=.28f),radius=w*.055f,center=p(.33f,.59f))
            drawCircle(Color(0xFFE89C9C).copy(alpha=.28f),radius=w*.055f,center=p(.67f,.59f))
        }
    }
}
@Composable
private fun InfoPanel(monochrome: Boolean, message: String) {
    val panel = if (monochrome) Color(0xFF252525) else Color.White
    val foreground = if (monochrome) Color.White else ink
    Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(20.dp)).padding(18.dp)) {
        Text(message, color = foreground, lineHeight = 24.sp)
    }
}

@Composable
private fun GameCard(colorIndex: Int, emoji: String, heading: String, subtitle: String, monochrome: Boolean, onClick: () -> Unit) {
    val panel = if (monochrome) Color(0xFF252525) else Color.White
    val foreground = if (monochrome) Color.White else ink
    val accent = if (monochrome) Color(0xFFBDBDBD) else palette[colorIndex % palette.size]
    Surface(onClick = onClick, color = panel, shape = RoundedCornerShape(22.dp), shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(54.dp).background(accent.copy(alpha = 0.22f), RoundedCornerShape(17.dp)), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 27.sp) }
            Column(Modifier.weight(1f)) {
                Text(heading, color = foreground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(subtitle, color = foreground.copy(alpha = 0.70f), fontSize = 12.sp)
            }
            Text("›", color = accent, fontSize = 28.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** Lightweight, real OpenGL ES 2.0 3D island scene used as the adventure-map backdrop. */
private class DrazonWorldView(context: android.content.Context, avatarType: Int, monochrome: Boolean) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(2)
        setRenderer(IslandWorldRenderer(avatarType, monochrome))
        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    }
}

private class IslandWorldRenderer(private val avatarType: Int, private val monochrome: Boolean) : GLSurfaceView.Renderer {
    private var program = 0
    private var positionHandle = 0
    private var colorHandle = 0
    private var mvpHandle = 0
    private lateinit var vertices: FloatBuffer
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val vp = FloatArray(16)
    private val mvp = FloatArray(16)
    private val vertexCount = 36

    private val vertexShader = """
        uniform mat4 uMVP;
        attribute vec4 aPosition;
        void main() { gl_Position = uMVP * aPosition; }
    """.trimIndent()
    private val fragmentShader = """
        precision mediump float;
        uniform vec4 uColor;
        void main() { gl_FragColor = uColor; }
    """.trimIndent()

    override fun onSurfaceCreated(gl: javax.microedition.khronos.opengles.GL10?, config: javax.microedition.khronos.egl.EGLConfig?) {
        if (monochrome) GLES20.glClearColor(0.08f, 0.08f, 0.08f, 1f) else GLES20.glClearColor(0.69f, 0.88f, 1f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        val v = loadShader(GLES20.GL_VERTEX_SHADER, vertexShader)
        val f = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentShader)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, v); GLES20.glAttachShader(it, f); GLES20.glLinkProgram(it)
        }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVP")
        val cube = floatArrayOf(
            -1f,-1f, 1f,  1f,-1f, 1f,  1f, 1f, 1f,  -1f,-1f, 1f,  1f,1f,1f,  -1f,1f,1f,
            -1f,-1f,-1f, -1f,1f,-1f, 1f,1f,-1f,  -1f,-1f,-1f, 1f,1f,-1f, 1f,-1f,-1f,
            -1f,1f,-1f, -1f,1f,1f, 1f,1f,1f,  -1f,1f,-1f, 1f,1f,1f, 1f,1f,-1f,
            -1f,-1f,-1f, 1f,-1f,-1f, 1f,-1f,1f,  -1f,-1f,-1f, 1f,-1f,1f, -1f,-1f,1f,
            1f,-1f,-1f, 1f,1f,-1f, 1f,1f,1f,  1f,-1f,-1f, 1f,1f,1f, 1f,-1f,1f,
            -1f,-1f,-1f, -1f,-1f,1f, -1f,1f,1f,  -1f,-1f,-1f, -1f,1f,1f, -1f,1f,-1f
        )
        vertices = ByteBuffer.allocateDirect(cube.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vertices.put(cube).position(0)
    }

    override fun onSurfaceChanged(gl: javax.microedition.khronos.opengles.GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(projection, 0, 38f, width.toFloat() / height.coerceAtLeast(1), 0.1f, 100f)
        Matrix.setLookAtM(view, 0, 8.5f, 8f, 11f, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: javax.microedition.khronos.opengles.GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0)
        // Floating pastel island base, stepping stones and five colorful adventure zones.
        drawCube(-0.2f, -1.05f, 0f, 5.2f, 0.32f, 3.7f, 0.22f, 0.78f, 0.72f)
        drawCube(-0.2f, -0.75f, 0f, 4.7f, 0.18f, 3.2f, 0.35f, 0.88f, 0.75f)
        drawCube(-2.8f, -0.50f, -1.5f, 0.65f, 0.18f, 0.65f, 0.25f, 0.75f, 0.98f)
        drawCube(-1.5f, -0.42f, -0.8f, 0.55f, 0.18f, 0.55f, 0.65f, 0.52f, 0.98f)
        drawCube(0f, -0.35f, 0f, 0.55f, 0.18f, 0.55f, 1f, 0.68f, 0.30f)
        drawCube(1.5f, -0.28f, 0.9f, 0.55f, 0.18f, 0.55f, 0.35f, 0.86f, 0.95f)
        drawCube(2.8f, -0.20f, 1.65f, 0.72f, 0.25f, 0.72f, 0.98f, 0.48f, 0.72f)
        // Candy-colored landmark towers.
        drawCube(-3.0f, -0.05f, -1.7f, 0.35f, 0.75f, 0.35f, 0.20f, 0.72f, 0.98f)
        drawCube(-1.7f, 0.10f, -0.9f, 0.42f, 0.95f, 0.42f, 0.60f, 0.45f, 0.95f)
        drawCube(0f, 0.25f, 0f, 0.45f, 1.15f, 0.45f, 1f, 0.68f, 0.28f)
        drawCube(1.6f, 0.35f, 1.0f, 0.42f, 1.05f, 0.42f, 0.25f, 0.78f, 0.95f)
        drawCube(3.0f, 0.55f, 1.8f, 0.62f, 1.35f, 0.62f, 0.98f, 0.40f, 0.68f)
        // Selected explorer avatar: outfit and hair silhouette vary by character.
        if (avatarType == 0) {
            drawCube(-2.2f, 0.35f, -1.15f, 0.22f, 0.34f, 0.22f, 0.20f, 0.55f, 0.98f)
            drawCube(-2.2f, 0.82f, -1.15f, 0.20f, 0.20f, 0.20f, 1f, 0.72f, 0.50f)
            drawCube(-2.2f, 1.02f, -1.15f, 0.21f, 0.08f, 0.21f, 0.38f, 0.22f, 0.14f)
        } else {
            drawCube(-2.2f, 0.35f, -1.15f, 0.22f, 0.34f, 0.22f, 0.98f, 0.35f, 0.70f)
            drawCube(-2.2f, 0.82f, -1.15f, 0.20f, 0.20f, 0.20f, 1f, 0.72f, 0.50f)
            drawCube(-2.2f, 0.91f, -1.15f, 0.24f, 0.18f, 0.24f, 0.42f, 0.20f, 0.48f)
            drawCube(-2.43f, 0.56f, -1.15f, 0.08f, 0.30f, 0.12f, 0.42f, 0.20f, 0.48f)
            drawCube(-1.97f, 0.56f, -1.15f, 0.08f, 0.30f, 0.12f, 0.42f, 0.20f, 0.48f)
        }
    }

    private fun drawCube(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        val shade = if (monochrome) 0.2126f * r + 0.7152f * g + 0.0722f * b else -1f
        GLES20.glUniform4f(colorHandle, if (monochrome) shade else r, if (monochrome) shade else g, if (monochrome) shade else b, 1f)
        vertices.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, vertices)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    private fun loadShader(type: Int, source: String): Int {
        return GLES20.glCreateShader(type).also {
            GLES20.glShaderSource(it, source)
            GLES20.glCompileShader(it)
        }
    }
}
