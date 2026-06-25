package com.example.qwennpu.game

data class Achievement(
    val id: String,
    val name: String,
    val description: String,
    val icon: String,
    var unlocked: Boolean = false,
    var unlockedAt: Long = 0L
)
