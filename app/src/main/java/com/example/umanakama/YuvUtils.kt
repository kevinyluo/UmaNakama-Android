package com.example.umanakama

import android.content.Context
import android.graphics.*
import android.media.Image
import android.util.Log
import java.nio.ByteBuffer
import android.graphics.*
import java.io.ByteArrayOutputStream


object YuvUtils {

    fun imageToNV21(image: Image): ByteArray {
        val width = image.width
        val height = image.height
        val ySize = width * height
        val uvSize = width * height / 4

        val nv21 = ByteArray(ySize + uvSize * 2)

        val yBuffer = image.planes[0].buffer
        val uBuffer = image.planes[1].buffer
        val vBuffer = image.planes[2].buffer

        var rowStride = image.planes[0].rowStride
        var pos = 0

        for (row in 0 until height) {
            yBuffer.position(row * rowStride)
            yBuffer.get(nv21, pos, width)
            pos += width
        }

        rowStride = image.planes[2].rowStride
        val pixelStride = image.planes[2].pixelStride

        for (row in 0 until height / 2) {
            vBuffer.position(row * rowStride)
            uBuffer.position(row * rowStride)
            for (col in 0 until width / 2) {
                nv21[pos++] = vBuffer.get()
                nv21[pos++] = uBuffer.get()
                vBuffer.position(vBuffer.position() + pixelStride - 1)
                uBuffer.position(uBuffer.position() + pixelStride - 1)
            }
        }

        return nv21
    }

    fun nv21ToBitmap(context: Context, nv21: ByteArray, width: Int, height: Int): Bitmap {
        val yuvImage = YuvImage(nv21, ImageFormat.NV21, width, height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, width, height), 100, out)
        val imageBytes = out.toByteArray()
        return BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
    }
}
