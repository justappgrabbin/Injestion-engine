package com.example.ui.state

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ByoModelConfig
import com.example.ai.LlmProviderMode
import com.example.ai.OptionalLlmClient
import com.example.ai.OptionalLlmPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LlmUiState {
    data object Idle : LlmUiState
    data object Loading : LlmUiState
    data class Streaming(val text: String, val isRulesetDraft: Boolean) : LlmUiState
    data class Success(val text: String, val isRulesetDraft: Boolean) : LlmUiState
    data class Error(val message: String) : LlmUiState
}

class OptionalLlmViewModel @JvmOverloads constructor(
    application: Application,
    private val prefs: OptionalLlmPreferences = OptionalLlmPreferences(application),
    private val client: OptionalLlmClient = OptionalLlmClient()
) : AndroidViewModel(application) {

    private val _mode = MutableStateFlow(prefs.loadMode())
    val mode: StateFlow<LlmProviderMode> = _mode.asStateFlow()

    private val _byoConfig = MutableStateFlow(prefs.loadByoConfig())
    val byoConfig: StateFlow<ByoModelConfig> = _byoConfig.asStateFlow()

    private val _uiState = MutableStateFlow<LlmUiState>(LlmUiState.Idle)
    val uiState: StateFlow<LlmUiState> = _uiState.asStateFlow()

    fun setMode(newMode: LlmProviderMode) {
        _mode.value = newMode
        prefs.saveMode(newMode)
        if (newMode == LlmProviderMode.OFF) {
            _uiState.value = LlmUiState.Idle
        }
    }

    fun updateByoConfig(config: ByoModelConfig) {
        _byoConfig.value = config
        prefs.saveByoConfig(config)
    }

    fun clearOutput() {
        _uiState.value = LlmUiState.Idle
    }

    fun synthesizeWithContext(
        userPrompt: String,
        kbState: AutoMindUiState,
        draftRuleset: Boolean
    ) {
        val activeMode = _mode.value
        if (activeMode == LlmProviderMode.OFF) {
            _uiState.value = LlmUiState.Error(
                "Language model is set to Off. Select Gemini (Firebase AI) or Bring Your Own LLM above to run optional synthesis."
            )
            return
        }
        val cleanPrompt = userPrompt.trim()
        if (cleanPrompt.isEmpty()) {
            _uiState.value = LlmUiState.Error("Enter a question or domain specification first.")
            return
        }

        val fullPrompt = buildContextualPrompt(cleanPrompt, kbState, draftRuleset)

        viewModelScope.launch {
            _uiState.value = LlmUiState.Loading
            try {
                val result = when (activeMode) {
                    LlmProviderMode.OFF -> throw IllegalStateException("LLM disabled.")
                    LlmProviderMode.FIREBASE_GEMINI -> client.streamWithFirebaseGemini(fullPrompt) { partial ->
                        _uiState.value = LlmUiState.Streaming(partial, draftRuleset)
                    }
                    LlmProviderMode.BYO_MODEL -> client.generateWithByoModel(_byoConfig.value, fullPrompt) { partial ->
                        _uiState.value = LlmUiState.Streaming(partial, draftRuleset)
                    }
                }
                _uiState.value = LlmUiState.Success(result, draftRuleset)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Optional LLM request timed out", e)
                _uiState.value = LlmUiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Optional LLM request failed", e)
                _uiState.value = LlmUiState.Error(e.localizedMessage ?: "LLM request failed.")
            }
        }
    }

    private fun buildContextualPrompt(
        userPrompt: String,
        kbState: AutoMindUiState,
        draftRuleset: Boolean
    ): String {
        val topRules = kbState.rulesList.take(8).joinToString("\n") {
            "- [${it.epistemicStatus}] ${it.name}: ${it.sourceText.take(140)}"
        }.ifEmpty { "(none yet)" }

        val topFormations = kbState.swarmFormations.take(5).joinToString("\n") {
            "- ${it.name} (coherence ${(it.coherence * 100).toInt()}%): ${it.memberLabels.joinToString(", ")}"
        }.ifEmpty { "(none yet)" }

        val topAddresses = kbState.addressesList.take(6).joinToString("\n") {
            "- ${it.label} [${it.addressCode}] (${it.status})"
        }.ifEmpty { "(none yet)" }

        val taskDirective = if (draftRuleset) {
            "Task: Draft 3 to 6 concise, testable ruleset lines using syntax like " +
                "`RULE <name>: WHEN <condition> -> <effect>` and `CONSTRAINT <name>: <law>` " +
                "so AutoMind's Pure-JS RulesetEngine can compile and execute them directly. " +
                "Output plain ruleset text without markdown code fences."
        } else {
            "Task: Provide a concise, grounded analytical synthesis connecting the current Pure-JS " +
                "Knowledge Base structures with the user's question."
        }

        return """
            |Current AutoMind Pure-JS Knowledge Base Snapshot:
            |Cycles=${kbState.cycleCounter}, Rules=${kbState.stats.rulesTotal}, Automata=${kbState.stats.automataCount}, Capabilities=${kbState.stats.executableCapsCount}/${kbState.stats.knownOpsCount}, HAL=${kbState.stats.halVocab} terms, Formations=${kbState.stats.swarmFormations}
            |
            |Top Rules:
            |$topRules
            |
            |Emerged Swarm Formations:
            |$topFormations
            |
            |5D Ontology Addresses:
            |$topAddresses
            |
            |$taskDirective
            |
            |User Input:
            |$userPrompt
        """.trimMargin()
    }

    private companion object {
        const val TAG = "OptionalLlmVM"
    }
}
