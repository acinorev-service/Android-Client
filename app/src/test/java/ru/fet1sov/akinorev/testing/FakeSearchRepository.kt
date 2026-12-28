package ru.fet1sov.akinorev.testing

import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.search.SearchRepository
import ru.fet1sov.akinorev.model.SearchPage

class FakeSearchRepository : SearchRepository {
    var result: AuthResult<SearchPage> =
        AuthResult.Success(SearchPage(query = "", groups = emptyList(), total = 0))
    var onSearch: (suspend (String, Int) -> AuthResult<SearchPage>)? = null
    val queries = mutableListOf<String>()

    override suspend fun search(query: String, limit: Int): AuthResult<SearchPage> {
        queries += query
        return onSearch?.invoke(query, limit) ?: result
    }
}
