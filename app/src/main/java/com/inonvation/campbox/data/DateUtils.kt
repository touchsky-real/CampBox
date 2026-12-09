package com.inonvation.campbox.data

import java.time.LocalDate

/**
 * 日期工具。统一今日日期字符串格式为 ISO-8601（YYYY-MM-DD）。
 */
object DateUtils {
    /** 今日日期字符串，ISO-8601 格式 YYYY-MM-DD */
    fun today(): String = LocalDate.now().toString()
}
