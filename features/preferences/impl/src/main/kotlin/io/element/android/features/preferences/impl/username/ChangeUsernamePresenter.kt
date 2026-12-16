/*
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.username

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import io.element.android.libraries.freeway.R as FreewayR

@Inject
class ChangeUsernamePresenter : Presenter<ChangeUsernameState> {
    @Composable
    override fun present(): ChangeUsernameState {
        val coroutineScope = rememberCoroutineScope()
        var username by remember { mutableStateOf(FreewayUsernames.myUsername.value.orEmpty()) }
        var problem by remember { mutableStateOf<Int?>(null) }
        val saveAction: MutableState<AsyncAction<Unit>> = remember { mutableStateOf(AsyncAction.Uninitialized) }

        LaunchedEffect(Unit) {
            if (username.isEmpty()) {
                FreewayUsernames.refresh()
                if (username.isEmpty()) username = FreewayUsernames.myUsername.value.orEmpty()
            }
        }

        fun handleEvent(event: ChangeUsernameEvent) {
            when (event) {
                is ChangeUsernameEvent.UpdateUsername -> {
                    username = event.username
                    problem = null
                }
                ChangeUsernameEvent.Save -> {
                    val name = username.trim().removePrefix("@")
                    if (!isValid(name)) {
                        problem = FreewayR.string.freeway_username_invalid
                    } else {
                        coroutineScope.save(name, saveAction) { problem = it }
                    }
                }
                ChangeUsernameEvent.CloseDialog -> saveAction.value = AsyncAction.Uninitialized
            }
        }

        return ChangeUsernameState(
            username = username,
            problem = problem,
            saveAction = saveAction.value,
            eventSink = ::handleEvent,
        )
    }

    private fun CoroutineScope.save(
        name: String,
        saveAction: MutableState<AsyncAction<Unit>>,
        onProblem: (Int) -> Unit,
    ) = launch {
        saveAction.value = AsyncAction.Loading
        when (val result = FreewayUsernames.change(name)) {
            is FreewayUsernames.ChangeResult.Changed -> saveAction.value = AsyncAction.Success(Unit)
            is FreewayUsernames.ChangeResult.Failed -> when (result.problem) {
                FreewayUsernames.Problem.TAKEN,
                FreewayUsernames.Problem.RESERVED -> {
                    saveAction.value = AsyncAction.Uninitialized
                    onProblem(FreewayR.string.freeway_username_taken)
                }
                FreewayUsernames.Problem.INVALID -> {
                    saveAction.value = AsyncAction.Uninitialized
                    onProblem(FreewayR.string.freeway_username_invalid)
                }
                FreewayUsernames.Problem.UNAVAILABLE -> saveAction.value = AsyncAction.Failure(Exception("Username change unavailable"))
            }
        }
    }

    companion object {
        private val usernamePattern = Regex("^[A-Za-z][A-Za-z0-9._]{2,19}$")

        /** 3–20 letters, digits, dots or underscores, starting with a letter. */
        fun isValid(username: String) = usernamePattern.matches(username)
    }
}
