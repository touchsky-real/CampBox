package com.inonvation.campbox.data

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInRunnerTest {
    @Test fun `签到和余额签名使用带斜杠的接口路径并保持同一份凭证`() {
        val runner = SignInRunner({ "changed-local-token" })
        val token = "request-token"
        val timestamp = "1797165543000"
        listOf("/signin/doUserSignIn", "/user/balance").forEach { path ->
            val headers = runner.headers(
                "https://userapi.qiekj.com$path", token, ApiConfig.USER_AGENT, timestamp, "android_app",
            )
            val text = "appSecret=${ApiConfig.ANDROID_SECRET}&channel=android_app" +
                "&timestamp=$timestamp&token=$token&version=${ApiConfig.VERSION}&$path"
            val expected = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            assertEquals(expected, headers["sign"])
            assertEquals(token, headers["Authorization"])
            assertEquals(token, headers["token"])
            assertEquals(ApiConfig.VERSION, headers["Version"])
            assertEquals(ApiConfig.USER_AGENT, headers["User-Agent"])
        }
    }

    @Test fun `签名使用传入的channel参数而非写死android_app`() {
        val runner = SignInRunner({ "token" })
        val path = "/signin/doUserSignIn"
        val timestamp = "1797165543000"
        val channel = "alipay"
        val headers = runner.headers(
            "https://userapi.qiekj.com$path", "tok", ApiConfig.USER_AGENT, timestamp, channel,
        )
        val text = "appSecret=${ApiConfig.ANDROID_SECRET}&channel=$channel" +
            "&timestamp=$timestamp&token=tok&version=${ApiConfig.VERSION}&$path"
        val expected = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertEquals(expected, headers["sign"])
    }
}
