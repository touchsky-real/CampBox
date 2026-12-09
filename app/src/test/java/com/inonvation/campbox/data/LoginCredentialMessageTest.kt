package com.inonvation.campbox.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** 登录无凭证提示的拼接规则：服务端原话必须透出，空白提示不得拼接。 */
class LoginCredentialMessageTest {
    private val baseText = "服务端受理了登录请求但未返回凭证，请稍后重试，或先用官方胖乖生活 App 登录一次"

    @Test fun `无服务端提示时只显示基础文案`() {
        assertEquals(baseText, loginNoCredentialMessage(ApiEnvelope<Unit>(code = 0, message = null)))
    }

    @Test fun `空白服务端提示不拼接`() {
        val msg = loginNoCredentialMessage(ApiEnvelope<Unit>(code = 0, message = "   "))
        assertFalse(msg.contains("服务端提示"))
        assertEquals(baseText, msg)
    }

    @Test fun `服务端风控文案拼入错误信息`() {
        val msg = loginNoCredentialMessage(ApiEnvelope<Unit>(code = 0, message = "操作频繁，请稍后再试"))
        assertEquals("$baseText（服务端提示：操作频繁，请稍后再试）", msg)
    }
}
