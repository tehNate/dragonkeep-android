package com.example.qwennpu

import android.content.Context
import android.os.Build
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*

object InferenceEngine {
    private var initialized = false
    private var nativeContext: Long = 0
    private var currentBackend: String = "none"
    private var activeModel: ModelSize = ModelSize.B0_8

    enum class ModelSize(
        val param: String,
        val ggufFile: String,
        val url: String,
        val minRamMb: Long,
        val description: String
    ) {
        B0_8(
            "0.8B",
            "Qwen3.5-0.8B-Q4_K_M.gguf",
            "https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF/resolve/main/Qwen3.5-0.8B-Q4_K_M.gguf",
            1024,
            "Qwen3.5-0.8B (Q4_K_M, ~608MB)"
        ),
        B2(
            "2B",
            "Qwen3.5-2B-Q4_K_M.gguf",
            "https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf",
            2048,
            "Qwen3.5-2B (Q4_K_M, ~1.3GB)"
        )
    }

    init {
        try {
            System.loadLibrary("llama_npu")
            Log.i("InferenceEngine", "Native library loaded")
        } catch (e: UnsatisfiedLinkError) {
            Log.e("InferenceEngine", "Failed to load native library: ${e.message}")
        }
    }

    private external fun nativeInit(modelPath: String): Long
    private external fun nativeEvaluate(context: Long, prompt: String): String
    private external fun nativeTokenize(context: Long, text: String): IntArray
    private external fun nativeGetBackendInfo(context: Long): String
    private external fun nativeDetectBackends(): String
    private external fun nativeRelease(context: Long)

    fun detectBackends(): String = nativeDetectBackends()

    fun getModelDir(ctx: Context): File {
        val dir = File(ctx.filesDir, "models")
        dir.mkdirs()
        return dir
    }

    fun getModelFile(ctx: Context, model: ModelSize): File {
        return File(getModelDir(ctx), model.ggufFile)
    }

    fun isModelDownloaded(ctx: Context, model: ModelSize): Boolean {
        val f = getModelFile(ctx, model)
        return f.exists() && f.length() > 1_000_000
    }

    suspend fun downloadModel(
        ctx: Context,
        model: ModelSize,
        onProgress: (Float) -> Unit = {}
    ): Boolean {
        val file = getModelFile(ctx, model)
        if (isModelDownloaded(ctx, model)) return true

        file.parentFile?.mkdirs()
        val tempFile = File(file.absolutePath + ".tmp")

        return withContext(Dispatchers.IO) {
            try {
                val url = URL(model.url)
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 30000
                conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", "QwenNPU-Android/1.0")
                conn.connect()

                val contentLen = conn.contentLengthLong
                val input = conn.inputStream
                val output = FileOutputStream(tempFile)
                val buf = ByteArray(8192)
                var total = 0L
                var len: Int

                while (input.read(buf).also { len = it } != -1) {
                    output.write(buf, 0, len)
                    total += len
                    if (contentLen > 0) {
                        onProgress(total.toFloat() / contentLen)
                    }
                }
                output.close()
                input.close()
                conn.disconnect()

                tempFile.renameTo(file)
                Log.i("InferenceEngine", "Downloaded ${model.ggufFile}: ${file.length()} bytes")
                true
            } catch (e: Exception) {
                Log.e("InferenceEngine", "Download failed: ${e.message}")
                tempFile.delete()
                false
            }
        }
    }

    fun initialize(ctx: Context, model: ModelSize): Boolean {
        if (initialized && activeModel == model) return true

        val file = getModelFile(ctx, model)
        if (!file.exists()) {
            Log.e("InferenceEngine", "Model file not found: ${file.absolutePath}")
            return false
        }

        if (initialized) {
            nativeRelease(nativeContext)
            initialized = false
        }

        Log.i("InferenceEngine", "Loading model=${file.name} size=${file.length()}")

        nativeContext = nativeInit(file.absolutePath)
        if (nativeContext == 0L) {
            Log.e("InferenceEngine", "nativeInit returned null")
            return false
        }

        currentBackend = nativeGetBackendInfo(nativeContext)
        activeModel = model
        initialized = true
        Log.i("InferenceEngine", "Ready: $model backend=$currentBackend")
        return true
    }

    fun generate(prompt: String): String {
        if (!initialized) return "Engine not initialized"
        return nativeEvaluate(nativeContext, prompt)
    }

    fun release() {
        if (initialized) {
            nativeRelease(nativeContext)
            initialized = false
        }
    }

    fun isInitialized(): Boolean = initialized
    fun getBackend(): String = currentBackend
    fun getActiveModel(): ModelSize = activeModel
}
