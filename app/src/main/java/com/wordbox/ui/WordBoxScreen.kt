package com.wordbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wordbox.R
import com.wordbox.ai.ReviewSentence
import com.wordbox.data.WordEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class ScreenTab(val titleRes: Int) {
    REVIEW(R.string.tab_review),
    WORDS(R.string.tab_words),
    SETTINGS(R.string.tab_settings)
}

@Composable
fun WordBoxScreen(
    viewModel: WordViewModel,
    onRequestExportBackup: () -> Unit,
    onRequestImportBackup: () -> Unit
) {
    val dueWords by viewModel.dueWords.collectAsStateWithLifecycle()
    val allWords by viewModel.allWords.collectAsStateWithLifecycle()
    val aiSentenceState by viewModel.aiSentenceState.collectAsStateWithLifecycle()
    val groqSettingsState by viewModel.groqSettingsState.collectAsStateWithLifecycle()
    val backupUiState by viewModel.backupUiState.collectAsStateWithLifecycle()

    var input by rememberSaveable { mutableStateOf("") }
    var selectedTabName by rememberSaveable { mutableStateOf(ScreenTab.REVIEW.name) }
    val selectedTab = runCatching { ScreenTab.valueOf(selectedTabName) }
        .getOrDefault(ScreenTab.REVIEW)

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Text(
                text = "WordBox",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )

            TabRow(selectedTabIndex = selectedTab.ordinal) {
                ScreenTab.entries.forEach { tab ->
                    Tab(
                        selected = tab == selectedTab,
                        onClick = { selectedTabName = tab.name },
                        text = { Text(stringResource(tab.titleRes)) }
                    )
                }
            }

            when (selectedTab) {
                ScreenTab.REVIEW -> {
                    ReviewTabContent(
                        input = input,
                        onInputChange = { input = it },
                        onAddWord = {
                            viewModel.addWord(input)
                            input = ""
                        },
                        dueWords = dueWords,
                        aiSentenceState = aiSentenceState,
                        settingsState = groqSettingsState,
                        onReviewed = viewModel::markReviewed,
                        onGenerate = viewModel::generateSentencesForDueWords
                    )
                }

                ScreenTab.WORDS -> {
                    WordsTabContent(allWords = allWords)
                }

                ScreenTab.SETTINGS -> {
                    SettingsTabContent(
                        state = groqSettingsState,
                        backupUiState = backupUiState,
                        onHomeLanguageChange = viewModel::updateHomeLanguage,
                        onTargetLanguageChange = viewModel::updateTargetLanguage,
                        onApiKeyChange = viewModel::updateGroqApiKey,
                        onBaseUrlChange = viewModel::updateGroqBaseUrl,
                        onModelChange = viewModel::updateGroqModel,
                        onExportWordBackup = onRequestExportBackup,
                        onImportWordBackup = onRequestImportBackup,
                        onShowApiEditor = viewModel::showGroqApiEditor,
                        onHideApiEditor = viewModel::hideGroqApiEditor,
                        onSave = viewModel::saveGroqSettings,
                        onClearApiKey = viewModel::clearGroqApiKey
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewTabContent(
    input: String,
    onInputChange: (String) -> Unit,
    onAddWord: () -> Unit,
    dueWords: List<WordEntity>,
    aiSentenceState: AiSentenceUiState,
    settingsState: GroqSettingsUiState,
    onReviewed: (WordEntity) -> Unit,
    onGenerate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                label = { Text(stringResource(R.string.new_word_label)) },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Button(
                onClick = onAddWord,
                enabled = input.isNotBlank()
            ) {
                Text(stringResource(R.string.add_word_button))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionHeader(
                    text = "${stringResource(R.string.due_words_title)} (${dueWords.size})"
                )
            }

            if (dueWords.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.no_due_words),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(dueWords, key = { "due-${it.id}" }) { word ->
                    DueWordCard(word = word, onReviewed = { onReviewed(word) })
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader(text = stringResource(R.string.ai_sentence_title))
                Text(
                    text = stringResource(
                        R.string.ai_language_summary,
                        settingsState.targetLanguage,
                        settingsState.homeLanguage
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onGenerate,
                    enabled = dueWords.isNotEmpty() &&
                        settingsState.hasApiKey &&
                        !aiSentenceState.isLoading
                ) {
                    Text(
                        if (aiSentenceState.isLoading) {
                            stringResource(R.string.ai_generate_loading)
                        } else {
                            stringResource(R.string.ai_generate_button)
                        }
                    )
                }
                aiSentenceState.generatedAtEpochMillis?.let { generatedAt ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.ai_generated_at,
                            formatMillis(generatedAt)
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (aiSentenceState.isLoading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.ai_loading_message))
                    }
                }
            }

            aiSentenceState.errorMessage?.let { message ->
                item {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (aiSentenceState.items.isNotEmpty()) {
                itemsIndexed(
                    aiSentenceState.items,
                    key = { index, item -> "ai-${item.word.lowercase()}-$index" }
                ) { _, item ->
                    AiSentenceCard(item = item)
                }
            }
        }
    }
}

@Composable
private fun WordsTabContent(allWords: List<WordEntity>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                text = "${stringResource(R.string.all_words_title)} (${allWords.size})"
            )
        }

        if (allWords.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.no_words_yet),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            items(allWords, key = { "all-${it.id}" }) { word ->
                AllWordCard(word = word)
            }
        }
    }
}

@Composable
private fun SettingsTabContent(
    state: GroqSettingsUiState,
    backupUiState: BackupUiState,
    onHomeLanguageChange: (String) -> Unit,
    onTargetLanguageChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onExportWordBackup: () -> Unit,
    onImportWordBackup: () -> Unit,
    onShowApiEditor: () -> Unit,
    onHideApiEditor: () -> Unit,
    onSave: () -> Unit,
    onClearApiKey: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(text = stringResource(R.string.language_settings_title))
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.targetLanguage,
                        onValueChange = onTargetLanguageChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.target_language_label)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = state.homeLanguage,
                        onValueChange = onHomeLanguageChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.home_language_label)) },
                        singleLine = true
                    )
                    Text(
                        text = stringResource(R.string.language_settings_hint),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = onSave) {
                        Text(stringResource(R.string.save_settings_button))
                    }
                }
            }
        }

        item {
            SectionHeader(text = stringResource(R.string.groq_settings_title))
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.hasApiKey) {
                        Text(
                            text = stringResource(
                                R.string.groq_api_key_saved,
                                state.maskedApiKey
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.groq_api_key_missing),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(onClick = if (state.isApiEditorVisible) onHideApiEditor else onShowApiEditor) {
                            Text(
                                text = if (state.isApiEditorVisible) {
                                    stringResource(R.string.hide_api_editor_button)
                                } else {
                                    stringResource(R.string.show_api_editor_button)
                                }
                            )
                        }
                        TextButton(onClick = onClearApiKey) {
                            Text(text = stringResource(R.string.groq_clear_key_button))
                        }
                    }

                    if (state.isApiEditorVisible) {
                        OutlinedTextField(
                            value = state.apiKey,
                            onValueChange = onApiKeyChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.groq_api_key_label)) },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = state.baseUrl,
                            onValueChange = onBaseUrlChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.groq_base_url_label)) },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = state.model,
                            onValueChange = onModelChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.groq_model_label)) },
                            singleLine = true
                        )
                        Button(onClick = onSave) {
                            Text(stringResource(R.string.save_settings_button))
                        }
                    }

                    state.statusMessage?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(text = stringResource(R.string.word_backup_title))
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.word_backup_description),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onExportWordBackup,
                            enabled = !backupUiState.isBusy
                        ) {
                            Text(stringResource(R.string.word_backup_save_button))
                        }
                        Button(
                            onClick = onImportWordBackup,
                            enabled = !backupUiState.isBusy
                        ) {
                            Text(stringResource(R.string.word_backup_load_button))
                        }
                    }

                    if (backupUiState.isBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(stringResource(R.string.word_backup_working))
                        }
                    }

                    backupUiState.statusMessage?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun DueWordCard(word: WordEntity, onReviewed: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = word.text, style = MaterialTheme.typography.titleMedium)
            Text(text = "Added: ${formatMillis(word.createdAtEpochMillis)}")
            Text(text = "Current stage: ${word.reviewCount}")
            TextButton(onClick = onReviewed) {
                Text(stringResource(R.string.reviewed_button))
            }
        }
    }
}

@Composable
private fun AiSentenceCard(item: ReviewSentence) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = item.word, style = MaterialTheme.typography.titleMedium)
            Text(text = item.sentence, style = MaterialTheme.typography.bodyLarge)
            if (item.hint.isNotBlank()) {
                Text(
                    text = "Translation: ${item.hint}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun AllWordCard(word: WordEntity) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = word.text, style = MaterialTheme.typography.titleMedium)
            Text(text = "Input time: ${formatMillis(word.createdAtEpochMillis)}")
            Text(text = "Next review: ${formatMillis(word.nextReviewAtEpochMillis)}")
            val reviewed = word.lastReviewedAtEpochMillis?.let { formatMillis(it) } ?: "Never"
            Text(text = "Last reviewed: $reviewed")
        }
    }
}

private fun formatMillis(epochMillis: Long): String {
    return DISPLAY_FORMATTER.format(Instant.ofEpochMilli(epochMillis))
}

private val DISPLAY_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
