package com.pocket.tune.auth

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap

/**
 * 二维码生成与解析工具类（基于 ZXing 引擎）
 */
object QrCodeUtils {

    /**
     * 将任意文本或授权 URL 编码为黑白分明的高清二维码 Bitmap
     *
     * @param content 原始文本/链接
     * @param sizePx 二维码正方形边长像素（默认 512px，保证在高分辨率手机屏幕上绝对清晰）
     * @param margin 边距白边格数（默认 1 格）
     */
    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        margin: Int = 1
    ): Bitmap {
        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
            put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            put(EncodeHintType.MARGIN, margin)
        }

        val bitMatrix = QRCodeWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            hints
        )

        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)

        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }

    /** [generateQrBitmap] 的兼容别名（网易云登录服务里按这个名字调用）。 */
    fun generateQrCodeBitmap(content: String, sizePx: Int = 512): Bitmap =
        generateQrBitmap(content, sizePx)

    /**
     * 将接口返回的二进制图片流（如 QQ 音乐直接返回的 PNG 字节）解码为 Bitmap
     */
    fun decodeImageBytesToBitmap(bytes: ByteArray): Bitmap? {
        return runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
