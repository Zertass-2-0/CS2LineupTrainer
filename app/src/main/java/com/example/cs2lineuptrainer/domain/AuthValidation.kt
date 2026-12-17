package com.example.cs2lineuptrainer.domain

// Проверка полей форм входа и регистрации. Чистые функции: возвращают текст ошибки или null, если всё хорошо.
// Серверные проверки (например, «почта уже занята») приходят отдельно из Firebase.

const val MIN_PASSWORD_LENGTH = 6
const val MAX_NAME_LENGTH = 30

private val EmailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")

fun validateEmail(email: String): String? = when {
    email.isBlank() -> "Введите почту"
    !EmailPattern.matches(email.trim()) -> "Некорректная почта"
    else -> null
}

fun validatePassword(password: String): String? = when {
    password.isEmpty() -> "Введите пароль"
    password.length < MIN_PASSWORD_LENGTH -> "Пароль: не меньше $MIN_PASSWORD_LENGTH символов"
    else -> null
}

// Имя необязательное, но не длиннее MAX_NAME_LENGTH.
fun validateName(name: String): String? =
    if (name.trim().length > MAX_NAME_LENGTH) "Имя: не больше $MAX_NAME_LENGTH символов" else null
