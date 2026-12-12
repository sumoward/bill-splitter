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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

internal suspend fun <T> File.useTemporaryCapture(scan: suspend (File) -> T): T =
    try {
        scan(this)
    } finally {
        withContext(Dispatchers.IO + NonCancellable) { delete() }
    }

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
        val bitmap = decodeOrientedBitmapFromUri(context, uri)
            ?: throw IllegalStateException("Could not decode selected photo.")
        scanBitmap(bitmap)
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

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(options.outWidth, options.outHeight)
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        return applyExifOrientation(raw, orientation)
    }

    private fun decodeOrientedBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri) ?: return null
        boundsStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight)
        }
        val raw = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        return applyExifOrientation(raw, orientation)
    }

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int = 2048): Int {
        if (width <= 0 || height <= 0) return 1
        // Keep high clarity while preventing OOM on 50MP / 200MP Galaxy S24 series cameras
        var sampleSize = 1
        while (width / sampleSize > maxDim || height / sampleSize > maxDim) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun applyExifOrientation(raw: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return raw
        }
        val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (transformed !== raw) {
            raw.recycle()
        }
        return transformed
    }
}
