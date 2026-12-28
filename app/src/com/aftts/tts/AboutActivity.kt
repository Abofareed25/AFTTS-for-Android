package com.aftts.tts

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.TreeMap

/** Fasih credits and licences, opened from the AFTTS settings screen. */
class AboutActivity : Base() {
    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        val sv = arrayOfNulls<ScrollView>(1)
        val ll = page(sv)
        addBack(ll)
        ll.addView(heading(getString(R.string.about_title)))
        ll.addView(section(getString(R.string.about_thanks_heading)))
        ll.addView(text(getString(R.string.about_thanks_body), 16, 4))
        ll.addView(section(getString(R.string.about_heading)))
        ll.addView(text(getString(R.string.about_body), 16, 4))
        ll.addView(text(getString(R.string.fasih_components), 15, 6))
        ll.addView(section(getString(R.string.about_voices_heading)))
        ll.addView(text(getString(R.string.about_cs), 14, 8))
        val by = TreeMap<String, StringBuilder>(String.CASE_INSENSITIVE_ORDER)
        val srt = ArrayList<Catalog.Voice>(Catalog.ALL)
        srt.sortWith(Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) })
        for (cv in srt) {
            val pr = Catalog.providerOf(cv)
            var sb = by[pr]
            if (sb == null) { sb = StringBuilder(); by[pr] = sb }
            sb.append(cv.name).append(": ").append(if (cv.license == null || cv.license.isEmpty()) "?" else cv.license).append("\n")
        }
        for (en in by.entries) {
            ll.addView(text(en.key + "\n" + en.value.toString().trim(), 14, 8))
        }
        val gpl = button(getString(R.string.about_gpl))
        gpl.setOnClickListener {
            gpl.isEnabled = false
            ll.addView(text(readAsset("licenses/GPL-3.0.txt", "https://www.gnu.org/licenses/gpl-3.0.txt"), 14, 4))
        }
        ll.addView(gpl)
        val cad = button(getString(R.string.about_cadence))
        cad.setOnClickListener {
            cad.isEnabled = false
            ll.addView(text(readAsset("licenses/Cadence-Pulse-LICENSE.txt", "https://github.com/notex29/cadence-pulse-android-sdk"), 14, 4))
        }
        ll.addView(cad)
        val smp = button(getString(R.string.about_samples))
        smp.setOnClickListener {
            smp.isEnabled = false
            ll.addView(text(readAsset("licenses/Sample-credits.txt", "https://github.com/Abofareed25/AFTTS-for-Android"), 14, 4))
        }
        ll.addView(smp)
        setContentView(sv[0])
        title = getString(R.string.about_title)
    }

    /** The licence text shipped in assets, or the address to read it at. */
    private fun readAsset(name: String, fallback: String): String {
        return try {
            getAssets().open(name).use { input: InputStream ->
                val o = ByteArrayOutputStream()
                val b = ByteArray(8192)
                var n: Int
                while (input.read(b).also { n = it } > 0) o.write(b, 0, n)
                String(o.toByteArray(), Charsets.UTF_8)
            }
        } catch (e: Exception) {
            fallback
        }
    }
}
