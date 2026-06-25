package com.example.qwennpu.game

data class GameEvent(
    val title: String,
    val description: String,
    val type: EventType,
    val effect: String = ""
)

enum class EventType {
    ENCOUNTER,
    TREASURE,
    WEATHER,
    RUMOR,
    DISCOVERY
}
