package com.example.taskgame

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskgame.model.Quest
import com.example.taskgame.model.SubTask
import com.example.taskgame.network.Repository
import com.example.taskgame.storage.loadCoins
import com.example.taskgame.storage.loadQuests
import com.example.taskgame.storage.loadXp
import com.example.taskgame.storage.saveCoins
import com.example.taskgame.storage.saveQuests
import com.example.taskgame.storage.saveXp
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.ColumnScope

enum class Screen {
    HOME, QUESTS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TaskGameApp()
                }
            }
        }
    }
}

@Composable
fun TaskGameApp() {
    val context = LocalContext.current
    val repo = remember { Repository() }
    val scope = rememberCoroutineScope()

    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    val quests = remember { mutableStateListOf<Quest>().apply { addAll(loadQuests(context)) } }
    var xp by rememberSaveable { mutableStateOf(loadXp(context)) }
    var coins by rememberSaveable { mutableStateOf(loadCoins(context)) }
    var loading by rememberSaveable { mutableStateOf(false) }
    var errorText by rememberSaveable { mutableStateOf("") }

    val completedSubtasks = quests.sumOf { q -> q.subtasks.count { it.done } }
    val totalSubtasks = quests.sumOf { it.subtasks.size }
    val pendingSubtasks = totalSubtasks - completedSubtasks
    val health = (100 - pendingSubtasks * 2).coerceIn(15, 100)
    val level = xp / 100 + 1
    val xpInLevel = xp % 100

    fun persist() {
        saveQuests(context, quests)
        saveXp(context, xp)
        saveCoins(context, coins)
    }

    when (screen) {
        Screen.HOME -> HomeScreen(
            health = health,
            level = level,
            xpInLevel = xpInLevel,
            coins = coins,
            questsCount = quests.size,
            completedSubtasks = completedSubtasks,
            totalSubtasks = totalSubtasks,
            onOpenTasks = { screen = Screen.QUESTS }
        )

        Screen.QUESTS -> QuestsScreen(
            quests = quests,
            loading = loading,
            errorText = errorText,
            onBack = { screen = Screen.HOME },
            onAddQuest = { title ->
                scope.launch {
                    try {
                        loading = true
                        errorText = ""
                        val response = repo.generateSteps(title)
                        val nextQuestId = (quests.maxOfOrNull { it.id } ?: 0) + 1
                        val subtasks = response.steps.mapIndexed { index, text ->
                            SubTask(id = index + 1, text = text)
                        }
                        quests.add(
                            Quest(
                                id = nextQuestId,
                                title = title,
                                expanded = true,
                                done = false,
                                subtasks = subtasks
                            )
                        )
                        persist()
                    } catch (e: Exception) {
                        errorText = e.message ?: "Не удалось получить шаги от API"
                    } finally {
                        loading = false
                    }
                }
            },
            onToggleExpand = { questId ->
                val index = quests.indexOfFirst { it.id == questId }
                if (index != -1) {
                    val q = quests[index]
                    quests[index] = q.copy(expanded = !q.expanded)
                    persist()
                }
            },
            onDeleteQuest = { questId ->
                val index = quests.indexOfFirst { it.id == questId }
                if (index != -1) {
                    quests.removeAt(index)
                    persist()
                }
            },
            onToggleSubtask = { questId, subtaskId ->
                val questIndex = quests.indexOfFirst { it.id == questId }
                if (questIndex != -1) {
                    val quest = quests[questIndex]
                    val before = quest.subtasks.firstOrNull { it.id == subtaskId }
                    val updated = quest.subtasks.map {
                        if (it.id == subtaskId) it.copy(done = !it.done) else it
                    }
                    if (before != null) {
                        if (!before.done) {
                            xp += 10
                            coins += 3
                        } else {
                            xp = (xp - 10).coerceAtLeast(0)
                            coins = (coins - 3).coerceAtLeast(0)
                        }
                    }
                    quests[questIndex] = quest.copy(
                        subtasks = updated,
                        done = updated.all { it.done }
                    )
                    persist()
                }
            }
        )
    }
}

@Composable
fun HomeScreen(
    health: Int,
    level: Int,
    xpInLevel: Int,
    coins: Int,
    questsCount: Int,
    completedSubtasks: Int,
    totalSubtasks: Int,
    onOpenTasks: () -> Unit
) {
    val anim = rememberInfiniteTransition(label = "hero")
    val scale by anim.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF111827), Color(0xFF2B5876), Color(0xFF4E4376))))
            .padding(18.dp)
    ) {
        Button(
            onClick = onOpenTasks,
            modifier = Modifier.align(Alignment.TopCenter),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC857), contentColor = Color.Black),
            shape = RoundedCornerShape(16.dp)
        ) { Text("Задачи", fontSize = 20.sp, fontWeight = FontWeight.Bold) }

        Column(
            modifier = Modifier.fillMaxSize().padding(top = 70.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Герой квестов", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(14.dp))
            Box(modifier = Modifier.scale(scale)) { CharacterView() }
            Spacer(modifier = Modifier.height(16.dp))
            HudCard {
                Text("Уровень $level", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Опыт", color = Color(0xFFEAF4FF), fontSize = 14.sp)
                GameBar(progress = xpInLevel / 100f, color = Color(0xFFFFC857), label = "$xpInLevel / 100")
                Spacer(modifier = Modifier.height(12.dp))
                Text("Здоровье", color = Color(0xFFEAF4FF), fontSize = 14.sp)
                GameBar(progress = health / 100f, color = if (health > 50) Color(0xFF2ECC71) else Color(0xFFE63946), label = "$health / 100")
                Spacer(modifier = Modifier.height(12.dp))
                Text("Монеты: $coins", color = Color(0xFFFFE082), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            HudCard {
                Text("Квестов: $questsCount", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (totalSubtasks == 0) "Добавь задачу, и API разложит её на 10 шагов."
                    else "Пройдено шагов: $completedSubtasks из $totalSubtasks",
                    color = Color(0xFFDDEBFF),
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
fun HudCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0x3324335E)),
        border = BorderStroke(1.dp, Color(0x66FFFFFF)),
        shape = RoundedCornerShape(20.dp)
    ) { Column(modifier = Modifier.padding(16.dp), content = content) }
}

@Composable
fun GameBar(progress: Float, color: Color, label: String) {
    Box(
        modifier = Modifier.fillMaxWidth().height(24.dp)
            .border(2.dp, Color.White, RoundedCornerShape(14.dp))
            .background(Color(0x44FFFFFF), RoundedCornerShape(14.dp))
    ) {
        Box(
            modifier = Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(color, RoundedCornerShape(14.dp))
        )
        Text(text = label, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
fun CharacterView() {
    Box(modifier = Modifier.size(240.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            drawCircle(Color(0xFFFFD6A5), radius = 44f, center = Offset(cx, 55f))
            drawArc(
                color = Color(0xFF5C3D2E),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - 46f, 15f),
                size = Size(92f, 48f),
                style = Stroke(width = 12f, cap = StrokeCap.Round)
            )
            drawCircle(Color.Black, radius = 4f, center = Offset(cx - 15f, 52f))
            drawCircle(Color.Black, radius = 4f, center = Offset(cx + 15f, 52f))
            drawLine(Color.Black, Offset(cx - 10f, 72f), Offset(cx + 10f, 72f), 4f, StrokeCap.Round)
            drawRoundRect(Color(0xFF6A4C93), topLeft = Offset(cx - 36f, 100f), size = Size(72f, 78f))
            drawLine(Color(0xFFFFD6A5), Offset(cx - 36f, 118f), Offset(cx - 78f, 145f), 10f, StrokeCap.Round)
            drawLine(Color(0xFFFFD6A5), Offset(cx + 36f, 118f), Offset(cx + 78f, 145f), 10f, StrokeCap.Round)
            drawLine(Color(0xFF1D3557), Offset(cx - 18f, 178f), Offset(cx - 35f, 228f), 12f, StrokeCap.Round)
            drawLine(Color(0xFF1D3557), Offset(cx + 18f, 178f), Offset(cx + 35f, 228f), 12f, StrokeCap.Round)
        }
    }
}

@Composable
fun QuestsScreen(
    quests: List<Quest>,
    loading: Boolean,
    errorText: String,
    onBack: () -> Unit,
    onAddQuest: (String) -> Unit,
    onToggleExpand: (Int) -> Unit,
    onDeleteQuest: (Int) -> Unit,
    onToggleSubtask: (Int, Int) -> Unit
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var newQuest by rememberSaveable { mutableStateOf("") }

    Box(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF8EDE3), Color(0xFFDDBEA9)))).padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onBack, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF84A59D), contentColor = Color.White)) {
                    Text("Назад")
                }
                Button(onClick = { showDialog = true }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF6BD60), contentColor = Color.Black)) {
                    Text("Новая задача", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("AI генерирует 10 шагов...")
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (errorText.isNotBlank()) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE5E5))) {
                    Text(errorText, modifier = Modifier.padding(12.dp), color = Color(0xFF9B2226))
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (quests.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Нет задач", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6D6875))
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                    items(quests, key = { it.id }) { quest ->
                        QuestCard(
                            quest = quest,
                            onToggleExpand = { onToggleExpand(quest.id) },
                            onDelete = { onDeleteQuest(quest.id) },
                            onToggleSubtask = { subId -> onToggleSubtask(quest.id, subId) }
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Новая задача") },
            text = {
                OutlinedTextField(
                    value = newQuest,
                    onValueChange = { newQuest = it },
                    label = { Text("Введите задачу") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = newQuest.trim()
                    if (value.isNotEmpty()) {
                        onAddQuest(value)
                        newQuest = ""
                        showDialog = false
                    }
                }) { Text("Создать") }
            },
            dismissButton = {
                TextButton(onClick = {
                    newQuest = ""
                    showDialog = false
                }) { Text("Отмена") }
            }
        )
    }
}

@Composable
fun QuestCard(
    quest: Quest,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit,
    onToggleSubtask: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = if (quest.done) Color(0xFFE8F7E8) else Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(38.dp).background(if (quest.done) Color(0xFF2ECC71) else Color(0xFFE07A5F), CircleShape), contentAlignment = Alignment.Center) {
                    Text(quest.id.toString(), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(quest.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2F3E46))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(if (quest.done) "Квест завершён" else "Шагов: ${quest.subtasks.size}", color = Color(0xFF6B705C), fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(if (quest.expanded) "Свернуть" else "Открыть", color = Color(0xFF1565C0), fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onToggleExpand() })
                Spacer(modifier = Modifier.width(18.dp))
                Text("Удалить", color = Color(0xFFD62828), fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onDelete() })
            }
            if (quest.expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                quest.subtasks.forEach { sub ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                        Text(if (sub.done) "✅" else "⬜", modifier = Modifier.clickable { onToggleSubtask(sub.id) })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = sub.text, modifier = Modifier.weight(1f), color = Color(0xFF2F3E46))
                    }
                }
            }
        }
    }
}
