package ru.fet1sov.akinorev.feature.messages.chat

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import java.util.Locale

internal data class SpellCheckError(
    val start: Int,
    val end: Int,
    val suggestions: List<String>,
)

internal data class SpellChunk(
    val start: Int,
    val end: Int,
)

private val SpellIgnoredTokenRegex = Regex(
    "(https?://\\S+|www\\.\\S+|@[A-Za-z0-9_]{2,24}|#[\\p{L}0-9_]+|\\[\\[[^\\]]+]])",
)

internal fun maskSpellCheckText(text: String): String {
    if (text.isEmpty()) return text
    val chars = text.toCharArray()
    for (index in chars.indices) {
        if (chars[index] == EmojiPlaceholderChar) chars[index] = ' '
    }
    SpellIgnoredTokenRegex.findAll(text).forEach { match ->
        for (index in match.range.first..match.range.last) {
            if (index in chars.indices) chars[index] = ' '
        }
    }
    return String(chars)
}

internal fun splitSpellCheckChunks(
    text: String,
    maxLength: Int = SpellChunkMaxLength,
): List<SpellChunk> {
    if (text.isEmpty() || maxLength <= 0) return emptyList()
    val chunks = mutableListOf<SpellChunk>()
    var cursor = 0
    val length = text.length
    while (cursor < length) {
        while (cursor < length && !text[cursor].isLetter()) cursor++
        if (cursor >= length) break
        var end = minOf(length, cursor + maxLength)
        if (end < length) {
            val space = text.lastIndexOf(' ', end - 1)
            if (space > cursor) end = space
        }
        if (end > cursor && text.substring(cursor, end).any { it.isLetter() }) {
            chunks += SpellChunk(cursor, end)
        }
        cursor = end
    }
    return chunks
}

internal class SpellCheckController(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val errorsState = mutableStateOf<List<SpellCheckError>>(emptyList())
    private val currentTextState = mutableStateOf("")
    private var session: SpellCheckerSession? = null
    private var sessionLocale: Locale? = null
    private var requestCounter = 0
    private var sequenceCounter = 0
    private var activeRequest: SpellCheckRequest? = null

    val errors: List<SpellCheckError> get() = errorsState.value

    val currentText: String get() = currentTextState.value

    private val listener = object : SpellCheckerSession.SpellCheckerSessionListener {
        override fun onGetSuggestions(results: Array<out SuggestionsInfo>?) = Unit

        override fun onGetSentenceSuggestions(results: Array<out SentenceSuggestionsInfo>?) {
            mainHandler.post { handleSentenceSuggestions(results) }
        }
    }

    fun onTextChanged(text: String) {
        if (text == currentTextState.value) return
        currentTextState.value = text
        activeRequest = null
        if (errorsState.value.isNotEmpty()) errorsState.value = emptyList()
    }

    fun clear() {
        activeRequest = null
        if (errorsState.value.isNotEmpty()) errorsState.value = emptyList()
    }

    fun request(text: String, locale: Locale, enabled: Boolean = true) {
        if (!enabled || text != currentTextState.value || text.isBlank()) {
            clear()
            return
        }
        val activeSession = ensureSession(locale)
        if (activeSession == null) {
            clear()
            return
        }
        val masked = maskSpellCheckText(text)
        val chunks = splitSpellCheckChunks(masked)
        if (chunks.isEmpty()) {
            clear()
            return
        }
        runCatching { activeSession.cancel() }
        val cookie = ++requestCounter
        val sequences = chunks.map { ++sequenceCounter }
        val textInfos = chunks.mapIndexed { index, chunk ->
            TextInfo(masked, chunk.start, chunk.end, cookie, sequences[index])
        }
        val startBySequence = sequences.indices.associate { index ->
            sequences[index] to chunks[index].start
        }
        activeRequest = SpellCheckRequest(
            text = text,
            cookie = cookie,
            startBySequence = startBySequence,
            chunkStarts = chunks.map { it.start },
        )
        runCatching {
            activeSession.getSentenceSuggestions(textInfos.toTypedArray(), SpellMaxSuggestions)
        }
    }

    fun close() {
        activeRequest = null
        runCatching { session?.close() }
        session = null
        sessionLocale = null
    }

    private fun ensureSession(locale: Locale): SpellCheckerSession? {
        val existing = session
        if (existing != null && sessionLocale == locale && !existing.isSessionDisconnected) {
            return existing
        }
        if (existing != null) runCatching { existing.close() }
        session = null
        sessionLocale = null
        val manager = appContext.getSystemService(Context.TEXT_SERVICES_MANAGER_SERVICE) as? TextServicesManager
            ?: return null
        val created = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!manager.isSpellCheckerEnabled) {
                null
            } else {
                val attributes = SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY or
                    SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO or
                    SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_GRAMMAR_ERROR or
                    SuggestionsInfo.RESULT_ATTR_DONT_SHOW_UI_FOR_SUGGESTIONS
                val params = SpellCheckerSession.SpellCheckerSessionParams.Builder()
                    .setLocale(locale)
                    .setSupportedAttributes(attributes)
                    .build()
                runCatching {
                    manager.newSpellCheckerSession(
                        params,
                        ContextCompat.getMainExecutor(appContext),
                        listener,
                    )
                }.getOrNull()
            }
        } else {
            runCatching {
                manager.newSpellCheckerSession(null, locale, listener, false)
            }.getOrNull()
        }
        session = created
        sessionLocale = locale
        return created
    }

    private fun handleSentenceSuggestions(results: Array<out SentenceSuggestionsInfo>?) {
        val request = activeRequest ?: return
        if (request.text != currentTextState.value) return
        val found = mutableListOf<SpellCheckError>()
        results?.forEachIndexed { resultIndex, sentence ->
            for (index in 0 until sentence.suggestionsCount) {
                val info = sentence.getSuggestionsInfoAt(index) ?: continue
                if (info.cookie != request.cookie) continue
                val chunkStart = request.startBySequence[info.sequence]
                    ?: request.chunkStarts.getOrNull(resultIndex)
                    ?: continue
                val offset = sentence.getOffsetAt(index)
                val length = sentence.getLengthAt(index)
                if (offset < 0 || length <= 0) continue
                val start = chunkStart + offset
                val end = start + length
                if (start < 0 || end > request.text.length || end <= start) continue
                val attributes = info.suggestionsAttributes
                val inDictionary = attributes and SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY != 0
                val looksLikeTypo = attributes and SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO != 0
                val looksLikeGrammarError =
                    attributes and SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_GRAMMAR_ERROR != 0
                if (inDictionary || (!looksLikeTypo && !looksLikeGrammarError)) continue
                val token = request.text.substring(start, end)
                if (!token.any { it.isLetter() } || token.contains(EmojiPlaceholderChar)) continue
                val suggestions = mutableListOf<String>()
                for (suggestionIndex in 0 until info.suggestionsCount) {
                    val suggestion = runCatching { info.getSuggestionAt(suggestionIndex) }
                        .getOrNull()
                        .orEmpty()
                    if (suggestion.isNotBlank() && suggestion != token && suggestion !in suggestions) {
                        suggestions += suggestion
                    }
                    if (suggestions.size >= SpellMaxSuggestions) break
                }
                found += SpellCheckError(start, end, suggestions)
            }
        }
        activeRequest = null
        errorsState.value = found.sortedBy { it.start }.distinctBy { it.start to it.end }
    }

    private data class SpellCheckRequest(
        val text: String,
        val cookie: Int,
        val startBySequence: Map<Int, Int>,
        val chunkStarts: List<Int>,
    )
}

internal const val EmojiPlaceholder = "\uFFFC"
internal const val EmojiPlaceholderChar = '\uFFFC'
internal const val SpellCheckDebounceMillis = 350L
internal const val SpellChunkMaxLength = 350
internal const val SpellMaxSuggestions = 5
