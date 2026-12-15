package com.samur005.rwxadmin.ui.common

import com.samur005.rwxadmin.ui.theme.FiraMono

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.util.Fmt
import kotlinx.serialization.json.JsonElement

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(title: String, onBack: (() -> Unit)? = null, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        },
        navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)),
    )
}

/** Shows loading / error / data with pull-to-refresh and an offline-cache banner. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StateView(vm: LoadVm, modifier: Modifier = Modifier, content: @Composable (JsonElement) -> Unit) {
    val snack = LocalSnack.current
    LaunchedEffect(vm.lastError) { vm.lastError?.let { snack.showSnackbar(it) } }
    PullToRefreshBox(isRefreshing = vm.refreshing, onRefresh = { vm.load(pull = true) }, modifier = modifier.fillMaxSize()) {
        when (val s = vm.state) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> ErrorView(s.message) { vm.load() }
            is UiState.Data -> Column(Modifier.fillMaxSize()) {
                if (s.fromCache) OfflineBanner(s.cachedAt)
                Box(Modifier.weight(1f)) { content(s.json) }
            }
        }
    }
}

@Composable
fun OfflineBanner(at: Long) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CloudOff, null, Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.offline_cache, java.text.SimpleDateFormat("dd.MM HH:mm").format(java.util.Date(at))), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun ErrorView(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        IconBadge(Icons.Default.ErrorOutline, color = com.samur005.rwxadmin.ui.theme.Mantine.red, size = 64.dp)
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        GradientButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
fun EmptyView(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SectionCard(title: String? = null, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 4.dp, height = 18.dp).background(Depth.accent, RoundedCornerShape(50)))
                    Spacer(Modifier.width(10.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                    action?.invoke()
                }
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
fun InfoRow(label: String, value: String?, mono: Boolean = false, onCopy: Boolean = false) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.42f))
        Text(
            value ?: "—", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.58f),
            fontFamily = if (mono) FiraMono else null, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        if (onCopy && value != null) IconButton(onClick = { copyText(ctx, value) }, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, tint: Color = MaterialTheme.colorScheme.primary) {
    GlassCard(modifier, shape = Depth.tileShape, glow = tint) {
        Column(Modifier.padding(14.dp)) {
            if (icon != null) { IconBadge(icon, tint, 34.dp); Spacer(Modifier.height(10.dp)) }
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

fun statusColor(status: String?): Color = when (status) {
    "ACTIVE", "online" -> Color(0xFF2FE39B)
    "DISABLED", "disabled" -> Color(0xFF8B949E)
    "LIMITED" -> Color(0xFFFFA94D)
    "EXPIRED", "offline" -> Color(0xFFFF6B6B)
    "connecting" -> Color(0xFFFFD43B)
    else -> Color(0xFF74C0FC)
}

@Composable
fun StatusDot(color: Color, size: Int = 10) {
    GlowDot(color, (size * 0.8f).dp)
}

@Composable
fun PlainDot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

@Composable
fun StatusChip(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(50), border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.35f))) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            PlainDot(color, 7)
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String = stringResource(R.string.confirm), destructive: Boolean = true, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirm, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun NumberDialog(title: String, label: String, initial: String = "30", onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { OutlinedTextField(v, { v = it.filter { c -> c.isDigit() || c == '-' } }, label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) },
        confirmButton = { TextButton(onClick = { v.toIntOrNull()?.let { onDismiss(); onConfirm(it) } }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

fun qrBitmap(text: String, size: Int = 720): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val px = IntArray(size * size) { i -> if (m[i % size, i / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
}

@Composable
fun QrDialog(title: String, text: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val bmp = remember(text) { runCatching { qrBitmap(text) }.getOrNull() }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth().aspectRatio(1f).background(Color.White))
                Spacer(Modifier.height(8.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, fontFamily = FiraMono, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        },
        confirmButton = { TextButton(onClick = { shareText(ctx, text) }) { Text(stringResource(R.string.share)) } },
        dismissButton = { TextButton(onClick = { copyText(ctx, text) }) { Text(stringResource(R.string.copy)) } },
    )
}

fun copyText(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("text", text))
    android.widget.Toast.makeText(ctx, ctx.getString(R.string.copied), android.widget.Toast.LENGTH_SHORT).show()
}

fun shareText(ctx: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    ctx.startActivity(Intent.createChooser(i, ctx.getString(R.string.share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Minimal bar chart drawn on Canvas (no third-party chart dependency). */
@Composable
fun BarChart(values: List<Double>, labels: List<String>, modifier: Modifier = Modifier, format: (Double) -> String = { Fmt.bytes(it) }) {
    if (values.isEmpty()) { EmptyView(stringResource(R.string.no_data)); return }
    val color = MaterialTheme.colorScheme.primary
    val maxV = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    var selected by remember(values) { mutableIntStateOf(values.lastIndex) }
    Column(modifier) {
        Text(
            "${labels.getOrNull(selected) ?: ""}: ${format(values.getOrElse(selected) { 0.0 })}",
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(6.dp))
        Canvas(
            Modifier.fillMaxWidth().height(140.dp).pointerTap { x, w ->
                val i = ((x / w) * values.size).toInt().coerceIn(0, values.lastIndex); selected = i
            },
        ) {
            val n = values.size
            val slot = size.width / n
            val bw = (slot * 0.7f).coerceAtLeast(2f)
            values.forEachIndexed { i, v ->
                val h = (v / maxV * (size.height - 4)).toFloat().coerceAtLeast(2f)
                drawRoundRect(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        if (i == selected) listOf(com.samur005.rwxadmin.ui.theme.Mantine.mintLight, color, color.copy(alpha = 0.5f)) else listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.15f)),
                        startY = size.height - h, endY = size.height),
                    topLeft = Offset(i * slot + (slot - bw) / 2, size.height - h),
                    size = Size(bw, h), cornerRadius = CornerRadius(10f, 10f),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(labels.firstOrNull() ?: "", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(labels.lastOrNull() ?: "", style = MaterialTheme.typography.labelSmall)
        }
    }
}

fun Modifier.pointerTap(onTap: (Float, Float) -> Unit): Modifier = this.then(
    Modifier.pointerInputTap(onTap)
)

@Composable
fun <T> DropdownField(label: String, options: List<T>, selected: T?, display: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = selected?.let(display) ?: "", onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) }, modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickableNoRipple { open = true })
        DropdownMenu(open, { open = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(display(o)) }, onClick = { open = false; onSelect(o) }) }
        }
    }
}
