package com.example.qwennpu.game

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

object PlayerSaveManager {

    private const val PREFS_NAME = "game_prefs"

    private const val KEY_PLAYER_X = "player_x"
    private const val KEY_PLAYER_Y = "player_y"
    private const val KEY_PLAYER_HEALTH = "player_health"
    private const val KEY_PLAYER_MP = "player_mp"
    private const val KEY_PLAYER_MAX_MP = "player_max_mp"
    private const val KEY_PLAYER_GOLD = "player_gold"
    private const val KEY_PLAYER_LEVEL = "player_level"
    private const val KEY_PLAYER_XP = "player_xp"
    private const val KEY_PLAYER_CLASS = "player_class"
    private const val KEY_FREED_DRAGONS = "freed_dragons"
    private const val KEY_DEFEATED_WARDENS = "defeated_wardens"
    private const val KEY_ABILITIES = "dragon_abilities"
    private const val KEY_LLM_ENABLED = "llm_enabled"
    private const val KEY_TALKED_NPCS = "talked_npcs"
    private const val KEY_ENTERED_CASTLES = "entered_castles"

    fun savePlayer(context: Context, player: Player) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putFloat(KEY_PLAYER_X, player.x)
            putFloat(KEY_PLAYER_Y, player.y)
            putInt(KEY_PLAYER_HEALTH, player.health)
            putInt(KEY_PLAYER_MP, player.mp)
            putInt(KEY_PLAYER_MAX_MP, player.maxMp)
            putInt(KEY_PLAYER_GOLD, player.gold)
            putInt(KEY_PLAYER_LEVEL, player.level)
            putInt(KEY_PLAYER_XP, player.xp)
            putString(KEY_PLAYER_CLASS, player.characterClass.name)
            putString(KEY_FREED_DRAGONS, jsonArrayFromSet(player.freedDragons.map { it.name }))
            putString(KEY_DEFEATED_WARDENS, jsonArrayFromSet(player.defeatedWardens.map { it.name }))
            putString(KEY_ABILITIES, jsonArrayFromSet(player.unlockedAbilities.map { it.name }))
            putString(KEY_TALKED_NPCS, jsonArrayFromSet(player.talkedNpcs.toList()))
            putString(KEY_ENTERED_CASTLES, jsonArrayFromSet(player.enteredCastles.map { it.name }))
            apply()
        }
    }

    fun loadPlayer(context: Context): Player {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val className = prefs.getString(KEY_PLAYER_CLASS, CharacterClass.WARRIOR.name)
        val charClass = try {
            CharacterClass.valueOf(className!!)
        } catch (_: Exception) {
            CharacterClass.WARRIOR
        }

        val player = Player(
            x = prefs.getFloat(KEY_PLAYER_X, 48f * 32),
            y = prefs.getFloat(KEY_PLAYER_Y, 40f * 32),
            health = prefs.getInt(KEY_PLAYER_HEALTH, charClass.baseHealth),
            mp = prefs.getInt(KEY_PLAYER_MP, 30),
            maxMp = prefs.getInt(KEY_PLAYER_MAX_MP, 30),
            gold = prefs.getInt(KEY_PLAYER_GOLD, 0),
            level = prefs.getInt(KEY_PLAYER_LEVEL, 1),
            xp = prefs.getInt(KEY_PLAYER_XP, 0),
            characterClass = charClass
        )

        loadJsonArray(prefs, KEY_FREED_DRAGONS).forEach { name ->
            try { player.freedDragons.add(Castle.valueOf(name)) } catch (_: Exception) {}
        }
        loadJsonArray(prefs, KEY_DEFEATED_WARDENS).forEach { name ->
            try { player.defeatedWardens.add(Castle.valueOf(name)) } catch (_: Exception) {}
        }
        loadJsonArray(prefs, KEY_ABILITIES).forEach { name ->
            try { player.unlockedAbilities.add(DragonAbility.valueOf(name)) } catch (_: Exception) {}
        }
        loadJsonArray(prefs, KEY_TALKED_NPCS).forEach { name ->
            player.talkedNpcs.add(name)
        }
        loadJsonArray(prefs, KEY_ENTERED_CASTLES).forEach { name ->
            try { player.enteredCastles.add(Castle.valueOf(name)) } catch (_: Exception) {}
        }

        player.applyClassStats()
        return player
    }

    fun saveOverworldPosition(context: Context, player: Player) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putFloat(KEY_PLAYER_X, player.x)
            putFloat(KEY_PLAYER_Y, player.y)
            apply()
        }
    }

    fun hasSave(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.contains(KEY_PLAYER_LEVEL)
    }

    fun clearSave(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            remove(KEY_PLAYER_X)
            remove(KEY_PLAYER_Y)
            remove(KEY_PLAYER_HEALTH)
            remove(KEY_PLAYER_GOLD)
            remove(KEY_PLAYER_LEVEL)
            remove(KEY_PLAYER_XP)
            remove(KEY_PLAYER_CLASS)
            remove(KEY_FREED_DRAGONS)
            remove(KEY_DEFEATED_WARDENS)
            remove(KEY_ABILITIES)
            apply()
        }
    }

    fun getClass(context: Context): CharacterClass {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val className = prefs.getString(KEY_PLAYER_CLASS, CharacterClass.WARRIOR.name)
        return try {
            CharacterClass.valueOf(className!!)
        } catch (_: Exception) {
            CharacterClass.WARRIOR
        }
    }

    fun setClass(context: Context, charClass: CharacterClass) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PLAYER_CLASS, charClass.name).apply()
    }

    fun isLlmEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_LLM_ENABLED, true)
    }

    fun setLlmEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_LLM_ENABLED, enabled).apply()
    }

    private fun jsonArrayFromSet(items: List<String>): String {
        val arr = JSONArray()
        for (item in items) arr.put(item)
        return arr.toString()
    }

    private fun loadJsonArray(prefs: SharedPreferences, key: String): List<String> {
        val json = prefs.getString(key, "[]") ?: "[]"
        val arr = JSONArray(json)
        val result = mutableListOf<String>()
        for (i in 0 until arr.length()) result.add(arr.getString(i))
        return result
    }
}
