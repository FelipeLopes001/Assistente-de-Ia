package br.com.meuassistenteia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpProtocolTest {
    @Test fun jsonRpcRequestHasRequiredEnvelope() {
        val request = McpProtocol.request(42, "tools/list")
        assertEquals("2.0", request.getString("jsonrpc"))
        assertEquals(42, request.getInt("id"))
        assertEquals("tools/list", request.getString("method"))
        assertTrue(request.has("params"))
    }

    @Test fun notificationsDoNotContainRequestId() {
        val notification = McpProtocol.notification("notifications/initialized")
        assertEquals("notifications/initialized", notification.getString("method"))
        assertFalse(notification.has("id"))
    }

    @Test fun protocolVersionIsPinnedToStableRevision() {
        assertEquals("2025-11-25", McpProtocol.VERSION)
    }
}
