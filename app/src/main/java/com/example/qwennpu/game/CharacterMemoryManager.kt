package com.example.qwennpu.game

import android.content.Context
import android.util.Log
import com.example.qwennpu.InferenceEngine
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object CharacterMemoryManager {

    private const val DIR_NAME = "character_memory"
    private const val MAX_MEMORIES = 12
    private const val PRUNE_DAYS = 7L
    private const val IM = "<|im_start|>"
    private const val IE = "</think>"

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // ============================================================
    // FILE I/O
    // ============================================================

    fun getMemoryDir(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getMemoryFile(context: Context, characterId: String): File {
        return File(getMemoryDir(context), "${characterId}.json")
    }

    fun load(context: Context, characterId: String): CharacterMemory {
        val file = getMemoryFile(context, characterId)
        if (!file.exists()) return CharacterMemory(characterId)

        return try {
            val json = JSONObject(file.readText())
            parseMemory(characterId, json)
        } catch (e: Exception) {
            Log.e("CharMemory", "Failed to load memory for $characterId", e)
            CharacterMemory(characterId)
        }
    }

    fun save(context: Context, memory: CharacterMemory) {
        val file = getMemoryFile(context, memory.characterId)
        try {
            val json = serializeMemory(memory)
            file.writeText(json.toString(2))
        } catch (e: Exception) {
            Log.e("CharMemory", "Failed to save memory for ${memory.characterId}", e)
        }
    }

    // ============================================================
    // MEMORY OPERATIONS
    // ============================================================

    fun addMemory(
        context: Context,
        characterId: String,
        bullets: List<String>,
        gameFacts: List<String> = emptyList()
    ) {
        val memory = load(context, characterId)
        val entry = MemoryEntry(
            timestamp = System.currentTimeMillis(),
            bullets = bullets,
            gameFacts = gameFacts
        )
        memory.memories.add(0, entry) // newest first
        memory.lastConversation = System.currentTimeMillis()

        // Apply decay and prune
        val pruned = decayAndPrune(memory)
        memory.memories.clear()
        memory.memories.addAll(pruned.memories)

        save(context, memory)
    }

    fun addGameFact(context: Context, characterId: String, fact: String) {
        val memory = load(context, characterId)
        memory.playerFacts.recentActivities.add(0, fact)
        if (memory.playerFacts.recentActivities.size > 10) {
            memory.playerFacts.recentActivities.removeAt(memory.playerFacts.recentActivities.size - 1)
        }
        save(context, memory)
    }

    fun addPlayerLike(context: Context, characterId: String, like: String) {
        val memory = load(context, characterId)
        if (!memory.playerFacts.likes.contains(like)) {
            memory.playerFacts.likes.add(like)
            if (memory.playerFacts.likes.size > 8) {
                memory.playerFacts.likes.removeAt(0)
            }
        }
        save(context, memory)
    }

    // ============================================================
    // DECAY AND PRUNING
    // ============================================================

    private fun decayAndPrune(memory: CharacterMemory): CharacterMemory {
        val now = System.currentTimeMillis()
        val maxAgeMs = TimeUnit.DAYS.toMillis(PRUNE_DAYS)

        // Remove entries older than PRUNE_DAYS
        memory.memories.removeAll { entry ->
            (now - entry.timestamp) > maxAgeMs
        }

        // Cap total memories
        while (memory.memories.size > MAX_MEMORIES) {
            memory.memories.removeAt(memory.memories.size - 1)
        }

        // Also prune old game facts
        while (memory.playerFacts.recentActivities.size > 10) {
            memory.playerFacts.recentActivities.removeAt(memory.playerFacts.recentActivities.size - 1)
        }

        return memory
    }

    fun getMemoryWeight(timestamp: Long): Float {
        val now = System.currentTimeMillis()
        val ageDays = TimeUnit.MILLISECONDS.toDays(now - timestamp)
        return when {
            ageDays < 1 -> 1.0f
            ageDays < 2 -> 0.7f
            ageDays < 3 -> 0.4f
            ageDays < 7 -> 0.15f
            else -> 0.0f
        }
    }

    fun getMemoryAgeLabel(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val ageDays = TimeUnit.MILLISECONDS.toDays(now - timestamp)
        return when {
            ageDays < 1 -> "Today"
            ageDays < 2 -> "Yesterday"
            ageDays < 3 -> "A couple days back"
            ageDays < 7 -> "Earlier this week"
            else -> "A while ago"
        }
    }

    // ============================================================
    // PROMPT BUILDING
    // ============================================================

    fun buildMemoryPrompt(context: Context, characterId: String): String {
        val memory = load(context, characterId)
        if (memory.memories.isEmpty() && memory.playerFacts.recentActivities.isEmpty()) {
            return ""
        }

        val sb = StringBuilder()

        // Recent conversation memories
        if (memory.memories.isNotEmpty()) {
            sb.appendLine("WHAT YOU REMEMBER ABOUT THE PLAYER:")
            val entriesToShow = memory.memories.take(6) // max 6 entries in prompt
            for (entry in entriesToShow) {
                val weight = getMemoryWeight(entry.timestamp)
                if (weight < 0.1f) continue
                val label = getMemoryAgeLabel(entry.timestamp)
                for (bullet in entry.bullets) {
                    sb.appendLine("- [$label] $bullet")
                }
                for (fact in entry.gameFacts) {
                    sb.appendLine("- [$label] $fact")
                }
            }
        }

        // Player facts
        val facts = memory.playerFacts
        val hasFacts = facts.name != null || facts.likes.isNotEmpty() || facts.recentActivities.isNotEmpty()
        if (hasFacts) {
            sb.appendLine("ABOUT THE PLAYER:")
            if (facts.name != null) {
                sb.appendLine("- Name: ${facts.name}")
            }
            if (facts.likes.isNotEmpty()) {
                sb.appendLine("- Likes: ${facts.likes.joinToString(", ")}")
            }
            if (facts.recentActivities.isNotEmpty()) {
                sb.appendLine("- Recent things they did:")
                for (activity in facts.recentActivities.take(5)) {
                    sb.appendLine("  - $activity")
                }
            }
        }

        return sb.toString()
    }

    // ============================================================
    // CONVERSATION SUMMARIZATION
    // ============================================================

    fun summarizeAndSave(
        context: Context,
        characterId: String,
        conversationHistory: List<Pair<String, String>>,
        gameFacts: List<String> = emptyList()
    ) {
        if (conversationHistory.isEmpty()) return

        scope.launch {
            try {
                val bullets = summarizeConversation(conversationHistory)
                if (bullets.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        addMemory(context, characterId, bullets, gameFacts)
                    }
                    Log.i("CharMemory", "Saved ${bullets.size} memory bullets for $characterId")
                }
            } catch (e: Exception) {
                Log.e("CharMemory", "Failed to summarize for $characterId", e)
                // Fallback: save raw keywords
                val fallbackBullets = extractFallbackBullets(conversationHistory)
                if (fallbackBullets.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        addMemory(context, characterId, fallbackBullets, gameFacts)
                    }
                }
            }
        }
    }

    private suspend fun summarizeConversation(
        history: List<Pair<String, String>>
    ): List<String> {
        if (!InferenceEngine.isInitialized()) {
            return extractFallbackBullets(history)
        }

        val conversationText = history.joinToString("\n") { (player, npc) ->
            "Player: $player\nNPC: $npc"
        }

        val prompt = "${IM}system\n" +
            "Summarize this conversation in 2-3 short bullet points. Focus on what the player talked about, asked about, or did. " +
            "Write from the character's perspective about the player. Each bullet should be one short sentence. " +
            "Format: one bullet per line starting with a dash.\n" +
            "${IE}\n" +
            "${IM}user\n$conversationText${IE}\n" +
            "${IM}assistant\n" +
            "- "

        val response = try {
            InferenceEngine.generate(prompt)
        } catch (e: Exception) {
            Log.e("CharMemory", "Summarize LLM failed", e)
            return extractFallbackBullets(history)
        }

        return response.trim()
            .lines()
            .map { it.trim().removePrefix("-").removePrefix("*").trim() }
            .filter { it.isNotBlank() && it.length > 5 }
            .take(3)
    }

    private fun extractFallbackBullets(history: List<Pair<String, String>>): List<String> {
        // Simple keyword extraction as fallback when LLM is unavailable
        val bullets = mutableListOf<String>()
        for ((playerMsg, _) in history.take(3)) {
            val msg = playerMsg.lowercase().trim()
            when {
                msg.contains("hello") || msg.contains("hi") || msg.contains("hey") ->
                    bullets.add("Player said hello")
                msg.contains("dragon") ->
                    bullets.add("Player asked about dragons")
                msg.contains("castle") || msg.contains("dungeon") ->
                    bullets.add("Player talked about castles")
                msg.contains("potion") || msg.contains("heal") || msg.contains("health") ->
                    bullets.add("Player asked about potions")
                msg.contains("name") ->
                    bullets.add("Player asked my name")
                msg.contains("help") || msg.contains("quest") || msg.contains("mission") ->
                    bullets.add("Player asked for help")
                msg.contains("weapon") || msg.contains("sword") || msg.contains("armor") ->
                    bullets.add("Player talked about equipment")
                msg.length > 10 ->
                    bullets.add("Player said: ${playerMsg.take(40)}")
            }
        }
        return bullets.take(3)
    }

    // ============================================================
    // JSON SERIALIZATION
    // ============================================================

    private fun serializeMemory(memory: CharacterMemory): JSONObject {
        val json = JSONObject()
        json.put("character_id", memory.characterId)
        json.put("last_conversation", memory.lastConversation)

        val memoriesArr = JSONArray()
        for (entry in memory.memories) {
            val entryJson = JSONObject()
            entryJson.put("timestamp", entry.timestamp)
            val bulletsArr = JSONArray()
            for (bullet in entry.bullets) bulletsArr.put(bullet)
            entryJson.put("bullets", bulletsArr)
            val factsArr = JSONArray()
            for (fact in entry.gameFacts) factsArr.put(fact)
            entryJson.put("game_facts", factsArr)
            memoriesArr.put(entryJson)
        }
        json.put("memories", memoriesArr)

        val factsJson = JSONObject()
        factsJson.put("name", memory.playerFacts.name ?: JSONObject.NULL)
        val likesArr = JSONArray()
        for (like in memory.playerFacts.likes) likesArr.put(like)
        factsJson.put("likes", likesArr)
        val activitiesArr = JSONArray()
        for (activity in memory.playerFacts.recentActivities) activitiesArr.put(activity)
        factsJson.put("recent_activities", activitiesArr)
        json.put("player_facts", factsJson)

        return json
    }

    private fun parseMemory(characterId: String, json: JSONObject): CharacterMemory {
        val memory = CharacterMemory(characterId)
        memory.lastConversation = json.optLong("last_conversation", 0L)

        val memoriesArr = json.optJSONArray("memories") ?: JSONArray()
        for (i in 0 until memoriesArr.length()) {
            val entryJson = memoriesArr.getJSONObject(i)
            val bulletsArr = entryJson.optJSONArray("bullets") ?: JSONArray()
            val bullets = mutableListOf<String>()
            for (j in 0 until bulletsArr.length()) bullets.add(bulletsArr.getString(j))
            val factsArr = entryJson.optJSONArray("game_facts") ?: JSONArray()
            val facts = mutableListOf<String>()
            for (j in 0 until factsArr.length()) facts.add(factsArr.getString(j))
            memory.memories.add(MemoryEntry(
                timestamp = entryJson.optLong("timestamp", 0L),
                bullets = bullets,
                gameFacts = facts
            ))
        }

        val factsJson = json.optJSONObject("player_facts")
        if (factsJson != null) {
            memory.playerFacts.name = factsJson.optString("name", null)
            val likesArr = factsJson.optJSONArray("likes") ?: JSONArray()
            for (i in 0 until likesArr.length()) memory.playerFacts.likes.add(likesArr.getString(i))
            val activitiesArr = factsJson.optJSONArray("recent_activities") ?: JSONArray()
            for (i in 0 until activitiesArr.length()) memory.playerFacts.recentActivities.add(activitiesArr.getString(i))
        }

        return memory
    }
}
