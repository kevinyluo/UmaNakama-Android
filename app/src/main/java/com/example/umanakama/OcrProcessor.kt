package com.example.umanakama

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object OcrProcessor {

    fun process(bitmap: Bitmap, context: Context, callback: (String) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val lines = visionText.textBlocks.flatMap { it.lines.map { it.text.trim() } }
                Log.d("UMA_DEBUG", "OCR lines: $lines")

                if (lines.size < 2) {
                    callback("Not enough text detected")
                    return@addOnSuccessListener
                }

                val combinedText = lines.joinToString("\n")
                val eventDetails = EventMatcher.match(combinedText, context)
                callback(eventDetails ?: "Event not found")
            }
            .addOnFailureListener { e ->
                Log.e("UMA_DEBUG", "OCR failed: ${e.message}")
                callback("OCR failed")
            }
    }
}

