package com.krealoop.loopsmith.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.krealoop.loopsmith.KreaLoopApplication
import com.krealoop.loopsmith.data.network.ConsoleResult
import com.krealoop.loopsmith.data.network.model.ApiEndpoint
import com.krealoop.loopsmith.data.network.model.ApiEndpoints
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class ConsoleUiState(
    val endpoints: List<ApiEndpoint> = ApiEndpoints.ALL,
    val selected: ApiEndpoint? = null,
    val loading: Boolean = false,
    val result: ConsoleResult? = null,
    val error: String? = null,
    val headerPreview: String? = null,
)

/** The status of the interface debugging page has very thin logic: select the interface → make a request → display the results. */
class ConsoleViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as KreaLoopApplication).container
    private val _state = MutableStateFlow(ConsoleUiState())
    val state: StateFlow<ConsoleUiState> = _state.asStateFlow()

    fun select(endpoint: ApiEndpoint) {
        _state.update { it.copy(selected = endpoint, error = null) }
    }

    fun send() {
        val endpoint = _state.value.selected ?: return
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val result = container.apiConsole.execute(endpoint.path)
                _state.update { it.copy(loading = false, result = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = "Request failed: ${e.message ?: e.javaClass.simpleName}",
                    )
                }
            }
        }
    }

    fun showHeaders() {
        _state.update { it.copy(headerPreview = container.apiConsole.headerPreview()) }
    }

    fun dismissHeaders() {
        _state.update { it.copy(headerPreview = null) }
    }
}