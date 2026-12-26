package com.example.clickerlegends

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow

private val Night = Color(0xFF090B18)
private val Panel = Color(0xFF171B31)
private val Purple = Color(0xFF9B7BFF)
private val Gold = Color(0xFFFFD166)
private val Mint = Color(0xFF5DE2C2)
private val White = Color(0xFFF4F2FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("legend_save", MODE_PRIVATE)
        setContent { ClickerLegends(prefs) }
    }
}

data class Pet(val name: String, val emoji: String, val bonus: Double, val rarity: String)
data class Upgrade(val name: String, val emoji: String, val description: String, val baseCost: Double, val kind: String)

private val pets = listOf(
    Pet("Cloud Kitty", "🐱", 0.10, "Common"),
    Pet("Lucky Fox", "🦊", 0.25, "Rare"),
    Pet("Mini Dragon", "🐉", 0.55, "Epic"),
    Pet("Star Phoenix", "🦅", 1.20, "Legendary"),
    Pet("Cosmic Slime", "🪼", 2.50, "Mythic")
)
private val upgrades = listOf(
    Upgrade("Stronger Finger", "👆", "+1 base coin per tap", 25.0, "tap"),
    Upgrade("Golden Gloves", "🧤", "Adds +5 coins per tap", 180.0, "tap"),
    Upgrade("Coin Magnet", "🧲", "+2 coins per second", 90.0, "auto"),
    Upgrade("Tiny Factory", "🏭", "+12 coins per second", 650.0, "auto"),
    Upgrade("Legend Engine", "⚙️", "+75 coins per second", 4200.0, "auto")
)

private fun fmt(v: Double): String {
    if (v < 1000) return floor(v).toLong().toString()
    val units = listOf("K", "M", "B", "T", "Qa", "Qi")
    var n = v
    var i = -1
    while (n >= 1000 && i < units.lastIndex) { n /= 1000.0; i++ }
    return String.format("%.2f%s", n, units[i])
}
private fun cost(base: Double, level: Int) = base * 1.17.pow(level.toDouble())

@Composable
fun ClickerLegends(prefs: android.content.SharedPreferences) {
    var coins by remember { mutableDoubleStateOf(prefs.getString("coins", "0")!!.toDoubleOrNull() ?: 0.0) }
    var lifetime by remember { mutableDoubleStateOf(prefs.getString("lifetime", "0")!!.toDoubleOrNull() ?: 0.0) }
    var tapLevel by remember { mutableIntStateOf(prefs.getInt("tap", 0)) }
    var gloveLevel by remember { mutableIntStateOf(prefs.getInt("glove", 0)) }
    var magnetLevel by remember { mutableIntStateOf(prefs.getInt("magnet", 0)) }
    var factoryLevel by remember { mutableIntStateOf(prefs.getInt("factory", 0)) }
    var engineLevel by remember { mutableIntStateOf(prefs.getInt("engine", 0)) }
    var rebirths by remember { mutableIntStateOf(prefs.getInt("rebirths", 0)) }
    var petIndex by remember { mutableIntStateOf(prefs.getInt("pet", -1)) }
    var petCount by remember { mutableIntStateOf(prefs.getInt("petCount", 0)) }
    var lastDaily by remember { mutableLongStateOf(prefs.getLong("daily", 0L)) }
    var lastSeen by remember { mutableLongStateOf(prefs.getLong("lastSeen", System.currentTimeMillis())) }
    var tab by remember { mutableStateOf("Home") }
    var toast by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }

    val now = System.currentTimeMillis()
    val petBonus = if (petIndex >= 0) pets[petIndex].bonus else 0.0
    val multiplier = (1.0 + rebirths * 0.5) * (1.0 + petBonus)
    val tapPower = (1.0 + tapLevel + gloveLevel * 5.0) * multiplier
    val perSecond = (magnetLevel * 2.0 + factoryLevel * 12.0 + engineLevel * 75.0) * multiplier
    val world = when {
        lifetime >= 1_000_000_000 -> "🌌 Cosmic Realm"
        lifetime >= 1_000_000 -> "🌋 Lava Lands"
        lifetime >= 10_000 -> "🌲 Mystic Forest"
        else -> "🌱 Starter Valley"
    }

    fun save() {
        prefs.edit()
            .putString("coins", coins.toString()).putString("lifetime", lifetime.toString())
            .putInt("tap", tapLevel).putInt("glove", gloveLevel).putInt("magnet", magnetLevel)
            .putInt("factory", factoryLevel).putInt("engine", engineLevel)
            .putInt("rebirths", rebirths).putInt("pet", petIndex).putInt("petCount", petCount)
            .putLong("daily", lastDaily).putLong("lastSeen", System.currentTimeMillis()).apply()
    }
    fun earn(amount: Double) { coins += amount; lifetime += amount }
    fun buy(u: Upgrade) {
        val level = when(u.kind) { "tap" -> tapLevel; "glove" -> gloveLevel; "magnet" -> magnetLevel; "factory" -> factoryLevel; else -> engineLevel }
        val price = cost(u.baseCost, level)
        if (coins >= price) {
            coins -= price
            when(u.kind) { "tap" -> tapLevel++; "glove" -> gloveLevel++; "magnet" -> magnetLevel++; "factory" -> factoryLevel++; else -> engineLevel++ }
            toast = "${u.name} upgraded!"
            save()
        } else toast = "Not enough coins yet!"
    }

    LaunchedEffect(Unit) {
        val away = ((System.currentTimeMillis() - lastSeen).coerceAtLeast(0L) / 1000L).coerceAtMost(8 * 60 * 60L)
        val rate = (magnetLevel * 2.0 + factoryLevel * 12.0 + engineLevel * 75.0) * (1.0 + rebirths * 0.5) * (1.0 + petBonus)
        if (away > 10 && rate > 0) {
            val bonus = away * rate * 0.25
            earn(bonus)
            toast = "Welcome back! +${fmt(bonus)} offline coins"
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            if (perSecond > 0) earn(perSecond)
            tick++
            if (tick % 5 == 0) save()
        }
    }
    LaunchedEffect(toast) {
        if (toast.isNotBlank()) { delay(2400); toast = "" }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = Purple, onBackground = White,
        onSurface = White, secondary = Mint
    )) {
        Column(Modifier.fillMaxSize().background(Night)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CLICKER", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("LEGENDS", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("💰 ${fmt(coins)}", color = Gold, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("⚡ ${fmt(perSecond)}/sec", color = Mint, fontSize = 12.sp)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when(tab) {
                    "Home" -> HomeScreen(coins, lifetime, world, tapPower, perSecond, petIndex, rebirths) { earn(tapPower); save() }
                    "Upgrades" -> UpgradeScreen(coins, listOf(
                        upgrades[0] to tapLevel, upgrades[1] to gloveLevel, upgrades[2] to magnetLevel,
                        upgrades[3] to factoryLevel, upgrades[4] to engineLevel
                    ), ::buy)
                    "Pets" -> PetsScreen(coins, petIndex, petCount, { cost(250.0, petCount) }) { price ->
                        if (coins >= price) {
                            coins -= price
                            val roll = (0..999).random()
                            petIndex = when { roll < 5 -> 4; roll < 45 -> 3; roll < 180 -> 2; roll < 500 -> 1; else -> 0 }
                            petCount++
                            toast = "You hatched ${pets[petIndex].name}!"
                            save()
                        } else toast = "You need more coins!"
                    }
                    "Rebirth" -> RebirthScreen(coins, rebirths, lifetime) {
                        if (coins >= 100_000.0 * (2.5.pow(rebirths.toDouble()))) {
                            coins = 0.0; tapLevel = 0; gloveLevel = 0; magnetLevel = 0; factoryLevel = 0; engineLevel = 0
                            rebirths++; toast = "REBIRTH! Permanent +50% boost!"
                            save()
                        } else toast = "Keep collecting coins to rebirth!"
                    }
                    else -> StatsScreen(lifetime, rebirths, petCount, tapPower, perSecond, lastDaily, {
                        val day = System.currentTimeMillis() / 86_400_000L
                        if (lastDaily != day) {
                            val reward = max(500.0, perSecond * 300.0 + tapPower * 100.0)
                            earn(reward); lastDaily = day; toast = "Daily reward: +${fmt(reward)} coins!"; save()
                        } else toast = "Daily reward already claimed. Come back tomorrow!"
                    })
                }
                if (toast.isNotBlank()) {
                    Surface(Modifier.align(Alignment.BottomCenter).padding(14.dp), color = Color(0xFF303653), shape = RoundedCornerShape(14.dp)) {
                        Text(toast, Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            NavigationBar(containerColor = Color(0xFF111529), contentColor = White) {
                listOf("Home", "Upgrades", "Pets", "Rebirth", "Stats").forEach { item ->
                    NavigationBarItem(selected = tab == item, onClick = { tab = item },
                        icon = { Icon(when(item) { "Home" -> Icons.Default.Home; "Upgrades" -> Icons.Default.Upgrade; "Pets" -> Icons.Default.Pets; "Rebirth" -> Icons.Default.Refresh; else -> Icons.Default.EmojiEvents }, contentDescription = item) },
                        label = { Text(item, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Gold, selectedTextColor = Gold,
                            indicatorColor = Color(0xFF292344), unselectedIconColor = Color.LightGray, unselectedTextColor = Color.LightGray))
                }
            }
        }
    }
}

@Composable
fun HomeScreen(coins: Double, lifetime: Double, world: String, tapPower: Double, perSecond: Double, petIndex: Int, rebirths: Int, onTap: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(color = Color(0xFF211D3D), shape = RoundedCornerShape(20.dp)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(world, Modifier.weight(1f), color = White, fontWeight = FontWeight.Bold)
                Text("♻️ $rebirths", color = Mint, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("YOUR TREASURE", color = Color.LightGray, fontSize = 12.sp, letterSpacing = 2.sp)
        Text("💰 ${fmt(coins)}", color = Gold, fontSize = 38.sp, fontWeight = FontWeight.Black)
        Text("+${fmt(tapPower)} per tap  •  +${fmt(perSecond)}/sec", color = Mint, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(248.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF5743A5), Color(0xFF25204A), Night))))
            Surface(
                modifier = Modifier.size(190.dp).clip(CircleShape).clickable { onTap() },
                color = Color(0xFF2D2859), shape = CircleShape, shadowElevation = 18.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (petIndex >= 0) listOf("🐱","🦊","🐉","🦅","🪼")[petIndex] else "💎", fontSize = 70.sp)
                        Text("TAP!", color = Gold, fontSize = 27.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Tap the crystal to collect coins!", color = Color.LightGray, fontSize = 14.sp)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MiniStat("TOTAL EARNED", fmt(lifetime))
            MiniStat("TAP POWER", fmt(tapPower))
            MiniStat("WORLD", world.substringBefore(" ").removeEmojiSafe())
        }
    }
}
private fun String.removeEmojiSafe() = replace(Regex("[^A-Za-z ]"), "").ifBlank { "Start" }

@Composable
fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun UpgradeScreen(coins: Double, rows: List<Pair<Upgrade, Int>>, onBuy: (Upgrade) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageTitle("⚡ POWER UP", "Spend coins to become unstoppable.") }
        items(rows) { (u, level) ->
            val price = cost(u.baseCost, level)
            Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(u.emoji, fontSize = 30.sp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(u.name, color = White, fontWeight = FontWeight.Bold)
                        Text(u.description, color = Color.LightGray, fontSize = 11.sp)
                        Text("LEVEL $level", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { onBuy(u) }, enabled = coins >= price, colors = ButtonDefaults.buttonColors(containerColor = Purple, disabledContainerColor = Color(0xFF38394B)), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("💰 ${fmt(price)}", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun PetsScreen(coins: Double, petIndex: Int, petCount: Int, price: () -> Double, onHatch: (Double) -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PageTitle("🥚 PET LAB", "Hatch a companion. Get a permanent boost.")
        Spacer(Modifier.height(16.dp))
        Text("🥚", fontSize = 90.sp)
        Text("MYSTERY EGG", color = Gold, fontWeight = FontWeight.Black, fontSize = 22.sp)
        Text("Hatch cost: ${fmt(price())} coins", color = Color.LightGray)
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onHatch(price()) }, enabled = coins >= price(), colors = ButtonDefaults.buttonColors(containerColor = Purple)) { Text("HATCH EGG ✨") }
        Text("Eggs opened: $petCount", color = Mint, modifier = Modifier.padding(12.dp))
        if (petIndex >= 0) {
            Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("YOUR ACTIVE PET", color = Color.LightGray, fontSize = 11.sp)
                    Text("${pets[petIndex].emoji} ${pets[petIndex].name}", color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${pets[petIndex].rarity} • +${(pets[petIndex].bonus * 100).toInt()}% earnings", color = Gold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Possible pets", color = White, fontWeight = FontWeight.Bold)
        pets.forEach { p -> Text("${p.emoji}  ${p.name}  •  ${p.rarity}  •  +${(p.bonus*100).toInt()}%", color = Color.LightGray, modifier = Modifier.padding(3.dp)) }
    }
}

@Composable
fun RebirthScreen(coins: Double, rebirths: Int, lifetime: Double, onRebirth: () -> Unit) {
    val requirement = 100_000.0 * 2.5.pow(rebirths.toDouble())
    Column(Modifier.fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PageTitle("♻️ REBIRTH", "Reset upgrades. Keep your legacy.")
        Spacer(Modifier.height(25.dp))
        Text("✨", fontSize = 90.sp)
        Text("LEGEND RESET", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Black)
        Text("Your next rebirth permanently adds +50% to all earnings.", color = Color.LightGray, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Text("Progress: ${fmt(coins)} / ${fmt(requirement)}", color = White, fontWeight = FontWeight.Bold)
        LinearProgressIndicator(progress = { (coins / requirement).toFloat().coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), color = Mint, trackColor = Panel)
        Button(onClick = onRebirth, enabled = coins >= requirement, colors = ButtonDefaults.buttonColors(containerColor = Purple), modifier = Modifier.fillMaxWidth()) {
            Text("REBIRTH FOR +50% BOOST")
        }
        Spacer(Modifier.height(20.dp))
        MiniStat("REBIRTHS", rebirths.toString())
        MiniStat("LIFETIME COINS", fmt(lifetime))
    }
}

@Composable
fun StatsScreen(lifetime: Double, rebirths: Int, petCount: Int, tapPower: Double, perSecond: Double, lastDaily: Long, onDaily: () -> Unit) {
    val day = System.currentTimeMillis() / 86_400_000L
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        PageTitle("🏆 LEGEND BOARD", "Your journey to the top.")
        Spacer(Modifier.height(12.dp))
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatLine("💰 Lifetime coins", fmt(lifetime))
                StatLine("⚡ Coins per tap", fmt(tapPower))
                StatLine("⏱ Coins per second", fmt(perSecond))
                StatLine("♻️ Rebirths", rebirths.toString())
                StatLine("🐾 Eggs hatched", petCount.toString())
                StatLine("🌟 Next milestone", when { lifetime < 10_000 -> "10K: Mystic Forest"; lifetime < 1_000_000 -> "1M: Lava Lands"; lifetime < 1_000_000_000 -> "1B: Cosmic Realm"; else -> "All worlds explored!" })
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("🎁 DAILY TREASURE", color = Gold, fontWeight = FontWeight.Black, fontSize = 18.sp)
        Text("Claim a free coin bonus once every day.", color = Color.LightGray, fontSize = 12.sp)
        Button(onClick = onDaily, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), colors = ButtonDefaults.buttonColors(containerColor = if(lastDaily == day) Color.DarkGray else Purple)) {
            Text(if(lastDaily == day) "CLAIMED TODAY ✓" else "CLAIM DAILY REWARD")
        }
        Spacer(Modifier.weight(1f))
        Text("Tip: upgrades keep earning while you play. Offline earnings are collected when you return.", color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun PageTitle(title: String, subtitle: String) {
    Column {
        Text(title, color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text(subtitle, color = Color.LightGray, fontSize = 12.sp)
    }
}
@Composable
fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.LightGray, fontSize = 13.sp)
        Text(value, color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
