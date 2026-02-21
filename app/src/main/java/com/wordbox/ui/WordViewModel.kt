package com.wordbox.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wordbox.ai.GroqAppSettings
import com.wordbox.ai.GroqCredentialStore
import com.wordbox.ai.GroqCredentials
import com.wordbox.ai.LanguagePreferences
import com.wordbox.ai.ReviewSentence
import com.wordbox.ai.ReviewSentenceGenerator
import com.wordbox.data.WordBackupManager
import com.wordbox.data.WordEntity
import com.wordbox.data.WordRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AiSentenceUiState(
    val isLoading: Boolean = false,
    val items: List<ReviewSentence> = emptyList(),
    val errorMessage: String? = null,
    val generatedAtEpochMillis: Long? = null
)

data class BackupUiState(
    val isBusy: Boolean = false,
    val statusMessage: String? = null
)

data class GroqSettingsUiState(
    val apiKey: String = "",
    val baseUrl: String = "",
    val model: String = "",
    val homeLanguage: String = "English",
    val targetLanguage: String = "English",
    val statusMessage: String? = null,
    val isApiEditorVisible: Boolean = false
) {
    val hasApiKey: Boolean
        get() = apiKey.isNotBlank()

    val maskedApiKey: String
        get() = if (apiKey.length <= 8) "********" else "${apiKey.take(4)}...${apiKey.takeLast(4)}"
}

class WordViewModel(
    private val repository: WordRepository,
    private val reviewSentenceGenerator: ReviewSentenceGenerator,
    private val credentialStore: GroqCredentialStore,
    private val backupManager: WordBackupManager
) : ViewModel() {
    val allWords = repository
        .observeAllWords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dueWords = repository
        .observeDueWords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _aiSentenceState = MutableStateFlow(AiSentenceUiState())
    val aiSentenceState: StateFlow<AiSentenceUiState> = _aiSentenceState

    private val _groqSettingsState = MutableStateFlow(credentialStore.load().toUiState())
    val groqSettingsState: StateFlow<GroqSettingsUiState> = _groqSettingsState

    private val _backupUiState = MutableStateFlow(BackupUiState())
    val backupUiState: StateFlow<BackupUiState> = _backupUiState

    fun addWord(text: String) {
        viewModelScope.launch {
            repository.addWord(text)
        }
    }

    fun markReviewed(word: WordEntity) {
        viewModelScope.launch {
            repository.markReviewed(word)
        }
    }

    fun showGroqApiEditor() {
        _groqSettingsState.value = _groqSettingsState.value.copy(
            isApiEditorVisible = true,
            statusMessage = null
        )
    }

    fun hideGroqApiEditor() {
        _groqSettingsState.value = _groqSettingsState.value.copy(
            isApiEditorVisible = false
        )
    }

    fun updateGroqApiKey(value: String) {
        _groqSettingsState.value = _groqSettingsState.value.copy(
            apiKey = value,
            statusMessage = null
        )
    }

    fun updateGroqBaseUrl(value: String) {
        _groqSettingsState.value = _groqSettingsState.value.copy(
            baseUrl = value,
            statusMessage = null
        )
    }

    fun updateGroqModel(value: String) {
        _groqSettingsState.value = _groqSettingsState.value.copy(
            model = value,
            statusMessage = null
        )
    }

    fun updateHomeLanguage(value: String) {
        _groqSettingsState.value = _groqSettingsState.value.copy(
            homeLanguage = value,
            statusMessage = null
        )
    }

    fun updateTargetLanguage(value: String) {
        _groqSettingsState.value = _groqSettingsState.value.copy(
            targetLanguage = value,
            statusMessage = null
        )
    }

    fun saveGroqSettings() {
        val sanitized = _groqSettingsState.value.toAppSettings()
        if (
            sanitized.credentials.baseUrl.isBlank() ||
            sanitized.credentials.model.isBlank() ||
            sanitized.languagePreferences.homeLanguage.isBlank() ||
            sanitized.languagePreferences.targetLanguage.isBlank()
        ) {
            _groqSettingsState.value = _groqSettingsState.value.copy(
                statusMessage = "Base URL, model, home language, and target language are required."
            )
            return
        }

        credentialStore.save(sanitized)
        _groqSettingsState.value = sanitized.toUiState(
            statusMessage = "Settings saved.",
            isApiEditorVisible = false
        )
    }

    fun clearGroqApiKey() {
        val current = _groqSettingsState.value.toAppSettings()
        val updated = current.copy(credentials = current.credentials.copy(apiKey = ""))

        credentialStore.save(updated)
        _groqSettingsState.value = updated.toUiState(
            statusMessage = "Groq API key cleared.",
            isApiEditorVisible = false
        )
    }

    fun generateSentencesForDueWords() {
        val dueWordTexts = dueWords.value
            .map { it.text.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (dueWordTexts.isEmpty()) {
            _aiSentenceState.value = _aiSentenceState.value.copy(
                errorMessage = "No due words to generate sentences for."
            )
            return
        }

        val settings = groqSettingsState.value.toAppSettings()
        val credentials = settings.credentials
        val languagePreferences = settings.languagePreferences

        if (!credentials.isConfigured) {
            _aiSentenceState.value = _aiSentenceState.value.copy(
                errorMessage = "Set your Groq API key in Settings first."
            )
            return
        }
        if (credentials.baseUrl.isBlank() || credentials.model.isBlank()) {
            _aiSentenceState.value = _aiSentenceState.value.copy(
                errorMessage = "Groq Base URL and model are required."
            )
            return
        }
        if (
            languagePreferences.homeLanguage.isBlank() ||
            languagePreferences.targetLanguage.isBlank()
        ) {
            _aiSentenceState.value = _aiSentenceState.value.copy(
                errorMessage = "Set both home and target language in Settings."
            )
            return
        }

        viewModelScope.launch {
            _aiSentenceState.value = _aiSentenceState.value.copy(
                isLoading = true,
                errorMessage = null
            )

            runCatching {
                reviewSentenceGenerator.generateSentences(
                    words = dueWordTexts,
                    credentials = credentials,
                    languagePreferences = languagePreferences
                )
            }
                .onSuccess { generated ->
                    _aiSentenceState.value = AiSentenceUiState(
                        isLoading = false,
                        items = generated,
                        errorMessage = if (generated.isEmpty()) {
                            "No AI sentences were returned."
                        } else {
                            null
                        },
                        generatedAtEpochMillis = System.currentTimeMillis()
                    )
                }
                .onFailure { throwable ->
                    _aiSentenceState.value = _aiSentenceState.value.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Failed to generate sentences."
                    )
                }
        }
    }

    fun exportWordList(uri: Uri?) {
        if (uri == null) {
            _backupUiState.value = BackupUiState(statusMessage = "Save canceled.")
            return
        }
        viewModelScope.launch {
            _backupUiState.value = BackupUiState(isBusy = true)
            runCatching { backupManager.exportToUri(uri) }
                .onSuccess { count ->
                    _backupUiState.value = BackupUiState(
                        isBusy = false,
                        statusMessage = "Saved $count words to backup."
                    )
                }
                .onFailure { throwable ->
                    _backupUiState.value = BackupUiState(
                        isBusy = false,
                        statusMessage = throwable.message ?: "Failed to save word backup."
                    )
                }
        }
    }

    fun importWordList(uri: Uri?) {
        if (uri == null) {
            _backupUiState.value = BackupUiState(statusMessage = "Load canceled.")
            return
        }
        viewModelScope.launch {
            _backupUiState.value = BackupUiState(isBusy = true)
            runCatching { backupManager.importFromUri(uri) }
                .onSuccess { count ->
                    _backupUiState.value = BackupUiState(
                        isBusy = false,
                        statusMessage = "Loaded $count words from backup."
                    )
                }
                .onFailure { throwable ->
                    _backupUiState.value = BackupUiState(
                        isBusy = false,
                        statusMessage = throwable.message ?: "Failed to load word backup."
                    )
                }
        }
    }

    private fun GroqSettingsUiState.toAppSettings(): GroqAppSettings {
        return GroqAppSettings(
            credentials = GroqCredentials(
                apiKey = apiKey.trim(),
                baseUrl = baseUrl.trim(),
                model = model.trim()
            ),
            languagePreferences = LanguagePreferences(
                homeLanguage = homeLanguage.trim(),
                targetLanguage = targetLanguage.trim()
            )
        )
    }

    private fun GroqAppSettings.toUiState(
        statusMessage: String? = null,
        isApiEditorVisible: Boolean = false
    ): GroqSettingsUiState {
        return GroqSettingsUiState(
            apiKey = credentials.apiKey,
            baseUrl = credentials.baseUrl,
            model = credentials.model,
            homeLanguage = languagePreferences.homeLanguage,
            targetLanguage = languagePreferences.targetLanguage,
            statusMessage = statusMessage,
            isApiEditorVisible = isApiEditorVisible
        )
    }
}

class WordViewModelFactory(
    private val repository: WordRepository,
    private val reviewSentenceGenerator: ReviewSentenceGenerator,
    private val credentialStore: GroqCredentialStore,
    private val backupManager: WordBackupManager
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WordViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return WordViewModel(
                repository = repository,
                reviewSentenceGenerator = reviewSentenceGenerator,
                credentialStore = credentialStore,
                backupManager = backupManager
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
