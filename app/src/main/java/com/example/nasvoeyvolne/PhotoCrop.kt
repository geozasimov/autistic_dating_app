package com.example.nasvoeyvolne

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.ByteArrayOutputStream

// Pan offsets are fractions of the frame, shared by preview and export.
internal data class Crop(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f) {
    fun scale(w: Int, h: Int) = maxOf(1f / w, (4f / 3f) / h) * zoom

    fun move(w: Int, h: Int, factor: Float, dx: Float, dy: Float): Crop {
        val z = (zoom * factor).coerceIn(1f, 5f)
        val next = copy(zoom = z)
        val sx = ((w * next.scale(w, h) - 1f) / 2).coerceAtLeast(0f)
        val sy = ((h * next.scale(w, h) * .75f - 1f) / 2).coerceAtLeast(0f)
        return next.copy(x = (x * z / zoom + dx).coerceIn(-sx, sx),
            y = (y * z / zoom + dy).coerceIn(-sy, sy))
    }

    fun draw(canvas: Canvas, photo: Bitmap, width: Float, height: Float) {
        val s = scale(photo.width, photo.height) * width
        val transform = Matrix().apply {
            setScale(s, s)
            postTranslate(width * (.5f + x) - photo.width * s / 2,
                height * (.5f + y) - photo.height * s / 2)
        }
        canvas.drawBitmap(photo, transform, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    fun jpeg(photo: Bitmap): ByteArray {
        val result = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        try {
            draw(Canvas(result), photo, 900f, 1200f)
            val output = ByteArrayOutputStream()
            result.compress(Bitmap.CompressFormat.JPEG, 88, output)
            return output.toByteArray().also { require(it.size <= 1_500_000) { "Фото слишком большое" } }
        } finally { result.recycle() }
    }
}

@Composable
internal fun CropDialog(photo: Bitmap, cancel: () -> Unit, save: (Crop) -> Unit) {
    var crop by remember(photo) { mutableStateOf(Crop()) }
    Dialog(onDismissRequest = cancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Кадрирование", style = MaterialTheme.typography.titleLarge)
                Text("Передвигайте фото и меняйте масштаб двумя пальцами")
                Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.aspectRatio(.75f).clipToBounds().pointerInput(photo) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            crop = crop.move(photo.width, photo.height, zoom, pan.x / size.width, pan.y / size.height)
                        }
                    }) { crop.draw(drawContext.canvas.nativeCanvas, photo, size.width, size.height) }
                }
                Slider(value = crop.zoom, valueRange = 1f..5f, onValueChange = {
                    crop = crop.move(photo.width, photo.height, it / crop.zoom, 0f, 0f)
                })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = cancel) { Text("Отмена") }
                    TextButton(onClick = { crop = Crop() }) { Text("Сброс") }
                    Button(onClick = { save(crop) }) { Text("Сохранить") }
                }
            }
        }
    }
}
