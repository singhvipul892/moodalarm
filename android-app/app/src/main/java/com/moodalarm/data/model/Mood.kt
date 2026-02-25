package com.moodalarm.data.model

enum class Mood(
    val displayName: String,
    val icon: String,
    val description: String
) {
    CALM("Calm", "🌊", "Soft waves"),
    GENTLE("Gentle", "🌸", "Soft chimes"),
    NATURE("Nature", "🌿", "Bird chirps"),
    MEDITATION("Meditate", "🧘", "Singing bowl"),
    ENERGETIC("Energetic", "⚡", "Upbeat pulse"),
    ALERT("Alert", "🔔", "Classic beep")
}
