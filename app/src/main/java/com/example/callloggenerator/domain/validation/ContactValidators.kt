package com.example.callloggenerator.domain.validation

fun validateContactName(value: String): String? =
    if (value.isBlank()) "请输入联系人姓名" else null

fun validatePhoneNumber(value: String): String? = when {
    value.isBlank() -> "请输入电话号码"
    value.count(Char::isDigit) < 3 -> "电话号码至少需要 3 位数字"
    else -> null
}
