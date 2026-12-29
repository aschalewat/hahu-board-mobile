package com.hahuboard.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Plays the 203 recorded syllables from `assets/audio/<key>.wav`.
 *
 * [play] suspends until the recording has finished, so a caller can chain syllables and pauses;
 * cancelling the calling coroutine stops the sound. A missing or undecodable recording is skipped
 * silently, as the original application did.
 */
class SyllablePlayer(private val context: Context, private val volume: () -> Float) {

    suspend fun play(soundKey: String) = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine { cont ->
            val player = MediaPlayer()
            var released = false
            fun release() {
                if (!released) {
                    released = true
                    runCatching { player.release() }
                }
            }
            cont.invokeOnCancellation { release() }
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                context.assets.openFd("audio/$soundKey.wav").use { fd ->
                    player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                }
                val v = volume().coerceIn(0f, 1f)
                player.setVolume(v, v)
                player.setOnCompletionListener {
                    release()
                    if (cont.isActive) cont.resume(Unit)
                }
                player.setOnErrorListener { _, _, _ ->
                    release()
                    if (cont.isActive) cont.resume(Unit)
                    true
                }
                player.prepare()
                player.start()
            } catch (e: IOException) {
                release()
                if (cont.isActive) cont.resume(Unit)
            } catch (e: IllegalStateException) {
                release()
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }
}
