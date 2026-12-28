package com.aftts.tts

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.io.File

object Player {
    @JvmStatic
    @Suppress("DEPRECATION")
    fun play(pcm: ByteArray, rate: Int) {
        val ch = AudioFormat.CHANNEL_OUT_MONO
        val min = AudioTrack.getMinBufferSize(rate, ch, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack(AudioManager.STREAM_MUSIC, rate, ch,
                AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 8192), AudioTrack.MODE_STREAM)
        try {
            t.play()
            var off = 0
            while (off < pcm.size) {
                val n = t.write(pcm, off, pcm.size - off)
                if (n <= 0) break
                off += n
            }
        } finally {
            try { t.stop() } catch (ignore: Throwable) {}
            t.release()
        }
    }

    /**
     * Plays audio while it is still being made. The track opens on the first buffer, so the first
     * words are heard as soon as the engine produces them instead of after the whole text is ready.
     * Writes block when the buffer is full, which is what keeps memory flat on a long text.
     */
    class Stream : Offline.Sink {
        private var track: AudioTrack? = null
        private var written = 0L          // frames handed to the track
        private var rate = 24000
        private var last = 0              // the last sample handed over, for the closing fade
        private var speed = 1f            // set before or during playback

        @Synchronized
        override fun start(sampleRate: Int) {
            if (track != null) return
            rate = sampleRate
            val ch = AudioFormat.CHANNEL_OUT_MONO
            val min = AudioTrack.getMinBufferSize(rate, ch, AudioFormat.ENCODING_PCM_16BIT)
            @Suppress("DEPRECATION")
            val t = AudioTrack(AudioManager.STREAM_MUSIC, rate, ch,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 8192), AudioTrack.MODE_STREAM)
            track = t
            written = 0
            t.play()
            if (speed != 1f) applySpeed(t, speed)
        }

        /**
         * The phone's own speed change (pitch kept). Used for the online voice, whose own speed
         * processing is what left a buzz at the end of a faster reading.
         */
        @Volatile private var closed = false

        override fun stopped(): Boolean = closed

        override fun speed(factor: Float): Boolean = setSpeed(factor)

        fun setSpeed(factor: Float): Boolean {
            if (factor < 0.5f || factor > 2f) return false // outside what the platform handles cleanly
            synchronized(this) {
                speed = factor
                val t = track ?: return true
                return applySpeed(t, factor)
            }
        }

        private fun applySpeed(t: AudioTrack, factor: Float): Boolean {
            return try {
                t.playbackParams = t.playbackParams.setSpeed(factor)
                true
            } catch (e: Throwable) {
                speed = 1f
                false
            }
        }

        override fun write(pcm: ByteArray, off: Int, len: Int) {
            val t = synchronized(this) { track } ?: return
            var o = off
            val end = off + len
            while (o < end) {
                val n = t.write(pcm, o, end - o)
                if (n <= 0) return
                o += n
                synchronized(this) {
                    written += n / 2
                    if (n >= 2) last = (((pcm[o - 2].toInt() and 0xFF) or (pcm[o - 1].toInt() shl 8)).toShort()).toInt()
                }
            }
        }

        /** Lets the queued audio play out, then closes the track. Call after the last write. */
        fun finish() {
            val t = synchronized(this) { track } ?: return
            fadeOut(t)
            val total = synchronized(this) { written }
            val realTime = (total * 1000L / rate) / Math.max(0.25f, synchronized(this) { speed }).toDouble()
            val deadline = System.currentTimeMillis() + 30000L + realTime.toLong()
            while (System.currentTimeMillis() < deadline) {
                if (t.playbackHeadPosition.toLong() >= total) break
                try { Thread.sleep(15) } catch (ie: InterruptedException) { Thread.currentThread().interrupt(); break }
            }
            // the last frames may still sit in the output buffer: give the device time to render them
            // instead of flushing them away, which is heard as a click right after the last word
            try { Thread.sleep(160) } catch (ie: InterruptedException) { Thread.currentThread().interrupt() }
            endOfStream()
        }

        /**
         * Closes the track after a normal end. No flush here on purpose: flush throws away whatever is
         * still in the output buffer, and cutting the waveform like that is heard as a click.
         */
        private fun endOfStream() {
            closed = true
            val t = synchronized(this) { val x = track; track = null; x } ?: return
            try { t.stop() } catch (ignore: Throwable) {}
            t.release()
        }

        /**
         * Eight milliseconds from the last sample down to zero. Without it the track can end on a
         * non-zero sample, which is heard as a small tick right after the last word.
         */
        private fun fadeOut(t: AudioTrack) {
            // 10 ms from the last sample to zero, then 40 ms of silence. Whatever the player does with
            // the very end of the stream - stop, flush, release - it lands inside that silence, so it
            // cannot cut the waveform and cannot be heard as a click.
            val fade = Math.max(8, rate * 10 / 1000)
            val quiet = Math.max(8, rate * 40 / 1000)
            val n = fade + quiet
            val start = synchronized(this) { last }
            val buf = ByteArray(n * 2)
            for (i in 0 until fade) {
                val v = (start.toLong() * (fade - i) / fade).toInt()
                buf[2 * i] = (v and 0xFF).toByte()
                buf[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
            }
            try {
                t.write(buf, 0, buf.size)
                synchronized(this) { written += n; last = 0 }
            } catch (ignore: Throwable) {}
        }

        /** Stops at once (the stop button, or a new request). Safe to call more than once. */
        fun stopNow() {
            closed = true
            val t = synchronized(this) { val x = track; track = null; x } ?: return
            try { t.pause() } catch (ignore: Throwable) {}
            try { t.flush() } catch (ignore: Throwable) {}
            try { t.stop() } catch (ignore: Throwable) {}
            t.release()
        }
    }
}
