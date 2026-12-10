package com.example.nasvoeyvolne

import android.os.Bundle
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
        val prefs = getSharedPreferences("demo_likes", MODE_PRIVATE)
        setContent {
            var likedIds by remember { mutableStateOf(prefs.getStringSet("liked", emptySet())?.toSet() ?: emptySet()) }
            var selected by remember { mutableStateOf<Profile?>(null) }
            var showIntro by remember { mutableStateOf(false) }
            MaterialTheme(colorScheme = lightColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                        Text("На своей волне", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Знакомства в удобном темпе", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        Text("Демо-прототип. Все профили вымышлены. Диагноз указывать не требуется.")
                        Spacer(Modifier.height(20.dp))
                        if (selected == null) {
                            Text("Знакомства", style = MaterialTheme.typography.headlineSmall)
                            demoProfiles.forEach { profile ->
                                Spacer(Modifier.height(12.dp))
                                ElevatedCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("${profile.name}, ${profile.age}", style = MaterialTheme.typography.titleLarge)
                                        Text(profile.interests)
                                        Spacer(Modifier.height(8.dp))
                                        Text("Общение: ${profile.communication}")
                                        Text("Первая встреча: ${profile.firstMeeting}")
                                        Spacer(Modifier.height(12.dp))
                                        Button(onClick = { selected = profile; showIntro = false }) { Text("Открыть профиль") }
                                    }
                                }
                            }
                        } else {
                            val profile = selected!!
                            TextButton(onClick = { selected = null; showIntro = false }) { Text("← К списку") }
                            Text("${profile.name}, ${profile.age}", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(8.dp))
                            Text("Интересы: ${profile.interests}")
                            Text("Как удобно общаться: ${profile.communication}")
                            Text("Первая встреча: ${profile.firstMeeting}")
                            Spacer(Modifier.height(16.dp))
                            if (profile.id !in likedIds) {
                                Button(onClick = {
                                    likedIds = MatchRules.like(likedIds, profile.id)
                                    prefs.edit().putStringSet("liked", likedIds).apply()
                                }) { Text("Мне интересно") }
                            } else if (MatchRules.canOpenChat(profile, likedIds)) {
                                Text("Взаимный интерес!", style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = { showIntro = true }) { Text("Подсказка для первого сообщения") }
                                if (showIntro) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("Привет, ${profile.name}! Мне тоже интересно ${profile.interests.substringBefore(',').lowercase()}. Хочешь немного пообщаться здесь в удобном темпе?")
                                    Text("Это только пример. Отправка сообщений в демо недоступна.")
                                }
                            } else {
                                Text("Интерес сохранён. Если он станет взаимным, здесь появится возможность начать общение.")
                            }
                            Spacer(Modifier.height(16.dp))
                            TextButton(onClick = {
                                likedIds = likedIds - profile.id
                                prefs.edit().putStringSet("liked", likedIds).apply()
                                showIntro = false
                            }) { Text("Убрать интерес") }
                        }
                    }
                }
            }
        }
    }
}
