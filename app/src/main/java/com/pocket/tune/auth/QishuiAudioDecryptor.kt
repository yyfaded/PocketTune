package com.pocket.tune.auth

import java.io.ByteArrayOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 汽水音乐 CENC 音频解密器（纯 Kotlin 实现，无外部原生依赖）。
 *
 * 协议与算法移植自两个 MIT 开源项目：
 * - 520Qiuyu/qishui-decrypt-tool（MIT License，lib/decode-spade.js 与 lib/cenc.js）：
 *   spade_a / PlayAuth → 16 字节 AES-128 密钥；支持非分片（moov/stbl）与分片（moof/trun）MP4。
 * - guowenye/qishui-api（MIT License，src/audioDecryptor.js）：
 *   非分片 MP4 清除 senc/sinf/saio/saiz 等加密盒、重写 stco 偏移，并在含 dfLa 盒时还原纯 FLAC 流。
 */
internal object QishuiAudioDecryptor {

    data class DecryptedAudio(
        val bytes: ByteArray,
        val extension: String
    )

    private val SPADE_PREFIX = intArrayOf(0xFA, 0x55)
    private val ENCRYPTED_BOX_TYPES = setOf("senc", "saio", "saiz", "sinf", "schi", "tenc", "schm", "frma")
    private val CONTAINER_BOX_TYPES = setOf("moov", "trak", "mdia", "minf", "stbl")
    private const val MAX_SAMPLE_COUNT = 250_000
    private const val MAX_CHUNK_COUNT = 250_000

    /**
     * 将汽水音乐返回的一级加密密钥（spade_a / PlayAuth Base64 字符串或 32 位 hex）解出 16 字节 AES-128 密钥。
     */
    fun decodeSpadeA(rawKeyOrSpade: String): ByteArray? {
        val trimmed = rawKeyOrSpade.trim()
        if (trimmed.isEmpty()) return null
        if (isHexKey(trimmed)) return hexToBytes(trimmed)

        val hexKey = decodeSpadeToHex(trimmed) ?: return null
        return if (isHexKey(hexKey)) hexToBytes(hexKey) else null
    }

    internal fun decodeSpadeToHex(spadeA: String): String? {
        val bytes = decodeBase64(spadeA) ?: return null
        if (bytes.size < 3) return null
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val paddingLength = (b0 xor b1 xor b2) - 48
        if (paddingLength < 0 || bytes.size < paddingLength + 2) return null

        val inner = bytes.copyOfRange(1, bytes.size - paddingLength)
        val decoded = decryptSpadeInner(inner)
        if (decoded.isEmpty()) return null

        val skipBytes = decodeBase36(decoded[0].toInt() and 0xFF)
        val decodedMessageLength = bytes.size - paddingLength - 2
        val endIndex = 1 + decodedMessageLength - skipBytes
        if (endIndex <= 1 || endIndex > decoded.size) return null

        val keyStr = String(decoded, 1, endIndex - 1, Charsets.UTF_8).trim()
        return keyStr.lowercase().takeIf { isHexKey(it) }
    }

    private fun decryptSpadeInner(bytes: ByteArray): ByteArray {
        val result = ByteArray(bytes.size)
        val buff = IntArray(SPADE_PREFIX.size + bytes.size)
        buff[0] = SPADE_PREFIX[0]
        buff[1] = SPADE_PREFIX[1]
        for (i in bytes.indices) {
            buff[i + 2] = bytes[i].toInt() and 0xFF
        }
        for (i in bytes.indices) {
            var value = ((bytes[i].toInt() and 0xFF) xor buff[i]) - Integer.bitCount(i) - 21
            while (value < 0) value += 0xFF
            result[i] = (value and 0xFF).toByte()
        }
        return result
    }

    private fun decodeBase36(codePoint: Int): Int = when (codePoint) {
        in 48..57 -> codePoint - 48
        in 97..122 -> codePoint - 97 + 10
        else -> 0xFF
    }

    private fun isHexKey(value: String): Boolean =
        value.length == 32 && value.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }

    private fun hexToBytes(hex: String): ByteArray {
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    /**
     * 解密 CENC（AES-128-CTR）加密的 MP4 音频流为 ExoPlayer 可直接解码的 .m4a 或 .flac 字节流。
     */
    fun decryptCencMp4(data: ByteArray, key: ByteArray): DecryptedAudio {
        require(key.size == 16) { "AES-128 密钥长度必须为 16 字节" }
        val topBoxes = readBoxes(data, 0, data.size)
        val moov = topBoxes.firstOrNull { it.type == "moov" }
            ?: error("音频容器缺少 moov box")
        val hasMoof = topBoxes.any { it.type == "moof" }
        return if (!hasMoof) {
            decryptNonFragmented(data, topBoxes, moov, key)
        } else {
            decryptFragmented(data, topBoxes, moov, key)
        }
    }

    private data class Mp4Box(
        val type: String,
        val start: Int,
        val size: Int,
        val headerSize: Int
    ) {
        val dataStart: Int get() = start + headerSize
        val dataEnd: Int get() = start + size
    }

    private data class StscEntry(
        val firstChunk: Int,
        val samplesPerChunk: Int
    )

    private fun decryptNonFragmented(
        data: ByteArray,
        topBoxes: List<Mp4Box>,
        moov: Mp4Box,
        key: ByteArray
    ): DecryptedAudio {
        val ftyp = topBoxes.firstOrNull { it.type == "ftyp" }
        val trak = findBox(data, "trak", moov.dataStart, moov.dataEnd) ?: error("缺少 trak box")
        val mdia = findBox(data, "mdia", trak.dataStart, trak.dataEnd) ?: error("缺少 mdia box")
        val minf = findBox(data, "minf", mdia.dataStart, mdia.dataEnd) ?: error("缺少 minf box")
        val stbl = findBox(data, "stbl", minf.dataStart, minf.dataEnd) ?: error("缺少 stbl box")
        val stblBoxes = readBoxes(data, stbl.dataStart, stbl.dataEnd)
        val stsd = stblBoxes.firstOrNull { it.type == "stsd" } ?: error("缺少 stsd box")
        val stsz = stblBoxes.firstOrNull { it.type == "stsz" } ?: error("缺少 stsz box")
        val stsc = stblBoxes.firstOrNull { it.type == "stsc" } ?: error("缺少 stsc box")
        val stco = stblBoxes.firstOrNull { it.type == "stco" } ?: error("缺少 stco box")
        val senc = stblBoxes.firstOrNull { it.type == "senc" }
            ?: findBox(data, "senc", moov.dataStart, moov.dataEnd)
            ?: error("缺少 senc box")

        val sampleSizes = parseStsz(data, stsz)
        val stscEntries = parseStsc(data, stsc)
        val chunkOffsets = parseStco(data, stco)
        val ivs = parseSenc(data, senc)
        if (ivs.size < sampleSizes.size) error("senc IV 数量不足(${ivs.size} < ${sampleSizes.size})")

        val sampleOffsets = buildSampleOffsets(chunkOffsets, stscEntries, sampleSizes)
        val decryptedMdatPayload = ByteArrayOutputStream(sampleSizes.sum().coerceAtLeast(1024))
        val keySpec = SecretKeySpec(key, "AES")
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")

        for (i in sampleSizes.indices) {
            val offset = sampleOffsets[i]
            val size = sampleSizes[i]
            if (offset < 0 || offset + size > data.size) error("音频样本越界($offset + $size > ${data.size})")
            val decrypted = decryptCtrSample(cipher, keySpec, data, offset, size, ivs[i])
            decryptedMdatPayload.write(decrypted)
        }
        val mdatBytes = decryptedMdatPayload.toByteArray()

        // 若内层为 FLAC 封装（含 dfLa 盒），直接还原标准原生 FLAC 文件
        val flacMeta = scanForFlacMetadata(data, stsd.dataStart, stsd.dataEnd)
        if (flacMeta != null) {
            val metaStart = if (flacMeta.size > 4) 4 else 0
            val out = ByteArrayOutputStream(4 + (flacMeta.size - metaStart) + mdatBytes.size)
            out.write("fLaC".toByteArray(Charsets.US_ASCII))
            out.write(flacMeta, metaStart, flacMeta.size - metaStart)
            out.write(mdatBytes)
            return DecryptedAudio(out.toByteArray(), ".flac")
        }

        val ctx = RebuildContext(sampleSizes, stscEntries, chunkOffsets.size)
        val ftypSize = ftyp?.size ?: 0
        val dummyMoovBody = rebuildContainerChildren(data, moov.dataStart, moov.dataEnd, 0, ctx)
        val newMdatDataOffset = ftypSize + (dummyMoovBody.size + 8) + 8
        val cleanMoovBody = rebuildContainerChildren(data, moov.dataStart, moov.dataEnd, newMdatDataOffset, ctx)

        val out = ByteArrayOutputStream(ftypSize + cleanMoovBody.size + 8 + mdatBytes.size + 8)
        if (ftyp != null) {
            out.write(data, ftyp.start, ftyp.size)
        }
        writeBox(out, "moov", cleanMoovBody)
        writeBox(out, "mdat", mdatBytes)
        return DecryptedAudio(out.toByteArray(), ".m4a")
    }

    private fun decryptFragmented(
        data: ByteArray,
        topBoxes: List<Mp4Box>,
        moov: Mp4Box,
        key: ByteArray
    ): DecryptedAudio {
        val out = data.copyOf()
        val keySpec = SecretKeySpec(key, "AES")
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")

        for (i in topBoxes.indices) {
            val box = topBoxes[i]
            if (box.type != "moof") continue
            val mdat = ((i + 1) until topBoxes.size)
                .asSequence()
                .map { topBoxes[it] }
                .takeWhile { it.type != "moof" }
                .firstOrNull { it.type == "mdat" }
            val traf = findBox(data, "traf", box.dataStart, box.dataEnd) ?: continue
            val trafBoxes = readBoxes(data, traf.dataStart, traf.dataEnd)
            val tfhd = trafBoxes.firstOrNull { it.type == "tfhd" } ?: continue
            val trun = trafBoxes.firstOrNull { it.type == "trun" } ?: continue
            val senc = trafBoxes.firstOrNull { it.type == "senc" } ?: continue

            var p = tfhd.dataStart
            val tfFlags = readUInt32BE(data, p) and 0xFFFFFF
            p += 8
            var defaultSampleSize = 0
            var baseDataOffset = box.start
            if ((tfFlags and 0x000001) != 0) {
                baseDataOffset = readUInt64BE(data, p).toInt()
                p += 8
            } else if ((tfFlags and 0x020000) != 0) {
                baseDataOffset = box.start
            }
            if ((tfFlags and 0x000002) != 0) p += 4
            if ((tfFlags and 0x000008) != 0) p += 4
            if ((tfFlags and 0x000010) != 0) {
                defaultSampleSize = readUInt32BE(data, p)
                p += 4
            }

            var q = trun.dataStart
            val trFlags = readUInt32BE(data, q) and 0xFFFFFF
            val sampleCount = readUInt32BE(data, q + 4)
            q += 8
            var dataOffset = 0
            if ((trFlags and 0x000001) != 0) {
                dataOffset = readInt32BE(data, q)
                q += 4
            }
            if ((trFlags and 0x000004) != 0) q += 4

            val sampleSizes = IntArray(sampleCount)
            for (s in 0 until sampleCount) {
                if ((trFlags and 0x000100) != 0) q += 4
                if ((trFlags and 0x000200) != 0) {
                    sampleSizes[s] = readUInt32BE(data, q)
                    q += 4
                } else {
                    sampleSizes[s] = defaultSampleSize
                }
                if ((trFlags and 0x000400) != 0) q += 4
                if ((trFlags and 0x000800) != 0) q += 4
            }

            val ivs = parseSenc(data, senc)
            var off = if ((trFlags and 0x000001) != 0) baseDataOffset + dataOffset else (mdat?.dataStart ?: box.dataEnd)
            if (mdat != null && off < mdat.dataStart) off = mdat.dataStart

            for (s in 0 until sampleCount) {
                val size = sampleSizes[s]
                if (s >= ivs.size || size <= 0 || off + size > out.size) break
                val decrypted = decryptCtrSample(cipher, keySpec, out, off, size, ivs[s])
                System.arraycopy(decrypted, 0, out, off, size)
                off += size
            }
        }

        // 将 moov 中 stsd 的 enca 标记还原为真实 codec（mp4a / fLaC）
        val moovBoxes = readBoxes(data, moov.dataStart, moov.dataEnd)
        for (trak in moovBoxes.filter { it.type == "trak" }) {
            val mdia = findBox(data, "mdia", trak.dataStart, trak.dataEnd) ?: continue
            val minf = findBox(data, "minf", mdia.dataStart, mdia.dataEnd) ?: continue
            val stbl = findBox(data, "stbl", minf.dataStart, minf.dataEnd) ?: continue
            val stsd = findBox(data, "stsd", stbl.dataStart, stbl.dataEnd) ?: continue
            patchEncaInPlace(out, data, stsd)
        }
        return DecryptedAudio(out, ".m4a")
    }

    private fun patchEncaInPlace(out: ByteArray, data: ByteArray, stsd: Mp4Box) {
        val encaPos = indexOfAscii(data, "enca", stsd.dataStart, stsd.dataEnd)
        if (encaPos < 0) return
        val hasDfla = indexOfAscii(data, "dfLa", encaPos + 4, stsd.dataEnd) >= 0
        val replacement = if (hasDfla) "fLaC" else "mp4a"
        val repBytes = replacement.toByteArray(Charsets.US_ASCII)
        System.arraycopy(repBytes, 0, out, encaPos, 4)
    }

    private class RebuildContext(
        val sampleSizes: IntArray,
        val stscEntries: List<StscEntry>,
        val chunkCount: Int
    )

    private fun rebuildContainerChildren(
        data: ByteArray,
        start: Int,
        end: Int,
        newMdatDataOffset: Int,
        ctx: RebuildContext
    ): ByteArray {
        val out = ByteArrayOutputStream()
        var pos = start
        while (pos + 8 <= end) {
            val boxSize = readUInt32BE(data, pos)
            if (boxSize < 8 || pos + boxSize > end) {
                out.write(data, pos, end - pos)
                break
            }
            val type = readAscii(data, pos + 4, 4)
            when {
                type in ENCRYPTED_BOX_TYPES -> {
                    // 跳过加密相关盒（senc / saio / saiz / sinf 等）
                }
                type == "stsd" -> {
                    val cleanStsd = rebuildStsdBody(data, pos + 8, pos + boxSize)
                    writeBox(out, "stsd", cleanStsd)
                }
                type == "stco" -> {
                    val offsets = calculateChunkOffsets(ctx.sampleSizes, ctx.stscEntries, ctx.chunkCount, newMdatDataOffset)
                    val cleanStco = buildStcoBody(data, pos + 8, offsets)
                    writeBox(out, "stco", cleanStco)
                }
                type in CONTAINER_BOX_TYPES -> {
                    val inner = rebuildContainerChildren(data, pos + 8, pos + boxSize, newMdatDataOffset, ctx)
                    writeBox(out, type, inner)
                }
                else -> {
                    out.write(data, pos, boxSize)
                }
            }
            pos += boxSize
        }
        return out.toByteArray()
    }

    /**
     * stsd 为 FullBox：前 8 字节是 version(1)+flags(3)+entry_count(4)，之后才是 sample entry（如 enca）。
     * enca 为 AudioSampleEntry：前 28 字节是声道/采样率等固定字段，之后才是 esds / sinf 等子盒。
     */
    private fun rebuildStsdBody(data: ByteArray, bodyStart: Int, bodyEnd: Int): ByteArray {
        if (bodyEnd - bodyStart < 8) return data.copyOfRange(bodyStart, bodyEnd)
        val out = ByteArrayOutputStream(bodyEnd - bodyStart)
        out.write(data, bodyStart, 8) // version + flags + entry_count
        var pos = bodyStart + 8
        while (pos + 8 <= bodyEnd) {
            val entrySize = readUInt32BE(data, pos)
            if (entrySize < 8 || pos + entrySize > bodyEnd) {
                out.write(data, pos, bodyEnd - pos)
                break
            }
            val entryType = readAscii(data, pos + 4, 4)
            if (entryType == "enca" && entrySize >= 36) {
                val entryOut = ByteArrayOutputStream(entrySize)
                // AudioSampleEntry 28 字节固定头
                entryOut.write(data, pos + 8, 28)
                var childPos = pos + 36
                val entryEnd = pos + entrySize
                while (childPos + 8 <= entryEnd) {
                    val childSize = readUInt32BE(data, childPos)
                    if (childSize < 8 || childPos + childSize > entryEnd) {
                        entryOut.write(data, childPos, entryEnd - childPos)
                        break
                    }
                    val childType = readAscii(data, childPos + 4, 4)
                    if (childType !in ENCRYPTED_BOX_TYPES) {
                        entryOut.write(data, childPos, childSize)
                    }
                    childPos += childSize
                }
                writeBox(out, "mp4a", entryOut.toByteArray())
            } else {
                out.write(data, pos, entrySize)
            }
            pos += entrySize
        }
        return out.toByteArray()
    }

    private fun decryptCtrSample(
        cipher: Cipher,
        keySpec: SecretKeySpec,
        data: ByteArray,
        offset: Int,
        length: Int,
        ivBytes: ByteArray
    ): ByteArray {
        val counter = ByteArray(16)
        val copyLen = ivBytes.size.coerceAtMost(16)
        System.arraycopy(ivBytes, 0, counter, 0, copyLen)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, IvParameterSpec(counter))
        return cipher.doFinal(data, offset, length)
    }

    private fun readBoxes(data: ByteArray, start: Int, end: Int): List<Mp4Box> {
        val boxes = mutableListOf<Mp4Box>()
        var p = start
        while (p + 8 <= end) {
            var size = readUInt32BE(data, p)
            val type = readAscii(data, p + 4, 4)
            var header = 8
            if (size == 1 && p + 16 <= end) {
                size = readUInt64BE(data, p + 8).toInt()
                header = 16
            } else if (size == 0) {
                size = end - p
            }
            if (size < header || p + size > end) break
            boxes.add(Mp4Box(type, p, size, header))
            p += size
        }
        return boxes
    }

    private fun findBox(data: ByteArray, targetType: String, start: Int, end: Int): Mp4Box? =
        readBoxes(data, start, end).firstOrNull { it.type == targetType }

    private fun parseStsz(data: ByteArray, stsz: Mp4Box): IntArray {
        val sampleSize = readUInt32BE(data, stsz.dataStart + 4)
        val sampleCount = readUInt32BE(data, stsz.dataStart + 8)
        require(sampleCount in 1..MAX_SAMPLE_COUNT) { "stsz 样本数量异常($sampleCount)" }
        if (sampleSize != 0) return IntArray(sampleCount) { sampleSize }
        val sizes = IntArray(sampleCount)
        var p = stsz.dataStart + 12
        for (i in 0 until sampleCount) {
            sizes[i] = readUInt32BE(data, p)
            p += 4
        }
        return sizes
    }

    private fun parseStsc(data: ByteArray, stsc: Mp4Box): List<StscEntry> {
        val count = readUInt32BE(data, stsc.dataStart + 4)
        val entries = ArrayList<StscEntry>(count)
        var p = stsc.dataStart + 8
        for (i in 0 until count) {
            entries.add(StscEntry(firstChunk = readUInt32BE(data, p), samplesPerChunk = readUInt32BE(data, p + 4)))
            p += 12
        }
        return entries
    }

    private fun parseStco(data: ByteArray, stco: Mp4Box): IntArray {
        val count = readUInt32BE(data, stco.dataStart + 4)
        require(count in 1..MAX_CHUNK_COUNT) { "stco chunk 数量异常($count)" }
        val offsets = IntArray(count)
        var p = stco.dataStart + 8
        for (i in 0 until count) {
            offsets[i] = readUInt32BE(data, p)
            p += 4
        }
        return offsets
    }

    private fun parseSenc(data: ByteArray, senc: Mp4Box): List<ByteArray> {
        var p = senc.dataStart
        val verFlags = readUInt32BE(data, p)
        val version = (verFlags ushr 24) and 0xFF
        val flags = verFlags and 0xFFFFFF
        val sampleCount = readUInt32BE(data, p + 4)
        require(sampleCount in 0..MAX_SAMPLE_COUNT) { "senc 样本数异常($sampleCount)" }
        p += 8
        val ivSize = if (version == 1) 16 else 8
        val ivs = ArrayList<ByteArray>(sampleCount)
        for (i in 0 until sampleCount) {
            if (p + ivSize > senc.dataEnd) break
            ivs.add(data.copyOfRange(p, p + ivSize))
            p += ivSize
            if ((flags and 0x02) != 0 && p + 2 <= senc.dataEnd) {
                val subCount = ((data[p].toInt() and 0xFF) shl 8) or (data[p + 1].toInt() and 0xFF)
                p += 2 + subCount * 6
            }
        }
        return ivs
    }

    private fun buildSampleOffsets(
        chunkOffsets: IntArray,
        stscEntries: List<StscEntry>,
        sampleSizes: IntArray
    ): IntArray {
        val offsets = IntArray(sampleSizes.size)
        var sampleIndex = 0
        for (c in chunkOffsets.indices) {
            val chunkNumber = c + 1
            val spc = samplesPerChunkFor(stscEntries, chunkNumber)
            var offset = chunkOffsets[c]
            for (s in 0 until spc) {
                if (sampleIndex >= sampleSizes.size) break
                offsets[sampleIndex] = offset
                offset += sampleSizes[sampleIndex]
                sampleIndex++
            }
        }
        if (sampleIndex != sampleSizes.size) {
            error("样本偏移表不匹配($sampleIndex != ${sampleSizes.size})")
        }
        return offsets
    }

    private fun calculateChunkOffsets(
        sampleSizes: IntArray,
        stscEntries: List<StscEntry>,
        chunkCount: Int,
        baseOffset: Int
    ): IntArray {
        val offsets = IntArray(chunkCount)
        var currentOffset = baseOffset
        var sampleIndex = 0
        for (chunkIndex in 1..chunkCount) {
            offsets[chunkIndex - 1] = currentOffset
            val spc = samplesPerChunkFor(stscEntries, chunkIndex)
            for (s in 0 until spc) {
                if (sampleIndex < sampleSizes.size) currentOffset += sampleSizes[sampleIndex]
                sampleIndex++
            }
        }
        return offsets
    }

    private fun samplesPerChunkFor(entries: List<StscEntry>, chunkNumber: Int): Int {
        var spc = entries.firstOrNull()?.samplesPerChunk ?: 1
        for (entry in entries) {
            if (chunkNumber >= entry.firstChunk) spc = entry.samplesPerChunk else break
        }
        return spc
    }

    private fun buildStcoBody(data: ByteArray, stcoBodyStart: Int, offsets: IntArray): ByteArray {
        val out = ByteArray(8 + offsets.size * 4)
        System.arraycopy(data, stcoBodyStart, out, 0, 8)
        var p = 8
        for (offset in offsets) {
            writeUInt32BE(out, p, offset)
            p += 4
        }
        return out
    }

    private fun scanForFlacMetadata(data: ByteArray, start: Int, end: Int): ByteArray? {
        val markerPos = indexOfAscii(data, "dfLa", start, end)
        if (markerPos < start + 4) return null
        val boxSize = readUInt32BE(data, markerPos - 4)
        if (boxSize < 8 || markerPos - 4 + boxSize > end) return null
        return data.copyOfRange(markerPos + 4, markerPos - 4 + boxSize)
    }

    private fun indexOfAscii(data: ByteArray, needle: String, start: Int, end: Int): Int {
        val n = needle.toByteArray(Charsets.US_ASCII)
        val limit = (end - n.size).coerceAtMost(data.size - n.size)
        outer@ for (i in start.coerceAtLeast(0)..limit) {
            for (j in n.indices) {
                if (data[i + j] != n[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun writeBox(out: ByteArrayOutputStream, type: String, body: ByteArray) {
        val header = ByteArray(8)
        writeUInt32BE(header, 0, body.size + 8)
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        System.arraycopy(typeBytes, 0, header, 4, 4)
        out.write(header)
        out.write(body)
    }

    private fun readInt32BE(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)

    private fun readUInt32BE(data: ByteArray, offset: Int): Int = readInt32BE(data, offset)

    private fun readUInt64BE(data: ByteArray, offset: Int): Long {
        val hi = readInt32BE(data, offset).toLong() and 0xFFFFFFFFL
        val lo = readInt32BE(data, offset + 4).toLong() and 0xFFFFFFFFL
        return (hi shl 32) or lo
    }

    private fun writeUInt32BE(dest: ByteArray, offset: Int, value: Int) {
        dest[offset] = ((value ushr 24) and 0xFF).toByte()
        dest[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        dest[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        dest[offset + 3] = (value and 0xFF).toByte()
    }

    private fun readAscii(data: ByteArray, offset: Int, length: Int): String =
        String(data, offset, length, Charsets.US_ASCII)

    /** 兼容 API 24+ 与 JVM 单元测试的纯 Kotlin Base64 解码器。 */
    private fun decodeBase64(input: String): ByteArray? {
        val clean = buildString(input.length) {
            for (ch in input) {
                when {
                    ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '+' || ch == '/' || ch == '=' -> append(ch)
                    ch == '-' -> append('+')
                    ch == '_' -> append('/')
                    ch.isWhitespace() -> Unit
                    else -> return null
                }
            }
        }
        if (clean.isEmpty()) return ByteArray(0)
        val padded = when (clean.length % 4) {
            0 -> clean
            2 -> "$clean=="
            3 -> "$clean="
            else -> return null
        }
        val out = ByteArrayOutputStream((padded.length * 3) / 4)
        var i = 0
        while (i < padded.length) {
            val c0 = base64Val(padded[i])
            val c1 = base64Val(padded[i + 1])
            val c2 = if (padded[i + 2] == '=') -1 else base64Val(padded[i + 2])
            val c3 = if (padded[i + 3] == '=') -1 else base64Val(padded[i + 3])
            if (c0 < 0 || c1 < 0 || (padded[i + 2] != '=' && c2 < 0) || (padded[i + 3] != '=' && c3 < 0)) {
                return null
            }
            out.write((c0 shl 2) or (c1 ushr 4))
            if (c2 >= 0) {
                out.write(((c1 and 0x0F) shl 4) or (c2 ushr 2))
                if (c3 >= 0) {
                    out.write(((c2 and 0x03) shl 6) or c3)
                }
            }
            i += 4
        }
        return out.toByteArray()
    }

    private fun base64Val(ch: Char): Int = when (ch) {
        in 'A'..'Z' -> ch - 'A'
        in 'a'..'z' -> ch - 'a' + 26
        in '0'..'9' -> ch - '0' + 52
        '+' -> 62
        '/' -> 63
        else -> -1
    }
}
