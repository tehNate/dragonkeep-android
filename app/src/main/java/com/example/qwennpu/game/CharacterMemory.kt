package com.example.qwennpu.game

data class CharacterMemory(
    val characterId: String,
    var lastConversation: Long = 0L,
    val memories: MutableList<MemoryEntry> = mutableListOf(),
    val playerFacts: PlayerFacts = PlayerFacts()
)

data class MemoryEntry(
    val timestamp: Long,
    val bullets: List<String>,
    val gameFacts: List<String> = emptyList()
)

data class PlayerFacts(
    var name: String? = null,
    val likes: MutableList<String> = mutableListOf(),
    val recentActivities: MutableList<String> = mutableListOf()
)
