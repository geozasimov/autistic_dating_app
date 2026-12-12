package com.example.nasvoeyvolne

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

internal fun compressPhoto(source: Bitmap): ByteArray {
    val ratio = minOf(1f, 1600f / maxOf(source.width, source.height))
    val bitmap = Bitmap.createScaledBitmap(source, (source.width * ratio).toInt().coerceAtLeast(1),
        (source.height * ratio).toInt().coerceAtLeast(1), true)
    try {
        val output = ByteArrayOutputStream()
        for (quality in listOf(87, 72, 55)) {
            output.reset()
            if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output) && output.size() <= 1_500_000)
                return output.toByteArray()
        }
        error("Фото слишком большое. Выберите другой снимок.")
    } finally {
        if (bitmap !== source) bitmap.recycle()
    }
}

@Composable
internal fun PhotoPreview(bitmap: Bitmap, name: String, cancel: () -> Unit, send: (() -> Unit)? = null) {
    Dialog(onDismissRequest = cancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (send != null) Text("Получатель · $name", color = Color.White)
            Image(bitmap.asImageBitmap(), "Фото", Modifier.fillMaxWidth().weight(1f), contentScale = ContentScale.Fit)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = cancel) { Text(if (send == null) "Закрыть" else "Отмена", color = Color.White) }
                if (send != null) Button(onClick = send) { Text("Отправить фото") }
            }
        }
    }
}

@Composable
internal fun ChatPhoto(api: ApiClient, id: Long) {
    var photo by remember(id) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    var full by remember(id) { mutableStateOf(false) }
    var attempt by remember(id) { mutableIntStateOf(0) }
    LaunchedEffect(id, attempt) {
        failed = false
        try {
            photo = withContext(Dispatchers.IO) {
                val bytes = api.attachment(id) ?: error("Фото недоступно")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                require(bounds.outWidth in 1..4096 && bounds.outHeight in 1..4096)
                val options = BitmapFactory.Options().apply {
                    while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize.coerceAtLeast(1) > 1600)
                        inSampleSize = inSampleSize.coerceAtLeast(1) * 2
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: error("Не удалось открыть фото")
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    val bitmap = photo
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), "Открыть фото", Modifier.widthIn(max = 230.dp).heightIn(max = 280.dp)
            .clip(RoundedCornerShape(12.dp)).clickable { full = true }, contentScale = ContentScale.Fit)
        if (full) PhotoPreview(bitmap, "", { full = false })
    } else if (failed) TextButton(onClick = { attempt++ }) { Text("Загрузить фото снова") }
    else Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}
