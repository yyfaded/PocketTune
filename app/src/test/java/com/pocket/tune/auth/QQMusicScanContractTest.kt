package com.pocket.tune.auth

import java.math.BigInteger
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QQMusicScanContractTest {
    @Test
    fun preservesExactMusicIdAndExchangesSeparateSessionCredentials() {
        val id = "11733720368547758078"
        val authorization = parseQQMusicScanAuthorization(
            """{"cookies":{"qqmusic_uin":{"value":"$id"},"qqmusic_key":{"value":"fixture-exchange-token"},"tmeLoginType":{"value":"1"}}}"""
        )
        assertEquals(id, authorization.musicId)
        assertEquals(id, BigInteger(authorization.musicId).toString())
        assertEquals(1, authorization.loginType)

        val response = JSONObject()
            .put("musicid", 123)
            .put("str_musicid", id)
            .put("musickey", "fixture-final-session")
        val account = parseQQMusicAccount(response, authorization.loginType)
        assertEquals(id, account.userId)
        assertEquals("fixture-final-session", account.token)
        assertEquals(account.token, account.extra["qm_keyst"])
        assertEquals(account.token, account.extra["qqmusic_key"])
        assertEquals(id, account.extra["qqmusic_uin"])
        assertEquals("1", account.extra["tmeLoginType"])
        assertFalse(account.extra.values.contains(authorization.token))
    }

    @Test
    fun rejectsIncompleteOrUnsafeCredentials() {
        val missingKey = """{"cookies":{"qqmusic_uin":{"value":"123456"}}}"""
        assertTrue(runCatching { parseQQMusicScanAuthorization(missingKey) }.isFailure)
        val unsafeSession = JSONObject().put("musicid", "123456").put("musickey", "token; other=x")
        assertTrue(runCatching { parseQQMusicAccount(unsafeSession, 6) }.isFailure)
    }

    @Test
    fun acceptsPartialAndAdjacentMqttFrames() {
        val route = "127.0.0.1:443"
        val ackBody = Buffer().writeByte(0).writeByte(0x9d).writeByte(3 + route.length)
            .writeByte(0x1c).writeShort(route.length).writeUtf8(route)
        val raw = Buffer().writeByte(0x20).writeByte(ackBody.size.toInt()).apply { writeAll(ackBody) }
        val input = Buffer().apply { write(raw, 4) }
        assertNull(QQMusicMqttPackets.takePacket(input))
        input.writeAll(raw)
        input.writeByte(0xd0).writeByte(0)
        val ack = QQMusicMqttPackets.parseConnectAck(requireNotNull(QQMusicMqttPackets.takePacket(input)))
        assertEquals(0x9d, ack.reason)
        assertEquals(route, ack.serverReference)
        assertEquals(13, QQMusicMqttPackets.takePacket(input)?.type)
        assertTrue(input.exhausted())
    }

    @Test
    fun emitsEventsForTheCurrentTopicOnly() {
        val topic = "management.qrcode_login/fixture"
        val properties = Buffer().writeByte(0x26).writeShort(4).writeUtf8("type")
            .writeShort(7).writeUtf8("scanned")
        val body = Buffer().writeShort(topic.length).writeUtf8(topic).writeByte(properties.size.toInt())
            .apply { writeAll(properties) }.writeUtf8("{}")
        val input = Buffer().writeByte(0x30).writeByte(body.size.toInt()).apply { writeAll(body) }
        val packet = QQMusicMqttPackets.takePacket(input)
        assertNotNull(packet)
        val copy = requireNotNull(packet).copy(body = packet.body.clone())
        assertNull(QQMusicMqttPackets.parsePublish(packet, topic + "-other"))
        assertEquals(QQMusicQrEvents.Event("scanned", "{}"), QQMusicMqttPackets.parsePublish(copy, topic))
    }
}
