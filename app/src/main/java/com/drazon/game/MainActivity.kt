package com.drazon.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
private val colors = listOf(Color(0xFF42C9F5), Color(0xFF9475FF), Color(0xFF38E2C2), Color(0xFFFFA64D), Color(0xFFFF79B7))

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
    var answer by remember { mutableStateOf("") }
    val lessons = if (english) listOf("Candlestick basics", "Market trend", "Support & resistance", "Risk management", "Trading psychology") else listOf("آشنایی با کندل‌ها", "تشخیص روند بازار", "حمایت و مقاومت", "مدیریت سرمایه", "روان‌شناسی معامله‌گری")

    MaterialTheme(colorScheme = lightColorScheme(primary = colors[1], background = bg, surface = Color.White)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
            Scaffold(containerColor = bg, bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(selected = page == "home", onClick = { page = "home" }, icon = { Text("🏠") }, label = { Text(if (english) "Home" else "خانه") })
                    NavigationBarItem(selected = page == "academy", onClick = { page = "academy" }, icon = { Text("🎓") }, label = { Text(if (english) "Academy" else "آکادمی") })
                    NavigationBarItem(selected = page == "profile", onClick = { page = "profile" }, icon = { Text("🏆") }, label = { Text(if (english) "Profile" else "پروفایل") })
                }
            }) { padding ->
                LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(if (english) "DRAZON GAME" else "گیم درازون", color = ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                                Text("LEARN • PLAY • LEVEL UP", color = colors[1], fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { english = !english; prefs.edit().putBoolean("english", english).apply() }) { Text(if (english) "فارسی" else "ENGLISH") }
                        }
                    }
                    when (page) {
                        "home" -> {
                            item {
                                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(colors[0], colors[1], colors[4])), RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(if (english) "Ready to master gold?" else "آماده‌ای استاد بازار طلا بشی؟", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                    Text(if (english) "Practice with virtual XAUUSD scenarios." else "با سناریوهای مجازی طلا مهارتت رو بالا ببر.", color = Color.White)
                                    Text("⭐ $xp XP     🏅 $wins", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                            item { GameCard(3, "🎯", if (english) "Gold market challenge" else "چالش بازار طلا", if (english) "Choose BUY, SELL or WAIT" else "خرید، فروش یا صبر؟") { page = "trade"; answer = "" } }
                            item { GameCard(2, "🎓", if (english) "Trading academy" else "آکادمی معامله‌گری", if (english) "Five learning stages" else "پنج مرحله آموزشی") { page = "academy" } }
                            item { GameCard(4, "🗺️", if (english) "Adventure map" else "نقشه ماجراجویی", if (english) "Learn and level up" else "یاد بگیر و ارتقا بگیر") { page = "academy" } }
                        }
                        "academy" -> {
                            item { Text(if (english) "TRADING ACADEMY" else "آکادمی معامله‌گری", color = ink, fontSize = 21.sp, fontWeight = FontWeight.Black) }
                            items(lessons.size) { index ->
                                GameCard(index, "✦", (index + 1).toString() + ". " + lessons[index], if (english) "Tap to complete • +20 XP" else "برای تکمیل لمس کن • ۲۰ امتیاز") {
                                    xp += 20
                                    prefs.edit().putInt("xp", xp).apply()
                                }
                            }
                        }
                        "profile" -> {
                            item {
                                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(colors[1], colors[4])), RoundedCornerShape(26.dp)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("🧑‍🚀", fontSize = 54.sp)
                                    Text(if (english) "Gold Explorer" else "کاوشگر طلا", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                    Text("$xp XP  •  $wins", color = Color.White)
                                }
                            }
                            item { Text(if (english) "Your badges" else "مدال‌های تو", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                            item { Text("🥉   🥈   🥇   💎   🏆", fontSize = 32.sp) }
                        }
                        "trade" -> {
                            item { Text("XAUUSD • DEMO MARKET", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Black) }
                            item {
                                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFFB8F3FF), Color(0xFFE7DFFF))), RoundedCornerShape(24.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (english) "Gold / US Dollar" else "طلا / دلار آمریکا", color = ink, fontWeight = FontWeight.Bold)
                                    Text("$2,650.40", color = ink, fontSize = 32.sp, fontWeight = FontWeight.Black)
                                    Text(if (english) "Illustrative sample price • not live" else "قیمت نمونه و غیرزنده", color = ink, fontSize = 12.sp)
                                    Text(if (english) "Sideways market. Wait for a clear breakout." else "بازار نوسانی است؛ منتظر شکست معتبر بمان.", color = ink)
                                }
                            }
                            item {
                                Text(if (english) "What would you do?" else "تصمیمت چیه؟", color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("BUY", "SELL", "WAIT").forEach { choice ->
                                        Button(onClick = {
                                            answer = choice
                                            if (choice == "WAIT") {
                                                xp += 30
                                                wins += 1
                                                prefs.edit().putInt("xp", xp).putInt("wins", wins).apply()
                                            }
                                        }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = when (choice) { "BUY" -> colors[2]; "SELL" -> colors[4]; else -> colors[1] })) {
                                            Text(if (english) choice else when (choice) { "BUY" -> "خرید"; "SELL" -> "فروش"; else -> "صبر" }, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            if (answer.isNotEmpty()) item {
                                Text(if (answer == "WAIT") {
                                    if (english) "Correct! Patience is a trading skill. +30 XP" else "آفرین! صبر هم مهارت معاملاتی است. ۳۰ امتیاز گرفتی."
                                } else {
                                    if (english) "Not this time. Waiting can protect capital in a sideways market." else "این بار نه! در بازار بی‌جهت، صبر می‌تواند از سرمایه محافظت کند."
                                }, color = ink, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameCard(colorIndex: Int, emoji: String, heading: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.White, shape = RoundedCornerShape(22.dp), shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(54.dp).background(colors[colorIndex].copy(alpha = 0.22f), RoundedCornerShape(17.dp)), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 27.sp) }
            Column(Modifier.weight(1f)) {
                Text(heading, color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(subtitle, color = ink.copy(alpha = 0.65f), fontSize = 12.sp)
            }
            Text("›", color = colors[colorIndex], fontSize = 28.sp, fontWeight = FontWeight.Black)
        }
    }
}
