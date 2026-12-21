package ru.fet1sov.akinorev.feature.legal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.legal.LegalRepository
import ru.fet1sov.akinorev.model.LegalContent

data class LegalUiState(
    val isLoading: Boolean = true,
    val content: LegalContent? = null,
    val isError: Boolean = false,
)

class LegalViewModel(
    private val repository: LegalRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(LegalUiState())
    val uiState: StateFlow<LegalUiState> = mutableUiState.asStateFlow()

    private var loadedLanguage: String? = null
    private var loadJob: Job? = null

    fun load(language: String) {
        val normalized = if (language.lowercase().startsWith("ru")) "ru" else "en"
        if (loadedLanguage == normalized && mutableUiState.value.content != null) return
        loadedLanguage = normalized
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            mutableUiState.value = LegalUiState(isLoading = true)
            val result = runCatching { repository.load(normalized) }
            if (loadedLanguage != normalized) return@launch
            result
                .onSuccess { content ->
                    mutableUiState.value = LegalUiState(isLoading = false, content = content)
                }
                .onFailure {
                    mutableUiState.value = LegalUiState(isLoading = false, isError = true)
                }
        }
    }

    fun retry(language: String) {
        loadedLanguage = null
        load(language)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                LegalViewModel(application.container.legalRepository)
            }
        }
    }
}
