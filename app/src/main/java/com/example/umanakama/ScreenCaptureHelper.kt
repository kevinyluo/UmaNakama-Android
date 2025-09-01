package com.example.umanakama

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import java.util.Timer
import java.util.TimerTask
import android.graphics.PixelFormat

class ScreenCaptureHelper(
    private val context: Context,
    resultCode: Int,
    data: Intent
) {
    private var mediaProjection: MediaProjection? = null
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private val timer = Timer()

    init {
        val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = projectionManager.getMediaProjection(resultCode, data)

        val metrics = DisplayMetrics()
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager.defaultDisplay.getRealMetrics(metrics)

        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)

        mediaProjection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                Log.d("UMA_DEBUG", "MediaProjection stopped")
                imageReader?.close()
                virtualDisplay?.release()
            }
        }, Handler(Looper.getMainLooper()))

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "UmaNakamaCapture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            null
        )
    }

    fun startCapturing(onFrame: (Bitmap) -> Unit) {
        timer.schedule(object : TimerTask() {
            override fun run() {
                val image = imageReader?.acquireLatestImage() ?: return
                val planes = image.planes

                val buffer = planes[0].buffer
                val pixelStride = planes[0].pixelStride
                val rowStride = planes[0].rowStride
                val rowPadding = rowStride - pixelStride * image.width

                val fullBitmap = Bitmap.createBitmap(
                    image.width + rowPadding / pixelStride,
                    image.height,
                    Bitmap.Config.ARGB_8888
                )
                fullBitmap.copyPixelsFromBuffer(buffer)
                image.close()

                try {
                    // 🟥 Draw red debug rectangle on the fullBitmap
                    val canvas = android.graphics.Canvas(fullBitmap)
                    val paint = android.graphics.Paint().apply {
                        color = android.graphics.Color.RED
                        strokeWidth = 4f
                        style = android.graphics.Paint.Style.STROKE
                    }
                    canvas.drawRect(162f, 362f, 850f, 510f, paint)

                    // Crop the red box area
                    val cropped = Bitmap.createBitmap(fullBitmap, 162, 362, 688, 148)
                    onFrame(cropped)// After cropping the image, this calls onFrame to process the cropped bitmap
                } catch (e: Exception) {
                    Log.e("UMA_DEBUG", "Failed to crop bitmap: ${e.message}")
                }
            }
        }, 0, 1000)
    }

    fun stopCapturing() {
        timer.cancel()
        imageReader?.close()
        virtualDisplay?.release()
        mediaProjection?.stop()
        Log.d("UMA_DEBUG", "Screen capturing stopped and resources released")
    }


}
