package com.inonvation.campbox.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.math.BigDecimal

class NotLoggedInException(message: String = "请先登录") : Exception(message)

/**
 * 服务端受理登录（code=0）但未返回任何凭证字段时的用户提示。
 * code=0 时服务端也可能在 message 附带原因（如风控文案），拼进错误便于用户截图排查。
 */
internal fun loginNoCredentialMessage(resp: ApiEnvelope<*>): String = buildString {
    append("服务端受理了登录请求但未返回凭证，请稍后重试，或先用官方胖乖生活 App 登录一次")
    resp.message?.takeIf { it.isNotBlank() }?.let { append("（服务端提示：$it）") }
}

class AppRepository(
    private val tokenStore: TokenStore,
    private val orderHistoryStore: OrderHistoryStore,
    private val locationProvider: WaterLocationProvider? = null,
    deviceIdProvider: () -> String? = { null },
) {
    private val api: DeviceApi

    init {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = HttpClientProvider.client.newBuilder()
            .addInterceptor(HeaderInterceptor({ tokenStore.readToken() }, deviceIdProvider))
            .addInterceptor(logging)
            .retryOnConnectionFailure(false)
            .build()
        api = Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(MoshiProvider.instance))
            .build()
            .create(DeviceApi::class.java)
    }

    fun localToken(): String? = tokenStore.readToken()
    fun saveToken(token: String) = tokenStore.saveToken(token)
    fun clearToken() = tokenStore.clear()
    fun readPhone(): String? = tokenStore.readPhone()
    fun savePhone(phone: String) = tokenStore.savePhone(phone)
    fun clearOrderHistory() = orderHistoryStore.clearAll()

    fun orderHistory(): List<OrderHistoryItem> = orderHistoryStore.list()
    fun waterHistoryTotals(): WaterHistoryTotals = orderHistoryStore.totals()

    suspend fun sendCode(phone: String) {
        api.sendCode(phone = phone).throwIfFailed()
    }

    suspend fun login(phone: String, code: String): String {
        val resp = api.login(phone = phone, verify = code)
        // 业务失败（code 非 0/200）直接抛出服务端原始提示，如“操作频繁”“账号受限”，便于用户截图排查
        resp.throwIfFailed()
        val token = resp.data?.resolvedToken() ?: error(loginNoCredentialMessage(resp))
        tokenStore.saveToken(token)
        return token
    }

    suspend fun queryBalance(): BalanceData {
        val token = requireToken()
        val resp = api.queryBalance(token)
        resp.throwIfFailed()
        return resp.requireData()
    }

    suspend fun latestDevices(): List<DeviceItem> {
        val token = requireToken()
        val resp = api.getLatestUsed(token = token)
        resp.throwIfFailed()
        return resp.data ?: emptyList()
    }

    /** 扫码只识别设备；确认设备后仍由现有开水流程处理位置、积分和订单。 */
    suspend fun resolveWaterCode(raw: String): DeviceItem {
        val code = parseWaterDeviceCode(raw) ?: error("未识别到胖乖设备码，请扫描饮水机上的二维码")
        val token = requireToken()
        val scan = try {
            api.scanDevice(mapOf(code.type to code.value), token).requireData()
        } catch (e: ApiException) {
            throw WaterScanException("识别二维码（goods/scan/v2）", e.code, e.message ?: "识别失败")
        }
        val id = scan.id?.takeIf { it.isNotBlank() } ?: error("平台未返回设备编号，请重新扫描")
        if (!scan.categoryCode.isNullOrBlank() && scan.categoryCode != "04") {
            error("这不是胖乖饮水机二维码，请扫描饮水机机身上的设备码")
        }
        val details = try {
            api.waterDeviceDetails(id, token).requireData()
        } catch (e: ApiException) {
            throw WaterScanException("获取设备详情（goods/normal/details）", e.code, e.message ?: "详情查询失败")
        }
        return scannedWaterDevice(scan, details)
    }

    suspend fun unlockDevice(
        device: DeviceItem,
        usePoints: Boolean = true,
        onStarted: suspend () -> Unit = {},
        onStep: suspend (String) -> Unit,
    ): UnlockResult {
        val token = requireToken()
        val goodsId = device.goodsId ?: device.id ?: error("设备缺少 goodsId")

        var currentStep = "准备解锁"
        var pointsEnabled = usePoints
        var pointsUnusedReason: String? = if (usePoints) null else "已在设置中关闭积分抵扣"
        try {
            onStep("正在获取 SKU")
            currentStep = "获取 SKU"
            val skuId = api.goodsid2sku(goodsId = goodsId, token = token).requireData().firstOrNull()?.skuId
                ?: error("未获取到 skuId")

            onStep("正在检测设备状态")
            currentStep = "设备预检"
            // 预检失败不阻断流程
            try {
                api.syncWater(skuId = skuId, token = token).throwIfFailed()
            } catch (e: CancellationException) {
                throw e
            } catch (e: TokenExpiredException) {
                throw e
            } catch (_: Exception) {
                // 只忽略预检失败，取消和登录失效必须继续上抛。
            }

            onStep("正在获取 IMEI")
            currentStep = "获取 IMEI"
            val imei = api.getImei(goodsId = goodsId, token = token).requireData().imei
                ?: error("未获取到 imei")

            onStep("正在开通后付")
            currentStep = "开通后付"
            api.addUserAfterPayChannel(token = token).throwIfFailed()

            onStep("正在检查位置风控")
            currentStep = "位置风控检查"
            api.isCheckLocation(imei = imei, token = token).throwIfFailed()

            // 官方 App 只在勾选积分时查风控，被拦截也只是取消勾选；对齐为降级继续，不阻断开水
            if (pointsEnabled) {
                onStep("正在检查积分")
                currentStep = "积分风控检查"
                val rule = try {
                    api.integralLimitRule(token).requireData()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: TokenExpiredException) {
                    throw e
                } catch (_: Exception) {
                    null // 规则查询失败不能擅自取消用户选择的积分抵扣。
                }
                rule?.unusedReason()?.let { reason ->
                    pointsEnabled = false
                    pointsUnusedReason = reason
                    onStep("$reason，本次不使用积分")
                }
            }
            if (pointsEnabled) {
                try {
                    val resp = api.useIntergral(token)
                    resp.throwIfFailed()
                    if (resp.data == true) {
                        pointsEnabled = false
                        pointsUnusedReason = "未实名认证，暂无法使用积分"
                        onStep("积分暂不可用（未实名认证），本次不使用积分")
                    }
                } catch (e: Exception) {
                    if (!e.isPointsRiskError()) throw e
                    pointsEnabled = false
                    pointsUnusedReason = pointsRiskReason(e)
                    onStep("积分暂不可用（${pointsUnusedReason}），本次不使用积分")
                }
            }

            onStep("正在启动解锁")
            currentStep = "获取定位"
            val location = locationProvider?.currentLocation()
                ?: throw LocationUnavailableException("当前设备不支持定位")
            val headers = mapOf(
                "imei" to imei,
                "categoryCode" to WATER_CATEGORY_CODE,
                "lat" to location.latitude.toString(),
                "lng" to location.longitude.toString(),
            )

            currentStep = "启动解锁"
            val unlock = try {
                api.unlockWater(headers = headers, skuId = skuId, promotions = promotions(pointsEnabled), token = token).requireData()
            } catch (e: Exception) {
                // 服务端在解锁环节才拦截实名/积分风控时，对齐官方关闭积分开关的行为重试一次
                if (pointsEnabled && e.isPointsRiskError()) {
                    pointsEnabled = false
                    pointsUnusedReason = pointsRiskReason(e)
                    api.unlockWater(headers = headers, skuId = skuId, promotions = promotions(false), token = token).requireData()
                } else {
                    throw e
                }
            }

        val orderNo = unlock.orderNo?.takeIf { it.isNotBlank() } ?: error("未获取到订单号")
        // 接到订单号立即落盘，即使 App 被关闭，也保留一条明确标记为待确认的记录。
        savePendingWater(device, orderNo, "开水指令已受理，使用与账单状态待确认", pointsUnusedReason)
        onStarted()
        onStep("开水指令已受理，正在确认设备状态")
        currentStep = "设备状态轮询"
        val usage = try {
            monitorWaterUsage(orderNo, query = {
                api.syncWater(skuId = skuId, token = token).requireData()
            }, onStep = onStep)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w(TAG, "设备状态轮询异常降级为待确认: ${e.javaClass.simpleName}: ${e.message}")
            WaterUsageOutcome.Pending(
                if (e is TokenExpiredException) "登录已失效，请重新登录后在胖乖生活核对本次订单"
                else "暂时无法确认设备状态，请在胖乖生活核对本次订单",
            )
        }
        if (usage is WaterUsageOutcome.Pending) {
            // 设备状态没确认不等于没出水：账单接口按订单号幂等，补调一次把真实结果捞回来
            return recoverPendingWater(
                device, orderNo, usage.reason, token,
                pointsWasRequested = usePoints,
                pointsUnusedReason = pointsUnusedReason,
                onStep = onStep,
            )
        }
        // 始终结算自己的订单，不能用设备最后一次返回的其他订单号替换。
        val finalOrderNo = orderNo

        // 水已出完，账单环节失败不应判为开水失败——降级为待确认订单，避免吓人的「未知错误」
        val (orderId, detail) = settleOrderBill(
            orderNo = finalOrderNo, token = token, onStep = onStep,
            createAttempts = 4, detailAttempts = 6, label = "",
        )
        if (detail == null) {
            val result = UnlockResult(
                orderNo = finalOrderNo, orderId = orderId,
                originPrice = "-", ticketCost = "-", integralCost = "-",
                otherPromotions = emptyList(), completedAt = System.currentTimeMillis(),
                note = "设备已结束使用，账单暂未确认，实际费用以胖乖生活账单为准",
                pointsUnusedReason = pointsUnusedReason,
            )
            saveWaterResult(device, result)
            return result
        }
        val result = buildBillResult(
            finalOrderNo, orderId, detail,
            pointsWasRequested = usePoints, pointsUnusedReason = pointsUnusedReason,
        )
        saveWaterResult(device, result)
        return result
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: TokenExpiredException) {
            throw e
        } catch (e: NotLoggedInException) {
            throw e
        } catch (e: UnlockException) {
            throw e
        } catch (e: Exception) {
            throwDiagnosed(e, currentStep)
        }
    }



    private fun savePendingWater(
        device: DeviceItem, orderNo: String, reason: String, pointsUnusedReason: String? = null,
    ): UnlockResult {
        val result = UnlockResult(
            orderNo = orderNo, orderId = "", originPrice = "-", ticketCost = "-", integralCost = "-",
            otherPromotions = emptyList(), completedAt = System.currentTimeMillis(),
            note = reason, usageConfirmed = false, pointsUnusedReason = pointsUnusedReason,
        )
        saveWaterResult(device, result)
        return result
    }

    private fun saveWaterResult(device: DeviceItem, result: UnlockResult) {
        orderHistoryStore.add(OrderHistoryItem(
            orderNo = result.orderNo, orderId = result.orderId,
            goodsName = device.goodsName.ifBlank { "未命名设备" },
            originPrice = result.originPrice, ticketCost = result.ticketCost,
            integralCost = result.integralCost, otherPromotions = result.otherPromotions,
            completedAt = result.completedAt, usageConfirmed = result.usageConfirmed, note = result.note,
            pointsUsedPoints = result.pointsUsedPoints, pointsUnusedReason = result.pointsUnusedReason,
        ))
    }

    /**
     * 结算账单：createAfterPay → order/sync 触发结算 → orderDetail。
     * createAfterPay 按订单号幂等（官方客户端对同一单也是无限重试），失败重试不会重复建单。
     * first 为空表示尚未拿到 orderId；second 为 null 表示尚未查到有效账单。
     */
    private suspend fun settleOrderBill(
        orderNo: String,
        token: String,
        onStep: suspend (String) -> Unit,
        createAttempts: Int,
        detailAttempts: Int,
        label: String,
        knownOrderId: String = "",
        timeoutMillis: Long = 45_000,
        stopOnTokenExpired: Boolean = false,
    ): Pair<String, OrderDetailData?> {
        // payType 由服务端在建单响应里下发（官方原样传给 order/sync）；拿不到时用官方默认 "0"
        var payType = "0"
        return settleWaterBill(
            createOrder = {
                val data = api.createAfterPay(orderNo = orderNo, token = token).requireData()
                data.payType?.takeIf { it.isNotBlank() }?.let { payType = it }
                data.orderId
            },
            queryDetail = { api.orderDetail(orderId = it, token = token).requireData().forOrder(orderNo) },
            queryExisting = { api.orderDetailByOrderNo(orderNo, token).requireData().forOrder(orderNo) },
            triggerSync = {
                val resp = api.orderSync(orderNo = orderNo, payType = payType, token = token)
                resp.throwIfFailed()
                resp.data?.code == "0"
            },
            knownOrderId = knownOrderId, timeoutMillis = timeoutMillis,
            stopOnTokenExpired = stopOnTokenExpired,
            onStep = onStep, createAttempts = createAttempts, detailAttempts = detailAttempts, label = label,
        )
    }

    /** 设备状态待确认时的兜底：补调账单接口，查到就落成真实结果，查不到维持待确认 */
    private suspend fun recoverPendingWater(
        device: DeviceItem,
        orderNo: String,
        reason: String,
        token: String,
        pointsWasRequested: Boolean,
        pointsUnusedReason: String?,
        onStep: suspend (String) -> Unit,
    ): UnlockResult {
        onStep("设备状态未确认，正在补查账单")
        val (orderId, detail) = settleOrderBill(
            orderNo = orderNo, token = token, onStep = onStep,
            createAttempts = PENDING_CREATE_ATTEMPTS, detailAttempts = PENDING_DETAIL_ATTEMPTS,
            label = "补查账单：",
        )
        if (detail != null) {
            val result = buildBillResult(
                orderNo, orderId, detail,
                pointsWasRequested = pointsWasRequested, pointsUnusedReason = pointsUnusedReason,
            )
            saveWaterResult(device, result)
            return result
        }
        if (orderId.isNotBlank()) {
            // 账单已建但还没出账：维持待确认，留给启动补查继续追
            val result = UnlockResult(
                orderNo = orderNo, orderId = orderId,
                originPrice = "-", ticketCost = "-", integralCost = "-",
                otherPromotions = emptyList(), completedAt = System.currentTimeMillis(),
                note = "账单已生成但暂未出账，实际费用以胖乖生活账单为准",
                usageConfirmed = false,
                pointsUnusedReason = pointsUnusedReason,
            )
            saveWaterResult(device, result)
            return result
        }
        return savePendingWater(device, orderNo, reason, pointsUnusedReason)
    }

    private fun buildBillResult(
        orderNo: String,
        orderId: String,
        detail: OrderDetailData,
        pointsWasRequested: Boolean,
        pointsUnusedReason: String?,
    ): UnlockResult {
        val ticketCost = detail.promotionList.firstOrNull { it.promotionType == 4 }?.discountAmount ?: "-"
        val integralCost = detail.promotionList.firstOrNull { it.promotionType == 8 }?.discountAmount ?: "-"
        val otherPromotions = detail.promotionList
            .filter { it.promotionType != 4 && it.promotionType != 8 }
            .map {
                PromotionItem(
                    promotionType = it.promotionType,
                    discountAmount = it.discountAmount,
                )
            }
        val usedPoints = integralCost.toBigDecimalOrNull()?.signum() == 1
        return UnlockResult(
            orderNo = orderNo,
            orderId = orderId,
            originPrice = detail.tradeOrderItem.firstOrNull()?.originPrice ?: "-",
            ticketCost = ticketCost,
            integralCost = integralCost,
            otherPromotions = otherPromotions,
            completedAt = System.currentTimeMillis(),
            pointsUnusedReason = when {
                usedPoints -> null
                pointsUnusedReason != null -> pointsUnusedReason
                pointsWasRequested -> "账单未显示积分抵扣"
                else -> null
            },
        )
    }

    /**
     * 启动补查：给历史待确认订单（含已建单但没出账的）把真实账单捞回来。
     * 只追最近 7 天内的，单次最多 10 笔；登录失效即停，单笔失败不影响其余。
     * 返回修复笔数。
     */
    suspend fun repairPendingOrders(
        preferredOrderNo: String? = null,
        onRepaired: (OrderHistoryItem) -> Unit = {},
    ): Int {
        val now = System.currentTimeMillis()
        val targets = orderHistory()
            .filter {
                !it.abandoned &&
                    (!it.usageConfirmed || it.originPrice == "-") &&
                    now - it.completedAt <= REPAIR_MAX_AGE_DAYS * 86_400_000L
            }
            .sortedByDescending { it.orderNo == preferredOrderNo }
            .take(REPAIR_MAX_ORDERS)
        if (targets.isEmpty()) return 0
        val token = requireToken()
        var repaired = 0
        for (item in targets) {
            if (localToken() != token) break
            // 按 orderNo 判存在：请求期间字段可能被回填更新，全字段比较会把旧快照误判为新条目造成双计
            if (orderHistory().none { it.orderNo == item.orderNo }) continue
            try {
                val updated = repairOne(item, token)
                // 请求期间可能已退出账号、清空历史或完成本单，旧快照不能重新写回。
                if (localToken() != token) break
                if (updated != null && orderHistory().any { it.orderNo == item.orderNo }) {
                    orderHistoryStore.add(updated)
                    repaired++
                    onRepaired(updated)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TokenExpiredException) {
                break
            } catch (e: Exception) {
                android.util.Log.w(TAG, "补查 ${item.orderNo} 失败: ${e.javaClass.simpleName}: ${e.message}")
            }
            delay(REPAIR_INTERVAL_MS)
        }
        return repaired
    }

    private suspend fun repairOne(item: OrderHistoryItem, token: String): OrderHistoryItem? {
        val (orderId, detail) = settleOrderBill(
            orderNo = item.orderNo, token = token, onStep = {},
            knownOrderId = item.orderId, createAttempts = 1, detailAttempts = 2,
            label = "", timeoutMillis = 20_000, stopOnTokenExpired = true,
        )
        if (detail == null) {
            android.util.Log.i(TAG, "补查 ${item.orderNo}：未取到账单（orderId=$orderId），下次再试")
            return null
        }
        if (!detail.hasBillAmount()) {
            android.util.Log.i(TAG, "补查 ${item.orderNo}：账单金额未出，下次再试")
            return null // 账单还没出，下次启动再试
        }
        // hasBillAmount 只保证首项金额非负可解析；显式判空防契约破坏后被空 catch 静默吞掉
        val originPrice = detail.tradeOrderItem.firstOrNull()?.originPrice?.takeIf {
            it.isNotBlank() && it.toBigDecimalOrNull() != null
        } ?: return null
        val usedPoints = detail.promotionList.firstOrNull { it.promotionType == 8 }
            ?.discountAmount?.toBigDecimalOrNull()?.signum() == 1
        return item.copy(
            orderId = orderId,
            originPrice = originPrice,
            ticketCost = detail.promotionList.firstOrNull { it.promotionType == 4 }?.discountAmount ?: "-",
            integralCost = detail.promotionList.firstOrNull { it.promotionType == 8 }?.discountAmount ?: "-",
            otherPromotions = detail.promotionList
                .filter { it.promotionType != 4 && it.promotionType != 8 }
                .map { PromotionItem(promotionType = it.promotionType, discountAmount = it.discountAmount) },
            usageConfirmed = true,
            abandoned = false,
            note = null,
            pointsUsedPoints = null,
            pointsUnusedReason = if (usedPoints) null else item.pointsUnusedReason,
        )
    }

    private fun OrderDetailData.forOrder(expectedOrderNo: String): OrderDetailData {
        check(orderNo.isNullOrBlank() || orderNo == expectedOrderNo) { "返回账单与本次订单不一致" }
        return this
    }

    // ── 官方账单列表（order/list）──

    /** 单页原始账单；second 为服务端返回的总条数 */
    private suspend fun fetchOfficialOrderPage(page: Int, token: String): Pair<List<OrderListItem>, Int> {
        val resp = api.orderList(
            page = page.toString(),
            pageSize = OFFICIAL_PAGE_SIZE.toString(),
            orderStatus = "",
            displayTag = OFFICIAL_DISPLAY_TAG,
            token = token,
        )
        resp.throwIfFailed()
        val data = resp.requireData()
        return data.items to data.total
    }

    /** 官方账单原始分页扫描结果：items 为全部状态条目，scannedAll 表示已确认扫完全部账单 */
    private data class OfficialScan(val items: List<OrderListItem>, val scannedAll: Boolean)

    /**
     * 逐页拉取官方饮水账单（displayTag=003，全部状态）。
     * 服务端 total 字段不可信（实测 40 条却报 total=1），终止只认「短页/空页/无新单号」；
     * 翻到页数上限仍未见短页时 scannedAll=false，核对端据此不判弃单。
     */
    private suspend fun scanOfficialOrders(maxPages: Int, token: String): OfficialScan {
        val all = mutableListOf<OrderListItem>()
        val seenOrderNos = mutableSetOf<String>()
        for (page in 1..maxPages) {
            val (items, total) = fetchOfficialOrderPage(page, token)
            android.util.Log.i(TAG, "order/list 第 $page 页：${items.size} 条（服务端 total=$total，累计 ${all.size + items.size}）")
            if (items.isEmpty()) return OfficialScan(all, scannedAll = true)
            val newNos = items.mapNotNull { it.orderNo?.takeIf(String::isNotBlank) }.filter { it !in seenOrderNos }
            seenOrderNos += newNos
            all += items
            if (newNos.isEmpty()) {
                // 服务端无视翻页参数原地重复：继续翻只会拿到相同数据，且无法证明扫完
                android.util.Log.w(TAG, "order/list 第 $page 页无新订单，停止翻页（未确认扫完）")
                return OfficialScan(all, scannedAll = false)
            }
            // 短页 = 最后一页（服务端实际遵守 pageSize 时）
            if (items.size < OFFICIAL_PAGE_SIZE) return OfficialScan(all, scannedAll = true)
        }
        android.util.Log.w(TAG, "order/list 翻到 $maxPages 页上限仍未见到短页")
        return OfficialScan(all, scannedAll = false)
    }

    /** 拉取官方饮水账单并换算为本机记录格式（只含已出账单） */
    suspend fun fetchOfficialOrders(maxPages: Int = OFFICIAL_MAX_PAGES, token: String = requireToken()): List<OrderHistoryItem> =
        scanOfficialOrders(maxPages, token).items.mapNotNull { OfficialOrderReconcile.toHistoryItem(it) }

    /**
     * 用官方账单列表核对本机待确认订单（启动补查的后置兜底）。
     * 刚打完水 2 小时内的单不判弃单——账单没出可能是服务端延迟，不是没账。
     * 核对成功/判弃单的直接落库并从返回列表剔除，其余保持待确认。
     * 返回 (修复笔数, 判弃单笔数, 仍未确认的记录)。
     */
    suspend fun reconcilePendingWithOfficial(
        maxPages: Int = OFFICIAL_MAX_PAGES,
        onRepaired: (OrderHistoryItem) -> Unit = {},
        token: String = requireToken(),
        nowMillis: Long = System.currentTimeMillis(),
    ): Triple<Int, Int, List<OrderHistoryItem>> {
        val pending = orderHistory().filter { !it.usageConfirmed || it.originPrice == "-" }
        if (pending.isEmpty()) return Triple(0, 0, emptyList())
        val scan = scanOfficialOrders(maxPages, token)
        val byOrderNo = scan.items.mapNotNull { item ->
            item.orderNo?.takeIf { it.isNotBlank() }?.let { it to item }
        }.toMap()
        // 扫描确认覆盖全部账单才能凭「列表里没有」判弃单
        val scannedAll = scan.scannedAll
        var repaired = 0
        var abandonedCount = 0
        val unresolved = mutableListOf<OrderHistoryItem>()
        for (item in pending) {
            // 冷静期：新单账单未出（服务端延迟）与「永远没账」现在还分不清，2 小时内不判弃单
            val inCooldown = nowMillis - item.completedAt < ABANDON_COOLDOWN_MS
            val verdict = OfficialOrderReconcile.reconcile(item, byOrderNo[item.orderNo], scannedAll)
            val updated = when {
                verdict is OfficialOrderReconcile.Verdict.NoBill && inCooldown -> null
                else -> when (verdict) {
                    is OfficialOrderReconcile.Verdict.Billed -> item.copy(
                        orderId = verdict.orderId.ifBlank { item.orderId },
                        originPrice = verdict.paid.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString(),
                        ticketCost = "-",
                        integralCost = "-",
                        otherPromotions = emptyList(),
                        usageConfirmed = true,
                        abandoned = false,
                        note = "来自官方账单，抵扣明细未提供",
                    )
                    is OfficialOrderReconcile.Verdict.NoBill -> item.copy(
                        usageConfirmed = false,
                        abandoned = true,
                        note = "服务端无此账单，不再补查",
                    )
                    OfficialOrderReconcile.Verdict.Undecided -> null
                }
            }
            if (updated == null) {
                unresolved += item
                continue
            }
            // 请求期间可能退出登录/清空历史，落库前再验一次仍存在
            if (orderHistory().none { it.orderNo == item.orderNo }) continue
            orderHistoryStore.replace(updated)
            if (!updated.abandoned) {
                repaired++
                onRepaired(updated)
            } else {
                abandonedCount++
            }
        }
        return Triple(repaired, abandonedCount, unresolved)
    }

    fun mergeOfficialOrders(orders: List<OrderHistoryItem>) = orderHistoryStore.mergeAll(orders)

    // wrap 抛出的 IllegalStateException 丢失步骤上下文，未包装异常时用 currentStep 兜底
    private fun throwDiagnosed(original: Throwable, step: String): Nothing {
        if (original is LocationUnavailableException) {
            val diagnosis = DiagnosisResult(
                primaryReason = original.message ?: "定位不可用",
                rawError = original.message ?: "",
                step = step,
                suggestions = listOf("检查手机定位服务是否开启", "确认已授予本应用定位权限"),
            )
            throw UnlockException(diagnosis.primaryReason, diagnosis, original)
        }
        val code = (original as? ApiException)?.code
            ?: if (original.message?.matches(Regex("HTTP \\d+.*")) == true) {
                original.message?.substringAfter("HTTP ")?.substringBefore(":")?.trim()?.toIntOrNull()
            } else null
        val diagnosis = DeviceErrorDiagnosis.diagnose(code, original.message, step)
        throw UnlockException(diagnosis.primaryReason, diagnosis, original)
    }

    // 服务端以消息文本区分风控拦截（如"未实名认证"、"积分风控拦截"），无专用错误码。
    // 「认证」单独出现多为校园网/实名认证语境之外的成功文案，故要求与「未」「失败」同现才判为风控。
    private fun Throwable.isPointsRiskError(): Boolean {
        if (this is TokenExpiredException || this is NotLoggedInException) return false
        if (this is LocationUnavailableException) return false
        val msg = message ?: return false
        return msg.contains("实名") || msg.contains("风控") ||
            msg.contains("认证") && (msg.contains("未") || msg.contains("失败") || msg.contains("拦截")) ||
            msg.contains("积分") && (msg.contains("拦截") || msg.contains("风险"))
    }

    // 把风控拦截的服务端消息翻译成给用户看的原因
    private fun pointsRiskReason(e: Throwable): String = when {
        e.message?.contains("实名") == true || e.message?.contains("认证") == true -> "未实名认证"
        e.message?.contains("风控") == true -> "积分风控限制"
        else -> e.message?.take(40) ?: "积分暂不可用"
    }

    private fun requireToken(): String = tokenStore.readToken()?.takeIf { it.isNotBlank() }
        ?: throw NotLoggedInException()

    private fun ApiEnvelope<*>.throwIfFailed() {
        if (code != null && code != 0 && code != 200) {
            val errorMsg = message ?: msg ?: "请求失败"
            if (TokenExpiredException.isTokenExpired(code, errorMsg)) {
                throw TokenExpiredException(errorMsg)
            }
            throw ApiException(code, errorMsg)
        }
    }

    suspend fun validateToken(token: String = requireToken()) {
        val resp = api.queryBalance(token)
        resp.requireData()
    }

    internal companion object {
        private const val TAG = "CampBoxBill"
        const val WATER_CATEGORY_CODE = "04"
        private const val PENDING_CREATE_ATTEMPTS = 4
        private const val PENDING_DETAIL_ATTEMPTS = 6
        private const val REPAIR_MAX_AGE_DAYS = 7
        private const val REPAIR_MAX_ORDERS = 10
        private const val REPAIR_INTERVAL_MS = 500L
        // order/list：官方客户端每页 40 条、displayTag=003（饮水）筛选
        private const val OFFICIAL_PAGE_SIZE = 40
        private const val OFFICIAL_DISPLAY_TAG = "003"

        // 服务端 total 字段不可信，只能靠短页判定扫完；本机 200+ 条 5 页未到底过，放宽到 15 页（600 条）兜底
        private const val OFFICIAL_MAX_PAGES = 15
        // 账单未出可能是服务端延迟；2 小时内不凭「列表没有」判弃单
        private const val ABANDON_COOLDOWN_MS = 2 * 60 * 60 * 1000L
        const val PROMOTIONS_WITH_POINTS =
            """[{"assetId":"0","oldPromotionId":"","orgId":"0","promotionId":"0","promotionType":"-6"},{"assetId":"0","oldPromotionId":"","orgId":"0","promotionId":"0","promotionType":"-7"},{"assetId":"0","oldPromotionId":"0","orgId":"0","promotionId":"0","promotionType":"8"}]"""

        // 官方不勾积分时追加 promotionType "-8"（显式关闭积分抵扣），并按需给出积分项
        fun promotions(usePoints: Boolean): String =
            if (usePoints) PROMOTIONS_WITH_POINTS else PROMOTIONS_WITHOUT_POINTS
        const val PROMOTIONS_WITHOUT_POINTS =
            """[{"assetId":"0","oldPromotionId":"","orgId":"0","promotionId":"0","promotionType":"-6"},{"assetId":"0","oldPromotionId":"","orgId":"0","promotionId":"0","promotionType":"-7"},{"assetId":"0","oldPromotionId":"0","orgId":"0","promotionId":"0","promotionType":"-8"}]"""
    }
}
