package com.example

import com.example.ui.state.AutoMindUiState
import com.example.ui.state.EngineStatsUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun cycleStages_matchCanonical14StagePipeline() {
        val state = AutoMindUiState()
        assertEquals(14, state.cycleStages.size)
        assertEquals("Ingest", state.cycleStages.first())
        assertEquals("Apply", state.cycleStages.last())
    }

    @Test
    fun statsModel_tracksDistinctionBetweenKnownAndExecutableCapabilities() {
        val stats = EngineStatsUi(knownOpsCount = 9, executableCapsCount = 6)
        assertTrue(stats.knownOpsCount >= stats.executableCapsCount)
    }
}
