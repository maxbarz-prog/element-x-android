/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.usersearch.impl

import dev.zacsweers.metro.ContributesBinding
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.freeway.FreewayUsernames
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.MatrixPatterns
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.usersearch.api.UserListDataSource
import io.element.android.libraries.usersearch.api.UserRepository
import io.element.android.libraries.usersearch.api.UserSearchResult
import io.element.android.libraries.usersearch.api.UserSearchResultState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

@ContributesBinding(SessionScope::class)
class MatrixUserRepository(
    private val client: MatrixClient,
    private val dataSource: UserListDataSource
) : UserRepository {
    override fun search(query: String): Flow<UserSearchResultState> = flow {
        val shouldQueryProfile = MatrixPatterns.isUserId(query) && !client.isMe(UserId(query))
        val shouldFetchSearchResults = query.trim().length >= MINIMUM_SEARCH_LENGTH
        // If the search term is a MXID that's not ours, we'll show a 'fake' result for that user, then update it when we get search results.
        val fakeSearchResult = if (shouldQueryProfile) {
            UserSearchResult(MatrixUser(UserId(query)))
        } else {
            null
        }
        if (shouldQueryProfile || shouldFetchSearchResults) {
            emit(UserSearchResultState(isSearching = shouldFetchSearchResults, results = listOfNotNull(fakeSearchResult)))
        }
        if (shouldFetchSearchResults) {
            val results = fetchSearchResults(query, shouldQueryProfile)
            emit(results)
        }
    }

    private suspend fun fetchSearchResults(query: String, shouldQueryProfile: Boolean): UserSearchResultState {
        // Debounce
        delay(DEBOUNCE_TIME_MILLIS)
        val linkedUsername = FreewayUsernames.usernameFromLink(query)
        // A pasted contact link means nothing to the chat server's user directory.
        val results = if (linkedUsername != null) {
            mutableListOf()
        } else {
            dataSource
                .search(query, MAXIMUM_SEARCH_RESULTS)
                .filter { !client.isMe(it.userId) }
                .map { UserSearchResult(it) }
                .toMutableList()
        }

        // If the query is another user's MXID and the result doesn't contain that user ID, query the profile information explicitly
        if (shouldQueryProfile && results.none { it.matrixUser.userId.value == query }) {
            results.add(
                0,
                dataSource.getProfile(UserId(query))
                    ?.let { UserSearchResult(it) }
                    ?: UserSearchResult(MatrixUser(UserId(query)), isUnresolved = true)
            )
        }

        if (!shouldQueryProfile) {
            addFreewayUsernameResults(query, linkedUsername, results)
        }

        return UserSearchResultState(results = results, isSearching = false)
    }

    /**
     * People are found by their Freeway username, which the chat server's user directory doesn't know about.
     * Like iOS, an exact username or a pasted contact link comes first, then usernames starting with the text.
     * They are shown under their display name, or `@username` when they have none.
     */
    private suspend fun addFreewayUsernameResults(query: String, linkedUsername: String?, results: MutableList<UserSearchResult>) {
        val name = linkedUsername ?: query.trim().removePrefix("@").lowercase()
        if (name.isEmpty() || name.contains(':')) return
        val exactMatch = FreewayUsernames.userId(name)?.let { FreewayUsernames.User(username = name, userId = it) }
        val prefixMatches = if (linkedUsername == null) FreewayUsernames.search(name).take(MAXIMUM_USERNAME_RESULTS) else emptyList()
        val freewayResults = (listOfNotNull(exactMatch) + prefixMatches)
            .distinctBy { it.userId }
            .filter { MatrixPatterns.isUserId(it.userId) && !client.isMe(UserId(it.userId)) }
            .map { user ->
                val userId = UserId(user.userId)
                val known = results.firstOrNull { it.matrixUser.userId == userId }?.matrixUser
                    ?: dataSource.getProfile(userId)
                    ?: MatrixUser(userId)
                UserSearchResult(
                    matrixUser = known.copy(displayName = known.displayName?.takeIf { it.isNotBlank() } ?: "@${user.username}"),
                    username = user.username,
                )
            }
        val freewayUserIds = freewayResults.map { it.matrixUser.userId }.toSet()
        results.removeAll { it.matrixUser.userId in freewayUserIds }
        results.addAll(0, freewayResults)
    }

    companion object {
        private const val DEBOUNCE_TIME_MILLIS = 250L
        private const val MINIMUM_SEARCH_LENGTH = 2
        private const val MAXIMUM_SEARCH_RESULTS = 10L
        private const val MAXIMUM_USERNAME_RESULTS = 5
    }
}
