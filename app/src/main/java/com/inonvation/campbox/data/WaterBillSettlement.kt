package com.inonvation.campbox.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "CampBoxBill"

internal fun OrderDetailData.hasBillAmount(): Boolean =
    tradeOrderItem.firstOrNull()?.originPrice?.toBigDecimalOrNull()?.signum()?.let { it >= 0 } == true

/** 已受理订单的账单补查失败不能抹掉使用状态；超时后仍保留已取得的订单 ID。 */
internal suspend fun settleWaterBill(
    createOrder: suspend () -> String?,
    queryDetail: suspend (String) -> OrderDetailData,
    onStep: suspend (String) -> Unit,
    createAttempts: Int,
    detailAttempts: Int,
    queryExisting: suspend () -> OrderDetailData? = { null },
    /** 主动触发服务端结算（order/sync）；返回是否受理成功，支付方式由调用方闭包持有。 */
    triggerSync: suspend () -> Boolean = { false },
    knownOrderId: String = "",
    label: String = "",
    timeoutMillis: Long = 20_000,
    retryMillis: Long = 1_500,
    requestTimeoutMillis: Long = 5_000,
    stopOnTokenExpired: Boolean = false,
): Pair<String, OrderDetailData?> {
    // 官方 PayStateAct 在出账前会主动调 order/sync 催促结算（1 秒节奏，最多 10 次）。
    // 这里随详情轮询补发：实际节奏跟随 retryMillis（1.5s），有效次数被 detailAttempts 封顶，
    // syncAttempts=10 仅作生产路径的上限保护（补查路径 detailAttempts 更大时会先触顶）。
    val syncAttempts = 10
    var syncUsed = 0

    suspend fun pushSync(): Boolean {
        if (syncUsed >= syncAttempts) return false
        syncUsed++
        return try {
            triggerSync()
        } catch (e: CancellationException) {
            throw e
        } catch (e: TokenExpiredException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "order/sync 触发失败（第 $syncUsed 次）: ${e.javaClass.simpleName}: ${e.message}")
            false
        }
    }

    var orderId = knownOrderId
    var detail: OrderDetailData? = null
    suspend fun findExisting(): Boolean {
        try {
            val existing = withTimeoutOrNull(requestTimeoutMillis) { queryExisting() }
            if (existing != null) {
                existing.id?.takeIf { it.isNotBlank() }?.let { orderId = it }
                if (existing.hasBillAmount()) {
                    detail = existing
                    return true
                }
                Log.i(TAG, "按订单号查到账单但金额未出（orderId=$orderId）")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TokenExpiredException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "按订单号查询账单失败: ${e.javaClass.simpleName}: ${e.message}")
        }
        return false
    }
    try {
        withTimeoutOrNull(timeoutMillis) {
            onStep("${label}正在按订单号查询账单")
            if (findExisting()) return@withTimeoutOrNull
            var attempt = 0
            while (orderId.isBlank() && attempt < createAttempts) {
                attempt++
                onStep("${label}正在创建后付订单")
                try {
                    orderId = withTimeoutOrNull(requestTimeoutMillis) { createOrder() }
                        ?.takeIf { it.isNotBlank() }.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: TokenExpiredException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "创建后付订单失败（第 $attempt 次）: ${e.javaClass.simpleName}: ${e.message}")
                }
                // 设备可能已自动结算；建单超时不能阻止读取已经生成的账单。
                if (orderId.isBlank() && findExisting()) return@withTimeoutOrNull
                if (orderId.isBlank() && attempt < createAttempts) {
                    onStep("${label}账单还未生成，稍后重试（$attempt/$createAttempts）")
                    delay(retryMillis)
                }
            }
            attempt = 0
            while (orderId.isNotBlank() && detail == null && attempt < detailAttempts) {
                attempt++
                // 与官方 PayStateAct 一致：出账前先主动触发 order/sync 催促结算。
                pushSync()
                onStep("${label}正在查询订单详情")
                try {
                    detail = withTimeoutOrNull(requestTimeoutMillis) { queryDetail(orderId) }
                        ?.takeIf { it.hasBillAmount() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: TokenExpiredException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "查询订单详情失败（第 $attempt 次，orderId=$orderId）: ${e.javaClass.simpleName}: ${e.message}")
                }
                if (detail == null && findExisting()) return@withTimeoutOrNull
                if (detail == null && attempt < detailAttempts) delay(retryMillis)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: TokenExpiredException) {
        if (stopOnTokenExpired) throw e
        // 开水指令已受理，保留待确认结果，重新登录后可继续补查。
    }
    return orderId to detail
}
