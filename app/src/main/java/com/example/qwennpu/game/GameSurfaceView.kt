package com.example.qwennpu.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView

enum class GameMode { OVERWORLD, PLATFORMER, COMBAT }

class GameSurfaceView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private var gameThread: Thread? = null
    @Volatile private var running = false

    var mode: GameMode = GameMode.OVERWORLD
        private set

    lateinit var overworld: OverworldWorld
        private set
    var platformer: GameWorld? = null
        private set

    private val overworldRenderer = OverworldRenderer()
    private val platformerRenderer = GameRenderer()
    private val platformerGen = PlatformerGenerator()

    val dialogueSystem = DialogueSystem()
    var llmBridge: LlmGameBridge? = null
    var eventGenerator: EventGenerator? = null
    var questManager: QuestManager? = null
    var achievementManager: AchievementManager? = null
    var combatManager = CombatManager()
    var activeCombat: CombatState? = null

    private var dpadState = 0
    private var jumpRequested = false
    private var interactRequested = false
    private var transitionAlpha = 0f
    private var transitioning = false
    private var transitionTarget: GameMode = GameMode.OVERWORLD
    private var pendingCastle: Castle = Castle.NONE

    var onDialogueStart: ((NPC) -> Unit)? = null
    var onDialogueEnd: (() -> Unit)? = null
    var onDialogueEndWithHistory: ((NPC?, List<Pair<String, String>>) -> Unit)? = null
    var onEventFired: ((GameEvent) -> Unit)? = null
    var onPortalEnter: ((String, Int) -> Unit)? = null
    var onExitReached: (() -> Unit)? = null
    var onDragonFreed: ((String) -> Unit)? = null
    var onWardenDefeated: ((String) -> Unit)? = null
    var onCombatStart: ((CombatState) -> Unit)? = null
    var onCombatUpdate: ((CombatState) -> Unit)? = null
    var onCombatEnd: ((CombatResult, CombatState) -> Unit)? = null
    var onQuestOffered: ((Quest) -> Unit)? = null
    var onQuestCompleted: ((Quest) -> Unit)? = null
    var onQuestTurnedIn: ((Quest, Boolean) -> Unit)? = null
    var onAchievementUnlocked: ((Achievement) -> Unit)? = null

    private val dpadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(80, 255, 255, 255)
    }
    private val dpadActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(150, 255, 255, 255)
    }
    private val actionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(80, 100, 200, 255)
    }
    private val actionActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(150, 100, 200, 255)
    }
    private val transitionPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 20f
        textAlign = Paint.Align.CENTER
    }

    private var dpadCenterX = 0f
    private var dpadCenterY = 0f
    private var dpadRadius = 0f
    private var actionCenterX = 0f
    private var actionCenterY = 0f
    private var actionRadius = 0f

    init {
        holder.addCallback(this)
        isFocusable = true
        overworld = OverworldWorld(context)
    }

    fun initEventSystem() {
        eventGenerator = EventGenerator(llmBridge!!, overworld, questManager)
        eventGenerator?.onEvent = { event -> onEventFired?.invoke(event) }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        gameThread = Thread(this, "GameLoop")
        gameThread?.start()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        overworld.camera.width = width
        overworld.camera.height = height
        platformer?.camera?.width = width
        platformer?.camera?.height = height

        dpadRadius = width * 0.1f
        dpadCenterX = width * 0.12f
        dpadCenterY = height * 0.75f

        actionRadius = width * 0.07f
        actionCenterX = width * 0.85f
        actionCenterY = height * 0.72f
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        gameThread?.join(1000)
        gameThread = null
    }

    override fun run() {
        var lastTime = System.nanoTime()
        while (running) {
            val now = System.nanoTime()
            val dt = ((now - lastTime) / 1_000_000_000f).coerceAtMost(0.05f)
            lastTime = now

            if (!dialogueSystem.active && !transitioning) {
                processInput(dt)
                when (mode) {
                    GameMode.OVERWORLD -> {
                        overworld.update(dt)
                        eventGenerator?.update(System.currentTimeMillis())
                        checkPortalTransition()
                    }
                    GameMode.PLATFORMER -> {
                        platformer?.update(dt)
                        checkExitTransition()
                    }
                    GameMode.COMBAT -> {
                        // Combat is turn-based, input handled via processCombatInput
                    }
                }
            }

            if (transitioning) {
                transitionAlpha += dt * 3f
                if (transitionAlpha >= 1f) {
                    completeTransition()
                }
            } else if (transitionAlpha > 0f) {
                transitionAlpha -= dt * 3f
                if (transitionAlpha < 0f) transitionAlpha = 0f
            }

            val canvas = holder.lockCanvas() ?: continue
            try {
                drawGame(canvas)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }

    private fun processInput(dt: Float) {
        when (mode) {
            GameMode.OVERWORLD -> processOverworldInput(dt)
            GameMode.PLATFORMER -> processPlatformerInput(dt)
            GameMode.COMBAT -> {} // Combat input is handled via combat action methods
        }
    }

    private fun processOverworldInput(dt: Float) {
        val speed = overworld.player.characterClass.baseSpeed
        overworld.player.vx = 0f
        overworld.player.vy = 0f

        if (dpadState and DPAD_LEFT != 0) {
            overworld.player.vx = -speed
            overworld.player.direction = Direction.LEFT
            overworld.player.facingRight = false
        }
        if (dpadState and DPAD_RIGHT != 0) {
            overworld.player.vx = speed
            overworld.player.direction = Direction.RIGHT
            overworld.player.facingRight = true
        }
        if (dpadState and DPAD_UP != 0) {
            overworld.player.vy = -speed
            overworld.player.direction = Direction.UP
        }
        if (dpadState and DPAD_DOWN != 0) {
            overworld.player.vy = speed
            overworld.player.direction = Direction.DOWN
        }

        if (interactRequested) {
            interactRequested = false
            if (overworld.isOnPortal()) {
                val portal = overworld.pendingPortal
                if (portal != null) {
                    pendingCastle = portal.castle
                    startTransition(GameMode.PLATFORMER)
                    onPortalEnter?.invoke(portal.name, portal.difficulty)
                }
            } else {
                val nearby = overworld.getNearbyNpc()
                if (nearby != null && !dialogueSystem.active) {
                    overworld.unlockCharacter(nearby)
                    dialogueSystem.startDialogue(nearby)
                    onDialogueStart?.invoke(nearby)
                }
            }
        }
    }

    private fun processPlatformerInput(dt: Float) {
        val pw = platformer ?: return
        val speed = pw.player.characterClass.baseSpeed

        pw.player.vx = 0f
        if (dpadState and DPAD_LEFT != 0) {
            pw.player.vx = -speed
            pw.player.facingRight = false
        }
        if (dpadState and DPAD_RIGHT != 0) {
            pw.player.vx = speed
            pw.player.facingRight = true
        }

        // Jump with double jump support (Thunder Jump ability)
        if (jumpRequested) {
            if (pw.player.grounded) {
                pw.player.vy = pw.player.characterClass.jumpPower
                pw.player.grounded = false
                pw.player.jumpCount = 1
            } else if (pw.player.jumpCount < pw.player.maxJumps) {
                pw.player.vy = pw.player.characterClass.jumpPower * 0.85f
                pw.player.jumpCount++
            }
        }
        jumpRequested = false

        if (interactRequested) {
            interactRequested = false
            val nearby = pw.getNearbyNpc()
            if (nearby != null && !dialogueSystem.active) {
                pw.unlockCharacter(nearby)

                // Track NPC talked to
                overworld.player.talkedNpcs.add(nearby.id)
                checkAchievement("npc_talked:${nearby.id}")
                if (nearby.id == "dragon_watcher" && overworld.player.enteredCastles.isEmpty()) {
                    checkAchievement("talk_ember_first")
                }

                // Warden encounter — start combat
                if (nearby.isWarden && !pw.wardenDefeated) {
                    startCombat(nearby)
                    return
                }

                // Quest offering for non-warden, non-dragon NPCs
                if (!nearby.isWarden && !nearby.isDragon) {
                    val qm = questManager
                    if (qm != null) {
                        val offered = qm.getOfferedQuestForNpc(nearby.id)
                        if (offered != null) {
                            // Player can accept
                            qm.acceptQuest(offered)
                            onQuestOffered?.invoke(offered)
                        } else if (qm.shouldOfferQuest(nearby)) {
                            qm.generateQuest(nearby, llmBridge, overworld.player) { quest ->
                                onQuestOffered?.invoke(quest)
                            }
                        } else {
                            val active = qm.getActiveQuestForNpc(nearby.id)
                            if (active != null && active.status == QuestStatus.COMPLETED) {
                                val leveled = qm.turnInQuest(active, overworld.player)
                                onQuestTurnedIn?.invoke(active, leveled)
                            }
                        }
                    }
                }

                dialogueSystem.startDialogue(nearby)
                onDialogueStart?.invoke(nearby)
            }
        }
    }

    private fun checkPortalTransition() {
        val portal = overworld.pendingPortal
        if (portal != null) {
            overworld.pendingPortal = null
        }
    }

    private fun checkExitTransition() {
        val pw = platformer ?: return
        if (pw.isExitReached()) {
            startTransition(GameMode.OVERWORLD)
            onExitReached?.invoke()
        }
    }

    private fun startTransition(target: GameMode) {
        transitioning = true
        transitionTarget = target
        transitionAlpha = 0f
    }

    private fun completeTransition() {
        when (transitionTarget) {
            GameMode.PLATFORMER -> {
                val portal = overworld.pendingPortal ?: OverworldWorld.PortalInfo("Dungeon", 1)
                val castle = if (pendingCastle != Castle.NONE) pendingCastle else portal.castle
                platformer = platformerGen.generate(portal.difficulty, currentPlayer = overworld.player, castle = castle)
                platformer?.camera?.width = width
                platformer?.camera?.height = height
                mode = GameMode.PLATFORMER

                // Track entered castles
                if (castle != Castle.NONE) {
                    overworld.player.enteredCastles.add(castle)
                    checkAchievement("castle_entered:${castle.name}")
                    if (overworld.player.enteredCastles.size >= 5) checkAchievement("all_castles")
                }
            }
            GameMode.OVERWORLD -> {
                val pw = platformer
                if (pw != null) {
                    overworld.player.health = pw.player.health
                    overworld.player.gold = pw.player.gold
                    overworld.player.level = pw.player.level
                    overworld.player.xp = pw.player.xp
                    overworld.player.maxHealth = pw.player.maxHealth

                    // Sync dragon progress
                    for (castle in pw.player.defeatedWardens) {
                        overworld.player.defeatedWardens.add(castle)
                    }
                    for (ability in pw.player.unlockedAbilities) {
                        overworld.player.unlockedAbilities.add(ability)
                    }
                    for (dragon in pw.player.freedDragons) {
                        overworld.player.freedDragons.add(dragon)
                    }

                    // If warden was defeated in this run, free the dragon
                    if (pw.wardenDefeated && pw.castle != Castle.NONE) {
                        pw.freeDragon()
                        overworld.player.unlockDragon(pw.castle)
                        val dragonName = NPC.dragonForCastle(pw.castle)?.name ?: "Dragon"
                        onDragonFreed?.invoke(dragonName)
                        PlayerSaveManager.savePlayer(context, overworld.player)
                        checkAchievement("dragon_freed:${pw.castle.name}")
                        if (overworld.player.freedDragons.size >= 5) checkAchievement("all_dragons")
                        if (overworld.player.unlockedAbilities.size >= 5) checkAchievement("all_abilities")
                        // Class-specific clear check
                        if (overworld.player.freedDragons.size >= 5) {
                            when (overworld.player.characterClass) {
                                CharacterClass.WARRIOR -> checkAchievement("warrior_clear")
                                CharacterClass.ARCHER -> checkAchievement("archer_clear")
                                CharacterClass.WIZARD -> checkAchievement("wizard_clear")
                            }
                        }
                    }
                }
                platformer = null
                overworld.player.vy = 0f
                overworld.player.vx = 0f
                PlayerSaveManager.saveOverworldPosition(context, overworld.player)
                pendingCastle = Castle.NONE
                mode = GameMode.OVERWORLD
            }
            GameMode.COMBAT -> {
                // Combat doesn't use transitions
            }
        }
        transitioning = false
        transitionAlpha = 1f
    }

    private fun drawGame(canvas: Canvas) {
        when (mode) {
            GameMode.OVERWORLD -> overworldRenderer.render(canvas, overworld)
            GameMode.PLATFORMER -> platformer?.let { platformerRenderer.render(canvas, it) }
            GameMode.COMBAT -> {
                // Draw the platformer as background
                platformer?.let { platformerRenderer.render(canvas, it) }
                // Combat overlay is drawn by GameActivity
            }
        }

        if (!dialogueSystem.active && mode != GameMode.COMBAT) {
            drawDpad(canvas)
            drawActionButton(canvas)
        }

        if (transitionAlpha > 0f) {
            transitionPaint.color = Color.argb((transitionAlpha * 255).toInt(), 0, 0, 0)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), transitionPaint)
        }
    }

    private fun drawDpad(canvas: Canvas) {
        val cx = dpadCenterX
        val cy = dpadCenterY
        val r = dpadRadius

        canvas.drawCircle(cx, cy, r, if (dpadState != 0) dpadActivePaint else dpadPaint)

        val arrowR = r * 0.6f
        val leftActive = dpadState and DPAD_LEFT != 0
        val rightActive = dpadState and DPAD_RIGHT != 0
        val upActive = dpadState and DPAD_UP != 0
        val downActive = dpadState and DPAD_DOWN != 0

        canvas.drawCircle(cx - arrowR, cy, r * 0.22f, if (leftActive) dpadActivePaint else dpadPaint)
        canvas.drawCircle(cx + arrowR, cy, r * 0.22f, if (rightActive) dpadActivePaint else dpadPaint)
        canvas.drawCircle(cx, cy - arrowR, r * 0.22f, if (upActive) dpadActivePaint else dpadPaint)
        if (mode == GameMode.OVERWORLD) {
            canvas.drawCircle(cx, cy + arrowR, r * 0.22f, if (downActive) dpadActivePaint else dpadPaint)
        }

        labelPaint.textSize = r * 0.35f
        canvas.drawText("\u25C0", cx - arrowR, cy + r * 0.08f, labelPaint)
        canvas.drawText("\u25B6", cx + arrowR, cy + r * 0.08f, labelPaint)
        canvas.drawText("\u25B2", cx, cy - arrowR + r * 0.08f, labelPaint)
        if (mode == GameMode.OVERWORLD) {
            canvas.drawText("\u25BC", cx, cy + arrowR + r * 0.08f, labelPaint)
        }
    }

    private fun drawActionButton(canvas: Canvas) {
        val paint = if (interactRequested) actionActivePaint else actionPaint
        canvas.drawCircle(actionCenterX, actionCenterY, actionRadius, paint)
        labelPaint.textSize = actionRadius * 0.45f
        val label = when {
            mode == GameMode.OVERWORLD && overworld.isOnPortal() -> "ENTER"
            mode == GameMode.OVERWORLD && overworld.getNearbyNpc() != null -> "TALK"
            mode == GameMode.PLATFORMER && platformer?.getNearbyNpc() != null -> "TALK"
            else -> "A"
        }
        canvas.drawText(label, actionCenterX, actionCenterY + actionRadius * 0.15f, labelPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (dialogueSystem.active || transitioning || mode == GameMode.COMBAT) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_DOWN -> {
                var newDpad = 0
                var newJump = false
                var newInteract = false

                for (i in 0 until event.pointerCount) {
                    val tx = event.getX(i)
                    val ty = event.getY(i)

                    val ddx = tx - dpadCenterX
                    val ddy = ty - dpadCenterY
                    if (ddx * ddx + ddy * ddy < dpadRadius * dpadRadius * 2f) {
                        if (ddx < -dpadRadius * 0.3f) newDpad = newDpad or DPAD_LEFT
                        if (ddx > dpadRadius * 0.3f) newDpad = newDpad or DPAD_RIGHT
                        if (ddy < -dpadRadius * 0.3f) {
                            newDpad = newDpad or DPAD_UP
                            if (mode == GameMode.PLATFORMER) newJump = true
                        }
                        if (ddy > dpadRadius * 0.3f && mode == GameMode.OVERWORLD) {
                            newDpad = newDpad or DPAD_DOWN
                        }
                    }

                    val adx = tx - actionCenterX
                    val ady = ty - actionCenterY
                    if (adx * adx + ady * ady < actionRadius * actionRadius * 2.5f) {
                        newInteract = true
                    }
                }

                dpadState = newDpad
                if (newJump) jumpRequested = true
                if (newInteract) interactRequested = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dpadState = 0
            }
        }
        return true
    }

    fun submitDialogueMessage(text: String) {
        val npc = dialogueSystem.currentNpc ?: return
        dialogueSystem.addPlayerMessage(text)
        llmBridge?.generateDialogue(npc, text) { response ->
            dialogueSystem.setNpcResponse(response)
        }
    }

    fun endDialogue() {
        val (npc, history) = dialogueSystem.endDialogue()
        onDialogueEndWithHistory?.invoke(npc, history)
        onDialogueEnd?.invoke()
    }

    // ==================== COMBAT ====================

    fun startCombat(npc: NPC) {
        val enemy = combatManager.createEnemy(npc, overworld.player.level)
        val state = combatManager.createCombatState(overworld.player, enemy)
        state.addLog("${enemy.name} appears!", false)
        activeCombat = state
        mode = GameMode.COMBAT
        onCombatStart?.invoke(state)
    }

    fun executeCombatAction(action: CombatAction) {
        val state = activeCombat ?: return
        if (!state.isPlayerTurn() || state.isBattleOver()) return

        val result = combatManager.executePlayerTurn(state, action)
        onCombatUpdate?.invoke(state)

        if (state.isBattleOver()) {
            endCombat(result, state)
        }
    }

    private fun endCombat(result: CombatResult, state: CombatState) {
        val player = overworld.player
        when (result) {
            CombatResult.VICTORY -> {
                val (leveled, msg) = combatManager.getVictoryRewards(state, player)
                state.addLog(msg, true)
                checkAchievement("first_combat_kill")
                if (state.turnsTaken <= 2) checkAchievement("speed_kill")
                if (state.damageTaken == 0 && state.enemy.isBoss) checkAchievement("no_damage_boss")
                if (player.level >= 5) checkAchievement("level_up:5")
                if (player.level >= 10) checkAchievement("level_up:10")
                if (player.level >= 20) checkAchievement("level_up:20")
                if (player.gold >= 500) checkAchievement("rich_500")
                if (state.enemy.hp <= 0 && state.playerHp < 5) checkAchievement("low_hp_survive:${state.playerHp}")

                // If warden, mark defeated
                if (state.enemy.isBoss) {
                    val pw = platformer
                    if (pw != null && !pw.wardenDefeated) {
                        pw.defeatWarden()
                        player.defeatedWardens.add(pw.castle)
                        onWardenDefeated?.invoke(state.enemy.name)
                        checkAchievement("warden_defeated:${state.enemy.castle.name}")
                        if (player.defeatedWardens.size >= 5) checkAchievement("all_wardens")
                    }
                }
            }
            CombatResult.DEFEAT -> {
                combatManager.applyDefeatPenalty(player)
            }
            CombatResult.FLED -> {
                // No penalty, return to platformer
            }
            CombatResult.ONGOING -> {}
        }
        onCombatEnd?.invoke(result, state)
        activeCombat = null
        mode = GameMode.PLATFORMER
    }

    // ==================== ACHIEVEMENTS ====================

    fun checkAchievement(event: String) {
        achievementManager?.check(event, overworld.player)
    }

    companion object {
        const val DPAD_LEFT = 1
        const val DPAD_RIGHT = 2
        const val DPAD_UP = 4
        const val DPAD_DOWN = 8
    }
}
