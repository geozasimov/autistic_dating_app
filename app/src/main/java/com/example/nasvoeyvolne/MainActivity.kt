package com.example.nasvoeyvolne

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.aspectRatio
import kotlin.math.roundToInt

private val nightInk = Color(0xFF17333A)
private val deepTeal = Color(0xFF246B6A)
private val pageBackground = Color(0xFFF2F7F5)
private val softTeal = Color(0xFFDCEDE9)
private val softApricot = Color(0xFFFFE9C7)
private val softBlue = Color(0xFFE3ECF8)
private val border = Color(0xFFC9DCD8)
private val secondaryText = Color(0xFF52666B)
private val danger = Color(0xFF9B3F3F)
private val autiTypography = Typography().run {
    copy(
        bodyLarge = bodyLarge.copy(fontSize = 18.sp, lineHeight = 27.sp),
        bodyMedium = bodyMedium.copy(fontSize = 16.sp, lineHeight = 24.sp),
        titleLarge = titleLarge.copy(fontSize = 23.sp, lineHeight = 29.sp),
        headlineSmall = headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
        labelLarge = labelLarge.copy(fontSize = 16.sp, lineHeight = 21.sp)
    )
}

private val portraitCells = listOf("lisa", "ilya", "aya", "timur", "vera", "lev")

private fun photoId(id: String): Int? = when (id) {
    in portraitCells -> R.drawable.portraits
    "mira" -> R.drawable.mira
    "alex" -> R.drawable.alex
    "sasha" -> R.drawable.sasha
    else -> null
}

internal val demoIds = portraitCells + listOf("mira", "alex", "sasha")
private enum class Page { FEED, CHATS, PROFILE, INTERESTS }

private object AutiDateTheme {
    @Composable
    fun Content(content: @Composable () -> Unit) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = deepTeal,
                onPrimary = Color.White,
                secondary = softApricot,
                background = pageBackground,
                onBackground = nightInk,
                surface = Color.White,
                onSurface = nightInk,
                outline = border,
                error = danger
            ),
            typography = autiTypography,
            content = content
        )
    }
}

class MainActivity : ComponentActivity() {
    private fun preparePhoto(uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Не удалось открыть фото" }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IllegalArgumentException("Не удалось открыть фото")
        val orientation = runCatching {
            contentResolver.openInputStream(uri)?.use {
                android.media.ExifInterface(it).getAttributeInt("Orientation", 1)
            }
        }.getOrNull()
        val matrix = android.graphics.Matrix()
        when (orientation) {
            2 -> matrix.setScale(-1f, 1f)
            3 -> matrix.setRotate(180f)
            4 -> matrix.setScale(1f, -1f)
            5 -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            6 -> matrix.setRotate(90f)
            7 -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
            8 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("connection", MODE_PRIVATE)
        prefs.edit().remove("code").apply()
        setContent {
            var server by remember { mutableStateOf(prefs.getString("server", "") ?: "") }
            var code by remember { mutableStateOf("") }
            var me by remember { mutableStateOf<RemoteProfile?>(null) }
            var profiles by remember { mutableStateOf<List<RemoteProfile>>(emptyList()) }
            var chats by remember { mutableStateOf<List<ChatPreview>>(emptyList()) }
            var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
            var selectedChat by remember { mutableStateOf<RemoteProfile?>(null) }
            var page by remember { mutableStateOf(Page.FEED) }
            var round by remember { mutableStateOf(FeedRound()) }
            var matchId by remember { mutableStateOf("") }
            var matchName by remember { mutableStateOf("") }
            var error by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            val drafts = remember { mutableStateMapOf<String, String>() }
            val draft = drafts[selectedChat?.id.orEmpty()].orEmpty()
            var more by remember { mutableStateOf(false) }
            var swipes by remember { mutableStateOf(prefs.getBoolean("swipes", true)) }
            var photos by remember { mutableStateOf(prefs.getBoolean("photos", true)) }
            var receipts by remember { mutableStateOf(prefs.getBoolean("receipts", false)) }
            var visible by remember { mutableStateOf(emptyList<Long>()) }
            val editor = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            fun notice(text: String) {
                android.widget.Toast.makeText(this@MainActivity, text, android.widget.Toast.LENGTH_SHORT).show()
            }
            var photoVersion by remember { mutableIntStateOf(0) }
            val scope = rememberCoroutineScope()

            fun api() = ApiClient(server.trim(), code.trim())
            fun request(block: suspend () -> Unit) {
                if (busy) return
                busy = true
                scope.launch {
                    error = ""
                    try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message ?: "Нет связи с сервером" }
                    finally { busy = false }
                }
            }
            var blocked by remember { mutableStateOf(emptyMap<String, String>()) }
            var sentId by remember { mutableStateOf<Long?>(null) }
            fun openChat(peer: RemoteProfile) {
                sentId = null
                selectedChat = peer
                page = Page.CHATS
                visible = emptyList()
                more = false
                messages = emptyList()
            }
            fun closeChat() {
                if (busy) return
                selectedChat = null
                messages = emptyList()
                visible = emptyList()
                error = ""
            }
            BackHandler(me != null && (selectedChat != null || page != Page.FEED || busy)) {
                if (selectedChat != null) closeChat() else if (!busy) page = Page.FEED
            }
            var pendingPhoto by remember { mutableStateOf<Bitmap?>(null) }
            fun signOut() {
                editor.removeState(me!!.id)
                editor.removeState("interests-" + me!!.id)
                code = ""
                drafts.clear()
                profiles = emptyList()
                chats = emptyList()
                blocked = emptyMap()
                round = round.restart()
                matchName = ""
                page = Page.FEED
                pendingPhoto = null
                selectedChat = null
                messages = emptyList()
                sentId = null
                visible = emptyList()
                error = ""
                me = null
            }
            val saveDetails: SaveDetails = { data ->
                request {
                    val client = api()
                    me = withContext(Dispatchers.IO) { client.updateDetails(data) }
                    if (data.has("paused")) {
                        round = round.restart()
                        matchName = ""
                        profiles = emptyList()
                        profiles = withContext(Dispatchers.IO) { client.profiles() }
                    }
                    notice("Сохранено")
                }
            }
            fun setBlock(id: String, value: Boolean) {
                request {
                    val client = api()
                    withContext(Dispatchers.IO) { client.block(id, value) }
                    if (value) {
                        blocked = blocked + (id to (selectedChat?.name ?: id))
                        drafts.remove(id)
                        selectedChat = null
                        messages = emptyList()
                        visible = emptyList()
                        profiles = profiles.filterNot { it.id == id }
                        chats = chats.filterNot { it.profile.id == id }
                        matchName = ""
                        notice("Пользователь заблокирован")
                    } else {
                        blocked = blocked - id
                        round = round.restore(id)
                        profiles = withContext(Dispatchers.IO) { client.profiles() }
                        notice("Блокировка снята")
                    }
                }
            }
            fun likeInterest(person: RemoteProfile) {
                request {
                    val updated = withContext(Dispatchers.IO) { api().like(person.id, true) }
                    profiles = profiles.map { if (it.id == person.id) updated else it }
                    if (updated.matched) chats = withContext(Dispatchers.IO) { api().chats() }
                    notice(if (updated.matched) "Взаимная симпатия" else "Симпатия отправлена")
                }
            }
            var chatPreview by remember(selectedChat?.id) { mutableStateOf<Bitmap?>(null) }
            var pickerPeer by remember { mutableStateOf<String?>(null) }
            val chatPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null && pickerPeer != null && pickerPeer == selectedChat?.id) request {
                    chatPreview = withContext(Dispatchers.IO) { preparePhoto(uri) }
                }
            }
            val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) request {
                    pendingPhoto = withContext(Dispatchers.IO) { preparePhoto(uri) }
                }
            }

            LaunchedEffect(me?.id, page, selectedChat?.id, server, code) {
                if (me == null) return@LaunchedEffect
                while (true) {
                    try {
                        val current = api()
                        if (page in listOf(Page.FEED, Page.INTERESTS) && hasWindowFocus() && !busy) {
                            val refreshed = withContext(Dispatchers.IO) { current.profiles() }
                            if (!busy) profiles = refreshed
                        }
                        if (page == Page.CHATS && hasWindowFocus() && !busy) {
                            val peer = selectedChat
                            val updatedChats = withContext(Dispatchers.IO) { current.chats() }
                            if (!busy) chats = updatedChats
                            if (peer != null) updatedChats.find { it.profile.id == peer.id }?.let {
                                if (!busy) selectedChat = it.profile
                            }
                            if (peer != null && !busy && chats.any { it.profile.id == peer.id }) {
                                val latest = withContext(Dispatchers.IO) { current.messages(peer.id) }
                                if (messages.isEmpty()) more = latest.size == 200
                                messages = mergeHistory(messages, latest)
                                val ids = messages.filter { it.id in visible && !it.read && it.senderId == peer.id }.map { it.id }
                                if (hasWindowFocus() && ids.isNotEmpty()) {
                                    withContext(Dispatchers.IO) { current.markRead(peer.id, ids, receipts) }
                                }
                            }
                            if (peer != null && chats.none { it.profile.id == peer.id } && !busy) {
                                drafts.remove(peer.id)
                                closeChat()
                            }
                            if (!busy) error = ""
                        }
                    } catch (e: CancellationException) { throw e } catch (e: Exception) { error = e.message ?: "Не удалось обновить данные" }
                    delay(3500)
                }
            }

            AutiDateTheme.Content {
                if (me == null) {
                    LoginScreen(
                        server = server,
                        code = code,
                        busy = busy,
                        error = error,
                        onServerChange = { server = it },
                        onCodeChange = { code = it },
                        onLogin = {
                            request {
                                val client = api()
                                val self = withContext(Dispatchers.IO) { client.login() }
                                val list = withContext(Dispatchers.IO) { client.profiles() }
                                val initialChats = withContext(Dispatchers.IO) { client.chats() }
                                blocked = withContext(Dispatchers.IO) {
                                    try { client.blocks() } catch (e: IllegalStateException) {
                                        error("Обновите server.py до версии 1.1 и перезапустите сервер")
                                    }
                                }
                                me = self
                                profiles = list
                                chats = initialChats
                                prefs.edit().putString("server", server.trim()).apply()
                            }
                        }
                    )
                } else {
                    val recipient = selectedChat
                    val preview = chatPreview
                    if (recipient != null && preview != null) {
                        PhotoPreview(preview, recipient.name, { chatPreview = null }) {
                            if (!busy) {
                                chatPreview = null
                                request {
                                    val sent = withContext(Dispatchers.IO) {
                                        api().sendPhoto(recipient.id, compressPhoto(preview))
                                    }
                                    messages = mergeHistory(messages, listOf(sent))
                                    sentId = sent.id
                                }
                            }
                        }
                    }
                    pendingPhoto?.let { photo ->
                        CropDialog(photo, { pendingPhoto = null }) { crop ->
                            pendingPhoto = null
                            request {
                                withContext(Dispatchers.IO) { api().uploadPhoto(crop.jpeg(photo)) }
                                photoVersion++
                                notice("Фото сохранено")
                            }
                        }
                    }
                    Scaffold(
                        containerColor = pageBackground,
                        topBar = {
                            if (selectedChat == null) AppHeader(page) else ChatHeader(
                                peer = selectedChat!!,
                                onBlock = { selectedChat?.let { setBlock(it.id, true) } },
                                me = me!!, save = saveDetails, onBack = ::closeChat
                            )
                        },
                        bottomBar = {
                            if (selectedChat == null) {
                                NavigationBar(containerColor = Color.White, modifier = Modifier.navigationBarsPadding()) {
                                    NavigationBarItem(
                                        enabled = !busy, selected = page == Page.FEED,
                                        onClick = { page = Page.FEED },
                                        icon = { Icon(painterResource(R.drawable.nav_feed), contentDescription = null) },
                                        label = { Text("Лента") }
                                    )
                                    NavigationBarItem(
                                        enabled = !busy, selected = page == Page.CHATS,
                                        onClick = { page = Page.CHATS },
                                        icon = { Icon(painterResource(R.drawable.nav_chat), contentDescription = null) },
                                        label = { Text("Чаты") }
                                    )
                                    NavigationBarItem(
                                        enabled = !busy, selected = page == Page.PROFILE,
                                        onClick = { page = Page.PROFILE },
                                        icon = { Icon(painterResource(R.drawable.nav_profile), contentDescription = null) },
                                        label = { Text("Анкета") }
                                    )
                                    NavigationBarItem(
                                        enabled = !busy, selected = page == Page.INTERESTS,
                                        onClick = { page = Page.INTERESTS },
                                        icon = { Icon(painterResource(R.drawable.nav_interests), contentDescription = null) },
                                        label = { Text("Интересы") }
                                    )
                                }
                            }
                        }
                    ) { padding ->
                        Column(Modifier.fillMaxSize().padding(padding)) {
                            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = deepTeal)
                            if (error.isNotBlank()) ErrorBanner(error)
                            val typing = selectedChat != null && WindowInsets.ime.getBottom(LocalDensity.current) > 0
                            when {
                                selectedChat != null -> Conversation(
                                    api = api(),
                                    pickPhoto = {
                                        pickerPeer = selectedChat?.id
                                        chatPicker.launch("image/*")
                                    },
                                    onBlock = { selectedChat?.let { setBlock(it.id, true) } },
                                    peer = selectedChat!!,
                                    myId = me!!.id,
                                    typing = typing, sentId = sentId, messages = messages,
                                    draft = draft,
                                    onDraft = { drafts[selectedChat!!.id] = it.take(1000) },
                                    onVisible = { visible = it },
                                    more = more,
                                    onOlder = {
                                        val id = selectedChat!!.id
                                        val before = messages.first().id
                                        request {
                                            val older = withContext(Dispatchers.IO) { api().messages(id, before) }
                                            more = older.size == 200
                                            messages = mergeHistory(older, messages)
                                        }
                                    },
                                    onSend = {
                                        val peer = selectedChat ?: return@Conversation
                                        val text = draft.trim()
                                        if (text.isNotEmpty()) request {
                                            val sent = withContext(Dispatchers.IO) { api().sendMessage(peer.id, text) }
                                            messages = mergeHistory(messages, listOf(sent))
                                            sentId = sent.id
                                            if (drafts[peer.id]?.trim() == text) drafts.remove(peer.id)
                                            chats = withContext(Dispatchers.IO) { api().chats() }
                                        }
                                    },
                                    enabled = !busy
                                )
                                page == Page.INTERESTS -> editor.SaveableStateProvider("interests-" + me!!.id) {
                                    InterestsPage(me!!, profiles, saveDetails, ::likeInterest, ::openChat, !busy)
                                }
                                page == Page.FEED && me!!.paused -> SearchSettings(me!!, saveDetails)
                                page == Page.FEED -> {
                                    val available = round.available(profiles)
                                    FeedScreen(
                                        me = me!!, photos = photos, swipes = swipes,
                                        likes = profiles.filter { it.likedByMe },
                                        onUndo = if (round.canUndo) ({ round = round.undo() }) else null,
                                        onUnlike = { person -> request {
                                            val updated = withContext(Dispatchers.IO) { api().like(person.id, false) }
                                            profiles = profiles.map { if (it.id == person.id) updated else it }
                                            round = round.restore(person.id)
                                            matchName = ""
                                            chats = withContext(Dispatchers.IO) { api().chats() }
                                        } },
                                        profilesCount = profiles.size,
                                        available = available,
                                        matchName = matchName,
                                        onOpenMatch = {
                                            chats.find { it.profile.id == matchId }?.let { openChat(it.profile) }
                                                ?: run { page = Page.CHATS }
                                            matchName = ""
                                        },
                                        onReset = {
                                            round = round.restart()
                                            matchName = ""
                                            request { profiles = withContext(Dispatchers.IO) { api().profiles() } }
                                        },
                                        onSkip = { person ->
                                            matchName = ""
                                            round = if (person.likedByMe) round.advance(person.id) else round.skip(person.id)
                                        },
                                        onLike = { person ->
                                            request {
                                                val updated = withContext(Dispatchers.IO) { api().like(person.id, true) }
                                                profiles = profiles.map { if (it.id == person.id) updated else it }
                                                round = round.advance(person.id)
                                                matchName = ""
                                                if (updated.matched) {
                                                    matchId = updated.id
                                                    matchName = updated.name
                                                    chats = withContext(Dispatchers.IO) { api().chats() }
                                                }
                                            }
                                        },
                                        api = api(),
                                        enabled = !busy
                                    )
                                }
                                page == Page.CHATS -> ChatList(
                                    chats = chats,
                                    api = api(),
                                    onOpen = ::openChat,
                                    onRefresh = { request { chats = withContext(Dispatchers.IO) { api().chats() } } }
                                )
                                else -> editor.SaveableStateProvider(me!!.id) { ProfileEditor(
                                    me = me!!,
                                    api = api(),
                                    photoVersion = photoVersion,
                                    saveDetails = saveDetails, blocked = blocked,
                                    unblock = { setBlock(it, false) },
                                    deleteAccount = { request {
                                        withContext(Dispatchers.IO) { api().deleteAccount() }
                                        signOut()
                                        notice("Анкета удалена")
                                    } },
                                    swipes = swipes, photos = photos, receipts = receipts,
                                    setOption = { option, value ->
                                        when (option) {
                                            "photos" -> photos = value
                                            "swipes" -> swipes = value
                                            "receipts" -> receipts = value
                                        }
                                        prefs.edit().putBoolean(option, value).apply()
                                    },
                                    onDeletePhoto = { request {
                                        withContext(Dispatchers.IO) { api().deletePhoto() }
                                        photoVersion++
                                        notice("Фото удалено")
                                    } },
                                    onPickPhoto = { photoPicker.launch("image/*") },
                                    onSave = { updated -> request { me = withContext(Dispatchers.IO) { api().updateMe(updated) }; notice("Анкета сохранена") } },
                                    onLogout = { if (!busy) signOut() }
                                ) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginScreen(
    server: String,
    code: String,
    busy: Boolean,
    error: String,
    onServerChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onLogin: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(pageBackground).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        BrandLockup()
        Text("Знакомства без угадываний", style = MaterialTheme.typography.headlineSmall, color = nightInk, fontWeight = FontWeight.Bold)
        Text("Для нейроотличных взрослых, 18+. Расскажите, как вам удобно общаться. Диагноз указывать не нужно.", color = secondaryText)
        Surface(shape = RoundedCornerShape(22.dp), color = softTeal, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Принципы приложения", style = MaterialTheme.typography.labelLarge, color = deepTeal, fontWeight = FontWeight.Bold)
                PrincipleRow("01", "Можно отвечать позже")
                PrincipleRow("02", "Можно не раскрывать диагноз")
                PrincipleRow("03", "Можно остановить разговор")
            }
        }
        Surface(shape = RoundedCornerShape(22.dp), color = Color.White, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Вход в демо", style = MaterialTheme.typography.titleLarge, color = nightInk, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = server,
                    onValueChange = onServerChange, enabled = !busy,
                    label = { Text("Адрес сервера") },
                    placeholder = { Text("https://адрес.trycloudflare.com") },
                    supportingText = { Text("Адрес выдаёт организатор демо.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = onCodeChange, enabled = !busy,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    label = { Text("Личный код") },
                    supportingText = { Text("У каждого участника свой код приглашения.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = onLogin,
                    enabled = !busy && server.isNotBlank() && code.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = deepTeal)
                ) { Text("Войти в АутиДейт") }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = deepTeal)
                if (error.isNotBlank()) ErrorBanner(error)
            }
        }
        Text("Демо только для взрослых. Не вводите реальные личные данные.", color = secondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BrandLockup() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(16.dp), color = deepTeal, modifier = Modifier.size(58.dp)) {
            Box(contentAlignment = Alignment.Center) { Text("∞", color = Color.White, fontWeight = FontWeight.Black, fontSize = 32.sp) }
        }
        Column {
            Text("АутиДейт", style = MaterialTheme.typography.titleLarge, color = nightInk, fontWeight = FontWeight.Black)
            Text("понятно · спокойно · по согласию", color = deepTeal, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PrincipleRow(number: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(number, color = deepTeal, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
        Text(text, color = nightInk)
    }
}

@Composable
private fun AppHeader(page: Page) {
    Surface(color = Color.White, shadowElevation = 1.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = softTeal, modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("∞", color = deepTeal, fontWeight = FontWeight.Black) }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("АутиДейт", color = nightInk, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                Text(
                    when (page) { Page.FEED -> "Лента без спешки"; Page.CHATS -> "Переписка в своём темпе"; Page.PROFILE -> "Ваши правила общения"; Page.INTERESTS -> "Специальные интересы" },
                    color = secondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun ChatHeader(peer: RemoteProfile, me: RemoteProfile, save: SaveDetails,
                       onBack: () -> Unit, onBlock: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Surface(color = Color.White, shadowElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("← Чаты") }
                Text(peer.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium, color = nightInk, fontWeight = FontWeight.Bold)
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Меню чата" }) {
                        Text("⋮", fontSize = 24.sp)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Заблокировать", color = danger) },
                            onClick = { menu = false; confirm = true })
                    }
                }
            }
            PeerLevel(peer, me, save)
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Заблокировать?") },
        text = { Text(blockWarning) },
        confirmButton = { Button(onClick = { confirm = false; onBlock() }) { Text("Заблокировать") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отмена") } })
}

@Composable
private fun ErrorBanner(error: String) {
    Surface(color = Color(0xFFFFE4E1), modifier = Modifier.fillMaxWidth()) {
        Text(error, color = danger, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
    }
}

@Composable
private fun FeedScreen(
    me: RemoteProfile, photos: Boolean, swipes: Boolean,
    likes: List<RemoteProfile>, onUnlike: (RemoteProfile) -> Unit, onUndo: (() -> Unit)?,
    profilesCount: Int,
    available: List<RemoteProfile>,
    matchName: String,
    onOpenMatch: () -> Unit,
    onReset: () -> Unit,
    onSkip: (RemoteProfile) -> Unit,
    onLike: (RemoteProfile) -> Unit,
    api: ApiClient,
    enabled: Boolean
) {
    val scroll = rememberScrollState()
    LaunchedEffect(available.firstOrNull()?.id) { scroll.scrollTo(0) }
    val viewed = (profilesCount - available.size).coerceAtLeast(0).coerceAtMost(profilesCount)
    val person = available.firstOrNull()
    var drag by remember(person?.id, person?.likedByMe, swipes, enabled) { mutableFloatStateOf(0f) }
    var expandedLikes by remember(person?.id, likes.size) { mutableStateOf(false) }
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (matchName.isNotBlank()) {
                Surface(shape = RoundedCornerShape(20.dp), color = softApricot, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Взаимный интерес", color = nightInk, fontWeight = FontWeight.Bold)
                            Text("Совпадение · $matchName", color = secondaryText)
                        }
                        Button(onClick = onOpenMatch, enabled = enabled, shape = RoundedCornerShape(14.dp)) { Text("Открыть чат") }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("$viewed из $profilesCount", Modifier.weight(1f), color = deepTeal, fontWeight = FontWeight.Bold)
                if (onUndo != null) TextButton(onClick = onUndo, enabled = enabled) { Text("Вернуть пропуск") }
                if (likes.isNotEmpty()) TextButton(onClick = { expandedLikes = !expandedLikes }) { Text("Симпатии · ${likes.size}") }
            }
            LinearProgressIndicator(progress = { viewed.toFloat() / profilesCount.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(), color = deepTeal, trackColor = softTeal)
            if (expandedLikes) likes.forEach { person ->
                androidx.compose.runtime.key(person.id) {
                    ConfirmAction("Отозвать · ${person.name}", "Чат закроется для обоих. История сохранится на случай новой взаимной симпатии.") { onUnlike(person) }
                }
            }
            if (person == null) {
                Surface(shape = RoundedCornerShape(22.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Все анкеты просмотрены", style = MaterialTheme.typography.titleLarge, color = nightInk, fontWeight = FontWeight.Bold)
                        Text("Покажем все анкеты заново. Симпатии и чаты сохранятся.", color = secondaryText)
                        OutlinedButton(onClick = onReset, enabled = enabled) { Text("Начать сначала") }
                    }
                }
            } else {
                SwipeProfile(me, photos, swipes, person, api, enabled && !expandedLikes, drag, { drag = it }, threshold,
                    onSkip = { onSkip(person) }, onLike = { onLike(person) })
            }
        }
        if (person != null && !expandedLikes) {
            DeckActions(person, enabled, swipes, swipeAction(drag, threshold, person.likedByMe),
                onSkip = { onSkip(person) }, onLike = { onLike(person) })
        }
    }
}

@Composable
private fun DeckActions(person: RemoteProfile, enabled: Boolean, swipes: Boolean, action: SwipeAction,
                        onSkip: () -> Unit, onLike: () -> Unit) {
    Surface(color = Color.White, shadowElevation = 5.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val hint = when {
                action == SwipeAction.LIKE -> "Отпустите, чтобы отправить симпатию"
                action == SwipeAction.SKIP -> "Отпустите, чтобы пропустить"
                action == SwipeAction.NEXT -> "Отпустите, чтобы перейти дальше"
                person.matched -> "Взаимная симпатия · чат открыт"
                person.likedByMe -> "Симпатия уже отправлена"
                swipes -> "Свайп влево — пропуск, вправо — симпатия"
                else -> null
            }
            if (hint != null) Text(hint, Modifier.fillMaxWidth(), color = deepTeal,
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            val shape = RoundedCornerShape(18.dp)
            if (person.likedByMe) {
                Button(onClick = onSkip, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = shape) { Text("Дальше") }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onSkip, enabled = enabled, shape = shape,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp), contentPadding = PaddingValues(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor =
                            if (action == SwipeAction.SKIP) softApricot else Color.White)) {
                        Text(if (swipes) "← Пропустить" else "Пропустить", color = nightInk)
                    }
                    Button(onClick = onLike, enabled = enabled, shape = shape,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp), contentPadding = PaddingValues(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor =
                            if (action == SwipeAction.LIKE) nightInk else deepTeal)) {
                        Text(if (swipes) "Симпатия →" else "Симпатия")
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
    val frame = modifier.background(softTeal)
    val label = "Фото: ${person.name}"
    if (picture == R.drawable.portraits) {
        val resources = LocalContext.current.resources
        val bitmap = remember(person.id, resources) {
            // Six equal cells, row-major. Decode only the selected portrait.
            val index = portraitCells.indexOf(person.id)
            resources.openRawResource(R.drawable.portraits).use { stream ->
                val decoder = android.graphics.BitmapRegionDecoder.newInstance(stream, false)!!
                try {
                    val x = index % 3
                    val y = index / 3
                    val rect = android.graphics.Rect(x * decoder.width / 3, y * decoder.height / 2,
                        (x + 1) * decoder.width / 3, (y + 1) * decoder.height / 2)
                    decoder.decodeRegion(rect, null)!!.asImageBitmap()
                } finally { decoder.recycle() }
            }
        }
        Image(bitmap, label, frame, contentScale = ContentScale.Crop)
    } else if (picture != null) Image(painterResource(picture), label, frame, contentScale = ContentScale.Crop)
    else if (remote != null) Image(remote!!, label, frame, contentScale = ContentScale.Crop)
    else Box(modifier.background(softTeal), contentAlignment = Alignment.Center) {
        Text(person.name.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall, color = deepTeal, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun SwipeProfile(me: RemoteProfile, photos: Boolean, swipes: Boolean, person: RemoteProfile,
                         api: ApiClient, enabled: Boolean, drag: Float, setDrag: (Float) -> Unit,
                         threshold: Float, onSkip: () -> Unit, onLike: () -> Unit) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth().offset { IntOffset(drag.coerceIn(-threshold, threshold).roundToInt(), 0) }
            .pointerInput(person.id, person.likedByMe, enabled, swipes, threshold) {
                var distance = 0f
                if (enabled && swipes) detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragCancel = { setDrag(0f) },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        distance += amount
                        setDrag(distance)
                    },
                    onDragEnd = {
                        setDrag(0f)
                        when (swipeAction(distance, threshold, person.likedByMe)) {
                            SwipeAction.LIKE -> onLike()
                            SwipeAction.SKIP, SwipeAction.NEXT -> onSkip()
                            SwipeAction.NONE -> Unit
                        }
                    }
                )
            },
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = Color.White)
    ) {
        Column {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${person.name}, ${person.age}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                    color = nightInk, fontWeight = FontWeight.Bold)
                Surface(color = softTeal, shape = RoundedCornerShape(12.dp)) {
                    Text(if (photoId(person.id) != null) "Демо · без ответов" else "Участник",
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = deepTeal,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            if (photos) Portrait(person, api, Modifier.fillMaxWidth().aspectRatio(.75f))
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(person.interests, color = deepTeal, fontWeight = FontWeight.Bold)
                Divider(color = border)
                val shared = sharedInterests(me.interests, person.interests)
                if (shared.isNotEmpty()) Surface(color = softTeal, shape = RoundedCornerShape(14.dp)) {
                    Text("Общие интересы · " + shared.joinToString(), Modifier.padding(12.dp), color = deepTeal)
                }
                PassportView(person)
                if (person.purpose.isNotBlank()) PreferenceLine("Цель знакомства", person.purpose)
                PreferenceLine("Общение", person.communication)
                PreferenceLine("Первая встреча", person.firstMeeting)
                if (person.replyPace.isNotBlank()) PreferenceLine("Темп ответов", person.replyPace)
                if (person.sensoryPreferences.isNotBlank()) PreferenceLine("Комфортно", person.sensoryPreferences)
            }
        }
    }
}

@Composable
private fun PreferenceLine(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = secondaryText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(value, color = nightInk)
    }
}

@Composable
private fun ChatList(chats: List<ChatPreview>, api: ApiClient, onOpen: (RemoteProfile) -> Unit, onRefresh: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Взаимные симпатии", style = MaterialTheme.typography.titleLarge, color = nightInk, fontWeight = FontWeight.Black)
                Text("Здесь нет обязательной скорости ответа.", color = secondaryText)
            }
            TextButton(onClick = onRefresh) { Text("Обновить") }
        }
        if (chats.isEmpty()) {
            Surface(shape = RoundedCornerShape(22.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Text("Когда интерес станет взаимным, здесь появится отдельное спокойное место для переписки.", modifier = Modifier.padding(24.dp), color = secondaryText)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(chats, key = { it.profile.id }) { chat ->
                    ElevatedCard(onClick = { onOpen(chat.profile) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Portrait(chat.profile, api, Modifier.width(54.dp).aspectRatio(.75f).clip(RoundedCornerShape(12.dp)))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(chat.profile.name, color = nightInk, fontWeight = FontWeight.Bold)
                                Text(if (chat.lastMessage?.hasPhoto == true) "Фото" else chat.lastMessage?.text ?: "Начать разговор", maxLines = 1, overflow = TextOverflow.Ellipsis, color = secondaryText)
                            }
                            if (chat.unreadCount > 0) Badge(containerColor = deepTeal) { Text(chat.unreadCount.toString()) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Conversation(
    api: ApiClient, pickPhoto: () -> Unit,
    peer: RemoteProfile,
    myId: String,
    onBlock: () -> Unit,
    typing: Boolean, sentId: Long?, messages: List<ChatMessage>,
    draft: String,
    more: Boolean, onOlder: () -> Unit, onVisible: (List<Long>) -> Unit,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var toolsOpen by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    fun append(text: String) {
        val next = listOf(draft, text).filter { it.isNotBlank() }.joinToString(" ")
        overflow = next.length > 1000
        if (!overflow) { onDraft(next); toolsOpen = false }
    }
    if (plan) MeetingPlan(peer, 1000 - draft.length - (if (draft.isBlank()) 0 else 1), { plan = false }) {
        append(it)
        plan = false
    }
    LaunchedEffect(sentId) {
        if (sentId != null && messages.any { it.id == sentId }) listState.scrollToItem(0)
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Long } }
            .collect { onVisible(it) }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), state = listState, reverseLayout = true, contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages.asReversed(), key = { it.id }) { message ->
                val mine = message.senderId == myId
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                    Surface(shape = RoundedCornerShape(18.dp), color = if (mine) softBlue else Color.White) {
                        Column(Modifier.widthIn(max = 310.dp).padding(horizontal = 15.dp, vertical = 11.dp)) {
                            if (message.hasPhoto) ChatPhoto(api, message.id)
                            if (message.text.isNotBlank()) Text(message.text, color = nightInk)
                            Spacer(Modifier.height(4.dp))
                            Text(localTime(message.createdAt) + if (mine && message.read) " · прочитано" else "", style = MaterialTheme.typography.labelSmall, color = secondaryText)
                        }
                    }
                }
            }
            if (more) item { TextButton(onClick = onOlder, enabled = enabled) { Text("Предыдущие сообщения") } }
        }
        if (!typing && listState.firstVisibleItemIndex > 0) TextButton(onClick = {
            scope.launch { listState.scrollToItem(0) }
        }) { Text("К последним сообщениям") }
        if (!typing && messages.isEmpty()) Text("Пока нет сообщений. Можно начать с короткого приветствия.", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = secondaryText)
        if (overflow) Text("Не хватает места. Сократите черновик.", color = danger)
        if (toolsOpen) AlertDialog(
            onDismissRequest = { toolsOpen = false },
            title = { Text("Добавить в чат") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Button(onClick = { toolsOpen = false; pickPhoto() }) { Text("Фото из галереи") }
                    AssistChip(onClick = { toolsOpen = false; plan = true }, label = { Text("План встречи") })
                    ExitChoices(::append, onBlock)
                    Text("Добавить фразу в черновик", style = MaterialTheme.typography.labelLarge)
                    listOf(
                        "Уточнить" to "Можешь пояснить, что ты имеешь в виду?",
                        "Границы" to "Я пока не хочу обсуждать эту тему. Давай сменим её?",
                        "Привет" to "Привет, ${peer.name}! Удобно немного пообщаться здесь?",
                        "Темп" to "Мне комфортно отвечать без спешки. Какой темп удобен тебе?",
                        "Встреча" to "Хочешь обсудить спокойный формат первой встречи?",
                        "Пауза" to "Сейчас мне нужна пауза. Я вернусь к разговору позже."
                    ).forEach { (label, text) ->
                        TextButton(onClick = { append(text) }) { Text(label) }
                    }
                    if (overflow) Text("Сократите черновик", color = danger)
                }
            },
            confirmButton = { TextButton(onClick = { toolsOpen = false }) { Text("Закрыть") } }
        )
        Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { toolsOpen = true }, enabled = enabled,
                modifier = Modifier.semantics { contentDescription = "Фото, шаблоны и план встречи" }) {
                Text("+", color = deepTeal, fontSize = 30.sp)
            }
            Column(Modifier.weight(1f)) {
                OutlinedTextField(value = draft, onValueChange = { overflow = false; onDraft(it) },
                    placeholder = { Text("Сообщение") }, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp), maxLines = 4)
                if (draft.length >= 900) Text("${draft.length}/1000", style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = onSend, enabled = enabled && draft.isNotBlank(),
                modifier = Modifier.semantics { contentDescription = "Отправить" }) {
                Text("➤", fontSize = 23.sp)
            }
        }
    }
}

@Composable
private fun ProfileEditor(
    me: RemoteProfile,
    api: ApiClient,
    photoVersion: Int,
    photos: Boolean, swipes: Boolean, receipts: Boolean,
    setOption: (String, Boolean) -> Unit,
    saveDetails: SaveDetails,
    blocked: Map<String, String>, unblock: (String) -> Unit,
    deleteAccount: () -> Unit,
    onDeletePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onSave: (RemoteProfile) -> Unit,
    onLogout: () -> Unit
) {
    var purpose by rememberSaveable(me.id) { mutableStateOf(me.purpose) }
    var name by rememberSaveable(me.id) { mutableStateOf(me.name) }
    var age by rememberSaveable(me.id) { mutableStateOf(me.age.toString()) }
    var interests by rememberSaveable(me.id) { mutableStateOf(me.interests) }
    var communication by rememberSaveable(me.id) { mutableStateOf(me.communication) }
    var meeting by rememberSaveable(me.id) { mutableStateOf(me.firstMeeting) }
    var pace by rememberSaveable(me.id) { mutableStateOf(me.replyPace) }
    var sensory by rememberSaveable(me.id) { mutableStateOf(me.sensoryPreferences) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Моя анкета", style = MaterialTheme.typography.headlineSmall, color = nightInk, fontWeight = FontWeight.Black)
        BatterySettings(me, saveDetails)
        SearchSettings(me, saveDetails)
        PassportEditor(me, saveDetails)
        Surface(shape = RoundedCornerShape(22.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Portrait(me, api, Modifier.fillMaxWidth().aspectRatio(.75f).clip(RoundedCornerShape(16.dp)), photoVersion)
                TextButton(onClick = onPickPhoto) { Text("Выбрать фото · необязательно") }
                ConfirmAction("Удалить фото", "Другие участники перестанут видеть это фото.", onDeletePhoto)
                Text("О вас", style = MaterialTheme.typography.labelLarge, color = deepTeal, fontWeight = FontWeight.Bold)
                OutlinedTextField(name, { name = it }, label = { Text("Имя") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(age, { age = it }, label = { Text("Возраст, 18+") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(purpose, { purpose = it.take(120) }, label = { Text("Цель знакомства · по желанию") },
                    supportingText = { Text("Дружба, отношения или пока просто общение") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(interests, { interests = it }, label = { Text("Интересы") }, supportingText = { Text("Например: книги, музыка, растения") }, modifier = Modifier.fillMaxWidth())
            }
        }
        Surface(shape = RoundedCornerShape(22.dp), color = softTeal, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Как со мной общаться", style = MaterialTheme.typography.titleLarge, color = nightInk, fontWeight = FontWeight.Bold)
                OutlinedTextField(communication, { communication = it }, label = { Text("Что помогает в общении") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pace, { pace = it }, label = { Text("Темп ответов · можно пусто") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(sensory, { sensory = it }, label = { Text("Комфортная обстановка · можно пусто") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(meeting, { meeting = it }, label = { Text("Формат первой встречи") }, modifier = Modifier.fillMaxWidth())
            }
        }
        Text("На этом устройстве", color = deepTeal, fontWeight = FontWeight.Bold)
        Option("Фото в ленте", photos) { setOption("photos", it) }
        Option("Свайпы в ленте", swipes) { setOption("swipes", it) }
        Option("Отправлять отметки о прочтении", receipts) { setOption("receipts", it) }
        Text("Если отключить отметки, у собеседника не появится «прочитано».", color = secondaryText)
        val problem = when {
            name.trim().length !in 1..60 -> "Укажите имя до 60 знаков"
            (age.toIntOrNull() ?: 0) !in 18..100 -> "Укажите возраст от 18 до 100 лет"
            listOf(interests, communication, meeting).any { it.trim().length !in 1..200 } ->
                "Заполните интересы, общение и формат встречи. До 200 знаков в каждом поле"
            pace.length > 120 || sensory.length > 120 -> "Темп и обстановка — до 120 знаков в каждом поле"
            else -> null
        }
        if (problem != null) Text(problem, color = danger)
        Button(
            enabled = problem == null,
            onClick = { onSave(me.copy(purpose = purpose, name = name, age = age.toIntOrNull() ?: 0, interests = interests, communication = communication, firstMeeting = meeting, replyPace = pace, sensoryPreferences = sensory)) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) { Text("Сохранить анкету") }
        if (blocked.isNotEmpty()) {
            Text("Заблокированные", fontWeight = FontWeight.Bold)
            blocked.forEach { (id, name) ->
                androidx.compose.runtime.key(id) {
                    ConfirmAction("Снять блокировку · $name", "Для нового чата нужна взаимная симпатия.") { unblock(id) }
                }
            }
        }
        ConfirmAction("Удалить анкету навсегда",
            "Удалятся профиль, фото, симпатии и переписка у обоих участников. Код перестанет работать. Если нужен перерыв, можно приостановить поиск.", deleteAccount)
        TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Выйти и сменить вход") }
        Spacer(Modifier.height(12.dp))
    }
}
