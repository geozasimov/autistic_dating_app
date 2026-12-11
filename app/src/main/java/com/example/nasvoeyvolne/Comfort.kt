package com.example.nasvoeyvolne

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal fun sharedInterests(left: String, right: String): List<String> {
    fun tags(text: String) = text.split(',', ';', '\n').map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }.toSet()
    return tags(left).intersect(tags(right)).toList()
}

internal fun mergeHistory(old: List<ChatMessage>, fresh: List<ChatMessage>) =
    (old + fresh).associateBy { it.id }.values.sortedBy { it.id }

internal fun localTime(utc: String): String {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    parser.timeZone = TimeZone.getTimeZone("UTC")
    return runCatching { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(parser.parse(utc)!!) }
        .getOrDefault(utc)
}

@Composable
internal fun Option(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, change)
    }
}

@Composable
internal fun ConfirmAction(label: String, detail: String, action: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(label) }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) }, text = { Text(detail) },
        confirmButton = { Button(onClick = { open = false; action() }) { Text("Подтвердить") } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Отмена") } }
    )
}

@Composable
internal fun MeetingPlan(peer: RemoteProfile, remaining: Int, close: () -> Unit, add: (String) -> Unit) {
    var place by remember { mutableStateOf(peer.firstMeeting) }
    var time by remember { mutableStateOf("") }
    var length by remember { mutableStateOf("30 минут") }
    var alternative by remember { mutableStateOf("можем перенести или остаться в переписке") }
    val proposal = "Предлагаю такой план. Формат — ${place.trim()}. Когда — ${time.trim()}. " +
        "Длительность — ${length.trim()}. Если планы изменятся, ${alternative.trim()}. Тебе подходит?"
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Предложить встречу") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (peer.sensoryPreferences.isNotBlank()) Text("Из анкеты · ${peer.sensoryPreferences}")
                OutlinedTextField(place, { place = it }, label = { Text("Место или формат") })
                OutlinedTextField(time, { time = it }, label = { Text("День и время") })
                OutlinedTextField(length, { length = it }, label = { Text("Сколько времени") })
                OutlinedTextField(alternative, { alternative = it }, label = { Text("Запасной вариант") })
                Text(if (proposal.length > remaining) "Сократите план или черновик." else "Предложение можно изменить перед отправкой.")
            }
        },
        confirmButton = {
            Button(onClick = { add(proposal) }, enabled = proposal.length <= remaining &&
                listOf(place, time, length, alternative).all { it.isNotBlank() }) { Text("В черновик") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } }
    )
}
