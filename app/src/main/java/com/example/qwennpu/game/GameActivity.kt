package com.example.qwennpu.game

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.example.qwennpu.InferenceEngine
import com.example.qwennpu.R
import kotlinx.coroutines.*

class GameActivity : AppCompatActivity() {

    private lateinit var gameView: GameSurfaceView
    private lateinit var dialogueOverlay: LinearLayout
    private lateinit var npcNameText: TextView
    private lateinit var dialogueText: TextView
    private lateinit var dialogueScroll: ScrollView
    private lateinit var dialogueInput: EditText
    private lateinit var eventBanner: LinearLayout
    private lateinit var eventTitle: TextView
    private lateinit var eventDesc: TextView

    // Combat UI
    private lateinit var combatOverlay: LinearLayout
    private lateinit var combatEnemyName: TextView
    private lateinit var combatEnemyHpBar: ProgressBar
    private lateinit var combatEnemyHpText: TextView
    private lateinit var combatLogScroll: ScrollView
    private lateinit var combatLogText: TextView
    private lateinit var combatPlayerHpText: TextView
    private lateinit var combatPlayerMpText: TextView
    private lateinit var combatPlayerHpBar: ProgressBar
    private lateinit var combatPlayerMpBar: ProgressBar
    private lateinit var combatActions: LinearLayout

    // Achievement UI
    private lateinit var achievementBanner: LinearLayout
    private lateinit var achievementIcon: TextView
    private lateinit var achievementName: TextView
    private lateinit var achievementDesc: TextView

    // Quest UI
    private lateinit var questBanner: LinearLayout
    private lateinit var questTitle: TextView
    private lateinit var questDesc: TextView

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val handler = Handler(Looper.getMainLooper())
    private var llmBridge: LlmGameBridge? = null
    private var questManager: QuestManager? = null
    private var achievementManager: AchievementManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_game)

        gameView = findViewById(R.id.gameSurfaceView)
        dialogueOverlay = findViewById(R.id.dialogueOverlay)
        npcNameText = findViewById(R.id.npcNameText)
        dialogueText = findViewById(R.id.dialogueText)
        dialogueScroll = findViewById(R.id.dialogueScroll)
        dialogueInput = findViewById(R.id.dialogueInput)
        eventBanner = findViewById(R.id.eventBanner)
        eventTitle = findViewById(R.id.eventTitle)
        eventDesc = findViewById(R.id.eventDesc)

        // Combat UI
        combatOverlay = findViewById(R.id.combatOverlay)
        combatEnemyName = findViewById(R.id.combatEnemyName)
        combatEnemyHpBar = findViewById(R.id.combatEnemyHpBar)
        combatEnemyHpText = findViewById(R.id.combatEnemyHpText)
        combatLogScroll = findViewById(R.id.combatLogScroll)
        combatLogText = findViewById(R.id.combatLogText)
        combatPlayerHpText = findViewById(R.id.combatPlayerHpText)
        combatPlayerMpText = findViewById(R.id.combatPlayerMpText)
        combatPlayerHpBar = findViewById(R.id.combatPlayerHpBar)
        combatPlayerMpBar = findViewById(R.id.combatPlayerMpBar)
        combatActions = findViewById(R.id.combatActions)

        // Achievement UI
        achievementBanner = findViewById(R.id.achievementBanner)
        achievementIcon = findViewById(R.id.achievementIcon)
        achievementName = findViewById(R.id.achievementName)
        achievementDesc = findViewById(R.id.achievementDesc)

        // Quest UI
        questBanner = findViewById(R.id.questBanner)
        questTitle = findViewById(R.id.questTitle)
        questDesc = findViewById(R.id.questDesc)

        // Initialize managers
        llmBridge = LlmGameBridge(this)
        questManager = QuestManager(this)
        achievementManager = AchievementManager(this)

        gameView.llmBridge = llmBridge
        gameView.questManager = questManager
        gameView.achievementManager = achievementManager
        gameView.initEventSystem()

        // Load quest state
        questManager?.loadQuests()

        // Achievement callback
        achievementManager?.onAchievementUnlocked = { achievement ->
            runOnUiThread { showAchievement(achievement) }
        }

        // Quest callbacks
        questManager?.onQuestOffered = { quest ->
            runOnUiThread { showQuestBanner("New Quest: ${quest.title}", quest.description) }
        }
        questManager?.onQuestCompleted = { quest ->
            runOnUiThread { showQuestBanner("Quest Complete!", "${quest.title} — Return to ${getNpcName(quest.giverNpcId)} for reward.") }
        }
        questManager?.onQuestTurnedIn = { quest ->
            runOnUiThread { showQuestBanner("Reward Received!", "+${quest.rewardGold} gold, +${quest.rewardXp} XP") }
        }

        // GameView callbacks
        gameView.onDialogueStart = { npc -> runOnUiThread { showDialogue(npc) } }
        gameView.onDialogueEnd = { runOnUiThread { hideDialogue() } }
        gameView.onDialogueEndWithHistory = { npc, history ->
            if (npc != null && history.isNotEmpty()) {
                CharacterMemoryManager.summarizeAndSave(this, npc.id, history)
            }
        }
        gameView.onEventFired = { event -> runOnUiThread { showEvent(event) } }
        gameView.onPortalEnter = { name, diff ->
            runOnUiThread {
                Toast.makeText(this, "Entering $name (difficulty $diff)", Toast.LENGTH_SHORT).show()
            }
        }
        gameView.onExitReached = {
            runOnUiThread {
                Toast.makeText(this, "Dungeon cleared! Returning to overworld...", Toast.LENGTH_SHORT).show()
            }
        }
        gameView.onWardenDefeated = { name ->
            runOnUiThread {
                Toast.makeText(this, "You defeated $name! The dragon is freed!", Toast.LENGTH_LONG).show()
            }
        }
        gameView.onDragonFreed = { name ->
            runOnUiThread {
                Toast.makeText(this, "$name joins you as a companion!", Toast.LENGTH_LONG).show()
            }
        }

        // Combat callbacks
        gameView.onCombatStart = { state ->
            runOnUiThread {
                showCombat(state)
            }
        }
        gameView.onCombatUpdate = { state ->
            runOnUiThread {
                updateCombatUI(state)
            }
        }
        gameView.onCombatEnd = { result, state ->
            runOnUiThread {
                updateCombatUI(state)
                showCombatResult(result, state)
            }
        }

        gameView.dialogueSystem.onStateChanged = {
            runOnUiThread { updateDialogueText() }
        }

        val sendButton = findViewById<Button>(R.id.sendDialogueButton)
        sendButton.setOnClickListener { sendDialogue() }
        findViewById<Button>(R.id.closeDialogueButton).setOnClickListener { closeDialogue() }

        // Combat action buttons
        findViewById<Button>(R.id.combatAttackBtn).setOnClickListener {
            gameView.executeCombatAction(CombatAction.ATTACK)
        }
        findViewById<Button>(R.id.combatMagicBtn).setOnClickListener {
            gameView.executeCombatAction(CombatAction.MAGIC)
        }
        findViewById<Button>(R.id.combatItemBtn).setOnClickListener {
            gameView.executeCombatAction(CombatAction.ITEM)
        }
        findViewById<Button>(R.id.combatFleeBtn).setOnClickListener {
            gameView.executeCombatAction(CombatAction.FLEE)
        }

        val llmEnabled = PlayerSaveManager.isLlmEnabled(this)
        if (!llmEnabled) {
            dialogueInput.visibility = View.GONE
            sendButton.visibility = View.GONE
        }

        dialogueInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                sendDialogue()
                true
            } else false
        }

        if (llmEnabled && !InferenceEngine.isInitialized()) {
            llmBridge?.initialize { ok ->
                if (!ok) Toast.makeText(this, "LLM init failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ==================== DIALOGUE ====================

    private fun showDialogue(npc: NPC) {
        dialogueOverlay.visibility = View.VISIBLE
        npcNameText.text = npc.name
        updateDialogueText()
        dialogueInput.requestFocus()
    }

    private fun hideDialogue() {
        dialogueOverlay.visibility = View.GONE
        dialogueInput.text.clear()
    }

    private fun updateDialogueText() {
        val sb = StringBuilder()
        for (msg in gameView.dialogueSystem.messages) {
            val prefix = when {
                msg.isPlayer -> "You: "
                else -> "${gameView.dialogueSystem.currentNpc?.name ?: "NPC"}: "
            }
            sb.appendLine("$prefix${msg.text}")
            sb.appendLine()
        }
        dialogueText.text = sb.toString().trim()
        dialogueScroll.post { dialogueScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendDialogue() {
        if (!PlayerSaveManager.isLlmEnabled(this)) {
            Toast.makeText(this, "LLM is disabled", Toast.LENGTH_SHORT).show()
            return
        }
        val text = dialogueInput.text.toString().trim()
        if (text.isEmpty() || gameView.dialogueSystem.isThinking()) return
        dialogueInput.text.clear()
        gameView.submitDialogueMessage(text)
    }

    private fun closeDialogue() {
        gameView.endDialogue()
    }

    // ==================== EVENTS ====================

    private fun showEvent(event: GameEvent) {
        eventTitle.text = event.title
        eventDesc.text = event.description
        eventBanner.visibility = View.VISIBLE
        handler.postDelayed({ eventBanner.visibility = View.GONE }, 6000)
    }

    // ==================== COMBAT ====================

    private fun showCombat(state: CombatState) {
        combatOverlay.visibility = View.VISIBLE
        updateCombatUI(state)
    }

    private fun updateCombatUI(state: CombatState) {
        combatEnemyName.text = state.enemy.name
        combatEnemyHpBar.max = state.enemy.maxHp
        combatEnemyHpBar.progress = state.enemy.hp
        combatEnemyHpText.text = "HP: ${state.enemy.hp}/${state.enemy.maxHp}"

        combatPlayerHpText.text = "HP: ${state.playerHp}/${state.playerMaxHp}"
        combatPlayerMpText.text = "MP: ${state.playerMp}/${state.playerMaxMp}"
        combatPlayerHpBar.max = state.playerMaxHp
        combatPlayerHpBar.progress = state.playerHp
        combatPlayerMpBar.max = state.playerMaxMp
        combatPlayerMpBar.progress = state.playerMp

        val sb = StringBuilder()
        for (entry in state.log) {
            sb.appendLine(entry.text)
            sb.appendLine()
        }
        combatLogText.text = sb.toString().trim()
        combatLogScroll.post { combatLogScroll.fullScroll(View.FOCUS_DOWN) }

        // Disable buttons during enemy turn
        val enabled = state.isPlayerTurn()
        combatActions.isEnabled = enabled
        for (i in 0 until combatActions.childCount) {
            combatActions.getChildAt(i).isEnabled = enabled
        }
    }

    private fun showCombatResult(result: CombatResult, state: CombatState) {
        val msg = when (result) {
            CombatResult.VICTORY -> "Victory! ${state.enemy.name} defeated!"
            CombatResult.DEFEAT -> "Defeated... You lose some gold."
            CombatResult.FLED -> "You fled from ${state.enemy.name}!"
            CombatResult.ONGOING -> return
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        // Delay hiding combat overlay so player can see final log
        handler.postDelayed({
            combatOverlay.visibility = View.GONE
        }, 2000)
    }

    // ==================== ACHIEVEMENTS ====================

    private fun showAchievement(achievement: Achievement) {
        achievementIcon.text = achievement.icon
        achievementName.text = achievement.name
        achievementDesc.text = achievement.description
        achievementBanner.visibility = View.VISIBLE
        handler.postDelayed({ achievementBanner.visibility = View.GONE }, 4000)
    }

    // ==================== QUESTS ====================

    private fun showQuestBanner(title: String, desc: String) {
        questTitle.text = title
        questDesc.text = desc
        questBanner.visibility = View.VISIBLE
        handler.postDelayed({ questBanner.visibility = View.GONE }, 5000)
    }

    private fun getNpcName(npcId: String): String {
        return NPC.allNpcs().find { it.id == npcId }?.name ?: "Unknown"
    }

    // ==================== LIFECYCLE ====================

    override fun onBackPressed() {
        if (gameView.dialogueSystem.active) {
            closeDialogue()
        } else if (gameView.activeCombat != null) {
            // Don't allow back during combat
        } else {
            super.onBackPressed()
        }
    }

    override fun onPause() {
        super.onPause()
        PlayerSaveManager.savePlayer(this, gameView.overworld.player)
    }

    override fun onDestroy() {
        super.onDestroy()
        PlayerSaveManager.savePlayer(this, gameView.overworld.player)
        scope.cancel()
        handler.removeCallbacksAndMessages(null)
    }
}
