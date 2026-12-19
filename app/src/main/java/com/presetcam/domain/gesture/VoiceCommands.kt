package com.presetcam.domain.gesture

import java.text.Normalizer

enum class VoiceCommand { TAKE_PHOTO, START_VIDEO, STOP_VIDEO }

/**
 * Turns what the recogniser heard into a camera command. Only whole words count, so "cheeseburger"
 * or "photographer" in a conversation nearby does not fire the shutter.
 */
object VoiceCommands {

    private val photoWords = listOf(
        "cheese", "smile", "capture", "shoot", "take a picture", "take a photo", "take picture", "take photo",
        "ouistiti", "souriez", "prends une photo", "prendre une photo",
    )
    private val startVideoWords = listOf("record video", "start recording", "start video", "record", "action", "filme", "enregistre")
    private val stopVideoWords = listOf("stop recording", "stop video", "stop", "cut", "arrete", "coupez")

    fun match(heard: String, videoMode: Boolean, recording: Boolean): VoiceCommand? {
        val text = normalise(heard)
        if (text.isBlank()) return null
        return when {
            recording -> if (stopVideoWords.any { contains(text, it) }) VoiceCommand.STOP_VIDEO else null
            videoMode -> if (startVideoWords.any { contains(text, it) } || photoWords.any { contains(text, it) }) VoiceCommand.START_VIDEO else null
            else -> if (photoWords.any { contains(text, it) }) VoiceCommand.TAKE_PHOTO else null
        }
    }

    internal fun normalise(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9 ]+"), " ")
            .replace(Regex(" +"), " ")
            .trim()

    private fun contains(text: String, phrase: String): Boolean = " $text ".contains(" $phrase ")
}
