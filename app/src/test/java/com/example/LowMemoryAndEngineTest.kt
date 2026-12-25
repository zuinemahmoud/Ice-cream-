package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.network.ChatTurn
import com.example.engine.AdaptiveMemoryManager
import com.example.engine.LocalAiEngine
import com.example.engine.MemorySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LowMemoryAndEngineTest {

    @Test
    fun `trimContext enforces 500 MB token and turn caps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val memoryManager = AdaptiveMemoryManager(context)
        val longHistory = (1..12).map { idx ->
            ChatTurn("user", "Message $idx " + "a".repeat(450))
        }

        val trimmed = memoryManager.trimContext(
            turns = longHistory,
            maxTokens = 4096,
            lowMemoryMode = true,
            availableRamMb = 140L
        )

        assertTrue("Expected at most 6 turns in low-memory mode", trimmed.size <= 6)
        val totalChars = trimmed.sumOf { it.content.length }
        assertTrue("Expected char budget <= 2048 for 512 tokens, got $totalChars", totalChars <= 2048)
    }

    @Test
    fun `trimContext shrinks further when available RAM is under 120 MB`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val memoryManager = AdaptiveMemoryManager(context)
        val turns = (1..8).map { idx -> ChatTurn("user", "Ligne $idx " + "b".repeat(300)) }

        val criticalTrimmed = memoryManager.trimContext(
            turns = turns,
            maxTokens = 2048,
            lowMemoryMode = true,
            availableRamMb = 95L
        )

        assertTrue("Expected <= 4 turns under 120 MB free RAM", criticalTrimmed.size <= 4)
        assertTrue(criticalTrimmed.sumOf { it.content.length } <= 1280)
    }

    @Test
    fun `memory snapshot classifies 500 MB profile accurately`() {
        val snap = MemorySnapshot(
            totalRamMb = 500L,
            availableRamMb = 135L,
            lowMemoryFlag = false,
            heapMaxMb = 96L,
            heapUsedMb = 32L,
            isLowRamDeviceProfile = true
        )
        assertTrue(snap.is500MbProfile)
        assertEquals("Très limitée", snap.headroomLabel)
    }

    @Test
    fun `local engine marks heavy models incompatible on 500 MB RAM`() {
        val local = LocalAiEngine()
        val heavyModels = local.microLlmCatalog.filter { it.paramsMillions >= 100 }
        assertTrue(heavyModels.isNotEmpty())
        assertTrue(heavyModels.none { it.tegra2Compatible })
        assertTrue(local.microLlmCatalog.any { it.id == "ice-local-utilities" && it.tegra2Compatible })
        assertFalse(local.offlineTranslateLookup("bonjour", "Arabe").contains("Aucune entrée"))
    }
}
