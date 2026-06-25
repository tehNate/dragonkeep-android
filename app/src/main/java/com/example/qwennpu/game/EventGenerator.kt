package com.example.qwennpu.game

class EventGenerator(
    private val llmBridge: LlmGameBridge,
    private val world: OverworldWorld,
    private val questManager: QuestManager? = null
) {
    private var lastEventTime = 0L
    private val eventIntervalMs = 45000L
    var currentEvent: GameEvent? = null
    var onEvent: ((GameEvent) -> Unit)? = null

    fun update(currentTimeMs: Long) {
        if (currentTimeMs - lastEventTime < eventIntervalMs) return
        lastEventTime = currentTimeMs

        if (!llmBridge.isLlmEnabled()) {
            val event = fallbackEvent()
            currentEvent = event
            applyEffect(event)
            questManager?.checkEventProgress(event)
            onEvent?.invoke(event)
            return
        }

        if (!llmBridge.isReady()) return
        llmBridge.generateEvent(world.npcs, world.player.level, world.player.dragonsFreedCount()) { event ->
            currentEvent = event
            applyEffect(event)
            questManager?.checkEventProgress(event)
            onEvent?.invoke(event)
        }
    }

    private fun applyEffect(event: GameEvent) {
        val effect = event.effect
        when {
            effect.contains("gold") -> {
                val amount = effect.filter { it.isDigit() }.toIntOrNull() ?: 5
                world.player.gold += amount
            }
            effect.contains("heal") -> {
                val amount = effect.filter { it.isDigit() }.toIntOrNull() ?: 10
                world.player.health = (world.player.health + amount).coerceAtMost(world.player.maxHealth)
            }
            effect.contains("damage") -> {
                val amount = effect.filter { it.isDigit() }.toIntOrNull() ?: 5
                world.player.health = (world.player.health - amount).coerceAtLeast(0)
            }
        }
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
}
