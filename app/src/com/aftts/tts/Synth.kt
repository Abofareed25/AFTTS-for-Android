package com.aftts.tts

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Chooses the source (Gemini or an offline voice) for a language and speaks, applying rate, pitch and volume. */
object Synth {
    @JvmStatic
    fun langOf(l: String?): String {
        if (l == null) return "en"
        val s = l.lowercase()
        return if (s == "ar" || s == "ara" || s.startsWith("ar")) "ar" else "en"
    }

    /** Arabic if the text has mostly Arabic letters, else English. */
    @JvmStatic
    fun langOfText(t: String): String {
        var ar = 0
        var lat = 0
        for (i in 0 until t.length) {
            val c = t[i]
            if (c >= '\u0600' && c <= '\u06FF') ar++ else if (Character.isLetter(c)) lat++
        }
        return if (ar > lat) "ar" else "en"
    }

    private fun clamp(v: Float, lo: Float, hi: Float): Float = Math.max(lo, Math.min(hi, v))

    /** Builds the reading configuration, dropping any chosen offline voice that is no longer installed. */
    @JvmStatic
    fun cfg(ctx: Context, p: SharedPreferences): Reader.Cfg {
        val c = Reader.Cfg()
        val ar = Prefs.src(p, "ar")
        val en = Prefs.src(p, "en")
        c.retainedOffline = java.util.function.Function { lang: String -> recoverRemoved(ctx, p, lang) }
        c.srcAr = if (RemovedVoice.source(ar)) c.retainedOffline.apply("ar") else usable(ctx, ar, null)
        c.srcEn = if (RemovedVoice.source(en)) c.retainedOffline.apply("en") else usable(ctx, en, null)
        c.emoji = readingSource(ctx, Prefs.rpVoice(p, Prefs.K_RP_EMOJI))
        c.number = readingSource(ctx, Prefs.rpVoice(p, Prefs.K_RP_NUMBER))
        c.punct = readingSource(ctx, Prefs.rpVoice(p, Prefs.K_RP_PUNCT))
        c.level = Prefs.punctLevel(p)
        c.arFasihEmoji = java.util.function.Function { emoji: String -> Fdict.emojiName(ctx, emoji) }
        return c
    }

    @JvmStatic
    fun recoverRemoved(ctx: Context, p: SharedPreferences, lang: String): String {
        return RemovedVoice.recover(lang, Prefs.src(p, lang), Catalog.ALL,
                java.util.function.Predicate { id: String -> ModelStore.installed(ctx, id) })
    }

    private fun readingSource(ctx: Context, source: String): String {
        return if (RemovedVoice.source(source)) RemovedVoice.OFFLINE_ONLY else usable(ctx, source, Reader.AUTO)
    }

    private fun usable(ctx: Context, src: String, fallback: String?): String {
        if (src.startsWith("off:") && fallback != null && !ModelStore.installed(ctx, src.substring(4))) return fallback
        if (src.startsWith(SysEngine.PREFIX) && !SysEngine.installed(ctx, src.substring(SysEngine.PREFIX.length)))
            return fallback ?: "gemini" // the device engine was uninstalled
        return src
    }

    /** Output stage shared by all segments: one sample rate for the whole request, so segments from voices with different rates are converted. */
    private class Mix(private val sink: Offline.Sink) : Offline.Sink {
        private var target = 0
        private var rs: Dsp.Resampler? = null
        private var segRate = 0
        private var first = true

        override fun start(rate: Int) {
            if (target == 0) { target = rate; sink.start(rate) }
            segRate = rate
            rs = if (rate != target) Dsp.Resampler(rate / target.toDouble()) else null
            if (!first) { // short gap between segments
                val gap = ByteArray((target * 40 / 1000) * 2)
                sink.write(gap, 0, gap.size)
            }
            first = false
        }

        override fun write(pcm: ByteArray, off: Int, len: Int) {
            val r = rs
            if (r == null) { sink.write(pcm, off, len); return }
            val s = r.process(Dsp.toShorts(pcm, off, len))
            if (s.isEmpty()) return
            val b = Dsp.toBytes(s, 1f)
            sink.write(b, 0, b.size)
        }

        override fun stopped(): Boolean = sink.stopped()

        override fun speed(factor: Float): Boolean = sink.speed(factor)
    }

    /**
     * Speaks mixed Arabic / English text. The text is split into Arabic, English, number, emoji and punctuation
     * pieces; each piece is spoken by the voice chosen for it. lang is only a hint for text with no letters at all.
     */
    @JvmStatic
    @Throws(TtsException::class)
    fun speak(ctx: Context, text: String, lang: String, sysRate: Float, sysPitch: Float, sink: Offline.Sink) {
        speak(ctx, text, lang, sysRate, sysPitch, null, sink)
    }

    /** forceVoice: an installed voice id chosen in the system voice list; it overrides the app's choice for that voice's language. */
    @JvmStatic
    @Throws(TtsException::class)
    fun speak(ctx: Context, text: String, lang: String, sysRate: Float, sysPitch: Float, forceVoice: String?, sink: Offline.Sink) {
        val p = Prefs.get(ctx)
        val cfg = cfg(ctx, p)
        if (RemovedVoice.id(forceVoice)) {
            cfg.srcAr = cfg.retainedOffline.apply("ar")
            cfg.srcEn = cfg.retainedOffline.apply("en")
            cfg.emoji = RemovedVoice.OFFLINE_ONLY
            cfg.number = RemovedVoice.OFFLINE_ONLY
            cfg.punct = RemovedVoice.OFFLINE_ONLY
        } else if (forceVoice != null) {
            val fv = Catalog.find(forceVoice)
            if (fv != null) {
                if (fv.lang == "ar" || fv.bilingual) cfg.srcAr = "off:$forceVoice"
                if (fv.lang == "en" || fv.bilingual) cfg.srcEn = "off:$forceVoice"
            }
        }
        val chunks = splitLongOffline(Reader.plan(text, lang, cfg))
        val mix = Mix(sink)
        val n = chunks.size
        if (n == 0) return
        // Warm every engine this request needs, in the background, so a language switch finds both ready.
        val seen = HashSet<String>()
        var arabicText = false
        for (c in chunks) {
            if (c.src.startsWith("off:") && seen.add(c.src)) {
                val vid = c.src.substring(4)
                val app = ctx.applicationContext
                val t = Thread({ Offline.warm(app, vid) }, "warm-$vid")
                t.isDaemon = true
                t.start()
            }
            if (c.src.startsWith(SysEngine.PREFIX) && seen.add(c.src)) {
                val pkg = c.src.substring(SysEngine.PREFIX.length)
                val app2 = ctx.applicationContext
                val t2 = Thread({ SysEngine.warm(app2, pkg) }, "warm-sys")
                t2.isDaemon = true
                t2.start()
            }
            if (Diacritizer.hasArabic(c.text.toString())) arabicText = true
        }
        if (arabicText) Diacritizer.warm(ctx)
        // Pipeline: the next chunk is synthesized by its own voice while the current one plays, so a switch
        // between Arabic and English does not add the synthesis time of the next piece to the gap.
        val pipes = arrayOfNulls<Pipe>(n)
        val cancelled = booleanArrayOf(false)
        try {
            for (i in 0 until n) {
                if (sink.stopped()) break
                start(ctx, chunks, i, pipes, sysRate, sysPitch, sink, cancelled)
                // a different voice can synthesize now; the same voice would only queue behind this one
                if (i + 1 < n && chunks[i + 1].src != chunks[i].src)
                    start(ctx, chunks, i + 1, pipes, sysRate, sysPitch, sink, cancelled)
                pipes[i]!!.drainInto(mix)
            }
        } finally {
            cancelled[0] = true
        }
    }

    /**
     * A long piece for an offline voice is cut at sentence ends before anything is synthesized, so the
     * first sentence is diacritized, synthesized and played while the rest is still being worked on.
     * Short pieces, and everything the online voice speaks, are left exactly as they were.
     */
    private fun splitLongOffline(chunks: List<Reader.Chunk>): List<Reader.Chunk> {
        var changed = false
        val out = ArrayList<Reader.Chunk>(chunks.size)
        for (c in chunks) {
            val t = c.text.toString()
            if (!c.src.startsWith("off:") || t.length <= 180) { out.add(c); continue }
            val parts = sentenceParts(t)
            if (parts.size <= 1) { out.add(c); continue }
            changed = true
            for (part in parts) {
                val nc = Reader.Chunk(c.src)
                nc.text.append(part)
                out.add(nc)
            }
        }
        return if (changed) out else chunks
    }

    /** Cuts at sentence ends, and at a space when a sentence is very long. */
    private fun sentenceParts(text: String): List<String> {
        val out = ArrayList<String>()
        val stop = ".!?" + '\u061F' + '\u06D4' + '\u2026' + "\n"
        val b = StringBuilder()
        for (ch in text) {
            b.append(ch)
            if (stop.indexOf(ch) >= 0) {
                val t = b.toString().trim()
                if (t.isNotEmpty()) out.add(t)
                b.setLength(0)
            } else if (b.length >= 240) {
                val cut = b.lastIndexOf(" ")
                if (cut > 40) {
                    out.add(b.substring(0, cut).trim())
                    val rest = b.substring(cut + 1)
                    b.setLength(0)
                    b.append(rest)
                }
            }
        }
        val tail = b.toString().trim()
        if (tail.isNotEmpty()) out.add(tail)
        return if (out.isEmpty()) listOf(text) else out
    }

    private fun start(ctx: Context, chunks: List<Reader.Chunk>, i: Int, pipes: Array<Pipe?>,
                      sysRate: Float, sysPitch: Float, real: Offline.Sink, cancelled: BooleanArray) {
        if (pipes[i] != null) return
        val pipe = Pipe(real, cancelled)
        pipes[i] = pipe
        val c = chunks[i]
        val t = Thread({
            try { speakOne(ctx, c.text.toString(), c.src, sysRate, sysPitch, pipe); pipe.finish(null) }
            catch (e: Throwable) { pipe.finish(e) }
        }, "synth-$i")
        t.isDaemon = true
        t.start()
    }

    /** Hands audio from a synthesis thread to the playing thread as it is produced. */
    private class Pipe(private val real: Offline.Sink, private val cancelled: BooleanArray) : Offline.Sink {
        private val q = LinkedBlockingQueue<Any>()
        @Volatile private var error: Throwable? = null

        override fun start(rate: Int) { q.add(rate) }

        override fun write(pcm: ByteArray, off: Int, len: Int) {
            q.add(java.util.Arrays.copyOfRange(pcm, off, off + len))
        }

        override fun stopped(): Boolean = cancelled[0] || real.stopped()

        override fun speed(factor: Float): Boolean = real.speed(factor)

        fun finish(e: Throwable?) { error = e; q.add(END) }

        @Throws(TtsException::class)
        fun drainInto(mix: Offline.Sink) {
            try {
                while (true) {
                    val o = q.poll(20, TimeUnit.MILLISECONDS)
                    if (o == null) { if (real.stopped()) return; continue }
                    if (o === END) break
                    if (o is Int) mix.start(o)
                    else { val b = o as ByteArray; mix.write(b, 0, b.size) }
                }
            } catch (ie: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
            val e = error
            if (e != null) {
                if (e is TtsException) throw e
                throw TtsException(TtsException.SERVER, e.toString())
            }
        }

        companion object {
            private val END = Any()
        }
    }

    @JvmStatic
    @Throws(TtsException::class)
    fun speakOne(ctx: Context, text: String, src: String, sysRate: Float, sysPitch: Float, sink: Offline.Sink) {
        if (RemovedVoice.UNAVAILABLE == src)
            throw TtsException(TtsException.NO_VOICE, ctx.getString(R.string.removed_voice_no_offline))
        val p = Prefs.get(ctx)
        val rate = clamp(Prefs.rate(p) * sysRate, 0.3f, 5f)
        val pitch = clamp(Prefs.pitch(p) * sysPitch, 0.5f, 2f)
        // Volume is read for every buffer, so moving the slider is heard at once, even mid-sentence;
        // rate and pitch are set for the whole utterance, so they apply from the next words.
        val rs = if (Math.abs(pitch - 1f) > 0.005f) Dsp.Resampler(pitch.toDouble()) else null // 1 point is 2%: act on it
        val out = object : Offline.Sink {
            override fun start(r: Int) { sink.start(r) }
            override fun write(pcm: ByteArray, off: Int, len: Int) {
                var s = Dsp.toShorts(pcm, off, len)
                if (rs != null) s = rs.process(s)
                if (s.isEmpty()) return
                val b = Dsp.toBytes(s, Prefs.vol(p))
                sink.write(b, 0, b.size)
            }
            override fun stopped(): Boolean = sink.stopped()
        }
        if (src.startsWith(SysEngine.PREFIX)) {
            SysEngine.speak(ctx, src.substring(SysEngine.PREFIX.length), langOfText(text), if (rs != null) rate / pitch else rate, text, out)
            return
        }
        if (src.startsWith("off:")) {
            val vid = src.substring(4)
            Offline.speak(ctx, vid, Prefs.spkFor(p, vid), if (rs != null) rate / pitch else rate, text, out)
            return
        }
        // The online voice is handed over untouched: no pitch resampler, no volume gain, no stretch,
        // no pace instruction. Its own audio exactly as it arrives at the normal settings, which is the
        // only version of it that has never been reported as noisy. The sliders still drive every other
        // engine, and this same code is what the system-wide text-to-speech service runs.
        GeminiClient.speak(ctx, text, sink)
    }

}
