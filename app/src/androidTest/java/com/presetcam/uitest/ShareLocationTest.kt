package com.presetcam.uitest

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.ui.share.ShareSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * A photo shared from the gallery or editor goes without its location unless "Keep location when
 * sharing" is on (R-077). The test writes a JPEG with a location and a camera model, prepares it
 * the way Share does, and reads the copy the receiving app would get.
 */
@RunWith(AndroidJUnit4::class)
class ShareLocationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = Gallery.target

    private fun note(text: String) = instrumentation.sendStatus(0, Bundle().apply { putString("share-location", text) })

    private fun photoWithLocation(): File {
        val dir = File(context.cacheDir, "share/test-source").apply { mkdirs() }
        val file = File(dir, "Located photo.jpg")
        val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(90, 140, 200)) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        ExifInterface(file).apply {
            setLatLong(36.8625, 10.1956)
            setAltitude(12.0)
            setAttribute(ExifInterface.TAG_MODEL, "SM-S938B")
            saveAttributes()
        }
        assertNotNull("the test photo must carry a location", ExifInterface(file).latLong)
        return file
    }

    @Test
    fun sharedCopyHasNoLocationButKeepsTheRest() {
        val source = photoWithLocation()
        val uri = FileProvider.getUriForFile(context, context.packageName + ".probe", source)
        val prepared = ShareSheet.prepare(context, listOf(ShareSheet.Item(uri, "image/jpeg", isVideo = false)), keepLocation = false)
        val sent = prepared.uris.single()
        assertNotEquals("a copy is sent, not the saved photo", uri, sent)
        assertEquals(0, prepared.locationKept)
        val exif = context.contentResolver.openInputStream(sent)!!.use { ExifInterface(it) }
        assertNull("the shared copy has no location", exif.latLong)
        assertNull("no altitude either", exif.getAttribute(ExifInterface.TAG_GPS_ALTITUDE))
        assertEquals("other details stay", "SM-S938B", exif.getAttribute(ExifInterface.TAG_MODEL))
        assertNotNull("the saved photo still has its location", ExifInterface(source).latLong)
        note("copy ${sent.lastPathSegment}: location removed, model kept, original untouched")
    }

    @Test
    fun keepLocationSendsThePhotoAsSaved() {
        val source = photoWithLocation()
        val uri = FileProvider.getUriForFile(context, context.packageName + ".probe", source)
        val prepared = ShareSheet.prepare(context, listOf(ShareSheet.Item(uri, "image/jpeg", isVideo = false)), keepLocation = true)
        assertEquals(uri, prepared.uris.single())
        assertEquals(0, prepared.locationKept)
    }

    @Test
    fun photoWithoutLocationIsSentAsSaved() {
        val dir = File(context.cacheDir, "share/test-source").apply { mkdirs() }
        val file = File(dir, "Plain photo.jpg")
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, context.packageName + ".probe", file)
        val prepared = ShareSheet.prepare(context, listOf(ShareSheet.Item(uri, "image/jpeg", isVideo = false)), keepLocation = false)
        assertEquals(uri, prepared.uris.single())
    }
}
