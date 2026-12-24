package com.example.engine

import android.app.ActivityManager
import android.content.Context
import com.example.data.network.ChatTurn
import kotlinx.coroutines.sync.Mutex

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

    val headroomLabel: String
        get() = when {
            lowMemoryFlag || availableRamMb < 180 -> "Critique"
            availableRamMb < 350 -> "Limitée"
            availableRamMb < 800 -> "Modérée"
            else -> "Confortable"
        }
}

class AdaptiveMemoryManager(private val context: Context) {

    // Prevents concurrent generations to avoid RAM spikes on 1 GB tablets.
    val generationMutex = Mutex()

    fun snapshot(): MemorySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)

        val rt = Runtime.getRuntime()
        val heapMaxMb = rt.maxMemory() / (1024 * 1024)
        val heapUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val totalRamMb = info.totalMem / (1024 * 1024)
        val availRamMb = info.availMem / (1024 * 1024)

        return MemorySnapshot(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            lowMemoryFlag = info.lowMemory,
            heapMaxMb = heapMaxMb,
            heapUsedMb = heapUsedMb,
            isLowRamDeviceProfile = totalRamMb in 1..1400
        )
    }

    /**
     * Truncates conversation turns to respect context token budget (~4 chars/token)
     * and tight RAM ceiling on 1 GB tablets.
     */
    fun trimContext(
        turns: List<ChatTurn>,
        maxTokens: Int,
        lowMemoryMode: Boolean
    ): List<ChatTurn> {
        val effectiveTokens = if (lowMemoryMode) maxTokens.coerceAtMost(1024) else maxTokens.coerceAtLeast(256)
        val charBudget = effectiveTokens * 4
        val result = ArrayDeque<ChatTurn>()
        var usedChars = 0
        for (i in turns.indices.reversed()) {
            val turn = turns[i]
            val cost = turn.content.length + 16
            if (result.isNotEmpty() && usedChars + cost > charBudget) break
            result.addFirst(turn)
            usedChars += cost
        }
        return result.toList()
    }

    fun requestLightCleanup() {
        System.gc()
    }
}
