package com.drazon.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    val prefs = remember { context.getSharedPreferences("drazon_game", 0) }
    var xp by remember { mutableIntStateOf(prefs.getInt("xp", 0)) }
    var wins by remember { mutableIntStateOf(prefs.getInt("wins", 0)) }
    var english by remember { mutableStateOf(prefs.getBoolean("english", false)) }
    var page by remember { mutableStateOf("home") }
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

    MaterialTheme(colorScheme = lightColorScheme(primary = palette[1], background = bg, surface = Color.White)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
            Scaffold(containerColor = bg, bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(selected = page == "home" || page == "trade", onClick = { page = "home" }, icon = { Text("🏠") }, label = { Text(if (english) "Home" else "خانه") })
                    NavigationBarItem(selected = page == "academy" || page == "lesson", onClick = { page = "academy" }, icon = { Text("🎓") }, label = { Text(if (english) "Academy" else "آکادمی") })
                    NavigationBarItem(selected = page == "profile", onClick = { page = "profile" }, icon = { Text("🏆") }, label = { Text(if (english) "Profile" else "پروفایل") })
                }
            }) { padding ->
                LazyColumn(
                    Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp)
                ) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(if (english) "DRAZON GAME" else "گیم درازون", color = ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                                Text("LEARN • PLAY • LEVEL UP", color = palette[1], fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { english = !english; prefs.edit().putBoolean("english", english).apply() }) {
                                Text(if (english) "فارسی" else "ENGLISH")
                            }
                        }
                    }
                    when (page) {
                        "home" -> {
                            item {
                                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(palette[0], palette[1], palette[4])), RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(if (english) "Ready to master gold?" else "آماده‌ای استاد بازار طلا بشی؟", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                    Text(if (english) "Practice with virtual XAUUSD scenarios." else "با سناریوهای مجازی طلا مهارتت رو بالا ببر.", color = Color.White)
                                    Text("⭐ " + xp + " XP     🏅 " + wins, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                            item { GameCard(3, "🎯", if (english) "Gold market challenge" else "چالش بازار طلا", if (english) "Three virtual market scenarios" else "سه سناریوی آموزشی بازار") { page = "trade"; scenarioAnswered = false; scenarioChoice = "" } }
                            item { GameCard(2, "🎓", if (english) "Trading academy" else "آکادمی معامله‌گری", if (english) "Five lessons with quizzes" else "پنج درس همراه آزمون") { page = "academy" } }
                            item { GameCard(4, "🗺️", if (english) "Adventure map" else "نقشه ماجراجویی", if (english) "Complete lessons to collect XP" else "درس‌ها را کامل کن و XP بگیر") { page = "academy" } }
                        }
                        "academy" -> {
                            item { Text(if (english) "TRADING ACADEMY" else "آکادمی معامله‌گری", color = ink, fontSize = 21.sp, fontWeight = FontWeight.Black) }
                            item { Text(if (english) completed.size.toString() + " of 5 lessons completed" else completed.size.toString() + " از ۵ درس تکمیل شده", color = palette[1], fontWeight = FontWeight.Bold) }
                            items(lessons.size) { index ->
                                val lesson = lessons[index]
                                GameCard(index, if (completed.contains(index)) "✅" else "📘",
                                    (index + 1).toString() + ". " + if (english) lesson.en else lesson.fa,
                                    if (english) { if (completed.contains(index)) "Completed" else "Read and answer • +25 XP" }
                                    else { if (completed.contains(index)) "تکمیل‌شده" else "مطالعه و پاسخ به آزمون • ۲۵ XP" }) {
                                    lessonIndex = index; selected = -1; answered = false; page = "lesson"
                                }
                            }
                        }
                        "lesson" -> {
                            val lesson = lessons[lessonIndex]
                            item { TextButton(onClick = { page = "academy" }) { Text(if (english) "← Back to academy" else "→ بازگشت به آکادمی") } }
                            item { Text((lessonIndex + 1).toString() + ". " + if (english) lesson.en else lesson.fa, color = ink, fontSize = 22.sp, fontWeight = FontWeight.Black) }
                            item { InfoPanel(if (english) lesson.bodyEn else lesson.bodyFa) }
                            item { Text(if (english) lesson.questionEn else lesson.questionFa, color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                            val options = if (english) lesson.optionsEn else lesson.optionsFa
                            items(options.size) { index ->
                                Surface(onClick = { if (!answered) selected = index },
                                    color = if (selected == index) palette[0].copy(alpha = 0.22f) else Color.White,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, if (selected == index) palette[1] else Color(0xFFE7EAF5))) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (selected == index) "🔘" else "⚪", modifier = Modifier.padding(end = 10.dp))
                                        Text(options[index], color = ink, fontWeight = FontWeight.SemiBold)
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
                                InfoPanel((if (english) { if (right) "Correct! " else "Not quite. " } else { if (right) "آفرین، پاسخ درست است! " else "این پاسخ درست نبود. " }) +
                                    (if (english) lesson.explainEn else lesson.explainFa) +
                                    if (!right && completed.contains(lessonIndex)) (if (english) " You completed this lesson earlier." else " این درس را قبلاً تکمیل کرده‌ای.") else "")
                            }
                            if (answered) item {
                                Button(onClick = { page = "academy" }, modifier = Modifier.fillMaxWidth()) { Text(if (english) "Continue" else "ادامه") }
                            }
                        }
                        "profile" -> {
                            item {
                                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(palette[1], palette[4])), RoundedCornerShape(26.dp)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("🧑‍🚀", fontSize = 54.sp)
                                    Text(if (english) "Gold Explorer" else "کاوشگر طلا", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                    Text(xp.toString() + " XP  •  " + wins, color = Color.White)
                                }
                            }
                            item { Text(if (english) "Learning progress" else "پیشرفت آموزشی", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                            item { LinearProgressIndicator(progress = { completed.size / 5f }, modifier = Modifier.fillMaxWidth(), color = palette[1], trackColor = palette[0].copy(alpha = 0.2f)) }
                            item { Text(if (english) completed.size.toString() + "/5 lessons completed" else completed.size.toString() + " از ۵ درس تکمیل شده", color = ink) }
                            item { Text(if (english) "Your badges" else "مدال‌های تو", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                            item { Text(if (completed.size >= 5) "🥉   🥈   🥇   💎   🏆" else "🥉   🔒   🔒   🔒   🔒", fontSize = 32.sp) }
                        }
                        "trade" -> {
                            val scenario = scenarios[scenarioIndex]
                            item { Text("XAUUSD • DEMO MARKET", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Black) }
                            item {
                                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFFB8F3FF), Color(0xFFE7DFFF))), RoundedCornerShape(24.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (english) "Gold / US Dollar" else "طلا / دلار آمریکا", color = ink, fontWeight = FontWeight.Bold)
                                    Text("$2,650.40", color = ink, fontSize = 32.sp, fontWeight = FontWeight.Black)
                                    Text(if (english) "Illustrative sample price • not live" else "قیمت نمونه و غیرزنده", color = ink, fontSize = 12.sp)
                                    Text(if (english) scenario.enTitle else scenario.faTitle, color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(if (english) scenario.en else scenario.fa, color = ink)
                                }
                            }
                            item { Text(if (english) "Choose your action" else "تصمیمت چیه؟", color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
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
                                            colors = ButtonDefaults.buttonColors(containerColor = when (choice) { "BUY" -> palette[2]; "SELL" -> palette[4]; else -> palette[1] })) {
                                            Text(if (english) choice else when (choice) { "BUY" -> "خرید"; "SELL" -> "فروش"; else -> "صبر" }, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            if (scenarioAnswered) item {
                                InfoPanel((if (scenarioChoice == scenario.answer) (if (english) "Correct! +20 XP. " else "آفرین! ۲۰ XP گرفتی. ") else (if (english) "Good try. " else "تلاش خوبی بود. ")) +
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
private fun InfoPanel(message: String) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(20.dp)).padding(18.dp)) {
        Text(message, color = ink, lineHeight = 24.sp)
    }
}

@Composable
private fun GameCard(colorIndex: Int, emoji: String, heading: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.White, shape = RoundedCornerShape(22.dp), shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(54.dp).background(palette[colorIndex].copy(alpha = 0.22f), RoundedCornerShape(17.dp)), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 27.sp) }
            Column(Modifier.weight(1f)) {
                Text(heading, color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(subtitle, color = ink.copy(alpha = 0.65f), fontSize = 12.sp)
            }
            Text("›", color = palette[colorIndex], fontSize = 28.sp, fontWeight = FontWeight.Black)
        }
    }
}