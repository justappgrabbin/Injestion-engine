package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.state.AutoMindUiState
import com.example.ui.state.SnapshotParser
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches AutoMind`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AutoMind", appName)
    }

    @Test
    fun `snapshot parser hydrates pure js engine output`() {
        val mockJsSnapshot = JSONObject().apply {
            put("cycleCounter", 3)
            put("revisionCounter", 3)
            put("stats", JSONObject().apply {
                put("artifacts", 2)
                put("hal", JSONObject().apply { put("vocabularySize", 18); put("cooccurrenceEdges", 42) })
                put("spacetime", JSONObject().apply { put("nodeCount", 12); put("edgeCount", 19) })
                put("rules", JSONObject().apply {
                    put("total", 5)
                    put("byStatus", JSONObject().apply {
                        put("explicit", 3); put("empirical", 1); put("inferred", 1); put("hypothesis", 0)
                    })
                })
                put("automata", JSONObject().apply {
                    put("automataCount", 6); put("knownOperationsCount", 7); put("executableCapabilitiesCount", 6)
                })
                put("swarm", JSONObject().apply {
                    put("particleCount", 10); put("formationCount", 1); put("tickCount", 12)
                })
                put("ontology", JSONObject().apply {
                    put("resolved", 4); put("partial", 2); put("unresolved", 0)
                })
                put("reflection", JSONObject().apply { put("hypothesisCount", 2) })
            })
            put("swarmParticles", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "concept:lattice")
                    put("label", "lattice")
                    put("kind", "concept")
                    put("state", "crystallized")
                    put("position5D", JSONArray(listOf(0.5, 0.4, 0.7, 0.8, 0.6)))
                    put("resonance", 0.85)
                    put("energy", 1.2)
                })
            })
        }

        val state = SnapshotParser.applySnapshot(AutoMindUiState(), mockJsSnapshot)
        assertTrue(state.isEngineReady)
        assertEquals(3, state.cycleCounter)
        assertEquals(5, state.stats.rulesTotal)
        assertEquals(1, state.swarmParticles.size)
        assertEquals("crystallized", state.swarmParticles.first().state)
    }
}
