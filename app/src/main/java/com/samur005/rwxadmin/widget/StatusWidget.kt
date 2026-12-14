package com.samur005.rwxadmin.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.samur005.rwxadmin.MainActivity
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.work.MonitorWorker

/** Home-screen widget: per panel nodes online/total and users online (data written by MonitorWorker). */
class StatusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = context.container.settings
        val data = s.getState("widget")?.let { runCatching { LenientJson.parseToJsonElement(it).list() }.getOrNull() } ?: emptyList()
        val at = s.getState("widget_at")?.toLongOrNull()
        provideContent { Content(context, data, at) }
    }

    @androidx.compose.runtime.Composable
    private fun Content(ctx: Context, data: List<kotlinx.serialization.json.JsonElement>, at: Long?) {
        val bg = ColorProvider(Color(0xFF020516))
        val fg = ColorProvider(Color(0xFFC9D1D9))
        val mint = ColorProvider(Color(0xFF03D7B3))
        val red = ColorProvider(Color(0xFFFF6B6B))
        Column(
            GlanceModifier.fillMaxSize().background(bg).cornerRadius(16.dp).padding(12.dp).clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(R.drawable.app_logo), null, GlanceModifier.size(22.dp))
                Spacer(GlanceModifier.width(8.dp))
                Text("RW-X", style = TextStyle(color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp), modifier = GlanceModifier.defaultWeight())
                Text("⟳", style = TextStyle(color = mint, fontSize = 18.sp), modifier = GlanceModifier.clickable(actionRunCallback<RefreshAction>()))
            }
            Spacer(GlanceModifier.height(6.dp))
            if (data.isEmpty()) Text(ctx.getString(R.string.widget_empty), style = TextStyle(color = fg, fontSize = 12.sp))
            data.forEach { p ->
                Text(p["panel"].str ?: "", style = TextStyle(color = mint, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                val err = p["error"].str
                if (err != null) Text(err.take(80), style = TextStyle(color = red, fontSize = 11.sp))
                else {
                    val on = p["nodesOnline"].int ?: 0; val tot = p["nodesTotal"].int ?: 0
                    Text(
                        "${ctx.getString(R.string.widget_nodes)}: $on/$tot   ${ctx.getString(R.string.widget_online)}: ${p["usersOnline"].long ?: "—"}",
                        style = TextStyle(color = if (on < tot) red else fg, fontSize = 13.sp),
                    )
                    val down = p["down"].list().mapNotNull { it.str }
                    if (down.isNotEmpty()) Text("↓ " + down.joinToString(", "), style = TextStyle(color = red, fontSize = 11.sp), maxLines = 2)
                }
                Spacer(GlanceModifier.height(4.dp))
            }
            if (at != null) Text(
                ctx.getString(R.string.widget_updated, java.text.SimpleDateFormat("HH:mm").format(java.util.Date(at))),
                style = TextStyle(color = ColorProvider(Color(0xFF8B949E)), fontSize = 10.sp),
            )
        }
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        MonitorWorker.runNow(context)
    }
}

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatusWidget()
}
