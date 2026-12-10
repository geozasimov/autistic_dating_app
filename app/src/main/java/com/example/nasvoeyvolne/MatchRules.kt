package com.example.nasvoeyvolne

data class Profile(
    val id: String,
    val name: String,
    val age: Int,
    val interests: String,
    val communication: String,
    val firstMeeting: String,
    val likesYou: Boolean
)

val demoProfiles = listOf(
    Profile("mira", "Мира", 25, "Книги, прогулки, коты", "Люблю переписку без спешки", "Тихое кафе", true),
    Profile("alex", "Алекс", 27, "Настолки, музыка, музеи", "Удобно договориться о времени ответа", "Прогулка в парке", false),
    Profile("sasha", "Саша", 24, "Кино, растения, рисование", "Предпочитаю прямые вопросы", "Онлайн-звонок", true)
)

object MatchRules {
    fun canOpenChat(profile: Profile, likedIds: Set<String>): Boolean =
        profile.likesYou && profile.id in likedIds

    fun like(likedIds: Set<String>, profileId: String): Set<String> = likedIds + profileId
}
