package com.billsplitter.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.media.ExifInterface
import com.billsplitter.app.model.OcrLineBox
import com.billsplitter.app.model.ParsedReceipt
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

data class ScanResult(
    val parsedReceipt: ParsedReceipt,
    val previewBitmap: Bitmap?
)

/**
 * Runs on-device ML Kit OCR on captured bill photos or gallery images and converts
 * bounding-box text lines into a structured [ParsedReceipt].
 */
object ReceiptOcrScanner {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun scanFromFile(file: File): ScanResult = withContext(Dispatchers.IO) {
        val bitmap = decodeOrientedBitmap(file)
            ?: throw IllegalStateException("Could not decode captured photo.")
        scanBitmap(bitmap)
    }

    suspend fun scanFromUri(context: Context, uri: Uri): ScanResult = withContext(Dispatchers.IO) {
        val inputImage = InputImage.fromFilePath(context, uri)
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
        val visionText = recognizer.process(inputImage).await()
        val boxes = extractBoxes(visionText)
        val imageHeight = inputImage.height.toFloat().coerceAtLeast(1f)
        val parsed = ReceiptParser.parseOcrBoxes(boxes, imageHeight)
        ScanResult(parsedReceipt = parsed, previewBitmap = bitmap)
    }

    suspend fun scanBitmap(bitmap: Bitmap): ScanResult = withContext(Dispatchers.IO) {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val visionText = recognizer.process(inputImage).await()
        val boxes = extractBoxes(visionText)
        val parsed = ReceiptParser.parseOcrBoxes(boxes, bitmap.height.toFloat().coerceAtLeast(1f))
        ScanResult(parsedReceipt = parsed, previewBitmap = bitmap)
    }

    private fun extractBoxes(visionText: com.google.mlkit.vision.text.Text): List<OcrLineBox> {
        val boxes = mutableListOf<OcrLineBox>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val rect = line.boundingBox ?: continue
                boxes.add(
                    OcrLineBox(
                        text = line.text,
                        left = rect.left.toFloat(),
                        top = rect.top.toFloat(),
                        right = rect.right.toFloat(),
                        bottom = rect.bottom.toFloat()
                    )
                )
            }
        }
        return boxes
    }

    private fun decodeOrientedBitmap(file: File): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, options)

        // Keep high clarity while preventing OOM on 48MP+ phone cameras
        val maxDim = 2048
        var sampleSize = 1
        while (options.outWidth / sampleSize > maxDim || options.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        if (rotationDegrees == 0f) return raw

        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }
}
