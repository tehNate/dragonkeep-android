package com.example.qwennpu.game

import android.content.Context
import android.util.Log
import com.example.qwennpu.InferenceEngine
import kotlinx.coroutines.*

class LlmGameBridge(private val context: Context) {
    companion object {
        private const val IM = "<|im_start|>"
        private const val IE = "</think>"
    }

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val npcHistories = mutableMapOf<String, MutableList<Pair<String, String>>>()

    fun initialize(callback: (Boolean) -> Unit) {
        scope.launch {
            val ok = InferenceEngine.initialize(context, InferenceEngine.ModelSize.B0_8)
            withContext(Dispatchers.Main) { callback(ok) }
        }
    }

    fun isReady(): Boolean = InferenceEngine.isInitialized()

    fun isLlmEnabled(): Boolean = PlayerSaveManager.isLlmEnabled(context)

    fun generateDialogue(npc: NPC, playerMessage: String, callback: (String) -> Unit) {
        if (!isLlmEnabled()) {
            scope.launch {
                val response = npc.greeting
                withContext(Dispatchers.Main) { callback(response) }
            }
            return
        }
        scope.launch {
            val history = npcHistories.getOrPut(npc.id) { mutableListOf() }
            val memoryPrompt = withContext(Dispatchers.IO) {
                CharacterMemoryManager.buildMemoryPrompt(context, npc.id)
            }
            val prompt = buildDialoguePrompt(npc, playerMessage, history, memoryPrompt)
            val response = try {
                InferenceEngine.generate(prompt)
            } catch (e: Exception) {
                Log.e("LlmGameBridge", "Generate failed", e)
                "...seems lost in thought..."
            }
            history.add(playerMessage to response)
            if (history.size > 6) history.removeAt(0)
            withContext(Dispatchers.Main) { callback(response.trim()) }
        }
    }

    fun generateEvent(npcs: List<NPC>, playerLevel: Int, dragonsFreed: Int = 0, callback: (GameEvent) -> Unit) {
        if (!isLlmEnabled()) {
            scope.launch {
                val event = fallbackEvent()
                withContext(Dispatchers.Main) { callback(event) }
            }
            return
        }
        scope.launch {
            val npcNames = npcs.joinToString(", ") { it.name }
            val prompt = buildEventPrompt(npcNames, playerLevel, dragonsFreed)
            val response = try {
                InferenceEngine.generate(prompt)
            } catch (e: Exception) {
                "A gentle breeze passes through the land of Ashenmoor."
            }
            val event = parseEvent(response)
            withContext(Dispatchers.Main) { callback(event) }
        }
    }

    fun clearHistory(npcId: String) { npcHistories.remove(npcId) }

    fun generateQuest(npc: NPC, playerLevel: Int, dragonsFreed: Int, callback: (Quest) -> Unit) {
        if (!isLlmEnabled()) {
            scope.launch {
                withContext(Dispatchers.Main) { callback(fallbackQuest(npc)) }
            }
            return
        }
        scope.launch {
            val prompt = buildQuestPrompt(npc, playerLevel, dragonsFreed)
            val response = try {
                InferenceEngine.generate(prompt)
            } catch (e: Exception) {
                Log.e("LlmGameBridge", "Quest generation failed", e)
                null
            }
            val quest = if (response != null) parseQuest(response, npc) else fallbackQuest(npc)
            withContext(Dispatchers.Main) { callback(quest) }
        }
    }

    fun generateCombatDescription(action: CombatAction, damage: Int, enemy: Enemy, isHit: Boolean, callback: (String) -> Unit) {
        if (!isLlmEnabled()) {
            scope.launch {
                val desc = fallbackCombatDescription(action, damage, enemy, isHit)
                withContext(Dispatchers.Main) { callback(desc) }
            }
            return
        }
        scope.launch {
            val prompt = buildCombatPrompt(action, damage, enemy, isHit)
            val response = try {
                InferenceEngine.generate(prompt)
            } catch (e: Exception) {
                fallbackCombatDescription(action, damage, enemy, isHit)
            }
            withContext(Dispatchers.Main) { callback(response.trim()) }
        }
    }

    private fun buildDialoguePrompt(npc: NPC, playerMessage: String, history: List<Pair<String, String>>, memoryPrompt: String = ""): String {
        val sb = StringBuilder()
        sb.append("${IM}system\n")
        sb.append("You are ${npc.name}, a ${npc.type} in a fantasy RPG. ${npc.systemPrompt}\n")
        if (npc.speechStyle.isNotEmpty()) {
            sb.append("SPEECH STYLE: ${npc.speechStyle}\n")
        }
        sb.append("Keep responses to 1-3 sentences. Stay in character.\n")
        if (memoryPrompt.isNotEmpty()) {
            sb.append("\n${memoryPrompt}\n")
        }
        sb.append("${IE}\n")
        for ((q, a) in history) {
            sb.append("${IM}user\n$q${IE}\n")
            sb.append("${IM}assistant\n$a${IE}\n")
        }
        sb.append("${IM}user\n$playerMessage${IE}\n")
        sb.append("${IM}assistant\n")
        return sb.toString()
    }

    private fun buildEventPrompt(npcNames: String, playerLevel: Int, dragonsFreed: Int): String {
        val sb = StringBuilder()
        sb.append("${IM}system\n")
        sb.append("You are a game master for a fantasy RPG set in Ashenmoor. Generate a random event.\n")
        sb.append("The player is a Dragonwalker exploring the land. Five dragons were imprisoned in castles by The Hollow.\n")
        sb.append("Format: TITLE: short title | DESC: 1 sentence | EFFECT: gold+N or heal+N or damage+N or none\n")
        sb.append("Active NPCs: $npcNames. Player level: $playerLevel. Dragons freed: $dragonsFreed/5.\n")
        sb.append("Reference castles, dragons, The Hollow, or Ashenmoor in the event when appropriate.\n")
        sb.append("${IE}\n")
        sb.append("${IM}user\nGenerate a random event.${IE}\n")
        sb.append("${IM}assistant\n")
        return sb.toString()
    }

    private fun parseEvent(response: String): GameEvent {
        val lines = response.trim().lines()
        var title = "Something happens..."
        var desc = response.trim()
        var effect = "none"
        for (line in lines) {
            val upper = line.uppercase().trim()
            when {
                upper.startsWith("TITLE:") -> title = line.substringAfter(":").trim()
                upper.startsWith("DESC:") -> desc = line.substringAfter(":").trim()
                upper.startsWith("EFFECT:") -> effect = line.substringAfter(":").trim().lowercase()
            }
        }
        val type = when {
            effect.contains("gold") -> EventType.TREASURE
            effect.contains("damage") -> EventType.ENCOUNTER
            effect.contains("heal") -> EventType.DISCOVERY
            else -> EventType.RUMOR
        }
        return GameEvent(title, desc, type, effect)
    }

    private fun fallbackEvent(): GameEvent {
        val events = listOf(
            GameEvent("A Strange Sound", "You hear a distant rumble from the mountains.", EventType.RUMOR, "none"),
            GameEvent("Lucky Find", "You spot a gold coin glinting in the grass.", EventType.TREASURE, "gold+5"),
            GameEvent("Minor Injury", "You stumble on a loose rock.", EventType.ENCOUNTER, "damage+3"),
            GameEvent("Herbal Remedy", "You find a healing herb by the path.", EventType.DISCOVERY, "heal+10"),
            GameEvent("Dragon Mark", "The mark on your hand pulses faintly.", EventType.RUMOR, "none"),
            GameEvent("Merchant's Cart", "A passing merchant tosses you a small pouch.", EventType.TREASURE, "gold+8"),
            GameEvent("Hollow Whispers", "Dark mist curls at the edge of the path.", EventType.ENCOUNTER, "damage+5"),
            GameEvent("Ancient Shrine", "You find a crumbling Dragonwalker shrine.", EventType.DISCOVERY, "heal+15")
        )
        return events.random()
    }

    private fun buildQuestPrompt(npc: NPC, playerLevel: Int, dragonsFreed: Int): String {
        val sb = StringBuilder()
        sb.append("${IM}system\n")
        sb.append("You are a quest giver in a fantasy RPG set in Ashenmoor. The NPC ${npc.name} (${npc.type}) wants to give the player a quest.\n")
        sb.append("${npc.systemPrompt}\n")
        sb.append("Format: TITLE: short quest title | DESC: 2 sentences | TYPE: fetch/deliver/explore/slay/escort | TARGET: keywords separated by commas | GOLD: amount | XP: amount\n")
        sb.append("Player level: $playerLevel. Dragons freed: $dragonsFreed/5. Make the quest appropriate to the NPC's personality and the player's progress.\n")
        sb.append("${IE}\n")
        sb.append("${IM}user\nGenerate a quest from ${npc.name}.${IE}\n")
        sb.append("${IM}assistant\n")
        return sb.toString()
    }

    private fun parseQuest(response: String, npc: NPC): Quest {
        val lines = response.trim().lines()
        var title = "A New Quest"
        var desc = response.trim()
        var type = QuestType.EXPLORE
        var target = "explore the land"
        var gold = 15
        var xp = 20
        for (line in lines) {
            val upper = line.uppercase().trim()
            when {
                upper.startsWith("TITLE:") -> title = line.substringAfter(":").trim()
                upper.startsWith("DESC:") -> desc = line.substringAfter(":").trim()
                upper.startsWith("TYPE:") -> {
                    val typeStr = line.substringAfter(":").trim().lowercase()
                    type = when {
                        typeStr.contains("fetch") -> QuestType.FETCH
                        typeStr.contains("deliver") -> QuestType.DELIVER
                        typeStr.contains("slay") -> QuestType.SLAY
                        typeStr.contains("escort") -> QuestType.ESCORT
                        else -> QuestType.EXPLORE
                    }
                }
                upper.startsWith("TARGET:") -> target = line.substringAfter(":").trim()
                upper.startsWith("GOLD:") -> gold = line.substringAfter(":").trim().filter { it.isDigit() }.toIntOrNull() ?: 15
                upper.startsWith("XP:") -> xp = line.substringAfter(":").trim().filter { it.isDigit() }.toIntOrNull() ?: 20
            }
        }
        val keywords = target.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return Quest(
            id = "quest_${npc.id}_${System.currentTimeMillis()}",
            title = title,
            description = desc,
            type = type,
            giverNpcId = npc.id,
            targetDescription = target,
            targetKeywords = keywords,
            targetCount = if (type == QuestType.EXPLORE) 3 else 2,
            rewardGold = gold,
            rewardXp = xp
        )
    }

    private fun fallbackQuest(npc: NPC): Quest {
        val ts = System.currentTimeMillis()
        return when (npc.id) {
            "merchant_1" -> Quest(
                id = "quest_${npc.id}_$ts", title = "Rare Ingredients",
                description = "Bazaar needs rare herbs from the wilderness for his potions.",
                type = QuestType.FETCH, giverNpcId = npc.id,
                targetDescription = "Find herbs in the wilderness",
                targetKeywords = listOf("herb", "plant", "forest", "root", "flower", "mushroom"),
                targetCount = 2, rewardGold = 25, rewardXp = 30
            )
            "guard_1" -> Quest(
                id = "quest_${npc.id}_$ts", title = "Scout the Path",
                description = "Captain Ironfist wants you to scout the roads ahead for dangers.",
                type = QuestType.EXPLORE, giverNpcId = npc.id,
                targetDescription = "Explore the roads and report back",
                targetKeywords = listOf("path", "road", "travel", "journey", "scout"),
                targetCount = 3, rewardGold = 15, rewardXp = 25
            )
            else -> Quest(
                id = "quest_${npc.id}_$ts", title = "A Simple Task",
                description = "${npc.name} asks you to explore the land and return with stories.",
                type = QuestType.EXPLORE, giverNpcId = npc.id,
                targetDescription = "Explore and find something interesting",
                targetKeywords = listOf("discover", "find", "explore", "strange", "ancient"),
                targetCount = 2, rewardGold = 10, rewardXp = 15
            )
        }
    }

    private fun buildCombatPrompt(action: CombatAction, damage: Int, enemy: Enemy, isHit: Boolean): String {
        val sb = StringBuilder()
        sb.append("${IM}system\n")
        sb.append("You are describing a turn-based RPG battle in 1 sentence. Be vivid and dramatic.\n")
        sb.append("${IE}\n")
        sb.append("${IM}user\n")
        sb.append("The player used ${action.name.lowercase()}")
        if (isHit) sb.append(" dealing $damage damage to ${enemy.name}")
        else sb.append(" but missed ${enemy.name}")
        sb.append(". Describe this in 1 sentence.${IE}\n")
        sb.append("${IM}assistant\n")
        return sb.toString()
    }

    private fun fallbackCombatDescription(action: CombatAction, damage: Int, enemy: Enemy, isHit: Boolean): String {
        if (!isHit) return when (action) {
            CombatAction.ATTACK -> "Your attack whiffs past ${enemy.name}!"
            CombatAction.MAGIC -> "Your spell fizzles out!"
            else -> ""
        }
        return when (action) {
            CombatAction.ATTACK -> listOf(
                "You strike ${enemy.name} for $damage damage!",
                "Your blade cuts deep — $damage damage!",
                "A solid hit! $damage damage to ${enemy.name}!",
                "You land a vicious blow for $damage!"
            ).random()
            CombatAction.MAGIC -> listOf(
                "Arcane energy erupts for $damage damage!",
                "Your spell blasts ${enemy.name} for $damage!",
                "Magic crackles — $damage damage!",
                "A surge of power deals $damage to ${enemy.name}!"
            ).random()
            CombatAction.ITEM -> "You use a potion and restore health!"
            CombatAction.FLEE -> "You attempt to flee!"
        }
    }
}
