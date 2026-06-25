package com.example.qwennpu.game

import android.content.Context
import android.util.Log

class QuestManager(private val context: Context) {

    private val activeQuests = mutableListOf<Quest>()
    private val completedQuests = mutableListOf<Quest>()
    private var questsCompletedCount = 0
    private val completedTypes = mutableSetOf<QuestType>()

    var onQuestOffered: ((Quest) -> Unit)? = null
    var onQuestCompleted: ((Quest) -> Unit)? = null
    var onQuestTurnedIn: ((Quest) -> Unit)? = null

    fun getActiveQuests(): List<Quest> = activeQuests.filter { it.status == QuestStatus.ACTIVE }
    fun getCompletedQuests(): List<Quest> = completedQuests.toList()
    fun getQuestsCompletedCount(): Int = questsCompletedCount
    fun getCompletedTypes(): Set<QuestType> = completedTypes.toSet()

    fun hasActiveQuestFrom(npcId: String): Boolean =
        activeQuests.any { it.giverNpcId == npcId && (it.status == QuestStatus.ACTIVE || it.status == QuestStatus.OFFERED) }

    fun getActiveQuestForNpc(npcId: String): Quest? =
        activeQuests.find { it.giverNpcId == npcId && it.status == QuestStatus.ACTIVE }

    fun getOfferedQuestForNpc(npcId: String): Quest? =
        activeQuests.find { it.giverNpcId == npcId && it.status == QuestStatus.OFFERED }

    fun acceptQuest(quest: Quest) {
        quest.status = QuestStatus.ACTIVE
        if (!activeQuests.contains(quest)) {
            activeQuests.add(quest)
        }
        saveQuests()
    }

    fun turnInQuest(quest: Quest, player: Player): Boolean {
        if (quest.status != QuestStatus.COMPLETED) return false
        quest.status = QuestStatus.TURNED_IN
        player.gold += quest.rewardGold
        val leveled = player.addXp(quest.rewardXp)
        activeQuests.remove(quest)
        completedQuests.add(quest)
        questsCompletedCount++
        completedTypes.add(quest.type)
        saveQuests()
        onQuestTurnedIn?.invoke(quest)
        return leveled
    }

    fun checkEventProgress(event: GameEvent) {
        for (quest in activeQuests.filter { it.status == QuestStatus.ACTIVE }) {
            val matched = quest.targetKeywords.any { keyword ->
                event.description.contains(keyword, ignoreCase = true) ||
                event.title.contains(keyword, ignoreCase = true) ||
                event.effect.contains(keyword, ignoreCase = true)
            }
            if (matched) {
                quest.advance()
                if (quest.isComplete()) {
                    quest.status = QuestStatus.COMPLETED
                    onQuestCompleted?.invoke(quest)
                }
            }
        }
        saveQuests()
    }

    fun shouldOfferQuest(npc: NPC): Boolean {
        if (npc.isWarden || npc.isDragon) return false
        if (hasActiveQuestFrom(npc.id)) return false
        return Math.random() < 0.4
    }

    fun generateQuest(npc: NPC, llmBridge: LlmGameBridge?, player: Player, callback: (Quest) -> Unit) {
        if (llmBridge == null || !llmBridge.isLlmEnabled() || !llmBridge.isReady()) {
            callback(fallbackQuest(npc, player))
            return
        }
        llmBridge.generateQuest(npc, player.level, player.dragonsFreedCount()) { quest ->
            activeQuests.add(quest)
            saveQuests()
            onQuestOffered?.invoke(quest)
            callback(quest)
        }
    }

    fun generateFallbackQuest(npc: NPC, player: Player): Quest {
        val quest = fallbackQuest(npc, player)
        activeQuests.add(quest)
        saveQuests()
        onQuestOffered?.invoke(quest)
        return quest
    }

    private fun fallbackQuest(npc: NPC, player: Player): Quest {
        val ts = System.currentTimeMillis()
        return when (npc.id) {
            "merchant_1" -> Quest(
                id = "quest_${npc.id}_$ts",
                title = "Rare Ingredients",
                description = "Bazaar needs rare herbs from the forest for his potions. Explore the land and find them.",
                type = QuestType.FETCH,
                giverNpcId = npc.id,
                targetDescription = "Find herbs in the wilderness",
                targetKeywords = listOf("herb", "plant", "forest", "root", "flower", "mushroom"),
                targetCount = 2,
                rewardGold = 25,
                rewardXp = 30
            )
            "guard_1" -> Quest(
                id = "quest_${npc.id}_$ts",
                title = "Scout the Path",
                description = "Captain Ironfist wants you to scout the roads ahead and report any dangers.",
                type = QuestType.EXPLORE,
                giverNpcId = npc.id,
                targetDescription = "Explore the roads and report back",
                targetKeywords = listOf("path", "road", "travel", "journey", "scout"),
                targetCount = 3,
                rewardGold = 15,
                rewardXp = 25
            )
            "villager_1" -> Quest(
                id = "quest_${npc.id}_$ts",
                title = "Old Memories",
                description = "Old Willow wants you to find traces of the old Dragonwalker order scattered across Ashenmoor.",
                type = QuestType.EXPLORE,
                giverNpcId = npc.id,
                targetDescription = "Find Dragonwalker relics",
                targetKeywords = listOf("relic", "shrine", "ancient", "dragonwalker", "mark", "ruins"),
                targetCount = 2,
                rewardGold = 20,
                rewardXp = 35
            )
            "blacksmith_1" -> Quest(
                id = "quest_${npc.id}_$ts",
                title = "Forge Materials",
                description = "Forge needs special materials — dragon scales, enchanted ore, anything from the castles.",
                type = QuestType.FETCH,
                giverNpcId = npc.id,
                targetDescription = "Collect materials for the forge",
                targetKeywords = listOf("scale", "ore", "metal", "crystal", "enchant", "dragon"),
                targetCount = 3,
                rewardGold = 30,
                rewardXp = 40
            )
            else -> Quest(
                id = "quest_${npc.id}_$ts",
                title = "A Simple Task",
                description = "${npc.name} asks you to explore the land and return with stories of what you find.",
                type = QuestType.EXPLORE,
                giverNpcId = npc.id,
                targetDescription = "Explore and find something interesting",
                targetKeywords = listOf("discover", "find", "explore", "strange", "ancient"),
                targetCount = 2,
                rewardGold = 10,
                rewardXp = 15
            )
        }
    }

    private fun saveQuests() {
        val prefs = context.getSharedPreferences("game_prefs", Context.MODE_PRIVATE)
        val arr = org.json.JSONArray()
        for (q in activeQuests) arr.put(questToJson(q))
        for (q in completedQuests) arr.put(questToJson(q))
        val meta = org.json.JSONObject()
        meta.put("completed_count", questsCompletedCount)
        val typesArr = org.json.JSONArray()
        for (t in completedTypes) typesArr.put(t.name)
        meta.put("completed_types", typesArr)
        prefs.edit()
            .putString("quests", arr.toString())
            .putString("quest_meta", meta.toString())
            .apply()
    }

    fun loadQuests() {
        val prefs = context.getSharedPreferences("game_prefs", Context.MODE_PRIVATE)
        val json = prefs.getString("quests", "[]") ?: "[]"
        val arr = org.json.JSONArray(json)
        activeQuests.clear()
        completedQuests.clear()
        for (i in 0 until arr.length()) {
            val q = questFromJson(arr.getJSONObject(i))
            when (q.status) {
                QuestStatus.ACTIVE, QuestStatus.OFFERED -> activeQuests.add(q)
                QuestStatus.COMPLETED, QuestStatus.TURNED_IN -> completedQuests.add(q)
                QuestStatus.FAILED -> {}
            }
        }
        val metaJson = prefs.getString("quest_meta", null)
        if (metaJson != null) {
            val meta = org.json.JSONObject(metaJson)
            questsCompletedCount = meta.optInt("completed_count", 0)
            val typesArr = meta.optJSONArray("completed_types")
            if (typesArr != null) {
                for (i in 0 until typesArr.length()) {
                    try { completedTypes.add(QuestType.valueOf(typesArr.getString(i))) } catch (_: Exception) {}
                }
            }
        }
    }

    private fun questToJson(q: Quest): org.json.JSONObject {
        val obj = org.json.JSONObject()
        obj.put("id", q.id)
        obj.put("title", q.title)
        obj.put("description", q.description)
        obj.put("type", q.type.name)
        obj.put("giverNpcId", q.giverNpcId)
        obj.put("targetDescription", q.targetDescription)
        obj.put("targetKeywords", org.json.JSONArray(q.targetKeywords))
        obj.put("progress", q.progress)
        obj.put("targetCount", q.targetCount)
        obj.put("status", q.status.name)
        obj.put("rewardGold", q.rewardGold)
        obj.put("rewardXp", q.rewardXp)
        obj.put("castleRequirement", q.castleRequirement.name)
        return obj
    }

    private fun questFromJson(obj: org.json.JSONObject): Quest {
        val keywordsArr = obj.optJSONArray("targetKeywords")
        val keywords = mutableListOf<String>()
        if (keywordsArr != null) {
            for (i in 0 until keywordsArr.length()) keywords.add(keywordsArr.getString(i))
        }
        return Quest(
            id = obj.getString("id"),
            title = obj.getString("title"),
            description = obj.getString("description"),
            type = QuestType.valueOf(obj.getString("type")),
            giverNpcId = obj.getString("giverNpcId"),
            targetDescription = obj.getString("targetDescription"),
            targetKeywords = keywords,
            progress = obj.getInt("progress"),
            targetCount = obj.getInt("targetCount"),
            status = QuestStatus.valueOf(obj.getString("status")),
            rewardGold = obj.getInt("rewardGold"),
            rewardXp = obj.getInt("rewardXp"),
            castleRequirement = try { Castle.valueOf(obj.getString("castleRequirement")) } catch (_: Exception) { Castle.NONE }
        )
    }
}
