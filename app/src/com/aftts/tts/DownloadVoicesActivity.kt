package com.aftts.tts

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView

/** Holds every offline voice provider; each provider screen has its own downloads. */
class DownloadVoicesActivity : Base() {
    private val provButtons = LinkedHashMap<String, Button>()

    private fun countIn(snapshot: List<Catalog.Voice>, name: String): Int {
        var n = 0
        for (v in snapshot) if (Catalog.providerOf(v) == name) n++
        return n
    }

    /** The catalog arrived after this page was drawn: only the numbers in the buttons change. */
    override fun onCatalogReady() {
        val snapshot = Catalog.stableSnapshot()
        for ((name, b) in provButtons) b.text = name + " (" + getString(R.string.offline_count, countIn(snapshot, name)) + ")"
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        val sv = arrayOfNulls<ScrollView>(1)
        val ll = page(sv)
        addBack(ll)
        ll.addView(heading(getString(R.string.download_voices)))
        VoiceSearch.add(this, ll, null)
        ll.addView(text(getString(R.string.download_voices_note), 14, 4))
        // Each engine is its own section, in alphabetical order.
        val provs = ArrayList<String>(java.util.Arrays.asList(*SettingsActivity.PROVIDERS))
        provs.sortWith(Comparator { a, b -> a.compareTo(b, ignoreCase = true) })
        val snapshot = Catalog.stableSnapshot()
        for (name in provs) {
            if (VoiceSearch.GEMINI == name) continue // online setup already has its own Settings entry
            val b = button(name + " (" + getString(R.string.offline_count, countIn(snapshot, name)) + ")")
            b.setOnClickListener { startActivity(Intent(this, ProviderActivity::class.java).putExtra("provider", name)) }
            provButtons[name] = b
            ll.addView(b)
        }
        val about = button(getString(R.string.about_btn))
        about.contentDescription = getString(R.string.about_btn)
        about.isFocusable = true
        about.isClickable = true
        about.setOnClickListener { startActivity(Intent(this, AboutActivity::class.java)) }
        ll.addView(about)
        setContentView(sv[0])
        // keep the Fasih voice list fresh: new voices on the GitHub release show up here
        Thread {
            val fresh = Catalog.refreshFasih(applicationContext) or Catalog.refreshAuto(applicationContext)
            runOnUiThread { if (!isFinishing && fresh) recreate() }
        }.start()
    }
}
