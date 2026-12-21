package ru.fet1sov.akinorev.feature.legal

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.legal.LegalRepository
import ru.fet1sov.akinorev.model.LegalContent

@OptIn(ExperimentalCoroutinesApi::class)
class LegalViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeLegalRepository()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(dispatcher)

    @Test
    fun load_normalizesLanguageAndCachesContent() = runTest(dispatcher) {
        val viewModel = LegalViewModel(repository)

        viewModel.load("ru-RU")
        advanceUntilIdle()
        assertEquals("ru", repository.languages.single())
        assertEquals("ru-title", viewModel.uiState.value.content?.title)
        assertFalse(viewModel.uiState.value.isLoading)

        viewModel.load("ru")
        advanceUntilIdle()
        assertEquals(1, repository.languages.size)

        viewModel.load("en-US")
        advanceUntilIdle()
        assertEquals(listOf("ru", "en"), repository.languages)
        assertEquals("en-title", viewModel.uiState.value.content?.title)
    }

    @Test
    fun loadFailure_exposesErrorAndRetryRecovers() = runTest(dispatcher) {
        repository.failure = IllegalStateException("broken")
        val viewModel = LegalViewModel(repository)

        viewModel.load("en")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isError)
        assertNull(viewModel.uiState.value.content)

        repository.failure = null
        viewModel.retry("en")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isError)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("en-title", viewModel.uiState.value.content?.title)
    }

    private class FakeLegalRepository : LegalRepository {
        val languages = mutableListOf<String>()
        var failure: Throwable? = null

        override suspend fun load(language: String): LegalContent {
            languages += language
            failure?.let { throw it }
            return LegalContent(title = "$language-title")
        }
    }
}
