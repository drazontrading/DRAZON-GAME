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

private data class Lesson(
    val fa: String, val en: String, val bodyFa: String, val bodyEn: String,
    val questionFa: String, val questionEn: String, val optionsFa: List<String>,
    val optionsEn: List<String>, val answer: Int, val explainFa: String, val explainEn: String
)

private val lessons = listOf(
    Lesson("آشنایی با کندل‌ها", "Candlestick basics",
        "هر کندل چهار داده دارد: بازشدن، بسته‌شدن، بیشترین و کمترین قیمت. بدنه فاصله قیمت باز و بسته‌شدن را نشان می‌دهد و سایه‌ها محدوده حرکت را مشخص می‌کنند. کندل به‌تنهایی سیگنال قطعی نیست.",
        "A candle shows open, close, high and low. Its body represents the open-to-close range; wicks show the extremes. One candle alone is never a guaranteed signal.",
        "اگر قیمت بسته‌شدن بالاتر از بازشدن باشد، کندل معمولاً چه نوعی است؟", "When close is above open, what type of candle is it?",
        listOf("صعودی / سبز", "نزولی / قرمز", "بدون بدنه"), listOf("Bullish / green", "Bearish / red", "No body"), 0,
        "درست است؛ بسته‌شدن بالاتر از بازشدن یعنی فشار خریداران در آن بازه بیشتر بوده است.",
        "Correct. A close above the open means buyers dominated that candle's period."),
    Lesson("تشخیص روند بازار", "Market trend",
        "روند صعودی معمولاً با سقف‌ها و کف‌های بالاتر ساخته می‌شود. روند نزولی سقف‌ها و کف‌های پایین‌تر دارد. اگر ساختار مشخصی نباشد، بازار می‌تواند خنثی و نوسانی باشد.",
        "An uptrend generally forms higher highs and higher lows. A downtrend forms lower highs and lower lows. Without a clear structure, the market may be ranging.",
        "کدام ساختار نشانه روند صعودی است؟", "Which structure suggests an uptrend?",
        listOf("سقف و کف پایین‌تر", "سقف و کف بالاتر", "حرکت بی‌نظم"), listOf("Lower highs and lows", "Higher highs and lows", "Random movement"), 1,
        "آفرین؛ توالی سقف‌ها و کف‌های بالاتر نشانه رایج ساختار صعودی است.",
        "Correct. Higher highs and higher lows are a common bullish structure."),
    Lesson("حمایت و مقاومت", "Support & resistance",
        "حمایت ناحیه‌ای است که در گذشته تقاضا مانع افت بیشتر شده است. مقاومت ناحیه‌ای است که عرضه جلوی رشد را گرفته است. این نواحی محدوده‌اند، نه یک قیمت دقیق و جادویی.",
        "Support is an area where demand previously slowed a decline. Resistance is an area where supply slowed a rise. Treat them as zones, not exact magical prices.",
        "ناحیه‌ای که چند بار جلوی رشد قیمت را گرفته، چیست؟", "A zone that repeatedly stopped price from rising is:",
        listOf("حمایت", "مقاومت", "حد ضرر"), listOf("Support", "Resistance", "Stop loss"), 1,
        "درست است؛ توقف رشد در یک ناحیه معمولاً نشانه مقاومت است.",
        "Correct. A zone that repeatedly caps advances is resistance."),
    Lesson("مدیریت سرمایه", "Risk management",
        "پیش از ورود، حد ضرر و مقدار ریسک را مشخص کن. ریسک هر معامله باید با اندازه حساب و برنامه معاملاتی هماهنگ باشد. برای جبران ضرر، حجم معامله را ناگهانی افزایش نده.",
        "Define your stop and risk before entering. Position risk should fit your account and plan. Never suddenly increase size to recover a loss.",
        "مهم‌ترین کار پیش از بازکردن معامله چیست؟", "What should you define before opening a trade?",
        listOf("تعیین حد ضرر و ریسک", "دو برابر کردن حجم", "نادیده گرفتن برنامه"),
        listOf("Set stop and risk", "Double the position", "Ignore the plan"), 0,
        "عالیه؛ کنترل ریسک باید پیش از ورود مشخص شده باشد.",
        "Exactly. Risk control belongs before the entry, not after it."),
    Lesson("روان‌شناسی معامله‌گری", "Trading psychology",
        "ترس از جا ماندن و انتقام از بازار می‌تواند تصمیم‌ها را خراب کند. به برنامه پایبند بمان، بعد از چند ضرر مکث کن و فقط به‌خاطر هیجان وارد معامله نشو.",
        "Fear of missing out and revenge trading can damage decisions. Follow your plan, pause after losses and never enter just because of excitement.",
        "بعد از یک ضرر غیرمنتظره، بهترین واکنش چیست؟", "After an unexpected loss, what is the best response?",
        listOf("ورود فوری با حجم بیشتر", "مکث و بازبینی برنامه", "حذف حد ضرر"),
        listOf("Immediately trade bigger", "Pause and review the plan", "Remove the stop"), 1,
        "درست انتخاب کردی؛ مکث کمک می‌کند تصمیم بعدی احساسی نباشد.",
        "Correct. A pause helps prevent the next decision from being emotional.")
)

private data class Scenario(val faTitle: String, val enTitle: String, val fa: String, val en: String, val answer: String, val whyFa: String, val whyEn: String)
private val scenarios = listOf(
    Scenario("روند صعودی با پولبک", "Uptrend pullback",
        "طلا سقف و کف بالاتر ساخته و اکنون به حمایت برگشته؛ هنوز کندل تأییدی نداریم.",
        "Gold made higher highs and lows, then returned to support. No confirmation candle yet.",
        "WAIT", "تا زمان تأیید عجله نکن؛ صبر برای ورود بهتر بخشی از برنامه است.",
        "Wait for confirmation. Patience is part of a trading plan."),
    Scenario("شکست حمایت", "Support breakdown",
        "قیمت زیر حمایت بسته شده، اما هنوز بازآزمایی یا تأیید شکست دیده نمی‌شود.",
        "Price closed below support, but there is no retest or confirmation yet.",
        "WAIT", "شکست اولیه همیشه معتبر نیست؛ منتظر تأیید یا بازآزمایی بمان.",
        "An initial break can fail. Wait for confirmation or a retest."),
    Scenario("رد قیمت در مقاومت", "Rejection at resistance",
        "قیمت به مقاومت رسیده و نشانه رد قیمت دیده می‌شود؛ حد ضرر و نسبت سود به زیان را هم بررسی کن.",
        "Price reached resistance and shows rejection. Still check your stop and reward-to-risk.",
        "SELL", "در این سناریوی آموزشی، رد قیمت در مقاومت ایده فروش را تقویت می‌کند؛ تأیید و مدیریت ریسک لازم است.",
        "In this learning scenario, rejection at resistance supports a sell idea; confirmation and risk control still matter.")
)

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
                                                CharacterPortrait(avatarType = avatar, modifier = Modifier.size(width = 116.dp, height = 142.dp))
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
                            item { GameCard(3, "🎯", if (english) "Market prediction challenge" else "چالش پیش‌بینی بازار", if (english) "Three virtual market scenarios" else "سه سناریوی آموزشی بازار", monochrome) { page = "trade"; scenarioAnswered = false; scenarioChoice = "" } }
                            item { GameCard(2, "🎓", if (english) "Trading academy" else "آکادمی معامله‌گری", if (english) "Five lessons with quizzes" else "پنج درس همراه آزمون", monochrome) { page = "academy" } }
                            item { GameCard(4, "🗺️", if (english) "3D adventure world" else "جهان ماجراجویی سه‌بعدی", if (english) "Explore islands and unlock missions" else "جزیره‌ها را کشف کن و مأموریت‌ها را باز کن", monochrome) { page = "map" } }
                        }
                        "academy" -> {
                            item { Text(if (english) "TRADING ACADEMY" else "آکادمی معامله‌گری", color = textColor, fontSize = 21.sp, fontWeight = FontWeight.Black) }
                            item { Text(if (english) completed.size.toString() + " of 5 lessons completed" else completed.size.toString() + " از ۵ درس تکمیل شده", color = uiPalette[1], fontWeight = FontWeight.Bold) }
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
                                    CharacterPortrait(avatarType = avatarType, modifier = Modifier.size(width = 150.dp, height = 178.dp))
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
                            item { Text("XAUUSD • DEMO MARKET", color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Black) }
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
    val skin = Color(0xFFF2C6A5)
    val skinShadow = Color(0xFFD99B7E)
    val hair = if (female) Color(0xFF34243F) else Color(0xFF30221E)
    val hairLight = if (female) Color(0xFF80506F) else Color(0xFF80513A)
    val outfit = if (female) Color(0xFFB94E9A) else Color(0xFF267BB7)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        fun p(x: Float, y: Float) = Offset(w*x, h*y)
        // Illustrated cinematic character card with layered lighting and depth.
        drawRoundRect(
            brush = Brush.linearGradient(
                if (female) listOf(Color(0xFFFFD8EF), Color(0xFFB9A6FF), Color(0xFF6D69B8))
                else listOf(Color(0xFFB9F0FF), Color(0xFF7CC8ED), Color(0xFF657DCA))
            ),
            topLeft = Offset(w*.015f,h*.015f), size = Size(w*.97f,h*.97f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w*.16f)
        )
        drawCircle(Color.White.copy(alpha=.20f), w*.34f, p(.50f,.34f))
        // Back hair silhouette, neck and shoulders.
        drawOval(hair, Offset(w*.18f,h*.12f), Size(w*.64f,h*.60f))
        drawOval(
            brush=Brush.verticalGradient(listOf(outfit.copy(.98f), outfit.copy(red=.55f, green=.35f, blue=.78f))),
            topLeft=Offset(w*.06f,h*.73f), size=Size(w*.88f,h*.38f)
        )
        drawRoundRect(skinShadow, Offset(w*.415f,h*.60f), Size(w*.17f,h*.20f),
            androidx.compose.ui.geometry.CornerRadius(w*.045f))
        // Face silhouette and soft cheek/jaw shading.
        drawOval(brush=Brush.linearGradient(listOf(Color(0xFFFFE0C7),skin,skinShadow),p(.28f,.22f),p(.72f,.72f)),
            topLeft=Offset(w*.255f,h*.205f),size=Size(w*.49f,h*.49f))
        drawOval(Color(0xFFFFB9A6).copy(alpha=.20f),Offset(w*.29f,h*.49f),Size(w*.15f,h*.10f))
        drawOval(Color(0xFFFFB9A6).copy(alpha=.20f),Offset(w*.57f,h*.49f),Size(w*.15f,h*.10f))
        // Ears.
        drawOval(skinShadow,Offset(w*.205f,h*.405f),Size(w*.105f,h*.145f))
        drawOval(skin,Offset(w*.215f,h*.42f),Size(w*.075f,h*.11f))
        drawOval(skinShadow,Offset(w*.69f,h*.405f),Size(w*.105f,h*.145f))
        drawOval(skin,Offset(w*.705f,h*.42f),Size(w*.075f,h*.11f))
        // Hairline and distinct hairstyle.
        if (female) {
            drawOval(hair,Offset(w*.17f,h*.105f),Size(w*.67f,h*.39f))
            drawOval(hair,Offset(w*.14f,h*.30f),Size(w*.18f,h*.48f))
            drawOval(hair,Offset(w*.68f,h*.28f),Size(w*.19f,h*.53f))
            val fringe=Path().apply {
                moveTo(w*.24f,h*.34f); quadraticTo(w*.30f,h*.10f,w*.51f,h*.20f)
                quadraticTo(w*.67f,h*.10f,w*.77f,h*.34f)
                quadraticTo(w*.62f,h*.29f,w*.53f,h*.32f)
                quadraticTo(w*.38f,h*.27f,w*.24f,h*.34f); close()
            }
            drawPath(fringe,hair)
            drawPath(Path().apply { moveTo(w*.29f,h*.20f); quadraticTo(w*.22f,h*.46f,w*.25f,h*.76f) },
                hairLight.copy(alpha=.85f),style=Stroke(w*.018f))
            drawPath(Path().apply { moveTo(w*.72f,h*.25f); quadraticTo(w*.80f,h*.50f,w*.76f,h*.78f) },
                hairLight.copy(alpha=.8f),style=Stroke(w*.016f))
        } else {
            drawOval(hair,Offset(w*.235f,h*.12f),Size(w*.53f,h*.27f))
            val fringe=Path().apply {
                moveTo(w*.25f,h*.34f); quadraticTo(w*.28f,h*.17f,w*.43f,h*.20f)
                quadraticTo(w*.52f,h*.12f,w*.60f,h*.22f)
                quadraticTo(w*.69f,h*.17f,w*.76f,h*.34f)
                lineTo(w*.25f,h*.36f); close()
            }
            drawPath(fringe,hair)
            drawPath(Path().apply { moveTo(w*.31f,h*.22f); quadraticTo(w*.48f,h*.12f,w*.65f,h*.22f) },
                hairLight.copy(alpha=.9f),style=Stroke(w*.025f))
        }
        // Eyes: shaped lids, iris, pupils and catchlights.
        for (x in listOf(.405f,.595f)) {
            drawLine(hair, p(x-.075f,.405f),p(x+.065f,.398f),w*.022f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
            drawOval(Color(0xFFFFF8F1),Offset(w*(x-.060f),h*.424f),Size(w*.12f,h*.060f))
            drawCircle(Color(0xFF79513F),w*.026f,p(x,.454f))
            drawCircle(Color(0xFF211F2B),w*.014f,p(x,.454f))
            drawCircle(Color.White,w*.008f,p(x-.008f,.444f))
            drawPath(Path().apply { moveTo(w*(x-.06f),h*.452f); quadraticTo(w*x,h*.493f,w*(x+.06f),h*.452f) },
                Color(0xFF8F5C50),style=Stroke(w*.010f))
        }
        // Nose bridge and nostrils.
        drawLine(Color(0xFFC58B73),p(.505f,.46f),p(.485f,.535f),w*.012f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(Color(0xFFB97869),p(.47f,.548f),p(.50f,.555f),w*.009f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(Color(0xFFB97869),p(.50f,.555f),p(.53f,.548f),w*.009f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
        // Lips and chin highlight.
        drawOval(Color(0xFFB85F68),Offset(w*.435f,h*.575f),Size(w*.13f,h*.045f))
        drawLine(Color(0xFFFFC1B5),p(.455f,.591f),p(.545f,.591f),w*.008f,cap=androidx.compose.ui.graphics.StrokeCap.Round)
        drawOval(Color.White.copy(alpha=.20f),Offset(w*.39f,h*.25f),Size(w*.08f,h*.22f))
        // Hero collar and small metallic accent.
        val collar=Path().apply { moveTo(w*.34f,h*.76f); lineTo(w*.50f,h*.88f); lineTo(w*.66f,h*.76f); lineTo(w*.59f,h*.73f); lineTo(w*.50f,h*.80f); lineTo(w*.41f,h*.73f); close() }
        drawPath(collar,Color(0xFFFFD36E))
        drawCircle(Color(0xFFFFE8A6),w*.025f,p(.50f,.91f))
        // Framing highlight.
        drawRoundRect(Color.White.copy(alpha=.24f),Offset(w*.025f,h*.025f),Size(w*.95f,h*.95f),
            androidx.compose.ui.geometry.CornerRadius(w*.15f),style=Stroke(w*.008f))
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
    val accent = if (monochrome) Color(0xFFBDBDBD) else palette[colorIndex]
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
