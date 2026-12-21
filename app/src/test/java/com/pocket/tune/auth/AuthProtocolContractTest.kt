package com.pocket.tune.auth

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class AuthProtocolContractTest {

    @Test
    fun qishuiExtractsAvatarFromNestedJsonObjectAndSerializedJsonString() {
        val rawObj = JSONObject(
            """{"need_complete_url":true,"template_prefix":"","uri":"","urls":["https://p3.douyinpic.com/aweme/720x720/aweme-avatar/test-black.jpeg?from=1"]}"""
        )
        assertEquals(
            "https://p3.douyinpic.com/aweme/720x720/aweme-avatar/test-black.jpeg?from=1",
            QishuiAuthService.extractQishuiImageUrl(rawObj)
        )
        assertEquals(
            "https://p3.douyinpic.com/aweme/720x720/aweme-avatar/test-black.jpeg?from=1",
            QishuiAuthService.extractQishuiImageUrl(rawObj.toString())
        )
        val coverObj = JSONObject(
            """{"urls":["https://p3-luna.douyinpic.com/img"],"uri":"tos-cn-i-xxx/abc","template_prefix":"c5"}"""
        )
        assertEquals(
            "https://p3-luna.douyinpic.com/img/tos-cn-i-xxx/abc~c5-resize:400:400.image",
            QishuiAuthService.extractQishuiImageUrl(coverObj)
        )
    }

    @Test
    fun qishuiParsesTitlePlaylistsIncludingLikedAndDouyinCollected() {
        val service = QishuiDataService()
        val account = MusicAccount(
            platform = MusicPlatform.QISHUI,
            userId = "u100",
            nickname = "tester",
            avatarUrl = "",
            token = "t"
        )
        val likedRow = JSONObject(
            """{
              "base_info": {"id": "pl_liked", "title": "我喜欢的音乐", "type": 1},
              "display_info": {"url_cover": {"urls": ["https://p3.douyinpic.com/cover1.jpeg"], "uri": ""}},
              "resource_cnt": {"media_count": 29, "track_cnt": 20, "douyin_like_video_cnt": 9}
            }"""
        )
        val douyinRow = JSONObject(
            """{
              "base_info": {"id": "pl_dy", "title": "抖音收藏的音乐", "type": 5},
              "display_info": {"url_cover": {"urls": ["https://p3.douyinpic.com/cover2.jpeg"], "uri": ""}},
              "resource_cnt": {"track_cnt": 10, "douyin_like_video_cnt": 12}
            }"""
        )
        val liked = service.parsePlaylist(likedRow, account, owned = true)
        val douyin = service.parsePlaylist(douyinRow, account, owned = true)

        assertNotNull(liked)
        assertEquals("我喜欢的音乐", liked!!.name)
        assertEquals(29, liked.songCount)
        assertTrue(liked.isFavoriteList)
        assertEquals("qishui_type:1", liked.sourceGid)
        assertEquals("https://p3.douyinpic.com/cover1.jpeg", liked.coverUrl)

        assertNotNull(douyin)
        assertEquals("抖音收藏的音乐", douyin!!.name)
        assertEquals(22, douyin.songCount)
        assertFalse(douyin.isFavoriteList)
        assertEquals("qishui_type:5", douyin.sourceGid)
        assertEquals("https://p3.douyinpic.com/cover2.jpeg", douyin.coverUrl)
    }

    @Test
    fun qishuiParsesTrackAndUgcVideoEntities() {
        val service = QishuiDataService()
        val ugcRow = JSONObject(
            """{
              "ugc_video_entity": {
                "base_info": {"id": "v999", "title": "抖音热曲片段", "duration": 45},
                "author": {"nickname": "某音乐人"},
                "display_info": {"url_cover": {"urls": ["https://p3.douyinpic.com/v999.jpeg"], "uri": ""}}
              }
            }"""
        )
        val parsed = service.parseTrack(ugcRow)
        assertNotNull(parsed)
        assertEquals("v999", parsed!!.songId)
        assertEquals("抖音热曲片段", parsed.title)
        assertEquals("某音乐人", parsed.artist)
        assertEquals(45_000L, parsed.durationMs)
        assertEquals("ugc_video", parsed.extra["media_type"])
        assertEquals("https://p3.douyinpic.com/v999.jpeg", parsed.coverUrl)
    }

    @Test
    fun qishuiDecodesRealSpadeAToAes128HexKey() {
        val hex = QishuiAudioDecryptor.decodeSpadeToHex("k7wdxFCMHsVPsgTPToEwy0+EN81mhyj5Z4Qs+WaoL+N8rzSqqg==")
        assertEquals("2b62729a4f27f2f9a2936f6f3e190296", hex)
        val bytes = QishuiAudioDecryptor.decodeSpadeA("k7wdxFCMHsVPsgTPToEwy0+EN81mhyj5Z4Qs+WaoL+N8rzSqqg==")
        assertNotNull(bytes)
        assertEquals(16, bytes!!.size)
    }

    @Test
    fun qishuiDecryptsNonFragmentedCencMp4AndStripsEncryptionBoxes() {
        val key = ByteArray(16) { (it + 1).toByte() }
        val plainSample0 = "HELLO_QISHUI_SAMPLE_0_0123456789".toByteArray(Charsets.US_ASCII)
        val plainSample1 = "SECOND_AUDIO_FRAME_ABCDEF12345678".toByteArray(Charsets.US_ASCII)
        val iv0 = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val iv1 = byteArrayOf(8, 7, 6, 5, 4, 3, 2, 1)

        fun encryptCtr(plain: ByteArray, iv8: ByteArray): ByteArray {
            val counter = ByteArray(16)
            System.arraycopy(iv8, 0, counter, 0, 8)
            val cipher = Cipher.getInstance("AES/CTR/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(counter))
            return cipher.doFinal(plain)
        }

        val enc0 = encryptCtr(plainSample0, iv0)
        val enc1 = encryptCtr(plainSample1, iv1)

        fun box(type: String, body: ByteArray): ByteArray {
            val out = ByteArray(8 + body.size)
            val size = out.size
            out[0] = ((size ushr 24) and 0xFF).toByte()
            out[1] = ((size ushr 16) and 0xFF).toByte()
            out[2] = ((size ushr 8) and 0xFF).toByte()
            out[3] = (size and 0xFF).toByte()
            System.arraycopy(type.toByteArray(Charsets.US_ASCII), 0, out, 4, 4)
            System.arraycopy(body, 0, out, 8, body.size)
            return out
        }

        fun u32(v: Int): ByteArray = byteArrayOf(
            ((v ushr 24) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            (v and 0xFF).toByte()
        )

        fun concat(vararg parts: ByteArray): ByteArray {
            val bos = ByteArrayOutputStream()
            parts.forEach { bos.write(it) }
            return bos.toByteArray()
        }

        val ftyp = box("ftyp", "M4A ".toByteArray(Charsets.US_ASCII) + u32(0) + "isom".toByteArray(Charsets.US_ASCII))
        val esds = box("esds", ByteArray(12) { 0x42 })
        val sinf = box("sinf", box("frma", "mp4a".toByteArray(Charsets.US_ASCII)))
        val enca = box("enca", concat(ByteArray(28), esds, sinf))
        val stsd = box("stsd", concat(u32(0), u32(1), enca))
        val stsz = box("stsz", concat(u32(0), u32(0), u32(2), u32(enc0.size), u32(enc1.size)))
        val stsc = box("stsc", concat(u32(0), u32(1), u32(1), u32(2), u32(1)))
        val senc = box("senc", concat(u32(0), u32(2), iv0, iv1))

        // Build moov with placeholder stco first so we know exact mdat offset
        fun buildMoov(chunkOffset: Int): ByteArray {
            val stco = box("stco", concat(u32(0), u32(1), u32(chunkOffset)))
            val stbl = box("stbl", concat(stsd, stsz, stsc, stco, senc))
            val minf = box("minf", stbl)
            val mdia = box("mdia", minf)
            val trak = box("trak", mdia)
            return box("moov", trak)
        }

        val dummyMoov = buildMoov(0)
        val mdatDataOffset = ftyp.size + dummyMoov.size + 8
        val moov = buildMoov(mdatDataOffset)
        val mdat = box("mdat", concat(enc0, enc1))
        val encryptedFile = concat(ftyp, moov, mdat)

        val decrypted = QishuiAudioDecryptor.decryptCencMp4(encryptedFile, key)
        assertEquals(".m4a", decrypted.extension)
        val ascii = String(decrypted.bytes, Charsets.ISO_8859_1)
        assertTrue(ascii.contains("mp4a"))
        assertFalse(ascii.contains("enca"))
        assertFalse(ascii.contains("senc"))
        assertFalse(ascii.contains("sinf"))
        assertTrue(ascii.contains("esds"))
        val expectedPayload = concat(plainSample0, plainSample1)
        val actualMdatTail = decrypted.bytes.copyOfRange(decrypted.bytes.size - expectedPayload.size, decrypted.bytes.size)
        assertArrayEquals(expectedPayload, actualMdatTail)
    }

    @Test
    fun neteaseParsesCookiesWithoutAttributesAndEncryptsWeapiForm() {
        val cookies = NeteaseAuthService.parseCookies(
            headerCookies = listOf(
                "MUSIC_U=abc123token; Max-Age=1296000; Expires=Fri, 01 Jan 2027 00:00:00 GMT; Path=/; HttpOnly",
                "__csrf=xyz987; Path=/; SameSite=None; Secure"
            ),
            bodyCookieStr = "NMTID=nmt42; Path=/; Expires=Fri, 01 Jan 2027 00:00:00 GMT, MUSIC_A=; Path=/"
        )
        assertEquals("abc123token", cookies["MUSIC_U"])
        assertEquals("xyz987", cookies["__csrf"])
        assertEquals("nmt42", cookies["NMTID"])
        assertFalse(cookies.containsKey("Path"))
        assertFalse(cookies.containsKey("Expires"))
        assertFalse(cookies.containsKey("Max-Age"))
        assertFalse(cookies.containsKey("SameSite"))

        val form = NeteaseAuthService.encryptWeapiForm("""{"type":3,"csrf_token":""}""")
        assertTrue(form.startsWith("params="))
        assertTrue(form.contains("&encSecKey="))
        val encSecKey = form.substringAfter("&encSecKey=")
        assertEquals(256, encSecKey.length)
    }

    @Test
    fun qqMusicParsesPtuiArgsHash33AndNickLogoProfile() {
        val args = QQMusicAuthService.parsePtuiArgs("ptuiCB('0','0','https://ptlogin2.y.qq.com/check_sig?a=1','0','登录成功！', '小明')")
        assertNotNull(args)
        assertEquals("0", args!![0])
        assertEquals("https://ptlogin2.y.qq.com/check_sig?a=1", args[2])
        assertEquals("小明", args[5])

        assertTrue(QQMusicAuthService.hash33("sample-qrsig", 0) >= 0)

        val account = parseQQMusicAccount(
            JSONObject()
                .put("str_musicid", "12345678")
                .put("musickey", "Q_H_L_validtoken")
                .put("nick", "测试昵称")
                .put("logo", "http://thirdqq.qlogo.cn/avatar.jpg"),
            loginType = 2
        )
        assertEquals("测试昵称", account.nickname)
        assertEquals("https://thirdqq.qlogo.cn/avatar.jpg", account.avatarUrl)
    }
}
