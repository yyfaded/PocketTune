package com.pocket.tune.auth

import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.Buffer
import okio.ByteString
import okio.ByteString.Companion.toByteString

/**
 * QQ Music publishes scan events over MQTT 5 on its own HTTPS origin.
 * Channel fields were cross-checked against yakult-green-tea/qq-music-api and QQMusicApi.
 */
internal class QQMusicQrEvents(private val client: OkHttpClient) {

    suspend fun <T> subscribe(id: String, useSubscription: suspend (suspend () -> Event) -> T): T {
        val topic = "management.qrcode_login/$id"
        var lastError: Exception? = null
        // Tencent's mu.y.qq.com occasionally redirects to an edge broker that returns HTTP 502;
        // retrying a fresh handshake usually lands on a healthy broker directly on hop 0.
        repeat(3) { attempt ->
            var path = HANDSHAKE_PATH
            var redirectCount = 0
            while (redirectCount < 4) {
                val frames = Channel<ByteString>(capacity = 16)
                val reader = PacketReader(frames)
                val socket = client.newWebSocket(
                    Request.Builder().url("wss://mu.y.qq.com$path")
                        .header("Sec-WebSocket-Protocol", "mqtt")
                        .build(),
                    object : WebSocketListener() {
                        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                            if (bytes.size > MAX_PACKET_SIZE || !frames.trySend(bytes).isSuccess) {
                                frames.close(IOException("QQ 音乐扫码消息超出限制"))
                                webSocket.cancel()
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            frames.close(IOException("QQ 音乐扫码连接失败"))
                        }

                        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                            frames.close(IOException("QQ 音乐扫码连接已断开"))
                        }
                    }
                )
                try {
                    val mqttId = "${System.currentTimeMillis()}${Random.nextInt(1000, 10_000)}"
                    socket.sendPacket(QQMusicMqttPackets.connect(mqttId, id))
                    val ack = withTimeoutOrNull(HANDSHAKE_TIMEOUT_MS) {
                        QQMusicMqttPackets.parseConnectAck(reader.next())
                    } ?: error("QQ 音乐扫码连接超时")
                    if (ack.reason == 0x9c || ack.reason == 0x9d) {
                        val route = ack.serverReference
                            ?.takeIf { it.matches(Regex("[a-zA-Z0-9.\\-\\[\\]:]+:[0-9]{1,5}")) }
                            ?: error("QQ 音乐扫码服务器返回了无效的路由")
                        // The broker reference is a path segment. TLS always terminates at mu.y.qq.com.
                        path = "$HANDSHAKE_PATH/$route"
                        redirectCount++
                        continue
                    }
                    check(ack.reason == 0) { "QQ 音乐扫码连接未被接受" }
                    socket.sendPacket(QQMusicMqttPackets.subscribe(topic))
                    withTimeoutOrNull(HANDSHAKE_TIMEOUT_MS) {
                        QQMusicMqttPackets.requireSubscription(reader.next())
                    } ?: error("QQ 音乐扫码订阅超时")

                    return coroutineScope {
                        val keepAlive = launch {
                            while (true) {
                                delay(30_000)
                                socket.sendPacket(byteArrayOf(0xC0.toByte(), 0x00).toByteString())
                            }
                        }
                        try {
                            useSubscription {
                                var event: Event? = null
                                while (event == null) {
                                    val packet = reader.next()
                                    when (packet.type) {
                                        3 -> event = QQMusicMqttPackets.parsePublish(packet, topic)
                                        14 -> error("QQ 音乐扫码连接已断开")
                                    }
                                }
                                event
                            }
                        } finally {
                            keepAlive.cancel()
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    // If a redirected hop failed (e.g. HTTP 502), break inner loop to retry fresh hop 0.
                    if (attempt < 2) {
                        delay(250L * (attempt + 1))
                        break
                    }
                    throw e
                } finally {
                    socket.cancel()
                    frames.cancel()
                }
            }
        }
        throw lastError ?: IllegalStateException("QQ 音乐扫码服务器重定向过多")
    }

    data class Event(val type: String, val payload: String)

    private class PacketReader(private val frames: Channel<ByteString>) {
        private val buffer = Buffer()

        suspend fun next(): QQMusicMqttPackets.Packet {
            while (true) {
                QQMusicMqttPackets.takePacket(buffer)?.let { return it }
                val frame = frames.receive()
                check(buffer.size + frame.size <= MAX_PACKET_SIZE) { "QQ 音乐扫码消息超出限制" }
                buffer.write(frame)
            }
        }
    }

    private fun WebSocket.sendPacket(packet: ByteString) {
        check(send(packet)) { "QQ 音乐扫码连接已断开" }
    }

    companion object {
        private const val HANDSHAKE_PATH = "/ws/handshake"
        private const val HANDSHAKE_TIMEOUT_MS = 12_000L
        private const val MAX_PACKET_SIZE = 65_536
    }
}

/** The CONNECT, SUBSCRIBE and receive subset of MQTT 5 used by the QQ Music login broker. */
internal object QQMusicMqttPackets {
    data class Packet(val header: Int, val body: Buffer) {
        val type get() = header ushr 4
    }

    data class ConnectAck(val reason: Int, val serverReference: String?)

    private data class Properties(val type: String? = null, val serverReference: String? = null)

    fun connect(clientId: String, id: String): ByteString = packet(0x10) {
        writeMqttString("MQTT")
        writeByte(5)
        writeByte(2)
        writeShort(45)
        writeProperties {
            writeByte(0x15)
            writeMqttString("pass")
            userProperty("tmeAppID", "qqmusic")
            userProperty("business", "management")
            userProperty("hashTag", id)
            userProperty("clientTag", "management.user")
            userProperty("userID", id)
        }
        writeMqttString(clientId)
    }

    fun subscribe(topic: String): ByteString = packet(0x82) {
        writeShort(1)
        writeProperties {
            userProperty("authorization", "tmelogin")
            userProperty("pubsub", "unicast")
        }
        writeMqttString(topic)
        writeByte(0)
    }

    fun takePacket(source: Buffer): Packet? {
        val prefix = Buffer()
        source.copyTo(prefix, 0, minOf(5L, source.size))
        if (prefix.exhausted()) return null
        val header = prefix.readUnsignedByte()
        val length = prefix.readVariableInteger() ?: return null
        val prefixSize = minOf(5L, source.size) - prefix.size
        if (source.size < prefixSize + length) return null
        source.skip(prefixSize)
        return Packet(header, Buffer().write(source.readByteArray(length.toLong())))
    }

    fun parseConnectAck(packet: Packet): ConnectAck {
        check(packet.header == 0x20) { "QQ 音乐扫码连接响应无效" }
        val body = packet.body
        body.readByte()
        val reason = body.readUnsignedByte()
        return ConnectAck(reason, body.readProperties().serverReference)
    }

    fun requireSubscription(packet: Packet) {
        check(packet.header == 0x90) { "QQ 音乐扫码订阅响应无效" }
        val body = packet.body
        check(body.readShort().toInt() == 1) { "QQ 音乐扫码订阅响应无效" }
        body.readProperties()
        check(body.readUnsignedByte() == 0 && body.exhausted()) { "QQ 音乐扫码订阅未获授权" }
    }

    fun parsePublish(packet: Packet, expectedTopic: String): QQMusicQrEvents.Event? {
        val body = packet.body
        val topic = body.readMqttString()
        val qos = (packet.header ushr 1) and 3
        if (qos != 0 || topic != expectedTopic) return null
        val type = body.readProperties().type ?: return null
        return QQMusicQrEvents.Event(type, body.readUtf8())
    }

    private fun packet(header: Int, content: Buffer.() -> Unit): ByteString {
        val body = Buffer().apply(content)
        return Buffer().apply {
            writeByte(header)
            writeVariableInteger(body.size.toInt())
            writeAll(body)
        }.readByteString()
    }

    private fun Buffer.writeProperties(content: Buffer.() -> Unit) {
        val properties = Buffer().apply(content)
        writeVariableInteger(properties.size.toInt())
        writeAll(properties)
    }

    private fun Buffer.userProperty(key: String, value: String) {
        writeByte(0x26)
        writeMqttString(key)
        writeMqttString(value)
    }

    private fun Buffer.readProperties(): Properties {
        val length = requireNotNull(readVariableInteger())
        val values = Buffer().write(readByteArray(length.toLong()))
        var type: String? = null
        var serverReference: String? = null
        while (!values.exhausted()) {
            val id = values.readUnsignedByte()
            when (id) {
                0x26 -> {
                    val name = values.readMqttString()
                    val value = values.readMqttString()
                    if (name == "type") type = value
                }
                0x1c -> serverReference = values.readMqttString()
                0x03, 0x08, 0x09, 0x12, 0x15, 0x16, 0x1a, 0x1f -> values.skip(values.readUnsignedShort().toLong())
                0x13, 0x21, 0x22, 0x23 -> values.skip(2)
                0x02, 0x11, 0x18, 0x27 -> values.skip(4)
                0x01, 0x17, 0x19, 0x24, 0x25, 0x28, 0x29, 0x2a -> values.skip(1)
                0x0b -> requireNotNull(values.readVariableInteger())
                else -> error("QQ 音乐返回了无法识别的扫码消息")
            }
        }
        return Properties(type, serverReference)
    }

    private fun Buffer.readUnsignedByte(): Int = readByte().toInt() and 0xff

    private fun Buffer.readUnsignedShort(): Int = readShort().toInt() and 0xffff

    private fun Buffer.readMqttString(): String = readUtf8(readUnsignedShort().toLong())

    private fun Buffer.writeMqttString(value: String) {
        val encoded = value.toByteArray(Charsets.UTF_8)
        require(encoded.size <= 0xffff)
        writeShort(encoded.size)
        write(encoded)
    }

    private fun Buffer.readVariableInteger(): Int? {
        var value = 0
        repeat(4) { index ->
            if (exhausted()) return null
            val digit = readUnsignedByte()
            value = value or ((digit and 0x7f) shl (7 * index))
            if (digit and 0x80 == 0) return value
        }
        error("QQ 音乐扫码消息长度无效")
    }

    private fun Buffer.writeVariableInteger(input: Int) {
        var remaining = input
        do {
            val digit = remaining and 0x7f
            remaining = remaining ushr 7
            writeByte(if (remaining == 0) digit else digit or 0x80)
        } while (remaining != 0)
    }
}

