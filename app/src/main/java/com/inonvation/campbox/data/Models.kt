package com.inonvation.campbox.data

import java.math.BigDecimal
import com.squareup.moshi.Json

data class ApiEnvelope<T>(
    val code: Int? = null,
    val msg: String? = null,
    val message: String? = null,
    val data: T? = null,
) {
    fun requireData(): T {
        if (code != null && code != 0 && code != 200) {
            val reason = message ?: msg ?: "请求失败"
            if (TokenExpiredException.isTokenExpired(code, reason)) throw TokenExpiredException(reason)
            throw ApiException(code, reason)
        }
        if (data != null) return data
        val rawMsg = message ?: msg ?: "接口未返回 data"
        if (TokenExpiredException.isTokenExpired(code, rawMsg)) {
            throw TokenExpiredException(rawMsg)
        }
        throw ApiException(code, rawMsg)
    }
}

data class EmptyData(
    val ignored: String? = null,
)

data class LoginData(
    val token: String? = null,
    // 官方 LoginBean 同时包含业务 code 和 token；部分兼容接口会把凭证放在 code。
    val code: String? = null,
    val accessToken: String? = null,
    val authorization: String? = null,
    val jwtToken: String? = null,
) {
    fun resolvedToken(): String? = sequenceOf(token, accessToken, authorization, jwtToken)
        .mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
        .firstOrNull()
        ?: code?.trim()?.takeIf { it.isNotEmpty() && it != "0" && it != "200" }
}

data class DeviceItem(
    val goodsId: String? = null,
    val goodsName: String = "",
    val id: String? = null,
)

data class BalanceData(
    val tokenCoin: String? = null,
    @Json(name = "integral") val integral: String? = null,
    val integralAmount: String? = null,
) {
    val ticketText: String
        get() = tokenCoin?.toDoubleOrNull()?.let { "%.2f".format(it / 100.0) } ?: "-"

    val pointsText: String get() = integral ?: "-"
}

data class SkuData(val skuId: String? = null)

data class ImeiData(
    val imei: String? = null,
)

data class UnlockData(
    val msgId: String? = null,
    val orderNo: String? = null,
)

data class SyncData(
    val workStatus: Int? = null,
    val identify: String? = null,
    // 官方客户端以 status 3/5 判定使用结束，6 时退出状态页；amount 为本单金额（元）。
    val status: Int? = null,
    val amount: String? = null,
)

data class AfterPayCreatingData(
    val orderId: String? = null,
    // 服务端指定的支付方式；官方客户端会把它原样传给 order/sync 触发结算
    val payType: String? = null,
)

// order/sync 响应：code == "0" 表示服务端已受理结算，其余值需重试
data class OrderSyncData(
    val code: String? = null,
    val messageId: String? = null,
)

data class IntegralLimitRule(
    val integralTotal: Int? = null,
    val minUsageCount: Int? = null,
    val isUserIntegral: Boolean? = null,
    val userIntegral: Boolean? = null,
) {
    fun unusedReason(): String? = when {
        integralTotal != null && integralTotal <= 0 -> "暂无可用积分"
        (userIntegral ?: isUserIntegral) == false && minUsageCount != null && minUsageCount > 0 ->
            "平台要求积分满 $minUsageCount 才可使用" + (integralTotal?.let { "（当前 $it）" } ?: "")
        (userIntegral ?: isUserIntegral) == false -> "暂未达到平台积分使用条件"
        else -> null
    }
}

data class OrderDetailData(
    val tradeOrderItem: List<TradeOrderItem> = emptyList(),
    val promotionList: List<PromotionItem> = emptyList(),
    val id: String? = null,
    val orderNo: String? = null,
)

data class TradeOrderItem(
    val originPrice: String? = null,
    // order/list 明细里的实付金额；order/detail 不返回该字段，保持可空
    val realPrice: String? = null,
)

data class PromotionItem(
    val promotionType: Int? = null,
    val discountAmount: String? = null,
)

data class UnlockResult(
    val orderNo: String,
    val orderId: String,
    val originPrice: String,
    val ticketCost: String,
    val integralCost: String,
    val otherPromotions: List<PromotionItem>,
    val completedAt: Long,
    // 非空表示出水成功但账单环节降级（费用以官方账单为准），UI 据此显示提示而非报错
    val note: String? = null,
    val usageConfirmed: Boolean = true,
    // 兼容旧记录字段；旧版换算的积分数不再展示，抵扣金额以 integralCost 为准。
    val pointsUsedPoints: String? = null,
    val pointsUnusedReason: String? = null,
)

// 服务端业务错误（保留 code 供诊断层使用，避免丢失后显示伪造的错误码）
class ApiException(
    val code: Int?,
    message: String,
) : Exception(message)



data class OrderHistoryItem(
    val orderNo: String,
    val orderId: String,
    val goodsName: String,
    val originPrice: String,
    val ticketCost: String,
    val integralCost: String,
    val otherPromotions: List<PromotionItem>,
    val completedAt: Long,
    val usageConfirmed: Boolean = true,
    val note: String? = null,
    val pointsUsedPoints: String? = null,
    val pointsUnusedReason: String? = null,
    // 补查确认服务端无此账单（未支付/支付超时/查无此单）后置 true：不再补查，花费按 0 计
    val abandoned: Boolean = false,
) {
    fun toUnlockResult(): UnlockResult = UnlockResult(
        orderNo = orderNo,
        orderId = orderId,
        originPrice = originPrice,
        ticketCost = ticketCost,
        integralCost = integralCost,
        otherPromotions = otherPromotions,
        completedAt = completedAt,
        note = note,
        usageConfirmed = usageConfirmed,
        pointsUsedPoints = pointsUsedPoints,
        pointsUnusedReason = pointsUnusedReason,
    )
}

// ── order/list（官方「我的订单」接口）响应模型 ──
// 官方以 orderStatus 分页（100=待付款、500=已支付、1000=已完成），displayTag 按类目过滤。
data class OrderListData(
    val items: List<OrderListItem> = emptyList(),
    val total: Int = 0,
)

data class OrderListItem(
    val id: String? = null,
    val orderNo: String? = null,
    // 0=未支付 1=支付超时 2=已支付 3=已完成 4=退款中 5=已退款（官方 OrderMyAdapter 状态表）
    val orderStatus: Int? = null,
    val machineName: String? = null,
    // 设备类目（用于确认导入的是饮水单；字段缺失时不拦截，靠 displayTag 服务端过滤兜底）
    val machineFunctionId: String? = null,
    val machineFunctionName: String? = null,
    val createTime: String? = null,
    val payTime: String? = null,
    val payPrice: String? = null,
    val orderType: Int? = null,
    val combineNo: String? = null,
    val tradeOrderItem: List<TradeOrderItem> = emptyList(),
)

class UnlockException(
    message: String,
    val diagnosis: DiagnosisResult,
    cause: Throwable? = null,
) : Exception(message, cause)

class TokenExpiredException(
    message: String = "登录已失效，请重新登录",
    cause: Throwable? = null,
) : Exception(message, cause) {
    companion object {
        fun isTokenExpired(code: Int?, message: String?): Boolean {
            if (code == 401 || code == 403) return true
            val msg = message?.lowercase() ?: return false
            if (msg.contains("未登录") || msg.contains("未登陆")) return true
            if (msg.contains("请先登录") || msg.contains("请先登陆")) return true
            if (msg.contains("token") && (msg.contains("过期") || msg.contains("无效")
                        || msg.contains("expired") || msg.contains("invalid"))) return true
            return false
        }
    }
}
