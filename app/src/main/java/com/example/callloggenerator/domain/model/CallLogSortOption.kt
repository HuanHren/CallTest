package com.example.callloggenerator.domain.model

enum class CallLogSortOption(val label: String) {
    TIME_DESC("最新时间"),
    TIME_ASC("时间升序"),
    NAME_ASC("联系人 A-Z"),
    NAME_DESC("联系人 Z-A"),
    DURATION_DESC("通话时长最长"),
    DURATION_ASC("通话时长最短")
}
