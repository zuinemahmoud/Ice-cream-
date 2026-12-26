package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.example.data.network.ChatTurn
import java.io.BufferedReader
import java.io.FileReader
import java.util.concurrent.atomic.AtomicBoolean

data class MemorySnapshot(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val lowMemoryFlag: Boolean,
    val heapMaxMb: Long,
    val heapUsedMb: Long,
    val isLowRamDeviceProfile: Boolean
) {
    val usedRamRatio: Float
        get() = if (totalRamMb > 0) ((totalRamMb - availableRamMb).toFloat() / totalRamMb).coerceIn(0f, 1f) else 0f

    val heapRatio: Float
        get() = if (heapMaxMb > 0) (heapUsedMb.toFloat() / heapMaxMb).coerceIn(0f, 1f) else 0f

    val is500MbProfile: Boolean
        get() = totalRamMb in 1..650

    val headroomLabel: String
        get() = when {
            lowMemoryFlag || availableRamMb < 85 -> "Critique"
            availableRamMb < 160 -> "Très limitée"
            availableRamMb < 300 -> "Limitée (500 Mo)"
            else -> "Confortable"
        }
}

class AdaptiveMemoryManager(private val context: Context) {

    // Prevents concurrent generations to avoid RAM spikes on 500 MB tablets (API 14+ safe).
    private val generating = AtomicBoolean(false)

    fun tryAcquireGeneration(): Boolean = generating.compareAndSet(false, true)
    fun releaseGeneration() {
        generating.set(false)
    }

    fun snapshot(): MemorySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)

        val rt = Runtime.getRuntime()
        val heapMaxMb = rt.maxMemory() / (1024 * 1024)
        val heapUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val totalBytes = if (Build.VERSION.SDK_INT >= 16) {
            info.totalMem
        } else {
            readTotalMemBytesFromProc()
        }
        val totalRamMb = totalBytes / (1024 * 1024)
        val availRamMb = info.availMem / (1024 * 1024)

        return MemorySnapshot(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            lowMemoryFlag = info.lowMemory,
            heapMaxMb = heapMaxMb,
            heapUsedMb = heapUsedMb,
            isLowRamDeviceProfile = totalRamMb in 1..650
        )
    }

    private fun readTotalMemBytesFromProc(): Long {
        return try {
            BufferedReader(FileReader("/proc/meminfo")).use { reader ->
                val line = reader.readLine() ?: return 500L * 1024L * 1024L
                val kb = line.replace(Regex("[^0-9]"), "").toLongOrNull() ?: (500L * 1024L)
                kb * 1024L
            }
        } catch (_: Exception) {
            500L * 1024L * 1024L
        }
    }

    fun shouldPreClean(snapshot: MemorySnapshot): Boolean =
        snapshot.lowMemoryFlag || (snapshot.availableRamMb in 1..110)

    fun recommendedConversationPageLimit(lowMemoryMode: Boolean): Int =
        if (lowMemoryMode) 20 else 50

    fun recommendedMessageWindowLimit(lowMemoryMode: Boolean): Int =
        if (lowMemoryMode) 40 else 120

    fun trimContext(
        turns: List<ChatTurn>,
        maxTokens: Int,
        lowMemoryMode: Boolean,
        availableRamMb: Long = 256L
    ): List<ChatTurn> {
        val effectiveTokens = when {
            lowMemoryMode && availableRamMb in 1..119 -> maxTokens.coerceAtMost(320)
            lowMemoryMode -> maxTokens.coerceAtMost(512)
            else -> maxTokens.coerceAtLeast(256)
        }
        val maxTurns = when {
            lowMemoryMode && availableRamMb in 1..119 -> 4
            lowMemoryMode -> 6
            else -> 18
        }
        val charBudget = effectiveTokens * 4
        val result = ArrayDeque<ChatTurn>()
        var usedChars = 0

        for (i in turns.indices.reversed()) {
            if (result.size >= maxTurns) break
            val turn = turns[i]
            val cappedContent = if (turn.content.length > charBudget - 32 && charBudget > 64) {
                turn.content.take(charBudget - 33) + "…"
            } else {
                turn.content
            }
            val cost = cappedContent.length + 16
            if (result.isNotEmpty() && usedChars + cost > charBudget) break
            result.addFirst(ChatTurn(turn.role, cappedContent))
            usedChars += cost
        }
        return result.toList()
    }

    fun requestLightCleanup() {
        System.gc()
    }
}
