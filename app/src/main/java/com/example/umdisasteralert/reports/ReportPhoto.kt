package com.example.umdisasteralert.reports

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max

internal object ReportPhoto {
    private const val MAX_EDGE = 960
    private const val MAX_BYTES = 384 * 1024

    /** Decode a bounded image and store a JPEG with the report, independent of the picker URI. */
    fun read(resolver: ContentResolver, uri: Uri): ByteArray {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val longestEdge = max(info.size.width, info.size.height)
                decoder.setTargetSampleSize(((longestEdge - 1) / MAX_EDGE + 1).coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            decodeSampled(resolver, uri)
        }
        try {
            val output = ByteArrayOutputStream()
            for (quality in listOf(82, 65, 45)) {
                output.reset()
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output) && output.size() <= MAX_BYTES) {
                    return output.toByteArray()
                }
            }
            throw IOException("Photo could not be stored within the size limit")
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeSampled(resolver: ContentResolver, uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Photo cannot be read")

        val options = BitmapFactory.Options()
        while (max(bounds.outWidth, bounds.outHeight) / options.inSampleSize.coerceAtLeast(1) > MAX_EDGE) {
            options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Photo cannot be read")
    }
}
