package com.inonvation.campbox.data

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 官方 order/list（我的订单）与本机接水记录之间的核对与换算。
 * 纯函数 + 固定时区，便于单元测试。
 *
 * 官方状态表（OrderMyAdapter 反编译）：0=未支付 1=支付超时 2=已支付 3=已完成 4=退款中 5=已退款。
 */
object OfficialOrderReconcile {
    /** 服务端已出账的状态：2 已支付、3 已完成（历史订单主要落在这两个状态） */
    private val BILLED_STATUS = setOf(2, 3)

    /** 服务端明确不会有账单的状态：0 未支付、1 支付超时、5 已退款 */
    private val UNBILLED_STATUS = setOf(0, 1, 5)

    // 官方 createTime 格式固定为 yyyy-MM-dd HH:mm:ss（App 内 DateUtils 同款格式）
    private fun timeFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).apply {
            timeZone = java.util.TimeZone.getTimeZone("Asia/Shanghai")
        }

    /** 官方实付口径（列表页「实付」）：明细 realPrice 求和，缺项按 0 兜底 */
    fun realPaidAmount(item: OrderListItem): BigDecimal =
        item.tradeOrderItem
            .mapNotNull { it.realPrice?.takeIf { v -> v.isNotBlank() }?.toBigDecimalOrNull() }
            .fold(BigDecimal.ZERO, BigDecimal::add)

    /** 明细里是否至少有一项可解析的实付金额；全部缺失时金额未知，不能当 0 元处理 */
    fun hasRealPrice(item: OrderListItem): Boolean =
        item.tradeOrderItem.any { it.realPrice?.takeIf { v -> v.isNotBlank() }?.toBigDecimalOrNull() != null }

    fun parseTime(value: String?): Long? {
        val text = value?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { timeFormat().parse(text)?.time }.getOrNull()
    }

    /**
     * 官方账单 → 本机记录。非饮水类目（displayTag 过滤前的脏数据）与已退款单跳过。
     * 列表接口只有实付金额，没有抵扣明细，所以 originPrice 记实付、小票/积分显示为「未显示抵扣」。
     * 状态未出账或金额全部不可解析时返回 null。
     */
    fun toHistoryItem(item: OrderListItem): OrderHistoryItem? {
        val orderNo = item.orderNo?.takeIf { it.isNotBlank() } ?: return null
        val status = item.orderStatus ?: return null
        val at = parseTime(item.payTime) ?: parseTime(item.createTime) ?: return null
        if (status !in BILLED_STATUS) return null
        if (!hasRealPrice(item)) return null
        val paid = realPaidAmount(item)
        return OrderHistoryItem(
            orderNo = orderNo,
            orderId = item.id ?: "",
            goodsName = item.machineName?.takeIf { it.isNotBlank() } ?: "接水订单",
            originPrice = paid.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString(),
            ticketCost = "-",
            integralCost = "-",
            otherPromotions = emptyList(),
            completedAt = at,
            usageConfirmed = true,
            note = "来自官方账单，抵扣明细未提供",
        )
    }

    /** 待确认/未出账单的核对结果 */
    sealed class Verdict {
        /** 服务端已出账：携带实付金额与本机 orderId 空缺时的订单 ID */
        data class Billed(val paid: BigDecimal, val orderId: String) : Verdict()

        /** 服务端明确没有账单（未支付/支付超时/已退款/查无此单），不再补查 */
        data object NoBill : Verdict()

        /** 账单状态未明（已支付但金额未出等），保持待确认下次再查 */
        data object Undecided : Verdict()
    }

    /**
     * 用官方列表核对本机一笔待确认订单。
     * official == null：分页里没有这单。scannedAll（已翻到列表末尾）时判查无此单，
     * 未翻到底时只查了最近一段，判 Undecided 留待下次。
     */
    fun reconcile(item: OrderHistoryItem, official: OrderListItem?, scannedAll: Boolean): Verdict {
        val status = official?.orderStatus
        val orderNo = official?.orderNo
        if (official == null || orderNo.isNullOrBlank() || status == null) {
            return if (scannedAll) Verdict.NoBill else Verdict.Undecided
        }
        if (status in UNBILLED_STATUS) return Verdict.NoBill
        if (status !in BILLED_STATUS) return Verdict.Undecided
        // 状态已出账但金额全缺（列表未刷出明细）：按未决处理，不能当 0 元落库
        if (!hasRealPrice(official)) return Verdict.Undecided
        val paid = realPaidAmount(official)
        if (paid.signum() < 0) return Verdict.Undecided
        return Verdict.Billed(paid, official.id ?: item.orderId)
    }
}
