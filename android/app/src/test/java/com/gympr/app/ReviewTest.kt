package com.gympr.app

import com.google.zxing.BinaryBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.gympr.app.data.GymprRepository
import com.gympr.app.data.TokenStore
import com.gympr.app.network.*
import com.gympr.app.ui.components.GymQr
import com.gympr.app.ui.screens.gyms.feeState
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class ReviewTest {
    @Test
    fun gymCodeRoundTripAndUnrelatedInputs() {
        val id = "b447c140-f5ca-4793-84b2-1da0c2b2623a"
        val bits = QRCodeWriter().encode(GymQr.encode(id), BarcodeFormat.QR_CODE, 256, 256)
        val pixels = IntArray(256 * 256) { if (bits[it % 256, it / 256]) 0 else -1 }
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(256, 256, pixels)))
        assertEquals(id, GymQr.decode(QRCodeReader().decode(image).text))
        listOf(null, "", "https://example.org", "gympr://checkin/", "gympr://checkin/a/b",
            "gympr://checkin/a?b", "gympr://checkin/hello world").forEach { assertNull(GymQr.decode(it)) }
    }

    @Test
    fun membershipDatesAreHalfOpen() {
        val now = Instant.parse("2027-01-01T00:00:00Z")
        val active = MembershipDto("m", "gym", "user", "Plan", startDate = now.toString())
        assertTrue(feeState(active, now).canCheckIn)
        assertFalse(feeState(active.copy(startDate = now.plusSeconds(1).toString()), now).canCheckIn)
        assertFalse(feeState(active.copy(endDate = now.toString()), now).canCheckIn)
    }

    @Test
    fun transientFailureReconnectAndRevocationRespectAccountSwitches() = runBlocking {
        val user = UserDto("a", "First", "a@example.test", "MEMBER")
        val session = AuthResponse("test", user, "refresh", "2100-01-01T00:00:00Z")
        var online = false
        var revoked = false
        val api = Proxy.newProxyInstance(ApiService::class.java.classLoader, arrayOf(ApiService::class.java)) { _, method, _ ->
            check(method.name == "me")
            if (!online) throw IOException("offline")
            if (revoked) throw retrofit2.HttpException(retrofit2.Response.error<UserDto>(
                401, byteArrayOf().toResponseBody()))
            user
        } as ApiService
        val repository = GymprRepository(api)
        val first = TokenStore.start(session).token
        assertTrue(repository.getMe(first).isFailure)
        assertEquals(first, TokenStore.handle.value)
        online = true
        assertEquals(user, repository.getMe(first).getOrThrow())
        val second = TokenStore.start(session.copy(user = user.copy(id = "b"))).token
        TokenStore.invalidate(first)
        assertNull(TokenStore.user(first))
        assertEquals("b", TokenStore.user(second)?.id)
        revoked = true
        assertTrue(repository.getMe(second).isFailure)
        assertNull(TokenStore.handle.value)
    }
}
