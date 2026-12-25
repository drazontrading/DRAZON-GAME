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
    var lessonIndex by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var answered by remember { mutableStateOf(false) }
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
            // Original upbeat arcade/adventure loop: punchy kick, snare, hi-hats,
            // driving bass and a bright synth hook. No external copyrighted track.
            val lead = doubleArrayOf(523.25, 659.25, 783.99, 659.25, 587.33, 698.46, 880.00, 783.99,
                523.25, 659.25, 987.77, 880.00, 783.99, 698.46, 659.25, 587.33)
            val beatSeconds = 0.5 // 120 BPM
            for (i in 0 until sampleCount) {
                val t = i.toDouble() / sampleRate
                val beatPhase = (t % beatSeconds) / beatSeconds
                val beatIndex = (t / beatSeconds).toInt()
                val barPhase = t % 2.0
                val kickEnv = if (beatPhase < 0.22) kotlin.math.exp(-beatPhase * 22.0) else 0.0
                val kickFreq = 48.0 + 92.0 * kotlin.math.exp(-beatPhase * 18.0)
                val kick = kotlin.math.sin(2.0 * Math.PI * kickFreq * t) * kickEnv * 0.72
                val snarePhase = (t % 1.0)
                val snareEnv = if (snarePhase in 0.0..0.19) kotlin.math.exp(-snarePhase * 24.0) else 0.0
                val noise = kotlin.math.sin(i * 12.9898) * kotlin.math.sin(i * 0.173 + 1.7)
                val snare = noise * snareEnv * 0.23
                val hatPhase = (t % 0.25)
                val hatEnv = kotlin.math.exp(-hatPhase * 75.0)
                val hats = kotlin.math.sin(i * 0.731) * hatEnv * 0.075
                val bassNote = doubleArrayOf(130.81, 130.81, 174.61, 196.00)[(beatIndex / 2) % 4]
                val bass = kotlin.math.sin(2.0 * Math.PI * bassNote * t) * 0.20 +
                    kotlin.math.sin(2.0 * Math.PI * bassNote * 2.0 * t) * 0.07
                val noteIndex = ((t / 0.25).toInt() % lead.size)
                val noteLocal = (t % 0.25)
                val leadEnv = minOf(1.0, noteLocal / 0.018, (0.25 - noteLocal) / 0.055).coerceAtLeast(0.0)
                val synth = (kotlin.math.sin(2.0 * Math.PI * lead[noteIndex] * t) * 0.20 +
                    kotlin.math.sin(2.0 * Math.PI * lead[noteIndex] * 2.0 * t) * 0.055) * leadEnv
                val accent = if (barPhase < 0.03) 0.04 else 0.0
                val mix = (kick + snare + hats + bass + synth + accent).coerceIn(-0.95, 0.95)
                pcm[i] = (mix * 25000.0).toInt().toShort()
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
                    NavigationBarItem(selected = page == "home" || page == "trade", onClick = { page = "home" }, icon = { Text("🏠") }, label = { Text(if (english) "Home" else "خانه") })
                    NavigationBarItem(selected = page == "academy" || page == "lesson", onClick = { page = "academy" }, icon = { Text("🎓") }, label = { Text(if (english) "Academy" else "آکادمی") })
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
                            Column {
                                Text(if (playerName.isBlank()) (if (english) "DRAZON GAME" else "گیم درازون") else playerName, color = textColor, fontSize = 24.sp, fontWeight = FontWeight.Black)
                                Text("LEARN • PLAY • LEVEL UP", color = uiPalette[1], fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = { page = "settings" }) {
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
                                        page = "home"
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
                            item { GameCard(2, "🧠", if (english) "TRADER TEST • 100 QUESTIONS" else "آزمون تریدر • ۱۰۰ سؤال", if (english) "4 tiers • 25 questions each • 100 total" else "۴ سطح • هر سطح ۲۵ سؤال • مجموعاً ۱۰۰ سؤال", monochrome) { page = "academy" } }
                            item { GameCard(3, "📈", if (english) "MARKET PREDICTION • 40 SCENARIOS" else "چالش پیش‌بینی بازار • ۴۰ سناریو", if (english) "40 virtual scenarios • 4 difficulty tiers" else "۴۰ سناریوی مجازی • ۴ سطح دشواری", monochrome) { page = "trade"; scenarioAnswered = false; scenarioChoice = "" } }
                            item { GameCard(4, "🎮", if (english) "TRADER MISSIONS • 40 MISSIONS" else "مأموریت معامله‌گر • ۴۰ مأموریت", if (english) "Mission content is being built" else "مراحل مأموریت هنوز در حال ساخت است", monochrome) { page = "map" } }
                            item { GameCard(1, "🗺️", if (english) "3D adventure world" else "جهان ماجراجویی سه‌بعدی", if (english) "Explore the five golden regions" else "کشف پنج منطقه جزایر طلایی", monochrome) { page = "map" } }
                        }
                        "academy" -> {
                            item { Text(if (english) "TRADING ACADEMY" else "آکادمی معامله‌گری", color = textColor, fontSize = 21.sp, fontWeight = FontWeight.Black) }
                            item { Text(if (english) completed.size.toString() + " of 100 questions completed" else completed.size.toString() + " از ۱۰۰ سؤال تکمیل شده", color = uiPalette[1], fontWeight = FontWeight.Bold) }
                            items(lessons.size) { index ->
                                val lesson = lessons[index]
                                GameCard(index, if (completed.contains(index)) "✅" else "📘",
                                    (index + 1).toString() + ". " + if (english) lesson.en else lesson.fa,
                                    if (english) { if (completed.contains(index)) "Completed" else "Read and answer • +25 XP" }
                                    else { if (completed.contains(index)) "تکمیل‌شده" else "مطالعه و پاسخ به آزمون • ۲۵ XP" }, monochrome) {
                                    lessonIndex = index; selected = -1; answered = false; page = "lesson"
                                }
                            }
                        }
                        "lesson" -> {
                            val lesson = lessons[lessonIndex]
                            item { TextButton(onClick = { page = "academy" }) { Text(if (english) "← Back to academy" else "→ بازگشت به آکادمی") } }
                            item { Text((lessonIndex + 1).toString() + ". " + if (english) lesson.en else lesson.fa, color = textColor, fontSize = 22.sp, fontWeight = FontWeight.Black) }
                            item { InfoPanel(monochrome, if (english) lesson.bodyEn else lesson.bodyFa) }
                            item { Text(if (english) lesson.questionEn else lesson.questionFa, color = textColor, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                            val options = if (english) lesson.optionsEn else lesson.optionsFa
                            items(options.size) { index ->
                                Surface(onClick = { if (!answered) selected = index },
                                    color = if (selected == index) uiPalette[0].copy(alpha = 0.22f) else Color.White,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, if (selected == index) uiPalette[1] else Color(0xFFE7EAF5))) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (selected == index) "🔘" else "⚪", modifier = Modifier.padding(end = 10.dp))
                                        Text(options[index], color = textColor, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            item {
                                Button(onClick = {
                                    if (!answered && selected >= 0) {
                                        answered = true
                                        if (selected == lesson.answer) {
                                            if (!completed.contains(lessonIndex)) {
                                                completed.add(lessonIndex)
                                                prefs.edit().putStringSet("completed", completed.map { it.toString() }.toSet()).apply()
                                                award(25)
                                            }
                                            wins += 1
                                            prefs.edit().putInt("wins", wins).apply()
                                        }
                                    }
                                }, enabled = selected >= 0 && !answered, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (english) "Check answer" else "بررسی پاسخ")
                                }
                            }
                            if (answered) item {
                                val right = selected == lesson.answer
                                InfoPanel(monochrome, (if (english) { if (right) "Correct! " else "Not quite. " } else { if (right) "آفرین، پاسخ درست است! " else "این پاسخ درست نبود. " }) +
                                    (if (english) lesson.explainEn else lesson.explainFa) +
                                    if (!right && completed.contains(lessonIndex)) (if (english) " You completed this lesson earlier." else " این درس را قبلاً تکمیل کرده‌ای.") else "")
                            }
                            if (answered) item {
                                Button(onClick = { page = "academy" }, modifier = Modifier.fillMaxWidth()) { Text(if (english) "Continue" else "ادامه") }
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
                                                        lessonIndex = index; selected = -1; answered = false; page = "lesson"
                                                    } else {
                                                        scenarioIndex = 2; scenarioAnswered = false; scenarioChoice = ""; page = "trade"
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
    val backdrop = if (female) listOf(Color(0xFFFFE6F1), Color(0xFFE7E0FF))
        else listOf(Color(0xFFDDF5FF), Color(0xFFE5E9FF))
    Box(modifier.background(Brush.linearGradient(backdrop), RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun p(x: Float, y: Float) = Offset(w * x, h * y)
            val skin = Color(0xFFF1C6A7)
            val skinShade = Color(0xFFD99F82)
            val hair = if (female) Color(0xFF68405D) else Color(0xFF49352F)
            val hairLight = if (female) Color(0xFF9B668A) else Color(0xFF806052)
            val eye = Color(0xFF4A332D)

            // Hair silhouette behind the face.
            if (female) {
                val back = Path().apply {
                    moveTo(w*.22f,h*.43f); cubicTo(w*.15f,h*.16f,w*.31f,h*.07f,w*.50f,h*.09f)
                    cubicTo(w*.79f,h*.07f,w*.88f,h*.28f,w*.79f,h*.58f)
                    lineTo(w*.76f,h*.91f); cubicTo(w*.68f,h*.98f,w*.62f,h*.83f,w*.60f,h*.66f)
                    lineTo(w*.39f,h*.66f); cubicTo(w*.36f,h*.88f,w*.27f,h*.98f,w*.20f,h*.88f)
                    close()
                }
                drawPath(back, hair)
            } else {
                drawOval(hair, topLeft=p(.19f,.12f), size=androidx.compose.ui.geometry.Size(w*.62f,h*.54f))
            }

            // Ears and softly shaped face.
            drawOval(skinShade, topLeft=p(.18f,.39f), size=androidx.compose.ui.geometry.Size(w*.16f,h*.23f))
            drawOval(skinShade, topLeft=p(.66f,.39f), size=androidx.compose.ui.geometry.Size(w*.16f,h*.23f))
            drawOval(skin, topLeft=p(.24f,.20f), size=androidx.compose.ui.geometry.Size(w*.52f,h*.65f))
            drawOval(Color(0xFFFFD8BE).copy(alpha=.55f), topLeft=p(.31f,.25f), size=androidx.compose.ui.geometry.Size(w*.38f,h*.48f))

            // Hairline and hairstyle.
            val fringe = Path().apply {
                moveTo(w*.22f,h*.43f)
                cubicTo(w*.19f,h*.18f,w*.32f,h*.09f,w*.51f,h*.12f)
                cubicTo(w*.73f,h*.10f,w*.84f,h*.27f,w*.77f,h*.44f)
                if (female) {
                    cubicTo(w*.69f,h*.34f,w*.65f,h*.27f,w*.57f,h*.27f)
                    cubicTo(w*.48f,h*.38f,w*.37f,h*.34f,w*.22f,h*.43f)
                } else {
                    cubicTo(w*.68f,h*.34f,w*.61f,h*.23f,w*.53f,h*.24f)
                    cubicTo(w*.43f,h*.20f,w*.34f,h*.31f,w*.22f,h*.43f)
                }
                close()
            }
            drawPath(fringe, hair)
            if (female) {
                val leftLock = Path().apply {
                    moveTo(w*.25f,h*.35f); cubicTo(w*.17f,h*.48f,w*.19f,h*.77f,w*.25f,h*.91f)
                    cubicTo(w*.32f,h*.96f,w*.34f,h*.77f,w*.32f,h*.61f); close()
                }
                val rightLock = Path().apply {
                    moveTo(w*.75f,h*.34f); cubicTo(w*.84f,h*.49f,w*.82f,h*.78f,w*.75f,h*.92f)
                    cubicTo(w*.68f,h*.96f,w*.67f,h*.76f,w*.69f,h*.60f); close()
                }
                drawPath(leftLock,hair); drawPath(rightLock,hair)
                drawPath(Path().apply { moveTo(w*.31f,h*.22f); cubicTo(w*.42f,h*.11f,w*.62f,h*.12f,w*.73f,h*.29f) },
                    hairLight, style=Stroke(width=w*.025f, cap=androidx.compose.ui.graphics.StrokeCap.Round))
            } else {
                drawPath(Path().apply { moveTo(w*.28f,h*.27f); cubicTo(w*.39f,h*.13f,w*.59f,h*.13f,w*.73f,h*.23f) },
                    hairLight, style=Stroke(width=w*.035f, cap=androidx.compose.ui.graphics.StrokeCap.Round))
                drawPath(Path().apply { moveTo(w*.30f,h*.34f); cubicTo(w*.43f,h*.23f,w*.57f,h*.20f,w*.70f,h*.29f) },
                    hairLight, style=Stroke(width=w*.018f, cap=androidx.compose.ui.graphics.StrokeCap.Round))
            }

            // Brows, expressive eyes, irises and catchlights.
            val browY = if (female) .405f else .40f
            drawLine(hair, p(.34f,browY), p(.45f,browY-.012f), w*.025f, cap=androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(hair, p(.55f,browY-.012f), p(.66f,browY), w*.025f, cap=androidx.compose.ui.graphics.StrokeCap.Round)
            for (x in listOf(.395f,.605f)) {
                drawOval(Color.White, topLeft=p(x-.067f,.435f), size=androidx.compose.ui.geometry.Size(w*.134f,h*.075f))
                drawCircle(Color(0xFF6C8D9A), radius=w*.032f, center=p(x,.473f))
                drawCircle(eye, radius=w*.019f, center=p(x,.476f))
                drawCircle(Color.White, radius=w*.009f, center=p(x-.009f,.463f))
            }
            // Nose and natural smile.
            drawLine(skinShade.copy(alpha=.75f), p(.50f,.49f), p(.485f,.57f), w*.012f, cap=androidx.compose.ui.graphics.StrokeCap.Round)
            drawPath(Path().apply {
                moveTo(w*.435f,h*.665f); quadraticTo(w*.50f,h*.715f,w*.565f,h*.665f)
            }, Color(0xFFB96870), style=Stroke(width=w*.021f, cap=androidx.compose.ui.graphics.StrokeCap.Round))
            drawCircle(Color(0xFFE89C9C).copy(alpha=.28f), radius=w*.055f, center=p(.33f,.59f))
            drawCircle(Color(0xFFE89C9C).copy(alpha=.28f), radius=w*.055f, center=p(.67f,.59f))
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
