package com.samur005.rwxadmin.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.samur005.rwxadmin.MainActivity
import com.samur005.rwxadmin.R

object Notifications {
    const val CH_NODES = "nodes"
    const val CH_USERS = "users"

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_NODES, ctx.getString(R.string.ch_nodes), NotificationManager.IMPORTANCE_HIGH).apply { description = ctx.getString(R.string.ch_nodes_desc) })
        nm.createNotificationChannel(NotificationChannel(CH_USERS, ctx.getString(R.string.ch_users), NotificationManager.IMPORTANCE_DEFAULT).apply { description = ctx.getString(R.string.ch_users_desc) })
    }

    fun show(ctx: Context, channel: String, id: Int, title: String, text: String, route: String? = null) {
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (route != null) putExtra(MainActivity.EXTRA_ROUTE, route)
        }
        val pi = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setColor(0xFF03D7B3.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }
}
