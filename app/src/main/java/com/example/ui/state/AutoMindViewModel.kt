package com.example.ui.state

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.JsSwarmRuntime
import com.example.engine.MultimodalExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets

class AutoMindViewModel(application: Application) : AndroidViewModel(application) {

    private val runtime = JsSwarmRuntime(application)
    private val _uiState = MutableStateFlow(AutoMindUiState())
    val uiState: StateFlow<AutoMindUiState> = _uiState.asStateFlow()

    init {
        initializeEngine()
    }

    private fun initializeEngine() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                runtime.ensureInitialized()
                val res = runtime.callBridge("window.AutoMindBridge.getDashboardSnapshot()")
                if (res.optBoolean("ok", false)) {
                    val snap = res.optJSONObject("data") ?: JSONObject()
                    _uiState.update {
                        SnapshotParser.applySnapshot(it, snap).copy(
                            isBusy = false,
                            statusBanner = "Pure-JS engine initialized locally (CPU-only, offline)"
                        )
                    }
                } else {
                    _uiState.update { it.copy(isBusy = false, errorMessage = res.optString("error")) }
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun clearNotices() {
        _uiState.update { it.copy(statusBanner = null, errorMessage = null) }
    }

    fun updateEngineSettings(
        bookModeEnabled: Boolean,
        autoDiscoverBehaviors: Boolean,
        behavioralAddressing: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val payload = JSONObject().apply {
                    put("bookModeEnabled", bookModeEnabled)
                    put("autoDiscoverBehaviors", autoDiscoverBehaviors)
                    put("behavioralAddressing", behavioralAddressing)
                }
                val quoted = JSONObject.quote(payload.toString())
                val res = runtime.callBridge("window.AutoMindBridge.updateSettings($quoted)")
                handleSnapshotResponse(res, "Updated Book & Behavioral Addressing settings")
                runtime.persistStateToDisk()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun ingestTextOrRuleset(title: String, content: String, modality: String, isRuleset: Boolean) {
        if (content.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val cleanTitle = title.ifBlank { if (isRuleset) "custom_ruleset" else "raw_input" }
                val bookMode = _uiState.value.engineSettings.bookModeEnabled
                if (bookMode && !isRuleset && modality == "text" && content.length > 6000) {
                    val payloads = withContext(Dispatchers.Default) {
                        MultimodalExtractor.splitTextIntoBookPayloads(
                            title = cleanTitle,
                            rawText = content,
                            sourceLocation = "direct_book_input"
                        )
                    }
                    val quoted = JSONObject.quote(JSONArray(payloads).toString())
                    val res = runtime.callBridge("window.AutoMindBridge.ingestBatch($quoted)")
                    handleSnapshotResponse(res, "Extracted ${payloads.size - 1} chapter/section(s) from '$cleanTitle'")
                } else {
                    val payload = JSONObject().apply {
                        put("title", cleanTitle)
                        put("modality", modality)
                        put("isRuleset", isRuleset)
                        put("content", content)
                        put("sourceLocation", "direct_input")
                    }
                    val quoted = JSONObject.quote(payload.toString())
                    val res = runtime.callBridge("window.AutoMindBridge.ingestPayload($quoted)")
                    handleSnapshotResponse(res, "14-stage cycle completed for '$cleanTitle'")
                }
                runtime.persistStateToDisk()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun ingestUri(uri: Uri, isRulesetHint: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val options = MultimodalExtractor.ExtractOptions(
                    bookModeEnabled = _uiState.value.engineSettings.bookModeEnabled
                )
                val payloads = withContext(Dispatchers.IO) {
                    MultimodalExtractor.extractFromUri(getApplication(), uri, isRulesetHint, options)
                }
                val arr = JSONArray(payloads)
                val quoted = JSONObject.quote(arr.toString())
                val res = runtime.callBridge("window.AutoMindBridge.ingestBatch($quoted)")
                handleSnapshotResponse(res, "Processed ${payloads.size} multimodal/book payload(s) through 14-stage cycle")
                runtime.persistStateToDisk()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun stepSwarm(iterations: Int = 6) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val res = runtime.callBridge("window.AutoMindBridge.stepSwarm($iterations)")
                handleSnapshotResponse(res, "Stepped 5D Swarm & Hexagram Mesh Automata ($iterations ticks)")
                runtime.persistStateToDisk()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun revisitUnresolved() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val res = runtime.callBridge("window.AutoMindBridge.revisitUnresolved()")
                val data = res.optJSONObject("data")
                val revisit = data?.optJSONObject("revisit")
                val revisited = revisit?.optInt("revisited", 0) ?: 0
                val newly = revisit?.optInt("newlyResolved", 0) ?: 0
                handleSnapshotResponse(res, "Revisited $revisited unresolved/partial items; resolved $newly")
                runtime.persistStateToDisk()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun searchUnified(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val quoted = JSONObject.quote(query)
                val res = runtime.callBridge("window.AutoMindBridge.queryUnified($quoted)")
                if (res.optBoolean("ok", false)) {
                    val data = res.optJSONObject("data") ?: JSONObject()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            searchResult = SnapshotParser.parseSearchResult(data)
                        )
                    }
                } else {
                    _uiState.update { it.copy(isBusy = false, errorMessage = res.optString("error")) }
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun runValidationExperiment() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val res = runtime.callBridge("window.AutoMindBridge.runValidationExperiment()")
                if (res.optBoolean("ok", false)) {
                    val data = res.optJSONObject("data") ?: JSONObject()
                    val parsed = SnapshotParser.parseValidationResult(data)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            validationResult = parsed,
                            statusBanner = if (parsed.passed) {
                                "Validation passed: rules ${parsed.beforeRules}->${parsed.afterRules}, HAL hits ${parsed.beforeHalHits}->${parsed.afterHalHits}"
                            } else {
                                "Validation completed with partial gains"
                            }
                        )
                    }
                } else {
                    _uiState.update { it.copy(isBusy = false, errorMessage = res.optString("error")) }
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun exportKnowledgeBaseToUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val res = runtime.callBridge("window.AutoMindBridge.exportKnowledgeBase()")
                if (res.optBoolean("ok", false)) {
                    val jsonStr = (res.optJSONObject("data") ?: JSONObject()).toString(2)
                    withContext(Dispatchers.IO) {
                        getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(jsonStr.toByteArray(StandardCharsets.UTF_8))
                        }
                    }
                    _uiState.update {
                        it.copy(isBusy = false, statusBanner = "Exported full Knowledge Base & lineage snapshot")
                    }
                } else {
                    _uiState.update { it.copy(isBusy = false, errorMessage = res.optString("error")) }
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun importKnowledgeBaseFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val rawJson = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes().toString(StandardCharsets.UTF_8)
                    } ?: ""
                }
                val quoted = JSONObject.quote(rawJson)
                val res = runtime.callBridge("window.AutoMindBridge.importKnowledgeBase($quoted)")
                handleSnapshotResponse(res, "Restored Knowledge Base snapshot; ready to resume incrementally")
                runtime.persistStateToDisk()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    fun resetKnowledgeBase() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val res = runtime.callBridge("window.AutoMindBridge.resetKnowledgeBase()")
                handleSnapshotResponse(res, "Knowledge Base reset to fresh state")
                runtime.persistStateToDisk()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    suspend fun exportKnowledgeBaseJson(): JSONObject? {
        return try {
            val res = runtime.callBridge("window.AutoMindBridge.exportKnowledgeBase()")
            if (res.optBoolean("ok", false)) res.optJSONObject("data") else null
        } catch (t: Throwable) {
            _uiState.update { it.copy(errorMessage = t.message ?: "Failed to export KB JSON") }
            null
        }
    }

    fun importKnowledgeBaseFromCloudMap(snapshotData: Map<String, Any?>, title: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                val jsonObj = com.example.firebase.FirestoreSyncRepository.firestoreMapToJsonObject(snapshotData)
                val quoted = JSONObject.quote(jsonObj.toString())
                val res = runtime.callBridge("window.AutoMindBridge.importKnowledgeBase($quoted)")
                handleSnapshotResponse(res, "Restored cloud snapshot '$title' into Pure-JS engine")
                runtime.persistStateToDisk()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, errorMessage = t.message) }
            }
        }
    }

    private fun handleSnapshotResponse(res: JSONObject, successMessage: String) {
        if (res.optBoolean("ok", false)) {
            val data = res.optJSONObject("data") ?: JSONObject()
            val snap = data.optJSONObject("snapshot") ?: data
            _uiState.update {
                SnapshotParser.applySnapshot(it, snap).copy(
                    isBusy = false,
                    statusBanner = successMessage
                )
            }
        } else {
            _uiState.update { it.copy(isBusy = false, errorMessage = res.optString("error", "Unknown JS error")) }
        }
    }
}
