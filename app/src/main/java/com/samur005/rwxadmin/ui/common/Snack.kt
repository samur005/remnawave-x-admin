package com.samur005.rwxadmin.ui.common

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import com.samur005.rwxadmin.net.toRussian
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val LocalSnack = staticCompositionLocalOf { SnackbarHostState() }

class ActionRunner(private val scope: CoroutineScope, private val snack: SnackbarHostState) {
    var busy by mutableStateOf(false)
        private set

    fun run(success: String? = "Готово", block: suspend () -> Unit) {
        if (busy) return
        scope.launch(com.samur005.rwxadmin.util.CrashLog.handler) {
            busy = true
            try {
                block()
                if (success != null) snack.showSnackbar(success)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (e !is com.samur005.rwxadmin.net.ApiException) com.samur005.rwxadmin.util.CrashLog.record(e, fatal = false, context = "action")
                snack.showSnackbar(e.toRussian())
            } finally {
                busy = false
            }
        }
    }

    fun toast(msg: String) { scope.launch(com.samur005.rwxadmin.util.CrashLog.handler) { snack.showSnackbar(msg) } }
}

@Composable
fun rememberAction(): ActionRunner {
    val scope = rememberCoroutineScope()
    val snack = LocalSnack.current
    return remember(scope, snack) { ActionRunner(scope, snack) }
}
