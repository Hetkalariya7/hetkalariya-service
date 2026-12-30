package com.hetkalariya.service.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.hetkalariya.service.utils.FileUtils
import java.io.File
import java.io.FileOutputStream

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    ENHANCED("Enhanced"),
    GRAYSCALE("Grayscale"),
    BLACK_WHITE("B&W Document")
}

object ImageProcessor {

    fun loadOrientedBitmap(context: Context, uri: Uri, maxDim: Int = 2400): Bitmap {
        val temp = FileUtils.copyUriToTempFile(context, uri, "img")
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(temp.absolutePath, opts)
                ?: throw IllegalStateException("Could not decode image file.")
            val exif = try { ExifInterface(temp.absolutePath) } catch (_: Exception) { null }
            val orientation = exif?.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            ) ?: ExifInterface.ORIENTATION_NORMAL
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                else -> return bmp
            }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            if (rotated != bmp) bmp.recycle()
            return rotated
        } finally {
            temp.delete()
        }
    }

    fun compressImage(
        context: Context,
        uri: Uri,
        quality: Int,
        maxDim: Int = 2200,
        onProgress: (Float, String) -> Unit
    ): File {
        onProgress(0.25f, "Loading image...")
        val bmp = loadOrientedBitmap(context, uri, maxDim)
        onProgress(0.65f, "Compressing at $quality% quality...")
        val out = FileUtils.createOutputFile(context, "compressed_img", "jpg")
        val flat = flattenToWhite(bmp)
        FileOutputStream(out).use { flat.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), it) }
        if (flat != bmp) flat.recycle()
        bmp.recycle()
        onProgress(1f, "Done!")
        return out
    }

    fun resizeImage(
        context: Context,
        uri: Uri,
        targetWidth: Int,
        targetHeight: Int,
        quality: Int = 92,
        onProgress: (Float, String) -> Unit
    ): File {
        onProgress(0.25f, "Loading image...")
        val bmp = loadOrientedBitmap(context, uri, 4000)
        onProgress(0.65f, "Resizing to ${targetWidth}×${targetHeight}...")
        val w = targetWidth.coerceIn(16, 6000)
        val h = targetHeight.coerceIn(16, 6000)
        val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
        val out = FileUtils.createOutputFile(context, "resized_${w}x${h}", "jpg")
        val flat = flattenToWhite(scaled)
        FileOutputStream(out).use { flat.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        if (flat != scaled) flat.recycle()
        if (scaled != bmp) scaled.recycle()
        bmp.recycle()
        onProgress(1f, "Done!")
        return out
    }

    fun cropImage(
        context: Context,
        uri: Uri,
        leftFraction: Float,
        topFraction: Float,
        rightFraction: Float,
        bottomFraction: Float,
        onProgress: (Float, String) -> Unit
    ): File {
        onProgress(0.25f, "Loading image...")
        val bmp = loadOrientedBitmap(context, uri, 3000)
        val x = (leftFraction.coerceIn(0f, 0.9f) * bmp.width).toInt()
        val y = (topFraction.coerceIn(0f, 0.9f) * bmp.height).toInt()
        val r = (rightFraction.coerceIn(leftFraction + 0.05f, 1f) * bmp.width).toInt()
        val b = (bottomFraction.coerceIn(topFraction + 0.05f, 1f) * bmp.height).toInt()
        val w = (r - x).coerceAtLeast(16)
        val h = (b - y).coerceAtLeast(16)
        onProgress(0.65f, "Cropping to ${w}×${h}...")
        val cropped = Bitmap.createBitmap(bmp, x, y, w, h)
        val out = FileUtils.createOutputFile(context, "cropped_img", "png")
        FileOutputStream(out).use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (cropped != bmp) cropped.recycle()
        bmp.recycle()
        onProgress(1f, "Done!")
        return out
    }

    fun convertFormat(
        context: Context,
        uri: Uri,
        targetExt: String,
        quality: Int = 92,
        onProgress: (Float, String) -> Unit
    ): File {
        onProgress(0.25f, "Decoding source image...")
        val bmp = loadOrientedBitmap(context, uri, 3200)
        val ext = targetExt.lowercase().trimStart('.')
        onProgress(0.7f, "Converting to ${ext.uppercase()}...")
        val out = FileUtils.createOutputFile(context, "converted", ext)
        FileOutputStream(out).use { fos ->
            when (ext) {
                "png" -> bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                "webp" -> {
                    val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                    bmp.compress(fmt, quality, fos)
                }
                else -> {
                    val flat = flattenToWhite(bmp)
                    flat.compress(Bitmap.CompressFormat.JPEG, quality, fos)
                    if (flat != bmp) {
                        flat.recycle()
                    }
                    Unit
                }
            }
            Unit
        }
        bmp.recycle()
        onProgress(1f, "Done!")
        return out
    }

    fun rotateAndFlipImage(
        context: Context,
        uri: Uri,
        degrees: Float,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        onProgress: (Float, String) -> Unit
    ): File {
        onProgress(0.25f, "Loading image...")
        val bmp = loadOrientedBitmap(context, uri, 3200)
        val matrix = Matrix().apply {
            postRotate(degrees)
            postScale(if (flipHorizontal) -1f else 1f, if (flipVertical) -1f else 1f)
        }
        onProgress(0.65f, "Applying transformation...")
        val result = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
        val out = FileUtils.createOutputFile(context, "rotated_img", "png")
        FileOutputStream(out).use { result.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (result != bmp) result.recycle()
        bmp.recycle()
        onProgress(1f, "Done!")
        return out
    }

    fun imagesToPdf(
        context: Context,
        uris: List<Uri>,
        marginPt: Int = 20,
        filter: ScanFilter = ScanFilter.ORIGINAL,
        onProgress: (Float, String) -> Unit
    ): File {
        if (uris.isEmpty()) throw IllegalArgumentException("Select at least one image.")
        val pdf = PdfDocument()
        val pageW = 595 // A4 width pt
        val pageH = 842 // A4 height pt

        uris.forEachIndexed { idx, uri ->
            onProgress(
                (idx + 1).toFloat() / (uris.size + 0.5f),
                "Adding image ${idx + 1} of ${uris.size}..."
            )
            var bmp = loadOrientedBitmap(context, uri, 2000)
            if (filter != ScanFilter.ORIGINAL) {
                val filtered = applyScanFilter(bmp, filter)
                if (filtered != bmp) bmp.recycle()
                bmp = filtered
            }
            val availW = pageW - marginPt * 2
            val availH = pageH - marginPt * 2
            val scale = minOf(availW.toFloat() / bmp.width, availH.toFloat() / bmp.height)
            val drawW = (bmp.width * scale).toInt()
            val drawH = (bmp.height * scale).toInt()
            val left = (pageW - drawW) / 2
            val top = (pageH - drawH) / 2

            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(
                bmp,
                Rect(0, 0, bmp.width, bmp.height),
                Rect(left, top, left + drawW, top + drawH),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            pdf.finishPage(page)
            bmp.recycle()
        }

        val out = FileUtils.createOutputFile(
            context,
            if (filter != ScanFilter.ORIGINAL) "scanned_doc" else "images_to_pdf",
            "pdf"
        )
        FileOutputStream(out).use { pdf.writeTo(it) }
        pdf.close()
        onProgress(1f, "PDF created!")
        return out
    }

    fun applyScanFilter(src: Bitmap, filter: ScanFilter): Bitmap {
        if (filter == ScanFilter.ORIGINAL) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint()
        val cm = ColorMatrix()
        when (filter) {
            ScanFilter.ENHANCED -> {
                val contrast = 1.35f
                val brightness = -18f
                cm.set(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            ScanFilter.GRAYSCALE -> {
                cm.setSaturation(0f)
            }
            ScanFilter.BLACK_WHITE -> {
                val sat = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 2.6f
                val shift = -200f
                val thresh = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, shift,
                        0f, contrast, 0f, 0f, shift,
                        0f, 0f, contrast, 0f, shift,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(sat)
                cm.postConcat(thresh)
            }
            ScanFilter.ORIGINAL -> Unit
        }
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun flattenToWhite(src: Bitmap): Bitmap {
        if (!src.hasAlpha()) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }
}
