package com.example.qwennpu.game

data class DialogueMessage(
    val text: String,
    val isPlayer: Boolean,
    val isThinking: Boolean = false
)

class DialogueSystem {
    var active = false
    var currentNpc: NPC? = null
    val messages = mutableListOf<DialogueMessage>()
    var onStateChanged: (() -> Unit)? = null

    private val conversationPairs = mutableListOf<Pair<String, String>>()

    fun startDialogue(npc: NPC) {
        active = true
        currentNpc = npc
        messages.clear()
        conversationPairs.clear()
        messages.add(DialogueMessage(npc.greeting, false))
        onStateChanged?.invoke()
    }

    fun addPlayerMessage(text: String) {
        messages.add(DialogueMessage(text, true))
        messages.add(DialogueMessage("...", false, true))
        onStateChanged?.invoke()
    }

    fun setNpcResponse(text: String) {
        val idx = messages.indexOfLast { it.isThinking }
        if (idx >= 0) {
            messages[idx] = DialogueMessage(text, false)
            // Find the player message that prompted this response
            if (idx > 0) {
                val playerMsg = messages[idx - 1]
                if (playerMsg.isPlayer) {
                    conversationPairs.add(playerMsg.text to text)
                }
            }
        }
        onStateChanged?.invoke()
    }

    fun endDialogue(): Pair<NPC?, List<Pair<String, String>>> {
        val npc = currentNpc
        val history = conversationPairs.toList()
        active = false
        currentNpc = null
        messages.clear()
        conversationPairs.clear()
        onStateChanged?.invoke()
        return npc to history
    }

    fun isThinking(): Boolean = messages.any { it.isThinking }
}
