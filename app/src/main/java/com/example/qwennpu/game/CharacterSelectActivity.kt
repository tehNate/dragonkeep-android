package com.example.qwennpu.game

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.qwennpu.InferenceEngine
import com.example.qwennpu.R
import kotlinx.coroutines.*

class CharacterSelectActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var unlockCount: TextView
    private lateinit var chatOverlay: LinearLayout
    private lateinit var chatNpcName: TextView
    private lateinit var chatText: TextView
    private lateinit var chatScroll: ScrollView
    private lateinit var chatInput: EditText

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var llmBridge: LlmGameBridge? = null
    private var activeNpc: NPC? = null
    private val chatMessages = mutableListOf<Pair<String, String>>()
    private val conversationPairs = mutableListOf<Pair<String, String>>()

    private val allNpcs = NPC.allNpcs()
    private val unlockedIds = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_character_select)

        recyclerView = findViewById(R.id.characterGrid)
        unlockCount = findViewById(R.id.unlockCount)
        chatOverlay = findViewById(R.id.chatOverlay)
        chatNpcName = findViewById(R.id.chatNpcName)
        chatText = findViewById(R.id.chatText)
        chatScroll = findViewById(R.id.chatScroll)
        chatInput = findViewById(R.id.chatInput)

        llmBridge = LlmGameBridge(this)
        if (PlayerSaveManager.isLlmEnabled(this) && !InferenceEngine.isInitialized()) {
            llmBridge?.initialize { }
        }

        loadUnlocked()

        recyclerView.layoutManager = GridLayoutManager(this, 4)
        recyclerView.adapter = CharacterAdapter()

        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
        findViewById<Button>(R.id.chatSendButton).setOnClickListener { sendChat() }
        findViewById<Button>(R.id.chatCloseButton).setOnClickListener { closeChat() }

        chatInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                sendChat()
                true
            } else false
        }

        updateCount()
    }

    private fun loadUnlocked() {
        val prefs = getSharedPreferences("game_prefs", Context.MODE_PRIVATE)
        val json = prefs.getString("unlocked_chars", "[]") ?: "[]"
        val arr = org.json.JSONArray(json)
        for (i in 0 until arr.length()) unlockedIds.add(arr.getString(i))
    }

    private fun updateCount() {
        unlockCount.text = "${unlockedIds.size}/${allNpcs.size} unlocked"
    }

    private fun openChat(npc: NPC) {
        activeNpc = npc
        chatMessages.clear()
        conversationPairs.clear()
        chatOverlay.visibility = View.VISIBLE
        chatNpcName.text = npc.name
        chatMessages.add("NPC" to npc.greeting)
        updateChatText()

        val llmEnabled = PlayerSaveManager.isLlmEnabled(this)
        chatInput.visibility = if (llmEnabled) View.VISIBLE else View.GONE
        val sendBtn = findViewById<Button>(R.id.chatSendButton)
        sendBtn.visibility = if (llmEnabled) View.VISIBLE else View.GONE
    }

    private fun closeChat() {
        val npc = activeNpc
        if (npc != null && conversationPairs.isNotEmpty()) {
            CharacterMemoryManager.summarizeAndSave(this, npc.id, conversationPairs.toList())
        }
        chatOverlay.visibility = View.GONE
        activeNpc = null
        chatMessages.clear()
        conversationPairs.clear()
        chatInput.text.clear()
    }

    private fun sendChat() {
        if (!PlayerSaveManager.isLlmEnabled(this)) {
            Toast.makeText(this, "LLM is disabled", Toast.LENGTH_SHORT).show()
            return
        }
        val text = chatInput.text.toString().trim()
        val npc = activeNpc ?: return
        if (text.isEmpty()) return
        chatInput.text.clear()

        chatMessages.add("You" to text)
        updateChatText()

        llmBridge?.generateDialogue(npc, text) { response ->
            chatMessages.add(npc.name to response)
            conversationPairs.add(text to response)
            updateChatText()
        }
    }

    private fun updateChatText() {
        val sb = StringBuilder()
        for ((speaker, msg) in chatMessages) {
            sb.appendLine("$speaker: $msg")
            sb.appendLine()
        }
        chatText.text = sb.toString().trim()
        chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
    }

    override fun onBackPressed() {
        if (chatOverlay.visibility == View.VISIBLE) {
            closeChat()
        } else {
            super.onBackPressed()
        }
    }

    private inner class CharacterAdapter : RecyclerView.Adapter<CharacterAdapter.VH>() {

        private val npcColors = mapOf(
            "merchant" to Color.rgb(255, 200, 50),
            "guard" to Color.rgb(200, 50, 50),
            "villager" to Color.rgb(50, 200, 100),
            "mysterious" to Color.rgb(150, 50, 200),
            "blacksmith" to Color.rgb(200, 130, 50),
            "fairy" to Color.rgb(100, 220, 255),
            "dragon" to Color.rgb(255, 100, 30),
            "witch" to Color.rgb(130, 30, 160),
            "warden" to Color.rgb(180, 30, 30)
        )

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val portrait: View = view.findViewById(R.id.portraitSquare)
            val lockIcon: ImageView = view.findViewById(R.id.lockIcon)
            val charName: TextView = view.findViewById(R.id.charName)
            val charType: TextView = view.findViewById(R.id.charType)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_character, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val npc = allNpcs[position]
            val unlocked = unlockedIds.contains(npc.id)

            holder.charName.text = if (unlocked) npc.name else "???"
            holder.charType.text = when {
                unlocked -> when {
                    npc.isDragon -> "Dragon Companion"
                    npc.isWarden -> "Corrupted Warden"
                    else -> npc.type
                }
                npc.isDragon -> "Locked — defeat ${npc.castle.displayName}"
                npc.isWarden -> "Locked — clear ${npc.castle.displayName}"
                else -> "Not yet met"
            }

            val bg = GradientDrawable()
            bg.cornerRadius = 8f
            if (unlocked) {
                bg.setColor(npcColors[npc.type] ?: Color.GRAY)
                holder.lockIcon.visibility = View.GONE
                holder.charName.alpha = 1f
                holder.charType.alpha = 1f
            } else {
                bg.setColor(Color.rgb(50, 50, 50))
                holder.lockIcon.visibility = View.VISIBLE
                holder.charName.alpha = 0.5f
                holder.charType.alpha = 0.5f
            }
            holder.portrait.background = bg

            holder.itemView.setOnClickListener {
                if (unlocked) {
                    openChat(npc)
                } else {
                    Toast.makeText(this@CharacterSelectActivity,
                        "Find ${npc.name} in the game first!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        override fun getItemCount() = allNpcs.size
    }
}
