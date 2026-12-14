package com.samur005.rwxadmin.net

class ApiException(
    val httpCode: Int,
    val errorCode: String?,
    val serverMessage: String?,
    cause: Throwable? = null,
) : Exception(serverMessage ?: "HTTP $httpCode", cause) {

    /** Human readable message in Russian. */
    fun russian(): String {
        val base = when (httpCode) {
            -1 -> "Нет соединения с панелью"
            -2 -> "Ответ панели не удалось разобрать"
            400 -> "Неверный запрос (400)"
            401 -> "Неверный или просроченный API-токен (401)"
            403 -> "Доступ запрещён (403): проверьте права токена или защиту reverse proxy"
            404 -> "Не найдено (404)"
            409 -> "Конфликт (409): объект уже существует"
            413 -> "Слишком большой запрос (413)"
            422 -> "Ошибка валидации (422)"
            429 -> "Слишком много запросов (429)"
            500 -> "Внутренняя ошибка панели (500)"
            502 -> "Панель недоступна (502 Bad Gateway)"
            503 -> "Сервис недоступен (503)"
            504 -> "Таймаут шлюза (504)"
            else -> "Ошибка HTTP $httpCode"
        }
        val extra = listOfNotNull(errorCode?.takeIf { it.isNotBlank() }, serverMessage?.takeIf { it.isNotBlank() })
            .joinToString(" · ")
        return if (extra.isEmpty()) base else "$base\n$extra"
    }
}

fun Throwable.toRussian(): String = when (this) {
    is ApiException -> russian()
    is java.net.UnknownHostException -> "Не удалось найти хост панели. Проверьте адрес и интернет."
    is java.net.SocketTimeoutException -> "Превышено время ожидания ответа панели"
    is javax.net.ssl.SSLException -> "Ошибка TLS/SSL: " + (message ?: "")
    is java.io.IOException -> "Сетевая ошибка: " + (message ?: javaClass.simpleName)
    is IllegalArgumentException -> "Некорректные данные: " + (message ?: "")
    else -> (message ?: javaClass.simpleName)
}
