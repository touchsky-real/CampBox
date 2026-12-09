package com.inonvation.campbox.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

/** 单日柱状图数据 */
data class WaterDayBar(
    val label: String,
    val spending: BigDecimal,
    val isToday: Boolean,
)

    /** 接水时段分布数据；label 形如「9-12 点」 */
    data class WaterTimeBucket(
        val label: String,
        val count: Int,
        val spending: BigDecimal,
    )

/**
 * 本机用水统计：全部由本地订单推导，与「累计花费」同源同生命周期（退出登录即清空）。
 * 纯函数计算，now 由调用方传入以便测试。
 */
data class WaterUsageStats(
    val totalSpending: BigDecimal = BigDecimal.ZERO,
    val totalCount: Int = 0,
    val todaySpending: BigDecimal = BigDecimal.ZERO,
    val todayCount: Int = 0,
    val monthSpending: BigDecimal = BigDecimal.ZERO,
    val monthCount: Int = 0,
    /** 平均每次实际花费，两位小数 */
    val avgSpending: BigDecimal = BigDecimal.ZERO,
    /** 近 7 天柱状图，从 6 天前到今天 */
    val daily: List<WaterDayBar> = emptyList(),
    /** 接水时段分布：0-5 / 5-9 / 9-12 / 12-14 / 14-18 / 18-24（小时区间，左闭右开） */
    val buckets: List<WaterTimeBucket> = emptyList(),
) {
    val hasData: Boolean get() = totalCount > 0

    /** 花费最高的一天下标；没有非零数据时为 -1 */
    val peakDayIndex: Int
        get() = daily.indices.filter { daily[it].spending.signum() > 0 }
            .maxByOrNull { daily[it].spending } ?: -1

    /** 接水最多的时段下标；没有记录时为 -1 */
    val peakBucketIndex: Int
        get() = buckets.indices.filter { buckets[it].count > 0 }
            .maxByOrNull { buckets[it].count } ?: -1

    companion object {
        private const val DAY_MILLIS = 86_400_000L
        private val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")
        // 时段划分与边界一致：凌晨<5、清晨<9、上午<12、中午<14、下午<18、其余为晚上
        private val BUCKET_LABELS = listOf("0-5 点", "5-9 点", "9-12 点", "12-14 点", "14-18 点", "18-24 点")

        fun from(orders: List<OrderHistoryItem>, now: Calendar): WaterUsageStats {
            fun dayStartOf(modify: (Calendar) -> Unit): Long {
                val c = (now.clone() as Calendar)
                c.set(Calendar.HOUR_OF_DAY, 0)
                c.set(Calendar.MINUTE, 0)
                c.set(Calendar.SECOND, 0)
                c.set(Calendar.MILLISECOND, 0)
                modify(c)
                return c.timeInMillis
            }
            val todayStart = dayStartOf { }
            val monthStart = dayStartOf { it.set(Calendar.DAY_OF_MONTH, 1) }
            val dailyStarts = (6 downTo 0).map { todayStart - it * DAY_MILLIS }

            val daily = dailyStarts.mapIndexed { index, start ->
                val cal = (now.clone() as Calendar)
                cal.timeInMillis = start
                WaterDayBar(
                    label = WEEKDAY_LABELS[(cal.get(Calendar.DAY_OF_WEEK) + 5) % 7],
                    spending = BigDecimal.ZERO,
                    isToday = index == 6,
                )
            }.toMutableList()
            val buckets = BUCKET_LABELS.map { WaterTimeBucket(it, 0, BigDecimal.ZERO) }.toMutableList()

            var total = BigDecimal.ZERO
            var totalCount = 0
            var todaySpending = BigDecimal.ZERO
            var todayCount = 0
            var monthSpending = BigDecimal.ZERO
            var monthCount = 0

            for (order in orders) {
                // 与「累计花费」口径一致：只统计已确认订单，账单待确认的不算钱也不算次数
                if (!order.usageConfirmed || order.abandoned) continue
                val expense = order.expenseForStats()
                total = total.add(expense)
                totalCount++
                val at = order.completedAt
                if (at >= todayStart) {
                    todaySpending = todaySpending.add(expense)
                    todayCount++
                }
                if (at >= monthStart) {
                    monthSpending = monthSpending.add(expense)
                    monthCount++
                }
                val dayIndex = ((at - dailyStarts[0]) / DAY_MILLIS).toInt()
                if (dayIndex in daily.indices) {
                    daily[dayIndex] = daily[dayIndex].copy(spending = daily[dayIndex].spending.add(expense))
                }
                val hour = (now.clone() as Calendar).apply { timeInMillis = at }.get(Calendar.HOUR_OF_DAY)
                val bucketIndex = when {
                    hour < 5 -> 0
                    hour < 9 -> 1
                    hour < 12 -> 2
                    hour < 14 -> 3
                    hour < 18 -> 4
                    else -> 5
                }
                buckets[bucketIndex] = buckets[bucketIndex].let {
                    it.copy(count = it.count + 1, spending = it.spending.add(expense))
                }
            }

            val avg = if (totalCount == 0) BigDecimal.ZERO
            else total.divide(totalCount.toBigDecimal(), 2, RoundingMode.HALF_UP)

            return WaterUsageStats(
                totalSpending = total,
                totalCount = totalCount,
                todaySpending = todaySpending,
                todayCount = todayCount,
                monthSpending = monthSpending,
                monthCount = monthCount,
                avgSpending = avg,
                daily = daily,
                buckets = buckets,
            )
        }
    }
}

/** 统计口径的单笔实际花费：与 WaterHistoryTotals 相同，小票支付计入支出 */
private fun OrderHistoryItem.expenseForStats(): BigDecimal =
    calculateWaterSpending(toUnlockResult()).toBigDecimalOrNull() ?: BigDecimal.ZERO

internal fun BigDecimal.moneyText(): String = setScale(2, RoundingMode.HALF_UP).toPlainString()
