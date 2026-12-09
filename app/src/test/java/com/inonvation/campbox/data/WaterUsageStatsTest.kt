package com.inonvation.campbox.data

import java.math.BigDecimal
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WaterUsageStatsTest {

    /** 固定「现在」：2026-12-09 12:00（周三），避免测试随时间漂移 */
    private fun nowCalendar(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"), Locale.CHINA).apply {
        clear()
        set(2026, Calendar.DECEMBER, 9, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun orderAt(
        time: Calendar,
        originPrice: String = "1.00",
        integralCost: String = "0",
        usageConfirmed: Boolean = true,
    ): OrderHistoryItem = OrderHistoryItem(
        orderNo = "no-${time.timeInMillis}",
        orderId = "order-${time.timeInMillis}",
        goodsName = "开水",
        originPrice = originPrice,
        ticketCost = "-",
        integralCost = integralCost,
        otherPromotions = emptyList(),
        completedAt = time.timeInMillis,
        usageConfirmed = usageConfirmed,
    )

    private fun cal(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"), Locale.CHINA).apply {
            clear()
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }

    @Test
    fun `空订单返回零值`() {
        val stats = WaterUsageStats.from(emptyList(), nowCalendar())
        assertFalse(stats.hasData)
        assertEquals(0, stats.totalCount)
        assertEquals(BigDecimal.ZERO, stats.totalSpending)
        assertEquals(7, stats.daily.size)
        assertEquals(4, stats.buckets.size)
    }

    @Test
    fun `今日本月与累计分开统计`() {
        val orders = listOf(
            orderAt(cal(2026, Calendar.DECEMBER, 9, 8, 30)),   // 今天
            orderAt(cal(2026, Calendar.DECEMBER, 9, 10, 0)),   // 今天
            orderAt(cal(2026, Calendar.DECEMBER, 8, 12, 0)),   // 昨天
            orderAt(cal(2026, Calendar.DECEMBER, 1, 12, 0)),   // 本月初
            orderAt(cal(2026, Calendar.NOVEMBER, 20, 12, 0)),  // 上月
        )
        val stats = WaterUsageStats.from(orders, nowCalendar())
        assertEquals(5, stats.totalCount)
        assertEquals(2, stats.todayCount)
        assertEquals(4, stats.monthCount)
        assertEquals(0, BigDecimal("5.00").compareTo(stats.totalSpending))
        assertEquals(0, BigDecimal("2.00").compareTo(stats.todaySpending))
        assertEquals(0, BigDecimal("4.00").compareTo(stats.monthSpending))
        assertEquals(0, BigDecimal("1.00").compareTo(stats.avgSpending))
    }

    @Test
    fun `未确认订单不计入任何统计`() {
        val orders = listOf(
            orderAt(cal(2026, Calendar.DECEMBER, 9, 8, 0), usageConfirmed = false),
            orderAt(cal(2026, Calendar.DECEMBER, 9, 9, 0)),
        )
        val stats = WaterUsageStats.from(orders, nowCalendar())
        assertEquals(1, stats.totalCount)
        assertEquals(0, BigDecimal("1.00").compareTo(stats.totalSpending))
    }

    @Test
    fun `近7天柱状图按日归档且标签正确`() {
        val orders = listOf(
            orderAt(cal(2026, Calendar.DECEMBER, 9, 8, 0)),   // 今天（周三）
            orderAt(cal(2026, Calendar.DECEMBER, 7, 8, 0)),   // 周一
            orderAt(cal(2026, Calendar.DECEMBER, 3, 8, 0)),   // 6 天前，柱状图最早一天
            orderAt(cal(2026, Calendar.DECEMBER, 2, 8, 0)),   // 7 天前，超出图表
        )
        val stats = WaterUsageStats.from(orders, nowCalendar())
        assertEquals(4, stats.totalCount)
        assertEquals(3, stats.daily.count { it.spending.signum() > 0 })
        assertTrue(stats.daily[6].isToday)
        assertEquals("三", stats.daily[6].label)
        assertEquals("四", stats.daily[0].label)
    }

    @Test
    fun `峰值日与峰值时段标记正确`() {
        val orders = listOf(
            orderAt(cal(2026, Calendar.DECEMBER, 8, 10, 0), originPrice = "4.00"), // 昨天上午，金额最大
            orderAt(cal(2026, Calendar.DECEMBER, 9, 6, 30)),                       // 今天清晨
            orderAt(cal(2026, Calendar.DECEMBER, 9, 7, 30)),                       // 今天清晨
            orderAt(cal(2026, Calendar.DECEMBER, 9, 12, 30)),                      // 今天中午
        )
        val stats = WaterUsageStats.from(orders, nowCalendar())
        assertEquals(5, stats.peakDayIndex) // 昨天：柱状图从 12-03 起，昨天 12-08 在下标 5
        assertEquals(1, stats.peakBucketIndex) // 上午 3 次（6:30、7:30、10:00 都落在 6-12）
        assertEquals(3, stats.buckets[1].count)
    }

    @Test
    fun `时段分桶覆盖全天`() {
        val orders = listOf(
            orderAt(cal(2026, Calendar.DECEMBER, 9, 2, 0)),  // 凌晨
            orderAt(cal(2026, Calendar.DECEMBER, 9, 9, 30)), // 上午
            orderAt(cal(2026, Calendar.DECEMBER, 9, 13, 0)), // 中午
            orderAt(cal(2026, Calendar.DECEMBER, 9, 20, 0)), // 晚上
        )
        val stats = WaterUsageStats.from(orders, nowCalendar())
        assertEquals(listOf(1, 1, 1, 1), stats.buckets.map { it.count })
    }

    @Test
    fun `无数据时峰值为负一`() {
        val stats = WaterUsageStats.from(emptyList(), nowCalendar())
        assertEquals(-1, stats.peakDayIndex)
        assertEquals(-1, stats.peakBucketIndex)
    }
}
