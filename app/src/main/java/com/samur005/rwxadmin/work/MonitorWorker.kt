package com.samur005.rwxadmin.work

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.*
import com.samur005.rwxadmin.R
import com.samur005.rwxadmin.container
import com.samur005.rwxadmin.data.Panel
import com.samur005.rwxadmin.net.*
import com.samur005.rwxadmin.util.Fmt
import com.samur005.rwxadmin.widget.StatusWidget
import kotlinx.serialization.json.*
import java.util.concurrent.TimeUnit

/** Periodic background check: node up/down, expiring users, traffic thresholds; refreshes the home-screen widget. */
class MonitorWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        val s = c.settings
        val summaries = mutableListOf<JsonObject>()
        for (panel in c.store.panels.value) {
            runCatching { summaries += checkPanel(panel, notify = panel.monitor && s.monitoringEnabled) }
                .onFailure { summaries += jsonOf("panel" to panel.name, "error" to it.toRussian()) }
        }
        s.putState("widget", JsonArray(summaries).toString())
        s.putState("widget_at", System.currentTimeMillis().toString())
        runCatching { StatusWidget().updateAll(applicationContext) }
        return Result.success()
    }

    private suspend fun checkPanel(panel: Panel, notify: Boolean): JsonObject {
        val c = applicationContext.container
        val s = c.settings
        val nodes = c.api.call(panel, "GET", "/api/nodes").data.unwrap().list()
        val online = runCatching { c.api.call(panel, "GET", "/api/system/stats").data.unwrap()["onlineStats"]["onlineNow"].long }.getOrNull()
        // --- node transitions ---
        val prevKey = "nodes_" + panel.id
        val prev = s.getState(prevKey)?.let { runCatching { LenientJson.parseToJsonElement(it).obj }.getOrNull() } ?: JsonObject(emptyMap())
        val now = buildJsonObject { nodes.forEach { n -> put(n["uuid"].str ?: "", JsonPrimitive(n["isDisabled"].bool != true && n["isConnected"].bool == true)) } }
        if (notify && s.notifyNodes && prev.isNotEmpty()) {
            nodes.forEach { n ->
                val u = n["uuid"].str ?: return@forEach
                if (n["isDisabled"].bool == true) return@forEach
                val was = prev[u].bool ?: return@forEach
                val isUp = now[u].bool == true
                val title = "${Fmt.flag(n["countryCode"].str)} ${n["name"].str}"
                if (was && !isUp) Notifications.show(applicationContext, Notifications.CH_NODES, (panel.id + u).hashCode(),
                    applicationContext.getString(R.string.n_node_down, title), "${panel.name}: ${n["lastStatusMessage"].str ?: ""}", "node/$u")
                if (!was && isUp) Notifications.show(applicationContext, Notifications.CH_NODES, (panel.id + u).hashCode(),
                    applicationContext.getString(R.string.n_node_up, title), panel.name, "node/$u")
            }
        }
        s.putState(prevKey, now.toString())

        // --- users: expiry & traffic (scan up to 1000 users, sorted by expiry) ---
        if (notify && (s.notifyExpiry || s.notifyTraffic)) runCatching {
            val q = mapOf(
                "start" to "0", "size" to "1000",
                "filters" to "[{\"id\":\"status\",\"value\":\"ACTIVE\"}]",
                "sorting" to "[{\"id\":\"expireAt\",\"desc\":false}]",
            )
            val users = c.api.call(panel, "GET", "/api/users", q, useCache = false).data.unwrap()["users"].list()
            val today = java.time.LocalDate.now().toString()
            val notifiedKey = "notified_" + panel.id
            val notified = (s.getState(notifiedKey) ?: "").split(',').filter { it.startsWith(today) }.toMutableSet()
            val expiring = mutableListOf<String>(); val traffic = mutableListOf<String>()
            for (u in users) {
                val name = u["username"].str ?: continue
                val dl = Fmt.daysLeft(u["expireAt"].str)
                if (s.notifyExpiry && dl != null && dl in 0..s.expiryDays.toLong() && notified.add("$today:e:$name")) expiring += "$name (${dl} дн)"
                val lim = u["trafficLimitBytes"].double ?: 0.0
                val used = u["userTraffic"]["usedTrafficBytes"].double ?: 0.0
                if (s.notifyTraffic && lim > 0 && used / lim * 100 >= s.trafficPercent && notified.add("$today:t:$name")) traffic += "$name ${(used / lim * 100).toInt()}%"
            }
            if (expiring.isNotEmpty()) Notifications.show(applicationContext, Notifications.CH_USERS, ("e" + panel.id).hashCode(),
                applicationContext.getString(R.string.n_expiry_title, expiring.size), panel.name + ": " + expiring.take(15).joinToString(", "), "users")
            if (traffic.isNotEmpty()) Notifications.show(applicationContext, Notifications.CH_USERS, ("t" + panel.id).hashCode(),
                applicationContext.getString(R.string.n_traffic_title, traffic.size), panel.name + ": " + traffic.take(15).joinToString(", "), "users")
            s.putState(notifiedKey, notified.joinToString(","))
        }
        return jsonOf(
            "panel" to panel.name,
            "nodesOnline" to nodes.count { it["isConnected"].bool == true && it["isDisabled"].bool != true },
            "nodesTotal" to nodes.count { it["isDisabled"].bool != true },
            "usersOnline" to online,
            "down" to nodes.filter { it["isDisabled"].bool != true && it["isConnected"].bool != true }.map { it["name"].str ?: "" },
        )
    }

    companion object {
        private const val NAME = "rwx-monitor"

        fun schedule(ctx: Context) {
            val s = ctx.container.settings
            val wm = WorkManager.getInstance(ctx)
            val req = PeriodicWorkRequestBuilder<MonitorWorker>(s.monitorIntervalMin.coerceAtLeast(15).toLong(), TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        fun runNow(ctx: Context) {
            WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<MonitorWorker>().build())
        }
    }
}
