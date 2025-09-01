package com.example.umanakama

import android.app.Activity
import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private var hasRequestedPermission = false

    private val projectionPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            Log.d("UMA_DEBUG", "Projection permission result: ${result.resultCode}")

            if (result.resultCode == RESULT_OK && result.data != null) {
                Log.d("UMA_DEBUG", "Permission granted — launching OverlayService")

                val intent = Intent(this, OverlayService::class.java).apply {
                    putExtra("resultCode", result.resultCode)
                    putExtra("data", result.data)
                }
                ContextCompat.startForegroundService(this, intent)
            } else {
                Log.e("UMA_DEBUG", "Screen capture permission was denied")
            }
        }

    override fun onResume() {
        super.onResume()
        Log.d("UMA_DEBUG", "onResume called")

        if (!hasRequestedPermission) {
            hasRequestedPermission = true
            Log.d("UMA_DEBUG", "Requesting screen capture permission")
            requestScreenCapturePermission()
        }
    }

    private fun requestScreenCapturePermission() {
        val mediaProjectionManager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val captureIntent = mediaProjectionManager.createScreenCaptureIntent()
        projectionPermissionLauncher.launch(captureIntent)
    }
}
