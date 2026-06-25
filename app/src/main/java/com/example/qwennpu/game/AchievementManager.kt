package com.example.qwennpu.game

import android.content.Context

class AchievementManager(private val context: Context) {

    private val achievements = mutableListOf<Achievement>()
    var onAchievementUnlocked: ((Achievement) -> Unit)? = null

    init {
        defineAchievements()
        loadState()
    }

    private fun defineAchievements() {
        achievements.clear()
        achievements.addAll(listOf(
            // Progress
            Achievement("first_dragon", "Dragon Whisperer", "Free your first dragon", "\uD83D\uDC09"),
            Achievement("all_dragons", "Pact Restored", "Free all 5 dragons", "\u2728"),
            Achievement("first_warden", "Warden Slayer", "Defeat your first Corrupted Warden", "\u2694\uFE0F"),
            Achievement("all_wardens", "The Cleansing", "Defeat all 5 Wardens", "\uD83D\uDD25"),
            Achievement("all_abilities", "Dragonwalker Ascended", "Unlock all 5 dragon abilities", "\uD83C\uDF1F"),

            // Exploration
            Achievement("all_npcs", "Social Butterfly", "Talk to every NPC in the game", "\uD83D\uDCAC"),
            Achievement("all_castles", "Castle Crawler", "Enter all 5 castles", "\uD83C\uDFF0"),
            Achievement("first_castle", "Dungeon Delver", "Enter your first castle", "\uD83D\uDEAA"),

            // Combat
            Achievement("no_damage_boss", "Untouchable", "Defeat a Warden without taking damage", "\uD83D\uDEE1\uFE0F"),
            Achievement("level_5", "Adventurer", "Reach level 5", "\u2B50"),
            Achievement("level_10", "Veteran", "Reach level 10", "\uD83C\uDF1F"),
            Achievement("level_20", "Legendary", "Reach level 20", "\uD83D\uDC51"),

            // Quests
            Achievement("first_quest", "Quest Starter", "Complete your first quest", "\uD83D\uDCCB"),
            Achievement("ten_quests", "Quest Veteran", "Complete 10 quests", "\uD83D\uDCDC"),
            Achievement("all_quest_types", "Jack of All Trades", "Complete one of each quest type", "\uD83C\uDFAF"),

            // Class-specific
            Achievement("warrior_clear", "Iron Champion", "Clear all castles as Warrior", "\uD83D\uDDE1\uFE0F"),
            Achievement("archer_clear", "Swift Shadow", "Clear all castles as Archer", "\uD83C\uDFF9"),
            Achievement("wizard_clear", "Arcane Master", "Clear all castles as Wizard", "\uD83E\uDDD9"),

            // Secret
            Achievement("talk_ember_first", "Prophetic", "Talk to Ember before entering any castle", "\uD83D\uDCDC"),
            Achievement("low_hp_survive", "Near Death", "Survive a hit with less than 5 HP", "\u2764\uFE0F"),
            Achievement("rich", "Hoarder", "Accumulate 500 gold", "\uD83D\uDCB0"),
            Achievement("first_kill", "First Blood", "Defeat your first enemy in combat", "\uD83D\uDCA2"),
            Achievement("speed_kill", "Blitz", "Defeat an enemy in 2 turns or less", "\u26A1")
        ))
    }

    fun getAll(): List<Achievement> = achievements.toList()

    fun getUnlocked(): List<Achievement> = achievements.filter { it.unlocked }

    fun isUnlocked(id: String): Boolean = achievements.find { it.id == id }?.unlocked == true

    fun check(event: String, player: Player? = null) {
        val now = System.currentTimeMillis()
        for (a in achievements) {
            if (a.unlocked) continue
            val match = when (a.id) {
                "first_dragon" -> event.startsWith("dragon_freed:")
                "all_dragons" -> event == "all_dragons"
                "first_warden" -> event.startsWith("warden_defeated:")
                "all_wardens" -> event == "all_wardens"
                "all_abilities" -> event == "all_abilities"
                "all_npcs" -> event == "all_npcs"
                "all_castles" -> event == "all_castles"
                "first_castle" -> event.startsWith("castle_entered:")
                "no_damage_boss" -> event == "no_damage_boss"
                "level_5" -> event == "level_up:5"
                "level_10" -> event == "level_up:10"
                "level_20" -> event == "level_up:20"
                "first_quest" -> event.startsWith("quest_completed:")
                "ten_quests" -> event == "quests_10"
                "all_quest_types" -> event == "all_quest_types"
                "warrior_clear" -> event == "warrior_clear"
                "archer_clear" -> event == "archer_clear"
                "wizard_clear" -> event == "wizard_clear"
                "talk_ember_first" -> event == "talk_ember_first"
                "low_hp_survive" -> event.startsWith("low_hp_survive:")
                "rich" -> event == "rich_500"
                "first_kill" -> event == "first_combat_kill"
                "speed_kill" -> event == "speed_kill"
                else -> false
            }
            if (match) {
                a.unlocked = true
                a.unlockedAt = now
                saveState()
                onAchievementUnlocked?.invoke(a)
            }
        }
    }

    private fun saveState() {
        val prefs = context.getSharedPreferences("game_prefs", Context.MODE_PRIVATE)
        val arr = org.json.JSONArray()
        for (a in achievements) {
            if (a.unlocked) {
                val obj = org.json.JSONObject()
                obj.put("id", a.id)
                obj.put("at", a.unlockedAt)
                arr.put(obj)
            }
        }
        prefs.edit().putString("achievements", arr.toString()).apply()
    }

    private fun loadState() {
        val prefs = context.getSharedPreferences("game_prefs", Context.MODE_PRIVATE)
        val json = prefs.getString("achievements", "[]") ?: "[]"
        val arr = org.json.JSONArray(json)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.getString("id")
            val at = obj.getLong("at")
            achievements.find { it.id == id }?.let {
                it.unlocked = true
                it.unlockedAt = at
            }
        }
    }

    fun getProgress(): String {
        val unlocked = achievements.count { it.unlocked }
        return "$unlocked/${achievements.size}"
    }
}
