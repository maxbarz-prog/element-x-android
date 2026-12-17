/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.username

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.Inject
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.freeway.FreewayUsernames
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.element.android.libraries.freeway.R as FreewayR

/**
 * Lets the user change their Freeway username, like the iPhone app: the name is lowercased as it's typed and
 * checked with the server after a short pause in typing. Save is only enabled for a free name that differs
 * from the current one.
 */
@Inject
class ChangeUsernamePresenter : Presenter<ChangeUsernameState> {
    @Composable
    override fun present(): ChangeUsernameState {
        val coroutineScope = rememberCoroutineScope()
        var current by remember { mutableStateOf(FreewayUsernames.myUsername.value.orEmpty()) }
        var username by remember { mutableStateOf(current) }
        var problem by remember { mutableStateOf<FreewayUsernames.Problem?>(null) }
        var isChecking by remember { mutableStateOf(false) }
        val saveAction: MutableState<AsyncAction<Unit>> = remember { mutableStateOf(AsyncAction.Uninitialized) }

        LaunchedEffect(Unit) {
            if (current.isEmpty()) {
                FreewayUsernames.refresh()
                val fetched = FreewayUsernames.myUsername.value.orEmpty()
                if (username.isEmpty()) username = fetched
                current = fetched
            }
        }

        val normalized = normalize(username)

        LaunchedEffect(normalized, current) {
            if (normalized == current || normalized.isEmpty()) {
                problem = null
                isChecking = false
                return@LaunchedEffect
            }
            isChecking = true
            try {
                // Waits for a pause in typing before asking the server.
                delay(CHECK_DELAY_MILLIS)
                problem = FreewayUsernames.problem(normalized)
            } finally {
                isChecking = false
            }
        }

        val canSave = normalized != current &&
            normalized.isNotEmpty() &&
            problem == null &&
            !isChecking &&
            saveAction.value !is AsyncAction.Loading

        fun handleEvent(event: ChangeUsernameEvent) {
            when (event) {
                is ChangeUsernameEvent.UpdateUsername -> username = event.username.lowercase()
                ChangeUsernameEvent.Save -> if (canSave) {
                    coroutineScope.save(normalized, saveAction) { problem = it }
                }
                ChangeUsernameEvent.CloseDialog -> saveAction.value = AsyncAction.Uninitialized
            }
        }

        return ChangeUsernameState(
            username = username,
            problem = problem?.let(::problemText),
            canSave = canSave,
            saveAction = saveAction.value,
            eventSink = ::handleEvent,
        )
    }

    private fun CoroutineScope.save(
        name: String,
        saveAction: MutableState<AsyncAction<Unit>>,
        onProblem: (FreewayUsernames.Problem) -> Unit,
    ) = launch {
        saveAction.value = AsyncAction.Loading
        when (val result = FreewayUsernames.change(name)) {
            is FreewayUsernames.ChangeResult.Changed -> saveAction.value = AsyncAction.Success(Unit)
            is FreewayUsernames.ChangeResult.Failed -> when (result.problem) {
                FreewayUsernames.Problem.UNAVAILABLE -> saveAction.value = AsyncAction.Failure(Exception("Username change unavailable"))
                else -> {
                    saveAction.value = AsyncAction.Uninitialized
                    onProblem(result.problem)
                }
            }
        }
    }

    companion object {
        private const val CHECK_DELAY_MILLIS = 400L

        /** What the server is asked about: the typed name without spaces or a leading @, in lowercase. */
        fun normalize(username: String) = username.trim().removePrefix("@").lowercase()

        @StringRes
        fun problemText(problem: FreewayUsernames.Problem): Int = when (problem) {
            FreewayUsernames.Problem.INVALID -> FreewayR.string.freeway_username_invalid
            FreewayUsernames.Problem.RESERVED,
            FreewayUsernames.Problem.TAKEN -> FreewayR.string.freeway_username_taken
            FreewayUsernames.Problem.UNAVAILABLE -> CommonStrings.error_unknown
        }
    }
}
