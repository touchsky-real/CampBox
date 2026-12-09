package com.inonvation.campbox.data

import retrofit2.http.Field
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.HeaderMap
import retrofit2.http.Header
import retrofit2.http.POST

interface DeviceApi {
    @FormUrlEncoded
    @POST("goods/scan/v2")
    suspend fun scanDevice(
        @FieldMap code: Map<String, String>,
        @Field("token") token: String,
    ): ApiEnvelope<WaterScanData>

    @FormUrlEncoded
    @POST("goods/normal/details")
    suspend fun waterDeviceDetails(
        @Field("goodsId") goodsId: String,
        @Field("token") token: String,
    ): ApiEnvelope<WaterDeviceDetails>

    @FormUrlEncoded
    @POST("common/sms/sendCode")
    suspend fun sendCode(
        @Field("phone") phone: String,
        @Field("template") template: String = "reg",
    ): ApiEnvelope<EmptyData>

    @FormUrlEncoded
    @POST("user/reg")
    suspend fun login(
        @Field("channel") channel: String = ApiConfig.LOGIN_CHANNEL,
        @Field("phone") phone: String,
        @Field("verify") verify: String,
    ): ApiEnvelope<LoginData>

    @FormUrlEncoded
    @POST("user/balance")
    suspend fun queryBalance(
        @Field("token") token: String,
        @Header("token") tokenHeader: String = token,
    ): ApiEnvelope<BalanceData>

    @FormUrlEncoded
    @POST("goods/latestUsed")
    suspend fun getLatestUsed(
        @Field("categoryCode") categoryCode: String = "5",
        @Field("token") token: String,
    ): ApiEnvelope<List<DeviceItem>>

    @FormUrlEncoded
    @POST("goods/normal/skus")
    suspend fun goodsid2sku(
        @Field("goodsId") goodsId: String,
        @Field("token") token: String,
    ): ApiEnvelope<List<SkuData>>

    @FormUrlEncoded
    @POST("goods/normal/details")
    suspend fun getImei(
        @Field("goodsId") goodsId: String,
        @Field("token") token: String,
    ): ApiEnvelope<ImeiData>

    @FormUrlEncoded
    @POST("userIntegral/checkUserIsRisk")
    // 官方以 data=true 表示被风控拦截（未实名认证），并非报错
    suspend fun useIntergral(@Field("token") token: String): ApiEnvelope<Boolean?>

    @FormUrlEncoded
    @POST("userIntegral/limitRule")
    suspend fun integralLimitRule(@Field("token") token: String): ApiEnvelope<IntegralLimitRule>

    @FormUrlEncoded
    @POST("payChannelRoute/addUserAfterPayChannel")
    suspend fun addUserAfterPayChannel(
        @Field("method") method: String = "15",
        @Field("token") token: String,
    ): ApiEnvelope<EmptyData>

    @FormUrlEncoded
    @POST("orderRisk/isCheckLocation")
    suspend fun isCheckLocation(
        @Field("categoryCode") categoryCode: String = "04",
        @Field("imei") imei: String,
        @Field("token") token: String,
    ): ApiEnvelope<EmptyData>

    @FormUrlEncoded
    @POST("goods/water/unlock")
    suspend fun unlockWater(
        @HeaderMap headers: Map<String, String>,
        @Field("skuId") skuId: String,
        @Field("promotions") promotions: String,
        @Field("token") token: String,
    ): ApiEnvelope<UnlockData>

    @FormUrlEncoded
    @POST("goods/water/sync")
    suspend fun syncWater(
        @Field("skuId") skuId: String,
        @Field("token") token: String,
    ): ApiEnvelope<SyncData>

    @FormUrlEncoded
    @POST("order/afterPay/creating")
    suspend fun createAfterPay(
        @Field("orderNo") orderNo: String,
        @Field("token") token: String,
    ): ApiEnvelope<AfterPayCreatingData>

    @FormUrlEncoded
    @POST("order/detail")
    suspend fun orderDetail(
        @Field("orderId") orderId: String,
        @Field("token") token: String,
    ): ApiEnvelope<OrderDetailData>

    @FormUrlEncoded
    @POST("order/detail")
    suspend fun orderDetailByOrderNo(
        @Field("orderNo") orderNo: String,
        @Field("token") token: String,
    ): ApiEnvelope<OrderDetailData>

    /**
     * 官方结算状态页在出账前主动调用：催促服务端与设备对账并生成账单。
     * 响应 code == "0" 表示受理成功，非 0 需按官方节奏（1 秒间隔，最多 10 次）重试。
     */
    @FormUrlEncoded
    @POST("order/sync")
    suspend fun orderSync(
        @Field("orderNo") orderNo: String,
        @Field("payType") payType: String,
        @Field("token") token: String,
    ): ApiEnvelope<OrderSyncData>

    /**
     * 官方「我的订单」列表：按类目（displayTag=003 饮水）分页拉取账单。
     * orderStatus 传空串表示全部状态；实付金额在 tradeOrderItem.realPrice。
     */
    @FormUrlEncoded
    @POST("order/list")
    suspend fun orderList(
        @Field("page") page: String,
        @Field("pageSize") pageSize: String,
        @Field("orderStatus") orderStatus: String = "",
        @Field("displayTag") displayTag: String = "003",
        @Field("token") token: String,
    ): ApiEnvelope<OrderListData>
}
