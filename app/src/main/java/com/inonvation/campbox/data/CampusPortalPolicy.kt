package com.inonvation.campbox.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** 官方登录入口：HTTP 80。认证前网关会掐断 HTTPS，只有 HTTP 页面能稳定加载。 */
internal const val CAMPUS_PORTAL_URL = "http://drcom.tyut.edu.cn/?wlanacip=219.226.127.249&url=http://www.msftconnecttest.com/redirect"

/** 把发现的 AC IP 与本机 IP 拼进登录入口；缺这两个参数时网关不知道给哪个 IP 放行，登录会 Portal 超时。 */
internal fun campusPortalUrl(acIp: String?, userIp: String?): String =
    CAMPUS_PORTAL_URL.toHttpUrlOrNull()!!.newBuilder().apply {
        if (!acIp.isNullOrBlank()) setQueryParameter("wlanacip", acIp)
        if (!userIp.isNullOrBlank()) setQueryParameter("wlanuserip", userIp)
    }.build().toString()

