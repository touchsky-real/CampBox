package com.inonvation.campbox.data

import android.content.Context
import com.squareup.moshi.Types

/**
 * 本机接水记录存储。
 *
 * 累计值不用「计数器」，而是按单号精确记账（orderNo → 实付金额，弃单记 0）：
 * 计数器模式在明细列表裁剪后无法自愈——一旦某次更新漏加/漏减，漂移将永久保留。
 * 单号记账天然幂等，任何一笔更新重复落库都不会重复计费。
 *
 * 明细列表保留最近 [MAX_HISTORY] 条用于展示；被裁剪的旧订单金额仍在账本里。
 */
class OrderHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("order_history", Context.MODE_PRIVATE)
    private val adapter = MoshiProvider.instance
        .adapter<List<OrderHistoryItem>>(
            Types.newParameterizedType(List::class.java, OrderHistoryItem::class.java),
        )

    @Synchronized
    fun list(): List<OrderHistoryItem> {
        val raw = prefs.getString(KEY_ORDERS, null) ?: return emptyList()
        return runCatching { adapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(item: OrderHistoryItem) {
        val previous = list()
        val next = (previous.filterNot { it.orderNo == item.orderNo } + item)
            .sortedByDescending { it.completedAt }
            .take(MAX_HISTORY)
        prefs.edit()
            .putString(KEY_ORDERS, adapter.toJson(next))
            .putString(ledgerKey(item.orderNo), ledgerAmount(item))
            .apply()
    }

    /**
     * 批量导入官方账单：按 orderNo 去重，只补本机没有的订单，已有记录（含待确认）一律不覆盖。
     * 全部新订单计入账本（包括被裁剪出明细列表的旧订单）。
     */
    @Synchronized
    fun mergeAll(incoming: List<OrderHistoryItem>) {
        val previous = list()
        val fresh = incoming
            .filter { incoming -> previous.none { it.orderNo == incoming.orderNo } }
            .distinctBy { it.orderNo }
        if (fresh.isEmpty()) return
        val editor = prefs.edit()
        val next = (previous + fresh).sortedByDescending { it.completedAt }.take(MAX_HISTORY)
        editor.putString(KEY_ORDERS, adapter.toJson(next))
        for (item in fresh) editor.putString(ledgerKey(item.orderNo), ledgerAmount(item))
        editor.apply()
    }

    /** 直接替换一笔订单（补查回填用），并同步账本 */
    @Synchronized
    fun replace(item: OrderHistoryItem) = add(item)

    /**
     * 累计值：直接由账本汇总。账本为空（老版本升级或账本损坏）时从现存明细重建并回写。
     */
    @Synchronized
    fun totals(): WaterHistoryTotals {
        val ledger = readLedger()
        if (ledger.isEmpty()) {
            val history = list()
            val rebuilt = WaterHistoryTotals.from(history)
            if (history.isNotEmpty()) {
                // 老版本升级：明细一次性迁入账本，之后按单号精确记账
                writeLedger(history.associate { it.orderNo to ledgerAmount(it) })
            }
            return rebuilt
        }
        return sumLedger(ledger)
    }

    /** 重置：明细、账本、开关标记一并清空 */
    @Synchronized
    fun clearAll() {
        prefs.edit().clear().apply()
    }

    // ── 账本（orderNo → "金额|状态"）──

    private fun ledgerKey(orderNo: String) = "$LEDGER_PREFIX$orderNo"

    /** 账本值：弃单记空串（占位表示「已确认服务端无账单」），正常单记实付金额 */
    private fun ledgerAmount(item: OrderHistoryItem): String =
        if (item.abandoned || !item.usageConfirmed || item.originPrice == "-") ""
        else calculateWaterSpending(item.toUnlockResult())

    private fun readLedger(): Map<String, String?> {
        val all = prefs.all
        val result = mutableMapOf<String, String?>()
        for ((key, value) in all) {
            if (key.startsWith(LEDGER_PREFIX) && value is String) {
                result[key.removePrefix(LEDGER_PREFIX)] = value
            }
        }
        return result
    }

    private fun writeLedger(entries: Map<String, String?>) {
        val editor = prefs.edit()
        for ((orderNo, amount) in entries) {
            editor.putString(ledgerKey(orderNo), amount ?: "")
        }
        editor.apply()
    }

    private companion object {
        const val KEY_ORDERS = "orders"
        const val LEDGER_PREFIX = "paid_"
        // 明细上限：官方账单导入后本机明细可到数百条；上限只影响展示，累计在账本里不受影响
        const val MAX_HISTORY = 500
    }
}

/** 账本汇总：空串 = 弃单（确认无账单），不计入；其他值按实付金额累加 */
internal fun sumLedger(ledger: Map<String, String?>): WaterHistoryTotals {
    var count = 0
    var spending = java.math.BigDecimal.ZERO
    for (amount in ledger.values) {
        if (amount.isNullOrEmpty()) continue
        count++
        amount.toBigDecimalOrNull()?.let { spending = spending.add(it) }
    }
    return WaterHistoryTotals(count, spending)
}
