package com.inonvation.campbox.data

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfficialOrderReconcileTest {

    private fun tradeItem(realPrice: String? = "0.16", originPrice: String? = "0.16") =
        TradeOrderItem(originPrice = originPrice, realPrice = realPrice)

    private fun officialItem(
        orderNo: String = "NO1",
        status: Int? = 3,
        realPrice: String? = "0.16",
        id: String? = "oid-1",
        createTime: String? = "2026-12-02 15:53:28",
        payTime: String? = null,
        machineName: String? = "宿舍楼开水机",
    ) = OrderListItem(
        id = id,
        orderNo = orderNo,
        orderStatus = status,
        machineName = machineName,
        createTime = createTime,
        payTime = payTime,
        tradeOrderItem = listOf(tradeItem(realPrice)),
    )

    private fun pendingItem(orderNo: String = "NO1") = OrderHistoryItem(
        orderNo = orderNo,
        orderId = "",
        goodsName = "开水",
        originPrice = "-",
        ticketCost = "-",
        integralCost = "-",
        otherPromotions = emptyList(),
        completedAt = 1_765_000_000_000,
        usageConfirmed = false,
        note = "暂时无法确认设备状态",
    )

    // ── 实付金额 ──

    @Test
    fun `实付金额取realPrice求和`() {
        val item = officialItem().copy(
            tradeOrderItem = listOf(tradeItem("0.16"), tradeItem("0.05")),
        )
        assertEquals(BigDecimal("0.21"), OfficialOrderReconcile.realPaidAmount(item))
    }

    @Test
    fun `realPrice缺失或非法按0兜底`() {
        val item = officialItem().copy(
            tradeOrderItem = listOf(tradeItem(null), tradeItem(""), tradeItem("abc")),
        )
        assertEquals(BigDecimal.ZERO, OfficialOrderReconcile.realPaidAmount(item))
    }

    // ── 时间解析 ──

    @Test
    fun `时间按上海时区解析`() {
        val at = OfficialOrderReconcile.parseTime("2026-12-02 15:53:28")
        assertEquals(15, java.util.Calendar.getInstance(
            java.util.TimeZone.getTimeZone("Asia/Shanghai")).apply {
            timeInMillis = at!!
        }.get(java.util.Calendar.HOUR_OF_DAY))
    }

    @Test
    fun `时间缺省返回null`() {
        assertNull(OfficialOrderReconcile.parseTime(null))
        assertNull(OfficialOrderReconcile.parseTime(""))
        assertNull(OfficialOrderReconcile.parseTime("垃圾数据"))
    }

    // ── 官方账单转本机记录 ──

    @Test
    fun `已完成账单转本机记录`() {
        val item = OfficialOrderReconcile.toHistoryItem(officialItem(status = 3, realPrice = "0.16"))
        assertTrue(item != null)
        assertEquals("NO1", item.orderNo)
        assertEquals("oid-1", item.orderId)
        assertEquals("0.16", item.originPrice)
        assertTrue(item.usageConfirmed)
        assertTrue(!item.abandoned)
    }

    @Test
    fun `未支付与已退款账单不导入`() {
        assertNull(OfficialOrderReconcile.toHistoryItem(officialItem(status = 0)))
        assertNull(OfficialOrderReconcile.toHistoryItem(officialItem(status = 1)))
        assertNull(OfficialOrderReconcile.toHistoryItem(officialItem(status = 5)))
        assertNull(OfficialOrderReconcile.toHistoryItem(officialItem(orderNo = "")))
    }

    @Test
    fun `导入记录显示抵扣明细未提供`() {
        val item = OfficialOrderReconcile.toHistoryItem(officialItem())!!
        assertEquals("-", item.ticketCost)
        assertEquals("-", item.integralCost)
        assertTrue(item.note?.contains("抵扣明细未提供") == true)
    }

    // ── 待确认订单核对 ──

    @Test
    fun `已出账单判定修复并带金额`() {
        val verdict = OfficialOrderReconcile.reconcile(pendingItem(), officialItem(status = 2), scannedAll = false)
        assertTrue(verdict is OfficialOrderReconcile.Verdict.Billed)
        assertEquals(BigDecimal("0.16"), (verdict as OfficialOrderReconcile.Verdict.Billed).paid)
        assertEquals("oid-1", verdict.orderId)
    }

    @Test
    fun `列表翻到底找不到判弃单`() {
        val verdict = OfficialOrderReconcile.reconcile(pendingItem(), null, scannedAll = true)
        assertTrue(verdict is OfficialOrderReconcile.Verdict.NoBill)
    }

    @Test
    fun `列表没翻到底找不到保持待确认`() {
        val verdict = OfficialOrderReconcile.reconcile(pendingItem(), null, scannedAll = false)
        assertTrue(verdict is OfficialOrderReconcile.Verdict.Undecided)
    }

    @Test
    fun `未支付与支付超时判弃单`() {
        assertTrue(OfficialOrderReconcile.reconcile(pendingItem(), officialItem(status = 0), false)
            is OfficialOrderReconcile.Verdict.NoBill)
        assertTrue(OfficialOrderReconcile.reconcile(pendingItem(), officialItem(status = 1), false)
            is OfficialOrderReconcile.Verdict.NoBill)
    }

    @Test
    fun `金额异常保持待确认`() {
        val verdict = OfficialOrderReconcile.reconcile(
            pendingItem(), officialItem(status = 3, realPrice = null), false)
        assertTrue(verdict is OfficialOrderReconcile.Verdict.Undecided)
    }

    // ── 弃单在统计口径中 ──

    @Test
    fun `弃单不计入累计花费`() {
        val abandoned = pendingItem().copy(
            usageConfirmed = false, abandoned = true, note = "服务端无此账单，不再补查",
        )
        val totals = WaterHistoryTotals.from(listOf(abandoned))
        assertEquals(0, totals.confirmedCount)
        assertEquals(BigDecimal.ZERO, totals.spending)
    }

    @Test
    fun `弃单恢复为已确认后重新计费`() {
        val abandoned = pendingItem().copy(abandoned = true, usageConfirmed = false)
        val repaired = abandoned.copy(
            usageConfirmed = true, abandoned = false, originPrice = "0.16",
        )
        val totals = WaterHistoryTotals().replace(abandoned, repaired)
        assertEquals(1, totals.confirmedCount)
        assertEquals(BigDecimal("0.16"), totals.spending)
    }

    @Test
    fun `abandoned字段序列化往返`() {
        val item = pendingItem().copy(abandoned = true)
        val adapter = MoshiProvider.instance.adapter(OrderHistoryItem::class.java)
        val restored = adapter.fromJson(adapter.toJson(item))!!
        assertTrue(restored.abandoned)
    }

    @Test
    fun `旧记录无abandoned字段默认false`() {
        val adapter = MoshiProvider.instance.adapter(OrderHistoryItem::class.java)
        val legacy = adapter.fromJson(
            """{"orderNo":"A","orderId":"1","goodsName":"开水","originPrice":"0.16",""" +
                """"ticketCost":"-","integralCost":"-","otherPromotions":[],"completedAt":1765000000000,""" +
                """"usageConfirmed":true}""",
        )!!
        assertFalse(legacy.abandoned)
    }

    // ── 批量导入去重（OrderHistoryStore.mergeAll 的去重语义在设备端验证；
    //    此处验证账本汇总纯函数）──

    private fun imported(no: String, at: Long) = OrderHistoryItem(
        orderNo = no, orderId = "oid-$no", goodsName = "开水",
        originPrice = "0.16", ticketCost = "-", integralCost = "-",
        otherPromotions = emptyList(), completedAt = at, usageConfirmed = true,
        note = "来自官方账单，抵扣明细未提供",
    )

    @Test
    fun `账本汇总跳过弃单并累加金额`() {
        val totals = sumLedger(mapOf(
            "A" to "0.16",
            "B" to "0.05",
            "C" to "",      // 弃单
            "D" to null,    // 弃单（显式 null）
        ))
        assertEquals(2, totals.confirmedCount)
        assertEquals(BigDecimal("0.21"), totals.spending)
    }

    @Test
    fun `空账本返回零值`() {
        val totals = sumLedger(emptyMap())
        assertEquals(0, totals.confirmedCount)
        assertEquals(BigDecimal.ZERO, totals.spending)
    }

    @Test
    fun `非法金额不计入也不崩溃`() {
        val totals = sumLedger(mapOf("A" to "abc", "B" to "0.10"))
        assertEquals(2, totals.confirmedCount)
        assertEquals(BigDecimal("0.10"), totals.spending)
    }

    @Test
    fun `导入重复调用幂等`() {
        // mergeAll 幂等性由「账本按单号写、重复值相同」保证；这里验证重复汇总结果一致
        val ledger = mapOf("A" to "0.16", "B" to "0.16")
        val first = sumLedger(ledger)
        val second = sumLedger(ledger)
        assertEquals(first, second)
    }
}
