package com.example.qwennpu.game

import android.graphics.Color

enum class Direction { UP, DOWN, LEFT, RIGHT }

enum class CharacterClass(
    val label: String,
    val baseHealth: Int,
    val baseSpeed: Float,
    val jumpPower: Float,
    val color: Int,
    val description: String
) {
    WARRIOR("Warrior", 150, 180f, -380f, Color.rgb(200, 50, 50), "High HP, strong melee"),
    ARCHER("Archer", 100, 220f, -420f, Color.rgb(50, 180, 80), "Fast, agile, ranged attacks"),
    WIZARD("Wizard", 80, 160f, -360f, Color.rgb(100, 50, 200), "Low HP, powerful magic");
}

enum class DragonAbility(
    val label: String,
    val dragonName: String,
    val castle: Castle,
    val color: Int,
    val description: String
) {
    FLAME_DASH("Flame Dash", "Ignis", Castle.EMBERHOLD, Color.rgb(255, 80, 20), "Pass through fire barriers"),
    WATER_WALK("Water Walk", "Saphros", Castle.TIDECRYPT, Color.rgb(40, 120, 255), "Cross shallow water"),
    THUNDER_JUMP("Thunder Jump", "Voltrix", Castle.STORMSPIRE, Color.rgb(255, 220, 40), "Double jump"),
    VINE_GRAPPLE("Vine Grapple", "Thornveil", Castle.ROOTMAZE, Color.rgb(40, 200, 80), "Swing across gaps"),
    SHADOW_PHASE("Shadow Phase", "Nocturne", Castle.VOIDKEEP, Color.rgb(160, 40, 220), "Pass through shadow walls");
}

data class Player(
    var x: Float = 100f,
    var y: Float = 300f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var width: Float = 24f,
    var height: Float = 40f,
    var grounded: Boolean = false,
    var facingRight: Boolean = true,
    var direction: Direction = Direction.DOWN,
    var health: Int = 100,
    var maxHealth: Int = 100,
    var mp: Int = 30,
    var maxMp: Int = 30,
    var gold: Int = 0,
    var level: Int = 1,
    var xp: Int = 0,
    var characterClass: CharacterClass = CharacterClass.WARRIOR,
    val unlockedAbilities: MutableSet<DragonAbility> = mutableSetOf(),
    val freedDragons: MutableSet<Castle> = mutableSetOf(),
    val defeatedWardens: MutableSet<Castle> = mutableSetOf(),
    val talkedNpcs: MutableSet<String> = mutableSetOf(),
    val enteredCastles: MutableSet<Castle> = mutableSetOf()
) {
    val left get() = x
    val right get() = x + width
    val top get() = y
    val bottom get() = y + height
    val centerX get() = x + width / 2
    val centerY get() = y + height / 2
    var jumpCount = 0
    val maxJumps: Int get() = if (hasAbility(DragonAbility.THUNDER_JUMP)) 2 else 1

    fun applyClassStats() {
        maxHealth = characterClass.baseHealth + (level - 1) * 10
        if (health > maxHealth) health = maxHealth
    }

    fun xpForNextLevel(): Int = level * 100

    fun addXp(amount: Int): Boolean {
        xp += amount
        var leveled = false
        while (xp >= xpForNextLevel()) {
            xp -= xpForNextLevel()
            level++
            maxHealth = characterClass.baseHealth + (level - 1) * 10
            health = maxHealth
            leveled = true
        }
        return leveled
    }

    fun hasAbility(ability: DragonAbility): Boolean = unlockedAbilities.contains(ability)

    fun unlockDragon(castle: Castle) {
        freedDragons.add(castle)
        defeatedWardens.add(castle)
        val ability = DragonAbility.entries.find { it.castle == castle }
        if (ability != null) {
            unlockedAbilities.add(ability)
        }
    }

    fun dragonsFreedCount(): Int = freedDragons.size
}
