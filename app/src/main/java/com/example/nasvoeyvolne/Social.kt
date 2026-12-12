package com.example.nasvoeyvolne

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject

internal typealias SaveDetails = (JSONObject) -> Unit

private val sea = Color(0xFF246B6A)
private val mint = Color(0xFFDCEDE9)
private val questions = linkedMapOf(
    "calls" to "Звонки", "sarcasm" to "Сарказм", "touch" to "Прикосновения",
    "messages" to "Частота сообщений", "plans" to "Спонтанность", "direct" to "Прямолинейность"
)
private val spectrum = Brush.horizontalGradient(listOf(Color(0xFFD66C67), Color(0xFFF2BD59), Color(0xFF269478)))
internal fun batteryLevel(raw: String): Int? = when (raw) {
    "rest" -> 15
    "slow" -> 50
    "open" -> 90
    else -> raw.toIntOrNull()?.takeIf { it in 0..100 }
}

@Composable
private fun Panel(color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = color, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun LevelControl(me: RemoteProfile, save: SaveDetails) {
    val current = batteryLevel(me.battery)
    var level by remember(me.id, current) { mutableFloatStateOf((current ?: 50).toFloat()) }
    Text("Моя социальная батарейка", style = MaterialTheme.typography.titleMedium, color = sea)
    Text(if (current == null) "Скрыта · выберите уровень" else "В чатах · $current%")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(9.dp)
            .clip(RoundedCornerShape(8.dp)).background(spectrum))
        Slider(value = level, onValueChange = { level = it }, valueRange = 0f..100f,
            modifier = Modifier.semantics { contentDescription = "Мой уровень в процентах" },
            colors = SliderDefaults.colors(thumbColor = sea,
                activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = { save(JSONObject().put("battery", level.roundToInt())) },
            enabled = current != level.roundToInt()) { Text("Показать ${level.roundToInt()}%") }
        if (current != null) TextButton(onClick = { save(JSONObject().put("battery", "")) }) { Text("Скрыть") }
    }
    Text("Уровень видят только ваши собеседники.", style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun BatterySettings(me: RemoteProfile, save: SaveDetails) {
    Panel { LevelControl(me, save) }
}

@Composable
internal fun PeerLevel(peer: RemoteProfile, me: RemoteProfile, save: SaveDetails) {
    val level = batteryLevel(peer.battery)
    var open by remember(peer.id) { mutableStateOf(false) }
    var edit by remember(peer.id) { mutableStateOf(false) }
    val info = if (level == null) "Статус скрыт" else "$level%"
    Box(Modifier.fillMaxWidth().semantics { contentDescription = "Социальная батарейка, ${peer.name}, $info" }
        .clickable { open = true }.height(24.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFE4EAE9))) {
            if (level != null) {
                Box(Modifier.fillMaxSize().background(spectrum))
                Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(1f - level / 100f)
                    .background(Color(0xFFE4EAE9)))
                if (level == 0) Box(Modifier.width(4.dp).fillMaxHeight().background(Color(0xFFD66C67)))
            }
        }
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false; edit = false },
        title = { Text("Социальная батарейка собеседника") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${peer.name} · $info", color = sea, style = MaterialTheme.typography.titleLarge)
                if (edit) LevelControl(me, save)
                else TextButton(onClick = { edit = true }) { Text("Изменить мою батарейку") }
            }
        },
        confirmButton = { TextButton(onClick = { open = false; edit = false }) { Text("Закрыть") } })
}

@Composable
internal fun PassportEditor(me: RemoteProfile, save: SaveDetails) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var publish by rememberSaveable { mutableStateOf(me.showPassport) }
    val values = questions.keys.map { id ->
        rememberSaveable(id) { mutableStateOf(me.passport[id].orEmpty()) }
    }
    Panel(mint) {
        Text("Паспорт коммуникации", style = MaterialTheme.typography.titleLarge)
        Text(if (me.showPassport) "Заполненные поля видны другим" else "Виден только вам")
        OutlinedButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Свернуть" else "Развернуть") }
        if (expanded) {
            Text("Заполните только важные для вас поля. Например, «Перед звонком напиши».")
            questions.values.forEachIndexed { i, title ->
                OutlinedTextField(values[i].value, { values[i].value = it.take(160) },
                    Modifier.fillMaxWidth(), label = { Text(title) })
            }
            Option("Показывать паспорт другим", publish) { publish = it }
            Button(onClick = {
                val data = JSONObject()
                questions.keys.forEachIndexed { i, key -> data.put(key, values[i].value) }
                save(JSONObject().put("passport", data).put("showPassport", publish))
            }) { Text("Сохранить паспорт") }
        }
    }
}

@Composable
internal fun PassportView(person: RemoteProfile) {
    if (!person.showPassport || person.passport.isEmpty()) return
    var expanded by remember(person.id) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) {
        Text(if (expanded) "Свернуть паспорт  ↑" else "Паспорт коммуникации  ↓")
    }
    if (expanded) questions.forEach { (id, title) ->
        person.passport[id]?.let {
            Text(title, fontWeight = FontWeight.Bold, color = sea)
            Text(it)
        }
    }
}

@Composable
internal fun InterestsPage(me: RemoteProfile, people: List<RemoteProfile>, save: SaveDetails,
                           like: (RemoteProfile) -> Unit, openChat: (RemoteProfile) -> Unit, enabled: Boolean) {
    var topic by rememberSaveable { mutableStateOf(me.topic) }
    var story by rememberSaveable { mutableStateOf(me.story) }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(mint) {
            Text("Мой специальный интерес", style = MaterialTheme.typography.titleLarge)
            if (me.topic.isNotBlank() && !editing) {
                Text(me.topic, fontWeight = FontWeight.Bold)
                Text(me.story)
            }
            if (!editing) {
                OutlinedButton(onClick = { editing = true }) {
                    Text(if (me.topic.isEmpty()) "Рассказать об увлечении" else "Редактировать")
                }
            } else {
                OutlinedTextField(topic, { topic = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("Тема") })
                OutlinedTextField(story, { story = it.take(1200) }, Modifier.fillMaxWidth(), minLines = 4,
                    label = { Text("Что вас увлекает?") }, supportingText = { Text("${story.length}/1200") })
                Button(enabled = enabled && topic.isNotBlank() && story.isNotBlank(), onClick = {
                    save(JSONObject().put("topic", topic).put("story", story))
                    editing = false
                }) { Text("Сохранить рассказ") }
                if (me.topic.isNotEmpty()) ConfirmAction("Удалить рассказ", "Текст исчезнет из раздела интересов.") {
                    topic = ""; story = ""; editing = false
                    save(JSONObject().put("topic", "").put("story", ""))
                }
            }
        }
        if (me.paused) {
            Text("Поиск на паузе. Ваш рассказ скрыт из поиска. Возобновить его можно в анкете.")
        } else {
            Text("Найти по увлечению", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Игра, музыка, наука…") })
            val found = people.filter { person ->
                listOf(person.topic, person.story, person.interests).any { it.contains(query.trim(), true) }
            }.sortedByDescending { it.story.isNotEmpty() }
            if (found.isEmpty()) Text("Попробуйте другое слово или часть названия.")
            found.forEach { person ->
                key(person.id) {
                    Panel {
                        Text(person.topic.ifBlank { person.interests }, color = sea, fontWeight = FontWeight.Bold)
                        Text("${person.name}, ${person.age}" + if (person.id in demoIds) " · Демо" else "")
                        if (person.story.isNotBlank()) Text(person.story)
                        Text(person.interests, style = MaterialTheme.typography.bodyMedium)
                        PassportView(person)
                        when {
                            person.matched -> Button(onClick = { openChat(person) }, enabled = enabled) { Text("Открыть чат") }
                            person.likedByMe -> Text("Симпатия отправлена", color = sea)
                            else -> OutlinedButton(onClick = { like(person) }, enabled = enabled) { Text("Отправить симпатию") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SearchSettings(me: RemoteProfile, save: SaveDetails) {
    Panel(mint) {
        Text(if (me.paused) "Поиск на паузе" else "Поиск включён", style = MaterialTheme.typography.titleLarge)
        Text("На паузе анкета и рассказ скрыты из поиска. Взаимные чаты остаются доступны.")
        OutlinedButton(onClick = { save(JSONObject().put("paused", !me.paused)) }) {
            Text(if (me.paused) "Возобновить поиск" else "Приостановить поиск")
        }
    }
}

@Composable
internal fun ExitChoices(choose: (String) -> Unit, block: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    AssistChip(onClick = { open = true }, label = { Text("Завершить общение") })
    if (open) AlertDialog(onDismissRequest = { open = false },
        title = { Text("Как закончить разговор?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Любую фразу можно изменить перед отправкой. Объяснять свой выбор необязательно.")
                listOf("Спасибо за предложение. Я не хочу встречаться.",
                    "Спасибо за общение. Я хочу завершить наше знакомство. Прошу больше не писать.",
                    "Я чувствую дружескую симпатию. Тебе хотелось бы остаться друзьями?").forEach { phrase ->
                    TextButton(onClick = { open = false; choose(phrase) }) { Text(phrase) }
                }
                ConfirmAction("Заблокировать без сообщения", blockWarning) { open = false; block() }
            }
        }, confirmButton = { TextButton(onClick = { open = false }) { Text("Закрыть") } })
}

internal const val blockWarning = "Вы исчезнете из лент и чатов друг друга. Сообщение не отправится. После разблокировки для доступа к истории потребуется новая взаимная симпатия."
