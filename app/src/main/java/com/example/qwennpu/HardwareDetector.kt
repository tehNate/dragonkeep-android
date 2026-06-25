package com.example.qwennpu

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File

class HardwareDetector(private val context: Context) {

    data class NnapiDevice(
        val name: String,
        val type: DeviceType
    )

    enum class DeviceType(val label: String) {
        CPU("CPU"),
        GPU("GPU"),
        NPU("NPU/APU"),
        DSP("DSP"),
        IP("IP"),
        OTHER("Unknown")
    }

    data class HardwareProfile(
        val totalRamMb: Long,
        val availRamMb: Long,
        val bigCores: Int,
        val littleCores: Int,
        val nnapiDevices: List<NnapiDevice>,
        val vulkanVersion: String,
        val cpuImpl: String,
        val cpuFeatures: List<String>
    )

    fun detect(): HardwareProfile {
        val mem = getMemoryInfo()
        val (big, little) = getCpuTopology()
        val nnapi = queryNNAPI()
        val vk = getVulkanVersion()
        val impl = getCpuImpl()
        val features = getCpuFeatures()

        Log.i("HardwareDetector",
            "RAM:${mem.first/1024/1024}MB/${mem.second/1024/1024}MB " +
            "CPU:$big+$little NNAPI:${nnapi.size} Vulkan:$vk")

        return HardwareProfile(
            totalRamMb = mem.second / (1024 * 1024),
            availRamMb = mem.first / (1024 * 1024),
            bigCores = big,
            littleCores = little,
            nnapiDevices = nnapi,
            vulkanVersion = vk,
            cpuImpl = impl,
            cpuFeatures = features
        )
    }

    fun recommendModel(profile: HardwareProfile = detect()): InferenceEngine.ModelSize {
        return if (profile.availRamMb >= 1800) {
            InferenceEngine.ModelSize.B2
        } else {
            InferenceEngine.ModelSize.B0_8
        }
    }

    private fun getMemoryInfo(): Pair<Long, Long> {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            Pair(mi.availMem, mi.totalMem)
        } catch (e: Exception) {
            Pair(1024L * 1024 * 1024, 2048L * 1024 * 1024)
        }
    }

    private fun getCpuTopology(): Pair<Int, Int> {
        var big = 0
        var little = 0
        try {
            val cpuDir = File("/sys/devices/system/cpu")
            val cpuDirs = cpuDir.listFiles { f -> f.name.matches(Regex("cpu\\d+")) } ?: emptyArray()
            for (cpu in cpuDirs) {
                val clusterFile = File(cpu, "topology/cluster_id")
                if (clusterFile.exists()) {
                    val id = clusterFile.readText().trim().toIntOrNull() ?: 0
                    if (id == 0) little++ else big++
                } else {
                    val maxFreq = File(cpu, "cpufreq/cpuinfo_max_freq")
                    if (maxFreq.exists()) {
                        val freq = maxFreq.readText().trim().toIntOrNull() ?: 0
                        if (freq > 2000000) big++ else little++
                    } else little++
                }
            }
            if (big + little == 0) {
                big = Runtime.getRuntime().availableProcessors()
            }
        } catch (e: Exception) {
            big = Runtime.getRuntime().availableProcessors()
        }
        return Pair(big, little)
    }

    private fun queryNNAPI(): List<NnapiDevice> {
        val devices = mutableListOf<NnapiDevice>()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return devices

        try {
            val nnClass = Class.forName("android.neuralnetworks.NeuralNetworks")
            val getDeviceCount = nnClass.getMethod("getDeviceCount")
            val count = getDeviceCount.invoke(null) as Int
            for (i in 0 until count) {
                try {
                    val getDevice = nnClass.getMethod("getDevice", Int::class.java)
                    val device = getDevice.invoke(null, i)
                    val dc = Class.forName("android.neuralnetworks.NeuralNetworks\$Device")
                    val getName = dc.getMethod("getName")
                    val getType = dc.getMethod("getType")
                    val name = getName.invoke(device) as String
                    val type = when (getType.invoke(device) as Int) {
                        1 -> DeviceType.CPU
                        2 -> DeviceType.GPU
                        3 -> DeviceType.NPU
                        4 -> DeviceType.DSP
                        5 -> DeviceType.IP
                        else -> DeviceType.OTHER
                    }
                    devices.add(NnapiDevice(name, type))
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
        return devices
    }

    private fun getVulkanVersion(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "none"
        val pm = context.packageManager
        return try {
            when {
                pm.hasSystemFeature("android.hardware.vulkan.version.1_3") -> "1.3"
                pm.hasSystemFeature("android.hardware.vulkan.version.1_2") -> "1.2"
                pm.hasSystemFeature("android.hardware.vulkan.version.1_1") -> "1.1"
                pm.hasSystemFeature("android.hardware.vulkan.level") -> "1.0"
                else -> "none"
            }
        } catch (_: Exception) { "unknown" }
    }

    private fun getCpuImpl(): String {
        return try {
            Build.HARDWARE
        } catch (_: Exception) { "unknown" }
    }

    private fun getCpuFeatures(): List<String> {
        val features = mutableListOf<String>()
        try {
            val lines = File("/proc/cpuinfo").readLines()
            for (line in lines) {
                if (line.startsWith("Features")) {
                    val feats = line.substringAfter(":").trim().split(" ")
                    for (f in feats) {
                        when (f) {
                            "neon" -> features.add("NEON")
                            "sve" -> features.add("SVE")
                            "sve2" -> features.add("SVE2")
                            "asimd" -> features.add("ASIMD")
                        }
                    }
                }
                if (line.startsWith("CPU part")) {
                    Log.d("HardwareDetector", "CPU part: ${line.substringAfter(":")}")
                }
            }
        } catch (_: Exception) {}
        return features
    }
}
