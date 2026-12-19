package com.presetcam.domain.sharing

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.ChecksumException
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.FormatException
import com.google.zxing.LuminanceSource
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.WriterException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** A QR code as modules (true = dark), quiet zone included. */
class QrMatrix(val size: Int, private val dark: BooleanArray) {
    operator fun get(x: Int, y: Int): Boolean = dark[y * size + x]
}

/** QR codes through ZXing core (pure Java, no Play Services, works offline). */
object QrCodes {
    private const val QUIET_ZONE_MODULES: Int = 4

    /** Medium error correction: survives a smudged screen or a bit of glare. Null if [text] can't fit one code. */
    fun encode(text: String): QrMatrix? = try {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to QUIET_ZONE_MODULES,
        )
        val bits = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
        val size = bits.width
        QrMatrix(size, BooleanArray(size * size) { bits.get(it % size, it / size) })
    } catch (e: WriterException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    /** Reads a code from a camera frame's luma (Y) plane; [rowStride] may be wider than [width]. */
    fun decodeLuma(luma: ByteArray, rowStride: Int, width: Int, height: Int): String? =
        decode(PlanarYUVLuminanceSource(luma, rowStride, height, 0, 0, width, height, false))

    /** Reads a code from ARGB pixels (a photo or screenshot). */
    fun decodeArgb(pixels: IntArray, width: Int, height: Int): String? = decode(RGBLuminanceSource(width, height, pixels))

    private fun decode(source: LuminanceSource): String? {
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        )
        val reader = QRCodeReader()
        // Light codes on a dark screen are read inverted too.
        for (candidate in listOf(source, source.invert())) {
            try {
                return reader.decode(BinaryBitmap(HybridBinarizer(candidate)), hints).text
            } catch (e: NotFoundException) {
                reader.reset()
            } catch (e: ChecksumException) {
                reader.reset()
            } catch (e: FormatException) {
                reader.reset()
            }
        }
        return null
    }
}
