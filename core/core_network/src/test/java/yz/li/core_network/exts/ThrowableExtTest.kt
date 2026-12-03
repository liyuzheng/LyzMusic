package yz.li.core_network.exts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import yz.li.core_network.ErrorResponse
import yz.li.core_network.NetworkExceptionConstantCode
import yz.li.core_tools.exts.toObject
import java.io.IOException

// 修改原因：为错误映射和错误体解析补回归测试，防止再次出现“所有错误都当 CANCEL”或 Gson/kotlinx 混用。
class ThrowableExtTest {

    @Test
    fun `io error maps to network error`() = runTest {
        val pair = IOException("timeout").toPair()
        assertEquals(NetworkExceptionConstantCode.NETWORK_ERROR, pair.first)
        assertEquals("timeout", pair.second)
    }

    @Test
    fun `cancellation is rethrown`() = runTest {
        try {
            CancellationException("cancelled").toPair()
            error("CancellationException should be rethrown")
        } catch (_: CancellationException) {
        }
    }

    @Test
    fun `error response supports nested and flat shapes`() {
        val nested: ErrorResponse =
            """{"error":{"code":401,"message":"unauthorized"}}""".toObject()!!
        assertEquals(401, nested.error?.code)
        assertEquals("unauthorized", nested.error?.message)

        val flat: ErrorResponse = """{"code":1001,"mes":"业务错误"}""".toObject()!!
        assertEquals(1001, flat.code)
        assertEquals("业务错误", flat.mes)
    }
}
