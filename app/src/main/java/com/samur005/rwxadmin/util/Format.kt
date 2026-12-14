package com.samur005.rwxadmin.util

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object Fmt {
    private val dt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale("ru"))
    private val d = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale("ru"))

    fun bytes(v: Double?): String {
        if (v == null) return "—"
        var x = v
        val units = listOf("Б", "КБ", "МБ", "ГБ", "ТБ", "ПБ")
        var i = 0
        while (abs(x) >= 1024 && i < units.lastIndex) { x /= 1024; i++ }
        return if (i == 0) "%.0f %s".format(x, units[i]) else "%.2f %s".format(Locale.US, x, units[i])
    }
    fun bytes(v: Long?): String = bytes(v?.toDouble())
    fun bytes(v: String?): String = bytes(v?.toDoubleOrNull())

    fun parse(iso: String?): Instant? = iso?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() ?: runCatching { Instant.parse(it) }.getOrNull() }

    fun dateTime(iso: String?): String = parse(iso)?.atZone(ZoneId.systemDefault())?.format(dt) ?: (iso ?: "—")
    fun date(iso: String?): String = parse(iso)?.atZone(ZoneId.systemDefault())?.format(d) ?: (iso ?: "—")

    fun relative(iso: String?): String {
        val t = parse(iso) ?: return "никогда"
        val sec = (System.currentTimeMillis() - t.toEpochMilli()) / 1000
        return when {
            sec < 0 -> "через " + span(-sec)
            sec < 60 -> "только что"
            else -> span(sec) + " назад"
        }
    }

    fun span(sec: Long): String = when {
        sec < 3600 -> "${sec / 60} мин"
        sec < 86400 -> "${sec / 3600} ч"
        else -> "${sec / 86400} дн"
    }

    fun daysLeft(iso: String?): Long? = parse(iso)?.let { (it.toEpochMilli() - System.currentTimeMillis()) / 86_400_000L }

    fun uptime(sec: Double?): String {
        if (sec == null) return "—"
        val s = sec.toLong()
        val dd = s / 86400; val h = (s % 86400) / 3600; val m = (s % 3600) / 60
        return if (dd > 0) "${dd}д ${h}ч" else "${h}ч ${m}м"
    }

    fun isoDay(daysAgo: Long): String = LocalDate.now().minusDays(daysAgo).toString()

    fun flag(cc: String?): String {
        val c = cc?.uppercase()?.takeIf { it.length == 2 && it.all { ch -> ch in 'A'..'Z' } } ?: return "🌐"
        return String(Character.toChars(0x1F1E6 + (c[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (c[1] - 'A')))
    }

    fun gbToBytes(gb: String): Long? = gb.replace(',', '.').trim().toDoubleOrNull()?.let { (it * 1024 * 1024 * 1024).toLong() }
    fun bytesToGb(b: Long?): String = if (b == null || b == 0L) "" else "%.2f".format(Locale.US, b / 1073741824.0).trimEnd('0').trimEnd('.')

    val STATUS_RU = mapOf("ACTIVE" to "Активен", "DISABLED" to "Отключён", "LIMITED" to "Лимит", "EXPIRED" to "Истёк")
    val STRATEGY_RU = mapOf("NO_RESET" to "Без сброса", "DAY" to "Ежедневно", "WEEK" to "Еженедельно", "MONTH" to "Ежемесячно", "MONTH_ROLLING" to "Скользящий месяц")
}
