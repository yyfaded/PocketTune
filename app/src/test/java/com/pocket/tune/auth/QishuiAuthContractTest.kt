package com.pocket.tune.auth

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

class QishuiAuthContractTest {

    @Test
    fun acceptsDirectQrEnvelopeAndNestedConfirmationEnvelope() {
        val qr = qishuiResponseData(JSONObject("""{"message":"success","data":{"error_code":0,"token":"fixture","qrcode":"iVBORw0KGgo="}}"""))
        val poll = qishuiResponseData(JSONObject("""{"data":{"data":{"status":"confirmed"}}}"""))
        assertEquals("fixture", qr.getString("token"))
        assertEquals("iVBORw0KGgo=", qr.getString("qrcode"))
        assertEquals("confirmed", poll.getString("status"))
    }

    @Test
    fun rejectsAnInnerErrorEvenIfOuterStatusIsZero() {
        val error = assertThrows(QishuiResponseException::class.java) {
            qishuiResponseData(JSONObject("""{"err_no":0,"data":{"error_code":28001008}}"""))
        }
        assertEquals(28001008, error.code)
    }

    @Test
    fun certificateRequestIncludesEmptyAttributesAndVerifiesAgainstItsPublicKey() {
        val pair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
        val der = createQishuiCertificateRequest(pair)
        val root = element(der, 0, 0x30)
        val info = element(der, root.first, 0x30)
        val algorithm = element(der, info.second, 0x30)
        val signature = element(der, algorithm.second, 0x03)

        assertArrayEquals(byteArrayOf(0xa0.toByte(), 0), der.copyOfRange(info.second - 2, info.second))
        assertEquals(0, der[signature.first].toInt())
        assertEquals(der.size, signature.second)
        val verified = Signature.getInstance("SHA256withECDSA").run {
            initVerify(pair.public)
            update(der, root.first, info.second - root.first)
            verify(der.copyOfRange(signature.first + 1, signature.second))
        }
        assertTrue(verified)
    }

    private fun element(der: ByteArray, index: Int, tag: Int): Pair<Int, Int> {
        assertEquals(tag, der[index].toInt() and 255)
        var start = index + 1
        var length = der[start++].toInt() and 255
        if (length >= 128) {
            val width = length and 127
            length = 0
            repeat(width) { length = length * 256 + (der[start++].toInt() and 255) }
        }
        return start to (start + length)
    }
}
