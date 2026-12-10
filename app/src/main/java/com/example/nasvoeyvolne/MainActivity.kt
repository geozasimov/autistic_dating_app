package com.example.nasvoeyvolne

import android.os.Bundle
import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("connection", MODE_PRIVATE)
        setContent {
            var server by remember { mutableStateOf(prefs.getString("server", "") ?: "") }
            var code by remember { mutableStateOf(prefs.getString("code", "") ?: "") }
            var connected by remember { mutableStateOf(false) }
            var me by remember { mutableStateOf<RemoteProfile?>(null) }
            var profiles by remember { mutableStateOf<List<RemoteProfile>>(emptyList()) }
            var selectedId by remember { mutableStateOf<String?>(null) }
            var error by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            var draft by remember { mutableStateOf("") }
            var copied by remember { mutableStateOf(false) }
            var editing by remember { mutableStateOf(false) }
            var name by remember { mutableStateOf("") }
            var age by remember { mutableStateOf("") }
            var interests by remember { mutableStateOf("") }
            var communication by remember { mutableStateOf("") }
            var firstMeeting by remember { mutableStateOf("") }
            var replyPace by remember { mutableStateOf("") }
            var sensoryPreferences by remember { mutableStateOf("") }

            fun runRequest(work: () -> Unit) {
                busy = true
                error = ""
                Thread {
                    try { work() } catch (e: Exception) {
                        runOnUiThread { error = e.message ?: "Нет связи с сервером" }
                    } finally { runOnUiThread { busy = false } }
                }.start()
            }
            fun client() = ApiClient(server.trim(), code.trim())
            fun connect() = runRequest {
                val api = client()
                val self = api.login()
                val list = api.profiles()
                runOnUiThread {
                    me = self; profiles = list; connected = true; editing = false
                    prefs.edit().putString("server", server.trim()).putString("code", code.trim()).apply()
                }
            }
            fun refresh() = runRequest {
                val list = client().profiles()
                runOnUiThread { profiles = list }
            }

            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                        Text("На своей волне", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Знакомства в удобном темпе", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        if (!connected) {
                            Text("Введите адрес общего сервера и личный код приглашения.")
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(server, { server = it }, label = { Text("Адрес сервера") },
                                placeholder = { Text("https://адрес.trycloudflare.com") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(code, { code = it }, label = { Text("Код приглашения") },
                                modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { connect() }, enabled = !busy && server.isNotBlank() && code.isNotBlank()) { Text("Подключиться") }
                            Spacer(Modifier.height(12.dp))
                            Text("Демо для взрослых. Не вводите реальные личные данные.")
                        } else {
                            Text("Вы: ${me?.name ?: ""}")
                            Row {
                                TextButton(onClick = { refresh() }, enabled = !busy) { Text("Обновить") }
                                TextButton(onClick = {
                                    val self = me ?: return@TextButton
                                    name = self.name; age = self.age.toString(); interests = self.interests
                                    communication = self.communication; firstMeeting = self.firstMeeting
                                    replyPace = self.replyPace; sensoryPreferences = self.sensoryPreferences
                                    editing = true; selectedId = null
                                }) { Text("Моя анкета") }
                                TextButton(onClick = { connected = false; selectedId = null; editing = false }) { Text("Сменить вход") }
                            }
                            if (editing) {
                                Text("Редактировать анкету", style = MaterialTheme.typography.titleLarge)
                                OutlinedTextField(name, { name = it }, label = { Text("Имя") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(age, { age = it }, label = { Text("Возраст, 18+") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(interests, { interests = it }, label = { Text("Интересы") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(communication, { communication = it }, label = { Text("Как удобно общаться") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(firstMeeting, { firstMeeting = it }, label = { Text("Первая встреча") }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                Text("Эти предпочтения необязательны. Напишите то, что удобно именно вам.")
                                OutlinedTextField(replyPace, { replyPace = it }, label = { Text("Темп ответов") },
                                    placeholder = { Text("Например: отвечаю вечером") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(sensoryPreferences, { sensoryPreferences = it }, label = { Text("Комфортная обстановка") },
                                    placeholder = { Text("Например: без громкой музыки") }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = {
                                    val self = me ?: return@Button
                                    runRequest {
                                        val updated = client().updateMe(self.copy(name = name, age = age.toIntOrNull() ?: 0,
                                            interests = interests, communication = communication, firstMeeting = firstMeeting,
                                            replyPace = replyPace, sensoryPreferences = sensoryPreferences))
                                        runOnUiThread { me = updated; editing = false }
                                    }
                                }, enabled = !busy) { Text("Сохранить") }
                                TextButton(onClick = { editing = false }) { Text("Отмена") }
                            } else if (selectedId == null) {
                                Text("Анкеты", style = MaterialTheme.typography.headlineSmall)
                                profiles.forEach { p ->
                                    Spacer(Modifier.height(10.dp))
                                    ElevatedCard(Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(16.dp)) {
                                            Text("${p.name}, ${p.age}", style = MaterialTheme.typography.titleLarge)
                                            Text(p.interests)
                                            if (p.matched) Text("Взаимный интерес")
                                            Button(onClick = { selectedId = p.id; draft = ""; copied = false }) { Text("Открыть профиль") }
                                        }
                                    }
                                }
                            } else {
                                val p = profiles.find { it.id == selectedId }
                                TextButton(onClick = { selectedId = null; draft = ""; copied = false }) { Text("← К списку") }
                                if (p != null) {
                                    Text("${p.name}, ${p.age}", style = MaterialTheme.typography.headlineSmall)
                                    Text("Интересы: ${p.interests}")
                                    Text("Общение: ${p.communication}")
                                    Text("Первая встреча: ${p.firstMeeting}")
                                    if (p.replyPace.isNotBlank()) Text("Темп ответов: ${p.replyPace}")
                                    if (p.sensoryPreferences.isNotBlank()) Text("Комфортная обстановка: ${p.sensoryPreferences}")
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = {
                                        runRequest {
                                            val updated = client().like(p.id, !p.likedByMe)
                                            runOnUiThread { profiles = profiles.map { if (it.id == p.id) updated else it }; draft = ""; copied = false }
                                        }
                                    }, enabled = !busy) { Text(if (p.likedByMe) "Убрать интерес" else "Мне интересно") }
                                    if (p.matched) {
                                        Text("Взаимный интерес!", style = MaterialTheme.typography.titleLarge)
                                        Spacer(Modifier.height(12.dp))
                                        Text("Помощник общения", style = MaterialTheme.typography.titleLarge)
                                        Text("Выберите фразу и измените её под себя. Ничего не отправляется автоматически.")
                                        OutlinedButton(onClick = { draft = "Привет, ${p.name}! Мне интересны ${p.interests.substringBefore(',').lowercase()}. Удобно ли тебе немного пообщаться здесь?"; copied = false }) { Text("Начать разговор") }
                                        OutlinedButton(onClick = { draft = "Мне комфортно отвечать ${me?.replyPace?.lowercase()?.ifBlank { "в своём темпе" } ?: "в своём темпе"}. А какой темп удобен тебе?"; copied = false }) { Text("Согласовать темп") }
                                        OutlinedButton(onClick = { draft = "Хочешь встретиться в формате, который удобен нам обоим? Мне подходит ${me?.firstMeeting?.lowercase() ?: "спокойная встреча"}. Если тебе не хочется, это нормально."; copied = false }) { Text("Предложить встречу") }
                                        OutlinedButton(onClick = { draft = "Сейчас мне нужна пауза в переписке. Я вернусь к разговору позже."; copied = false }) { Text("Обозначить паузу") }
                                        if (draft.isNotBlank()) {
                                            OutlinedTextField(draft, { draft = it; copied = false }, label = { Text("Ваш текст") },
                                                modifier = Modifier.fillMaxWidth(), minLines = 3)
                                            Button(onClick = {
                                                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                                                clipboard.setPrimaryClip(ClipData.newPlainText("Текст сообщения", draft))
                                                copied = true
                                            }) { Text("Скопировать текст") }
                                            if (copied) Text("Скопировано. Вы сами решаете, отправлять ли сообщение.")
                                        }
                                    } else if (p.likedByMe) Text("Интерес сохранён. Другой участник ещё не ответил.")
                                }
                            }
                        }
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
