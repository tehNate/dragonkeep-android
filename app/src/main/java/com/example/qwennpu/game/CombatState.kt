package com.example.qwennpu.game

enum class CombatAction {
    ATTACK,
    MAGIC,
    ITEM,
    FLEE
}

enum class CombatResult {
    ONGOING,
    VICTORY,
    DEFEAT,
    FLED
}

data class Enemy(
    val name: String,
    val maxHp: Int,
    var hp: Int,
    val attack: Int,
    val defense: Int,
    val magicPower: Int,
    val xpReward: Int,
    val goldReward: Int,
    val isBoss: Boolean = false,
    val castle: Castle = Castle.NONE
) {
    val hpPercent: Float get() = hp.toFloat() / maxHp.coerceAtLeast(1)
}

data class CombatLogEntry(
    val text: String,
    val isPlayerAction: Boolean = true
)

data class CombatState(
    val enemy: Enemy,
    var playerHp: Int,
    var playerMaxHp: Int,
    var playerMp: Int,
    var playerMaxMp: Int,
    var playerAttack: Int,
    var playerDefense: Int,
    var playerMagic: Int,
    var turn: Int = 0,
    var result: CombatResult = CombatResult.ONGOING,
    val log: MutableList<CombatLogEntry> = mutableListOf(),
    var turnsTaken: Int = 0,
    var damageTaken: Int = 0
) {
    val playerHpPercent: Float get() = playerHp.toFloat() / playerMaxHp.coerceAtLeast(1)
    val playerMpPercent: Float get() = playerMp.toFloat() / playerMaxMp.coerceAtLeast(1)
    val enemyHpPercent: Float get() = enemy.hpPercent

    fun isPlayerTurn(): Boolean = result == CombatResult.ONGOING && turn == 0
    fun isEnemyTurn(): Boolean = result == CombatResult.ONGOING && turn == 1
    fun isBattleOver(): Boolean = result != CombatResult.ONGOING

    fun addLog(text: String, isPlayerAction: Boolean = true) {
        log.add(CombatLogEntry(text, isPlayerAction))
        if (log.size > 20) log.removeAt(0)
    }
}
