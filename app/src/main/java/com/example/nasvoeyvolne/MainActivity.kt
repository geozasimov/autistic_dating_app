package com.example.nasvoeyvolne

import android.os.Bundle
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val ink = Color(0xFF20233B)
private val violet = Color(0xFF6D5BD0)
private val pale = Color(0xFFF7F5FF)

private fun photoId(id: String): Int? = when (id) {
    "mira" -> R.drawable.mira
    "alex" -> R.drawable.alex
    "sasha" -> R.drawable.sasha
    else -> null
}

private enum class Page { FEED, CHATS, PROFILE }

class MainActivity : ComponentActivity() {
    private fun preparePhoto(uri: Uri): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Не удалось открыть фото" }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1200) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IllegalArgumentException("Не удалось открыть фото")
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)
        bitmap.recycle()
        return output.toByteArray().also { require(it.size <= 1_500_000) { "Фото слишком большое" } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("connection", MODE_PRIVATE)
        setContent {
            var server by remember { mutableStateOf(prefs.getString("server", "") ?: "") }
            var code by remember { mutableStateOf(prefs.getString("code", "") ?: "") }
            var me by remember { mutableStateOf<RemoteProfile?>(null) }
            var profiles by remember { mutableStateOf<List<RemoteProfile>>(emptyList()) }
            var chats by remember { mutableStateOf<List<ChatPreview>>(emptyList()) }
            var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
            var selectedChat by remember { mutableStateOf<RemoteProfile?>(null) }
            var page by remember { mutableStateOf(Page.FEED) }
            var seen by remember { mutableStateOf<Set<String>>(emptySet()) }
            var matchName by remember { mutableStateOf("") }
            var error by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            var draft by remember { mutableStateOf("") }
            var photoVersion by remember { mutableIntStateOf(0) }
            val scope = rememberCoroutineScope()
            fun api() = ApiClient(server.trim(), code.trim())
            fun request(block: suspend () -> Unit) {
                scope.launch {
                    busy = true; error = ""
                    try { block() } catch (e: Exception) { error = e.message ?: "Нет связи с сервером" }
                    finally { busy = false }
                }
            }
            fun openChat(peer: RemoteProfile) {
                selectedChat = peer; page = Page.CHATS; draft = ""; messages = emptyList()
            }
            val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) request {
                    val bytes = withContext(Dispatchers.IO) { preparePhoto(uri) }
                    withContext(Dispatchers.IO) { api().uploadPhoto(bytes) }
                    photoVersion++
                }
            }

            LaunchedEffect(me?.id, page, selectedChat?.id, server, code) {
                if (me == null) return@LaunchedEffect
                while (true) {
                    try {
                        val current = api()
                        if (page == Page.CHATS) {
                            val peer = selectedChat
                            if (peer != null) {
                                messages = withContext(Dispatchers.IO) { current.messages(peer.id) }
                                withContext(Dispatchers.IO) { current.markRead(peer.id) }
                            }
                            chats = withContext(Dispatchers.IO) { current.chats() }
                        }
                    } catch (e: Exception) { error = e.message ?: "Не удалось обновить чат" }
                    delay(3500)
                }
            }

            MaterialTheme(colorScheme = lightColorScheme(primary = violet, background = pale, surface = Color.White)) {
                if (me == null) {
                    Column(Modifier.fillMaxSize().background(pale).padding(24.dp), verticalArrangement = Arrangement.Center) {
                        Text("На своей волне", style = MaterialTheme.typography.headlineLarge, color = ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Знакомства в удобном темпе", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(28.dp))
                        OutlinedTextField(server, { server = it }, label = { Text("Адрес сервера") },
                            placeholder = { Text("https://адрес.trycloudflare.com") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(code, { code = it }, label = { Text("Личный код приглашения") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Spacer(Modifier.height(20.dp))
                        Button(onClick = { request {
                            val client = api()
                            val self = withContext(Dispatchers.IO) { client.login() }
                            val list = withContext(Dispatchers.IO) { client.profiles() }
                            me = self; profiles = list; chats = withContext(Dispatchers.IO) { client.chats() }
                            prefs.edit().putString("server", server.trim()).putString("code", code.trim()).apply()
                        } }, enabled = !busy && server.isNotBlank() && code.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                            Text("Подключиться")
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Демо для взрослых. Не вводите реальные личные данные.", style = MaterialTheme.typography.bodySmall)
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Scaffold(
                        topBar = {
                            Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 12.dp)) {
                                if (selectedChat != null) {
                                    TextButton(onClick = { selectedChat = null; messages = emptyList() }) { Text("← Все чаты") }
                                    Text(selectedChat!!.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink)
                                    Text("Можно отвечать в своём темпе", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    Text("На своей волне", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink)
                                    Text(when (page) { Page.FEED -> "Лента знакомств"; Page.CHATS -> "Ваши чаты"; Page.PROFILE -> "Моя анкета" },
                                        style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        },
                        bottomBar = {
                            if (selectedChat == null) NavigationBar {
                                NavigationBarItem(page == Page.FEED, { page = Page.FEED }, icon = { Text("♡") }, label = { Text("Лента") })
                                NavigationBarItem(page == Page.CHATS, { page = Page.CHATS }, icon = { Text("✉") }, label = { Text("Чаты") })
                                NavigationBarItem(page == Page.PROFILE, { page = Page.PROFILE }, icon = { Text("◯") }, label = { Text("Анкета") })
                            }
                        }
                    ) { padding ->
                        Column(Modifier.fillMaxSize().padding(padding).background(pale)) {
                            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.fillMaxWidth().padding(12.dp))
                            when {
                                selectedChat != null -> Conversation(
                                    peer = selectedChat!!, myId = me!!.id, messages = messages, draft = draft,
                                    onDraft = { draft = it.take(1000) }, onSend = {
                                        val peer = selectedChat ?: return@Conversation
                                        val text = draft.trim()
                                        if (text.isNotEmpty()) request {
                                            val sent = withContext(Dispatchers.IO) { api().sendMessage(peer.id, text) }
                                            messages = messages + sent; draft = ""
                                            chats = withContext(Dispatchers.IO) { api().chats() }
                                        }
                                    }, enabled = !busy
                                )
                                page == Page.FEED -> {
                                    val available = profiles.filter { !it.likedByMe && it.id !in seen }
                                        .sortedBy { when (it.id) { "mira" -> 0; "alex" -> 1; "sasha" -> 2; else -> 3 } }
                                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                                        if (matchName.isNotBlank()) {
                                            ElevatedCard(Modifier.fillMaxWidth(), colors = CardDefaults.elevatedCardColors(containerColor = Color(0xFFE7E0FF))) {
                                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Взаимная симпатия с $matchName!", modifier = Modifier.weight(1f))
                                                    TextButton(onClick = { page = Page.CHATS; matchName = "" }) { Text("В чат") }
                                                }
                                            }
                                            Spacer(Modifier.height(12.dp))
                                        }
                                        Text("${minOf(profiles.size, profiles.size - available.size + 1)} / ${profiles.size}",
                                            style = MaterialTheme.typography.labelLarge)
                                        Spacer(Modifier.height(8.dp))
                                        if (available.isEmpty()) {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text("Анкеты на сегодня просмотрены", style = MaterialTheme.typography.titleLarge)
                                                    TextButton(onClick = { seen = emptySet(); request {
                                                        profiles = withContext(Dispatchers.IO) { api().profiles() }
                                                    } }) { Text("Посмотреть снова") }
                                                }
                                            }
                                        } else {
                                            val person = available.first()
                                            SwipeProfile(person, api(), enabled = !busy,
                                                onSkip = { seen = seen + person.id },
                                                onLike = { request {
                                                    val updated = withContext(Dispatchers.IO) { api().like(person.id, true) }
                                                    profiles = profiles.map { if (it.id == person.id) updated else it }
                                                    seen = seen + person.id
                                                    if (updated.matched) { matchName = updated.name; chats = withContext(Dispatchers.IO) { api().chats() } }
                                                } })
                                        }
                                    }
                                }
                                page == Page.CHATS -> ChatList(chats, api(), onOpen = { openChat(it) },
                                    onRefresh = { request { chats = withContext(Dispatchers.IO) { api().chats() } } })
                                else -> ProfileEditor(me!!, api(), photoVersion, onPickPhoto = { photoPicker.launch("image/*") }, onSave = { updated -> request {
                                    me = withContext(Dispatchers.IO) { api().updateMe(updated) }
                                } }, onLogout = { me = null; selectedChat = null; messages = emptyList() })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Portrait(person: RemoteProfile, api: ApiClient, modifier: Modifier = Modifier, photoVersion: Int = 0) {
    val picture = photoId(person.id)
    var remote by remember(person.id, photoVersion) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(person.id, photoVersion) {
        if (picture == null) try {
            val bytes = withContext(Dispatchers.IO) { api.photo(person.id) }
            remote = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
        } catch (_: Exception) { remote = null }
    }
    if (picture != null) Image(painterResource(picture), contentDescription = "Фото: ${person.name}",
        modifier = modifier, contentScale = ContentScale.Crop)
    else if (remote != null) Image(remote!!, contentDescription = "Фото: ${person.name}",
        modifier = modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(Color(0xFFDCD5F6)), contentAlignment = Alignment.Center) {
        Text(person.name.take(1).uppercase(), style = MaterialTheme.typography.headlineLarge, color = violet)
    }
}

@Composable
private fun SwipeProfile(person: RemoteProfile, api: ApiClient, enabled: Boolean, onSkip: () -> Unit, onLike: () -> Unit) {
    var drag by remember(person.id) { mutableFloatStateOf(0f) }
    Column {
        ElevatedCard(
            Modifier.fillMaxWidth().offset { IntOffset(drag.roundToInt(), 0) }
                .pointerInput(person.id, enabled) {
                    if (enabled) detectHorizontalDragGestures(
                        onHorizontalDrag = { change, amount -> change.consume(); drag += amount },
                        onDragEnd = {
                            if (drag > 130f) onLike() else if (drag < -130f) onSkip()
                            drag = 0f
                        }
                    )
                }, shape = RoundedCornerShape(24.dp)
        ) {
            Column {
                Portrait(person, api, Modifier.fillMaxWidth().height(300.dp))
                Column(Modifier.padding(18.dp)) {
                    Text("${person.name}, ${person.age}", style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, color = ink)
                    Text(person.interests, style = MaterialTheme.typography.titleMedium, color = violet)
                    Spacer(Modifier.height(10.dp))
                    Text("Общение: ${person.communication}")
                    Text("Первая встреча: ${person.firstMeeting}")
                    if (person.replyPace.isNotBlank()) Text("Темп ответов: ${person.replyPace}")
                    if (person.sensoryPreferences.isNotBlank()) Text("Комфортно: ${person.sensoryPreferences}")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onSkip, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Пропустить") }
            Button(onClick = onLike, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Нравится ♡") }
        }
        Spacer(Modifier.height(8.dp))
        Text("Листайте: влево — пропустить, вправо — нравится. Кнопки работают так же.",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ChatList(chats: List<ChatPreview>, api: ApiClient, onOpen: (RemoteProfile) -> Unit, onRefresh: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Совпадения", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), color = ink)
            TextButton(onClick = onRefresh) { Text("Обновить") }
        }
        if (chats.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Когда симпатия станет взаимной, здесь появится чат.")
            }
        } else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(chats, key = { it.profile.id }) { chat ->
                ElevatedCard(onClick = { onOpen(chat.profile) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Portrait(chat.profile, api, Modifier.size(56.dp).clip(CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(chat.profile.name, fontWeight = FontWeight.Bold, color = ink)
                            Text(chat.lastMessage?.text ?: "Начните разговор в удобном темпе",
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (chat.unreadCount > 0) Badge { Text(chat.unreadCount.toString()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Conversation(peer: RemoteProfile, myId: String, messages: List<ChatMessage>, draft: String,
                         onDraft: (String) -> Unit, onSend: () -> Unit, enabled: Boolean) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), state = listState,
            contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages, key = { it.id }) { message ->
                val mine = message.senderId == myId
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                    Surface(shape = RoundedCornerShape(18.dp), color = if (mine) Color(0xFFE5DFFF) else Color.White) {
                        Column(Modifier.widthIn(max = 300.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(message.text, color = ink)
                            Spacer(Modifier.height(4.dp))
                            Text(message.createdAt.drop(11).take(5) + " UTC" + if (mine && message.read) " · прочитано" else "",
                                style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                }
            }
        }
        if (messages.isEmpty()) Text("Пока нет сообщений. Можно начать с короткого приветствия.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Text("Помощник: выберите фразу и измените её под себя", style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 16.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(
                "Поздороваться" to "Привет, ${peer.name}! Удобно немного пообщаться здесь?",
                "Темп" to "Мне комфортно отвечать без спешки. Какой темп удобен тебе?",
                "Встреча" to "Хочешь обсудить спокойный формат первой встречи?",
                "Пауза" to "Сейчас мне нужна пауза. Я вернусь к разговору позже."
            )) { (label, text) ->
                SuggestionChip(onClick = { onDraft(text) }, label = { Text(label) })
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White).padding(12.dp), verticalAlignment = Alignment.Bottom) {
            OutlinedTextField(draft, onDraft, label = { Text("Сообщение") },
                modifier = Modifier.weight(1f), maxLines = 4, supportingText = { Text("${draft.length}/1000") })
            Spacer(Modifier.width(8.dp))
            Button(onClick = onSend, enabled = enabled && draft.isNotBlank(), modifier = Modifier.padding(bottom = 20.dp)) {
                Text("➤")
            }
        }
    }
}

@Composable
private fun ProfileEditor(me: RemoteProfile, api: ApiClient, photoVersion: Int, onPickPhoto: () -> Unit,
                          onSave: (RemoteProfile) -> Unit, onLogout: () -> Unit) {
    var name by remember(me.id) { mutableStateOf(me.name) }
    var age by remember(me.id) { mutableStateOf(me.age.toString()) }
    var interests by remember(me.id) { mutableStateOf(me.interests) }
    var communication by remember(me.id) { mutableStateOf(me.communication) }
    var meeting by remember(me.id) { mutableStateOf(me.firstMeeting) }
    var pace by remember(me.id) { mutableStateOf(me.replyPace) }
    var sensory by remember(me.id) { mutableStateOf(me.sensoryPreferences) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
            Text("Как вам удобно знакомиться?", style = MaterialTheme.typography.titleLarge, color = ink)
            Text("Дополнительные предпочтения можно оставить пустыми.")
            Spacer(Modifier.height(12.dp))
            Portrait(me, api, Modifier.size(112.dp).clip(RoundedCornerShape(20.dp)), photoVersion)
            TextButton(onClick = onPickPhoto) { Text("Выбрать фото") }
            OutlinedTextField(name, { name = it }, label = { Text("Имя") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(age, { age = it }, label = { Text("Возраст, 18+") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(interests, { interests = it }, label = { Text("Интересы") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(communication, { communication = it }, label = { Text("Как удобно общаться") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(meeting, { meeting = it }, label = { Text("Первая встреча") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pace, { pace = it }, label = { Text("Темп ответов") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sensory, { sensory = it }, label = { Text("Комфортная обстановка") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Button(onClick = { onSave(me.copy(name = name, age = age.toIntOrNull() ?: 0,
                interests = interests, communication = communication, firstMeeting = meeting,
                replyPace = pace, sensoryPreferences = sensory)) }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить анкету") }
            TextButton(onClick = onLogout) { Text("Сменить вход") }
        }
    }
}
