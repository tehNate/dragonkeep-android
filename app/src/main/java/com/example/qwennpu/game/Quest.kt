package com.example.qwennpu.game

enum class QuestType {
    FETCH,      // Go somewhere and collect something
    DELIVER,    // Bring a message/item to another NPC
    EXPLORE,    // Visit a specific location
    SLAY,       // Defeat enemies in combat
    ESCORT      // Protect an NPC (simplified: reach a location)
}

enum class QuestStatus {
    OFFERED,    // NPC offered, player hasn't accepted
    ACTIVE,     // Player accepted and working on it
    COMPLETED,  // Objective done, return to NPC
    TURNED_IN,  // Rewards given
    FAILED      // Expired or abandoned
}

data class Quest(
    val id: String,
    val title: String,
    val description: String,
    val type: QuestType,
    val giverNpcId: String,
    val targetDescription: String,
    val targetKeywords: List<String> = emptyList(),
    var progress: Int = 0,
    val targetCount: Int = 1,
    var status: QuestStatus = QuestStatus.OFFERED,
    val rewardGold: Int = 10,
    val rewardXp: Int = 20,
    val castleRequirement: Castle = Castle.NONE
) {
    fun isComplete(): Boolean = progress >= targetCount && status == QuestStatus.ACTIVE

    fun advance(amount: Int = 1) {
        if (status == QuestStatus.ACTIVE) {
            progress = (progress + amount).coerceAtMost(targetCount)
        }
    }
}
