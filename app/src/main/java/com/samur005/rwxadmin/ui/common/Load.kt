package com.samur005.rwxadmin.ui.common

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samur005.rwxadmin.net.ApiResult
import com.samur005.rwxadmin.net.toRussian
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement

sealed interface UiState {
    data object Loading : UiState
    data class Error(val message: String) : UiState
    data class Data(val json: JsonElement, val fromCache: Boolean, val cachedAt: Long) : UiState
}

/** Generic ViewModel that loads one API resource and supports pull-to-refresh. */
class LoadVm : ViewModel() {
    var state by mutableStateOf<UiState>(UiState.Loading)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var loader: (suspend () -> ApiResult)? = null
    private var job: Job? = null

    fun init(l: suspend () -> ApiResult) {
        val first = loader == null
        loader = l
        if (first) load()
    }

    fun load(pull: Boolean = false) {
        val l = loader ?: return
        job?.cancel()
        job = viewModelScope.launch(com.samur005.rwxadmin.util.CrashLog.handler) {
            if (pull) refreshing = true else if (state !is UiState.Data) state = UiState.Loading
            state = try {
                val r = l()
                UiState.Data(r.data, r.fromCache, r.cachedAt)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (e !is com.samur005.rwxadmin.net.ApiException && e !is java.io.IOException) com.samur005.rwxadmin.util.CrashLog.record(e, fatal = false, context = "load")
                if (state is UiState.Data && pull) { refreshing = false; lastError = e.toRussian(); return@launch }
                UiState.Error(e.toRussian())
            }
            refreshing = false
        }
    }

    var lastError by mutableStateOf<String?>(null)

    val data: JsonElement? get() = (state as? UiState.Data)?.json
}

@Composable
fun rememberLoad(key: String, loader: suspend () -> ApiResult): LoadVm {
    val vm: LoadVm = viewModel(key = key)
    LaunchedEffect(vm) { vm.init(loader) }
    return vm
}
