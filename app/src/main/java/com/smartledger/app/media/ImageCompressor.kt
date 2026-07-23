package com.smartledger.app.media

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * 方法描述:高分辨率图片压缩后再送大模型，节省 token
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.3.0      新增压缩工具
 */
object ImageCompressor {

    /**
     * 方法描述:压缩 Bitmap 为 JPEG Base64（最长边限制 + 质量递减）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.String
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun toJpegBase64(bitmap: Bitmap, maxSide: Int = 1280, maxBytes: Int = 350_000): String {
        var bmp = scaleDown(bitmap, maxSide)
        var quality = 78
        var bytes: ByteArray
        do {
            val stream = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            bytes = stream.toByteArray()
            quality -= 12
        } while (bytes.size > maxBytes && quality >= 40)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun scaleDown(src: Bitmap, maxSide: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = maxOf(w, h)
        if (longest <= maxSide) return src
        val scale = maxSide.toFloat() / longest
        val matrix = Matrix().apply { postScale(scale, scale) }
        return Bitmap.createBitmap(src, 0, 0, w, h, matrix, true)
    }
}
