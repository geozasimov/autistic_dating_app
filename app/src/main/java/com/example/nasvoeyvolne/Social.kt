package com.example.nasvoeyvolne

import androidx.compose.foundation.layout.*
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
private val levels = linkedMapOf("open" to "Есть силы общаться", "slow" to "Отвечу позже",
    "rest" to "Беру паузу", "" to "Скрыть статус")
internal fun batteryText(value: String) = if (value.isEmpty()) "" else levels[value].orEmpty()

@Composable
private fun Panel(color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = color, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
internal fun BatteryBar(me: RemoteProfile, save: SaveDetails) {
    var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = true }, color = mint, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Моя социальная батарейка", color = sea, style = MaterialTheme.typography.labelLarge)
                Text(batteryText(me.battery).ifEmpty { "Статус скрыт" })
            }
            Text("Изменить", color = sea, fontWeight = FontWeight.Bold)
        }
    }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("Социальная батарейка") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Видят только собеседники во всех ваших чатах. Статус действует, пока вы его не измените.")
                levels.forEach { (id, title) ->
                    TextButton(onClick = {
                        open = false
                        save(JSONObject().put("battery", id))
                    }) { Text((if (id == me.battery) "✓  " else "") + title) }
                }
            }
        }, confirmButton = { TextButton(onClick = { open = false }) { Text("Закрыть") } })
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
