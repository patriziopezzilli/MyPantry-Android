package com.patriziopezzilli.mypantry.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.patriziopezzilli.mypantry.core.intake.RecognizedLine
import kotlinx.coroutines.tasks.await

interface TextRecognizing {
    suspend fun recognize(bitmap: Bitmap): List<RecognizedLine>
}

class MLKitTextRecognizer : TextRecognizing {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun recognize(bitmap: Bitmap): List<RecognizedLine> {
        val image = InputImage.fromBitmap(bitmap, 0)
        val result = recognizer.process(image).await()
        val lines = mutableListOf<RecognizedLine>()
        for (block in result.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox
                if (box != null) {
                    lines.add(
                        RecognizedLine(
                            text = line.text,
                            left = box.left.toFloat(),
                            top = box.top.toFloat(),
                            width = box.width().toFloat(),
                            height = box.height().toFloat()
                        )
                    )
                } else {
                    lines.add(RecognizedLine(line.text, 0f, lines.size * 20f, 100f, 18f))
                }
            }
        }
        return lines
    }

    @Suppress("DEPRECATION")
    fun decodeUri(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= 28) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        } catch (_: Exception) {
            null
        }
    }
}
