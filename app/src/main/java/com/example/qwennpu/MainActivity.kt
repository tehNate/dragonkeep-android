package com.example.qwennpu

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.qwennpu.game.CharacterClass
import com.example.qwennpu.game.PlayerSaveManager
import kotlinx.coroutines.*

class MainActivity : AppCompatActivity() {

    private lateinit var chatAdapter: ChatAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var inputEditText: EditText
    private lateinit var sendButton: ImageButton
    private lateinit var attachButton: ImageButton
    private lateinit var resetButton: ImageButton
    private lateinit var modelButton: Button
    private lateinit var playGameButton: Button
    private lateinit var charactersButton: Button
    private lateinit var statusText: TextView
    private lateinit var hwDetailText: TextView
    private lateinit var downloadPanel: LinearLayout
    private lateinit var downloadProgress: ProgressBar
    private lateinit var downloadLabel: TextView
    private lateinit var downloadButton: Button
    private lateinit var classSpinner: Spinner
    private lateinit var classDescText: TextView
    private lateinit var llmToggle: Switch

    private val messages = mutableListOf<ChatMessage>()
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var inferenceJob: Job? = null
    private var hwDetailVisible = false
    private var documentContext: String = ""

    private var currentModel = InferenceEngine.ModelSize.B0_8
    private val hwDetector by lazy { HardwareDetector(this) }
    private var hwProfile: HardwareDetector.HardwareProfile? = null

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                scope.launch { handleAttachedFile(uri) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recyclerView = findViewById(R.id.chatRecyclerView)
        inputEditText = findViewById(R.id.inputEditText)
        sendButton = findViewById(R.id.sendButton)
        attachButton = findViewById(R.id.attachButton)
        resetButton = findViewById(R.id.resetButton)
        modelButton = findViewById(R.id.modelButton)
        playGameButton = findViewById(R.id.playGameButton)
        charactersButton = findViewById(R.id.charactersButton)
        statusText = findViewById(R.id.statusText)
        hwDetailText = findViewById(R.id.hwDetailText)
        downloadPanel = findViewById(R.id.downloadPanel)
        downloadProgress = findViewById(R.id.downloadProgress)
        downloadLabel = findViewById(R.id.downloadLabel)
        downloadButton = findViewById(R.id.downloadButton)
        classSpinner = findViewById(R.id.classSpinner)
        classDescText = findViewById(R.id.classDescText)
        llmToggle = findViewById(R.id.llmToggle)

        setupClassSpinner()
        setupLlmToggle()

        chatAdapter = ChatAdapter(messages)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = chatAdapter

        sendButton.setOnClickListener { sendMessage() }
        attachButton.setOnClickListener { openFilePicker() }
        resetButton.setOnClickListener { resetChat() }
        modelButton.setOnClickListener { toggleModel() }
        playGameButton.setOnClickListener { startActivity(Intent(this, com.example.qwennpu.game.GameActivity::class.java)) }
        charactersButton.setOnClickListener { startActivity(Intent(this, com.example.qwennpu.game.CharacterSelectActivity::class.java)) }
        downloadButton.setOnClickListener { startDownload() }
        statusText.setOnClickListener { toggleHwDetail() }

        inputEditText.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                sendMessage()
                true
            } else false
        }

        startupSequence()
    }

    private fun setupClassSpinner() {
        val classes = CharacterClass.entries
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, classes.map { it.label })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        classSpinner.adapter = adapter

        val savedClass = PlayerSaveManager.getClass(this)
        classSpinner.setSelection(classes.indexOf(savedClass))
        classDescText.text = savedClass.description

        classSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = classes[position]
                classDescText.text = selected.description
                PlayerSaveManager.setClass(this@MainActivity, selected)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupLlmToggle() {
        llmToggle.setOnCheckedChangeListener { _, isChecked ->
            PlayerSaveManager.setLlmEnabled(this, isChecked)
            applyLlmState(isChecked)
            if (isChecked && !InferenceEngine.isInitialized()) {
                startupSequence()
            }
        }
    }

    private fun applyLlmState(enabled: Boolean) {
        if (enabled) {
            inputEditText.isEnabled = InferenceEngine.isInitialized()
            sendButton.isEnabled = InferenceEngine.isInitialized()
            attachButton.isEnabled = true
            modelButton.visibility = View.VISIBLE
        } else {
            inputEditText.isEnabled = false
            inputEditText.hint = "LLM disabled"
            sendButton.isEnabled = false
            attachButton.isEnabled = false
            modelButton.visibility = View.GONE
            downloadPanel.visibility = View.GONE
        }
    }

    private fun startupSequence() {
        val llmEnabled = PlayerSaveManager.isLlmEnabled(this)
        llmToggle.isChecked = llmEnabled
        applyLlmState(llmEnabled)

        if (!llmEnabled) {
            statusText.text = "LLM disabled — game works without AI"
            return
        }

        scope.launch {
            statusText.text = "Detecting hardware..."
            hwProfile = withContext(Dispatchers.IO) { hwDetector.detect() }
            updateHwDetail()

            val recommended = hwDetector.recommendModel(hwProfile!!)
            currentModel = recommended
            modelButton.text = currentModel.param

            statusText.text = hwStatusLine()

            val downloaded = InferenceEngine.isModelDownloaded(this@MainActivity, currentModel)
            if (downloaded) {
                initModel(currentModel)
            } else {
                downloadPanel.visibility = View.VISIBLE
                downloadLabel.text = "Need ${currentModel.description}"
                statusText.text = "Download ${currentModel.param} or tap to swap"
            }
        }
    }

    private fun hwStatusLine(): String {
        val p = hwProfile ?: return "Detecting..."
        val nnapi = p.nnapiDevices.firstOrNull { it.type == HardwareDetector.DeviceType.NPU }
        val npu = nnapi?.name ?: "NNAPI:${p.nnapiDevices.size}"
        val vk = if (p.vulkanVersion != "none") "VK${p.vulkanVersion}" else ""
        return "$npu ${p.bigCores}+${p.littleCores}C $vk"
    }

    private fun toggleHwDetail() {
        hwDetailVisible = !hwDetailVisible
        updateHwDetail()
    }

    private fun updateHwDetail() {
        val p = hwProfile ?: return
        hwDetailText.visibility = if (hwDetailVisible) View.VISIBLE else View.GONE
        if (hwDetailVisible) {
            val npuDevs = p.nnapiDevices.joinToString("\n  ") { "  ${it.name} (${it.type.label})" }
            hwDetailText.text = """
CPU: ${p.cpuImpl} (${p.bigCores}p+${p.littleCores}e)
Features: ${p.cpuFeatures.joinToString(", ").ifEmpty { "NEON" }}
RAM: ${p.totalRamMb}MB total / ${p.availRamMb}MB free
NNAPI: ${if (npuDevs.isEmpty()) "none" else "\n$npuDevs"}
Vulkan: ${p.vulkanVersion}
GGML: ${InferenceEngine.detectBackends().substringAfter(":")}
Model: ${currentModel.description}
Backend: ${InferenceEngine.getBackend()}
            """.trimIndent()
        }
    }

    private fun toggleModel() {
        currentModel = when (currentModel) {
            InferenceEngine.ModelSize.B0_8 -> InferenceEngine.ModelSize.B2
            InferenceEngine.ModelSize.B2 -> InferenceEngine.ModelSize.B0_8
        }
        modelButton.text = currentModel.param
        downloadPanel.visibility = View.VISIBLE
        downloadLabel.text = currentModel.description

        if (InferenceEngine.isModelDownloaded(this, currentModel)) {
            downloadPanel.visibility = View.GONE
            initModel(currentModel)
        } else {
            statusText.text = "Download ${currentModel.param}"
        }
    }

    private fun startDownload() {
        scope.launch {
            downloadButton.isEnabled = false
            downloadProgress.visibility = View.VISIBLE
            downloadProgress.progress = 0
            downloadLabel.text = "Downloading ${currentModel.param}..."

            val ok = InferenceEngine.downloadModel(this@MainActivity, currentModel) { pct ->
                scope.launch {
                    downloadProgress.progress = (pct * 100).toInt()
                    downloadLabel.text = "Downloading ${(pct * 100).toInt()}%"
                }
            }

            downloadButton.isEnabled = true
            if (ok) {
                downloadLabel.text = "${currentModel.param} ready"
                downloadProgress.visibility = View.GONE
                delay(300)
                downloadPanel.visibility = View.GONE
                initModel(currentModel)
            } else {
                downloadLabel.text = "Download failed — check WiFi"
                downloadProgress.visibility = View.GONE
            }
        }
    }

    private fun initModel(model: InferenceEngine.ModelSize) {
        scope.launch(Dispatchers.IO) {
            val ok = InferenceEngine.initialize(this@MainActivity, model)
            withContext(Dispatchers.Main) {
                if (ok) {
                    statusText.text = "${hwStatusLine()} | ${model.param}"
                    updateHwDetail()
                    inputEditText.isEnabled = true
                    sendButton.isEnabled = true
                } else {
                    statusText.text = "Init failed"
                }
            }
        }
    }

    private fun sendMessage() {
        if (!PlayerSaveManager.isLlmEnabled(this)) {
            Toast.makeText(this, "LLM is disabled. Enable it in the AI toggle.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!InferenceEngine.isInitialized()) {
            Toast.makeText(this, "Model not loaded", Toast.LENGTH_SHORT).show()
            return
        }
        val text = inputEditText.text.toString().trim()
        if (text.isEmpty()) return

        inputEditText.text.clear()
        messages.add(ChatMessage(text, true))
        chatAdapter.notifyItemInserted(messages.size - 1)
        recyclerView.smoothScrollToPosition(messages.size - 1)

        sendButton.isEnabled = false
        statusText.text = "Generating..."

        inferenceJob = scope.launch(Dispatchers.IO) {
            val result = InferenceEngine.generate(buildChatMLPrompt(text))
            withContext(Dispatchers.Main) {
                if (result.startsWith("Error") || result.startsWith("Engine not")) {
                    messages.add(ChatMessage("Error: $result", false, true))
                } else {
                    messages.add(ChatMessage(result.trim(), false, true))
                }
                chatAdapter.notifyItemInserted(messages.size - 1)
                recyclerView.smoothScrollToPosition(messages.size - 1)
                statusText.text = "${hwStatusLine()} | ${currentModel.param}"
                sendButton.isEnabled = true
            }
        }
    }

    private fun buildChatMLPrompt(userInput: String): String {
        val sb = StringBuilder()
        sb.append("<|im_start|>system\nYou are Qwen3.5, a helpful AI assistant running on a mobile device. Answer concisely.<|im_end|>\n")
        if (documentContext.isNotEmpty()) {
            sb.append("<|im_start|>system\nReferenced document content for the user's questions:\n$documentContext<|im_end|>\n")
        }
        for (msg in messages) {
            if (msg.isUser) {
                sb.append("<|im_start|>user\n${msg.text}<|im_end|>\n")
            } else {
                sb.append("<|im_start|>assistant\n${msg.text}<|im_end|>\n")
            }
        }
        sb.append("<|im_start|>user\n${userInput}<|im_end|>\n")
        sb.append("<|im_start|>assistant\n")
        return sb.toString()
    }

    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "text/plain",
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/msword"
            ))
        }
        filePickerLauncher.launch(intent)
    }

    private suspend fun handleAttachedFile(uri: Uri) {
        val mimeType = contentResolver.getType(uri) ?: "application/octet-stream"
        val fileName = DocumentParser.getFileName(this, uri)

        statusText.text = "Reading $fileName..."
        val text = withContext(Dispatchers.IO) {
            DocumentParser.extractText(this@MainActivity, uri, mimeType)
        }

        if (text.startsWith("Error") || text.startsWith("Unsupported") || text.startsWith("Legacy")) {
            Toast.makeText(this, text, Toast.LENGTH_LONG).show()
            statusText.text = hwStatusLine()
            return
        }

        documentContext = if (documentContext.isEmpty()) text else "$documentContext\n\n---\n\n$text"
        val charCount = text.length
        messages.add(ChatMessage("📄 $fileName loaded ($charCount chars)", true))
        chatAdapter.notifyItemInserted(messages.size - 1)
        recyclerView.smoothScrollToPosition(messages.size - 1)

        statusText.text = "${hwStatusLine()} | ${currentModel.param}"
        Toast.makeText(this, "$fileName loaded ($charCount chars)", Toast.LENGTH_SHORT).show()
    }

    private fun resetChat() {
        inferenceJob?.cancel()
        messages.clear()
        documentContext = ""
        chatAdapter.notifyDataSetChanged()
        statusText.text = "Chat reset"
        sendButton.isEnabled = true
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        InferenceEngine.release()
    }
}
