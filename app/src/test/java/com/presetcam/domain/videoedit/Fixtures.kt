package com.presetcam.domain.videoedit

/** Shared test data: 10 s videos, a photo and a song. */
internal object Fixtures {
    const val S: Long = Us.PER_SECOND

    val videoA = MediaSource("a", "content://a.mp4", SourceKind.VIDEO, 10 * S, width = 1920, height = 1080, frameRate = 30f)
    val videoB = MediaSource("b", "content://b.mp4", SourceKind.VIDEO, 10 * S, width = 1920, height = 1080, frameRate = 30f)
    val videoC = MediaSource("c", "content://c.mp4", SourceKind.VIDEO, 10 * S, width = 1920, height = 1080, frameRate = 30f)
    val photo = MediaSource("p", "content://p.jpg", SourceKind.IMAGE, 0, width = 4000, height = 3000)
    val song = MediaSource("song", "content://song.m4a", SourceKind.AUDIO, 60 * S)
    val voice = MediaSource("voice", "content://voice.m4a", SourceKind.AUDIO, 20 * S)

    fun editor(): TimelineEditor = TimelineEditor(IdGenerator.sequential())

    fun EditResult.ok(): EditResult.Applied =
        this as? EditResult.Applied ?: throw AssertionError("expected the edit to apply, got $this")

    /** Three whole 10 s clips a, b, c, with every source added. */
    fun threeClips(editor: TimelineEditor = editor()): Timeline {
        var t = Timeline()
        for (s in listOf(videoA, videoB, videoC, photo, song, voice)) t = editor.addSource(t, s).ok().timeline
        for (id in listOf("a", "b", "c")) t = editor.insertClip(t, id).ok().timeline
        return t
    }
}
