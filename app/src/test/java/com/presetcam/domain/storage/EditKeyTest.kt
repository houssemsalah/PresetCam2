package com.presetcam.domain.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditKeyTest {

    @Test
    fun oneLocalPhotoGetsOneNameByEveryRoute() {
        val routes = listOf(
            "content://media/external/images/media/1234",
            "content://media/external_primary/images/media/1234",
            "content://media/picker/0/com.android.providers.media.photopicker/media/1234",
            "content://media/picker_get_content/0/com.android.providers.media.photopicker/media/1234",
            "content://com.android.providers.media.documents/document/image%3A1234",
        )
        assertEquals(setOf("media:image:1234"), routes.map(EditKey::canonical).toSet())
    }

    @Test
    fun otherAddressesKeepTheirOwnName() {
        val others = listOf(
            "content://media/picker/0/com.google.android.apps.photos.cloudpicker/media/1234",
            "content://media/external/video/media/1234",
            "content://com.android.providers.media.documents/document/video%3A1234",
            "content://com.android.externalstorage.documents/document/primary%3ADCIM%2Fa.jpg",
            "file:///sdcard/DCIM/a.jpg",
        )
        for (a in others) assertEquals(a, EditKey.canonical(a))
    }

    @Test
    fun differentPhotosNeverShareAName() {
        assertTrue(EditKey.canonical("content://media/external/images/media/12") != EditKey.canonical("content://media/external/images/media/123"))
    }

    @Test
    fun editsAreKeptForThousandsOfPhotos() {
        // 3,000 typical edit files of 6 KB: all kept (the old rule kept 500).
        val docs = (0 until 3000).map { EditRetention.Doc("d$it.json", 6_000, it.toLong()) }
        assertTrue(EditRetention.toRemove(docs).isEmpty())
    }

    @Test
    fun aStorePastItsBudgetLosesOnlyItsOldestFiles() {
        val docs = (0 until 3000).map { EditRetention.Doc("d$it.json", 30_000, it.toLong()) }
        val removed = EditRetention.toRemove(docs)
        assertTrue(removed.isNotEmpty())
        val kept = docs.filter { it.name !in removed }
        assertTrue(kept.sumOf { it.bytes } <= EditRetention.BUDGET_BYTES)
        // Every removed file is older than every kept one, and the newest 2,000 all stay.
        val newestRemoved = docs.filter { it.name in removed }.maxOf { it.modified }
        assertTrue(newestRemoved < kept.minOf { it.modified })
        assertTrue(kept.size >= EditRetention.KEEP_ALWAYS)
    }
}
