package com.samur005.rwxadmin.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.ui.common.*
import com.samur005.rwxadmin.ui.theme.FiraMono
import com.samur005.rwxadmin.ui.theme.Mantine
import com.samur005.rwxadmin.util.CrashLog

/** Journal of crashes and caught errors with copy / share. */
@Composable
fun CrashLogScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf(CrashLog.read()) }
    Scaffold(topBar = {
        AppTopBar(stringResource(R.string.crash_log_title), onBack = { nav.popBackStack() }, actions = {
            if (text.isNotBlank()) {
                IconButton(onClick = { copyText(ctx, text) }) { Icon(Icons.Default.ContentCopy, stringResource(R.string.copy)) }
                IconButton(onClick = { shareText(ctx, text) }) { Icon(Icons.Default.Share, stringResource(R.string.share)) }
                IconButton(onClick = { CrashLog.clear(); text = "" }) { Icon(Icons.Default.DeleteSweep, stringResource(R.string.crash_clear)) }
            }
        })
    }) { pad ->
        if (text.isBlank()) Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconBadge(Icons.Default.Verified, size = 64.dp)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.crash_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else Column(Modifier.padding(pad).fillMaxSize()) {
            Text(stringResource(R.string.crash_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            GlassCard(Modifier.padding(12.dp).fillMaxSize()) {
                SelectionContainer {
                    Text(text, fontFamily = FiraMono, fontSize = 11.sp, lineHeight = 15.sp,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp))
                }
            }
        }
    }
}

/** Shown after the app restarted because of a crash. */
@Composable
fun CrashReportDialog(report: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        icon = { IconBadge(Icons.Default.BugReport, color = Mantine.orange) },
        title = { Text(stringResource(R.string.crash_title)) },
        text = {
            Column {
                Text(stringResource(R.string.crash_body))
                Spacer(Modifier.height(10.dp))
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                    Text(report.take(4000), fontFamily = FiraMono, fontSize = 10.sp, lineHeight = 13.sp,
                        modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(8.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = { shareText(ctx, report) }) { Text(stringResource(R.string.share)) } },
        dismissButton = {
            Row {
                TextButton(onClick = { copyText(ctx, report) }) { Text(stringResource(R.string.copy)) }
                TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
            }
        },
    )
}
