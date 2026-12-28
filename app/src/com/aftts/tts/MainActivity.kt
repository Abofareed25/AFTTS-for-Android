package com.aftts.tts

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.AdapterView
import java.util.ArrayList

class MainActivity : Base() {
    private var testField: EditText? = null
    private var status: TextView? = null
    private var speakBtn: Button? = null
    @Volatile private var testStop = false
    @Volatile private var speaking = false
    @Volatile private var stream: Player.Stream? = null
    private val warmed = HashSet<String>()

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        val sv = arrayOfNulls<ScrollView>(1)
        val ll = page(sv)
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = android.view.Gravity.CENTER_VERTICAL
        val title = heading(getString(R.string.app_name))
        head.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val sz = dp(48)
        val set = ImageButton(this)
        set.setImageResource(android.R.drawable.ic_menu_preferences)
        set.colorFilter = android.graphics.PorterDuffColorFilter(if (isDark) 0xFFFFFFFF.toInt() else 0xFF222222.toInt(), android.graphics.PorterDuff.Mode.SRC_ATOP)
        set.background = null
        set.scaleType = ImageView.ScaleType.CENTER_INSIDE
        set.contentDescription = getString(R.string.settings_button_desc)
        set.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        head.addView(set, LinearLayout.LayoutParams(sz, sz))
        ll.addView(head)

        addChooser(ll, "ar")
        addChooser(ll, "en")

        ll.addView(section(getString(R.string.sec_test)))
        val field = EditText(this)
        field.minLines = 2
        // Two lines: the default test sentence is English on the first and Arabic on the second,
        // so one Speak tests an English voice and an Arabic voice in the same request.
        field.setSingleLine(false)
        field.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        field.setText(R.string.sample_text)
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f)
        target48(field)
        ll.addView(label(getString(R.string.label_test), field))
        ll.addView(field)
        testField = field
        // One button: it starts the speech, becomes Stop while speaking, and turns back into Speak
        // when the last word has played.
        val btn = button(getString(R.string.speak))
        btn.setOnClickListener { if (speaking) stopSpeaking() else doSpeak() }
        ll.addView(btn)
        speakBtn = btn
        val st = text(getString(R.string.status_idle), 16, 12)
        st.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE
        ll.addView(st)
        status = st

        // 50 is the normal sound for all three; each swipe moves 5
        ll.addView(section(getString(R.string.sec_sliders)))
        addSlider(ll, R.string.label_rate, "rate", 25, 250)
        addSlider(ll, R.string.label_pitch, "pitch", 25, 100)
        addSlider(ll, R.string.label_volume, "vol", 0, 100)
        val reset = button(getString(R.string.sliders_reset))
        reset.setOnClickListener {
            p.edit().putFloat("rate", 1f).putFloat("pitch", 1f).putFloat("vol", 1f).apply()
            recreate()
        }
        ll.addView(reset)
        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        outer.addView(sv[0], LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = text("Made by ABO FAREED", 12, 0)
        footer.gravity = android.view.Gravity.CENTER
        footer.alpha = 0.6f
        footer.setPadding(0, dp(12), 0, dp(4))
        footer.isFocusable = true
        footer.contentDescription = getString(R.string.made_by_cd)
        outer.addView(footer)
        setContentView(outer)
    }

    /**
     * One slider on the 50-is-normal scale, saving the multiplier the engines use. A TalkBack swipe
     * moves 5; the minus and plus buttons beside it move one point each and are separate stops.
     */
    private fun addSlider(ll: LinearLayout, labelRes: Int, key: String, min: Int, max: Int) {
        val name = getString(labelRes)
        val lab = label(name, null)
        val cur = Math.round(p.getFloat(key, 1f) * 50f)
        val sb = accessibleSlider(name, min, max, cur, lab, 5, 50,
                java.util.function.IntConsumer { v -> p.edit().putFloat(key, v / 50f).apply() })
        ll.addView(lab)
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = android.view.Gravity.CENTER_VERTICAL
        val minus = button("-")
        minus.contentDescription = getString(R.string.slider_down, name)
        minus.setOnClickListener {
            sb.progress = Math.max(0, sb.progress - 1)
            say((min + sb.progress).toString()) // just the new number
        }
        val plus = button("+")
        plus.contentDescription = getString(R.string.slider_up, name)
        plus.setOnClickListener {
            sb.progress = Math.min(sb.max, sb.progress + 1)
            say((min + sb.progress).toString())
        }
        row.addView(minus, LinearLayout.LayoutParams(dp(56), dp(48)))
        row.addView(sb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(plus, LinearLayout.LayoutParams(dp(56), dp(48)))
        ll.addView(row)
    }

    // The dropdowns are built from the voices known at the moment the page opens and filled in when the
    // catalog finishes loading, so opening the page never waits for that.
    private val chooserSpinners = HashMap<String, Spinner>()
    private val chooserIds = HashMap<String, ArrayList<String>>()
    private val chooserNames = HashMap<String, ArrayList<String>>()
    private val chooserHold = HashMap<String, Boolean>()

    private fun chooserItems(lang: String, ids: ArrayList<String>, names: ArrayList<String>) {
        ids.clear()
        names.clear()
        val saved = Prefs.src(p, lang)
        if (RemovedVoice.source(saved)) {
            val fallback = Synth.recoverRemoved(this, p, lang)
            val voice = if (fallback.startsWith("off:")) Catalog.find(fallback.substring(4)) else null
            ids.add(saved)
            names.add(if (voice == null) getString(R.string.removed_voice_no_offline)
                    else getString(R.string.removed_voice_using, Prefs.displayName(p, voice)))
        }
        if (p.getString(Prefs.K_KEY, "")!!.trim().isNotEmpty()) {
            ids.add("gemini")
            names.add(getString(R.string.src_gemini) + " - " + p.getString(Prefs.K_VOICE, "Leda"))
        }
        for (v in Catalog.ALL)
            if (v.lang == lang && ModelStore.installed(this, v.id)) {
                ids.add("off:" + v.id)
                names.add(Prefs.displayName(p, v) + " (" + Catalog.providerOf(v) + ")")
            }
        for (e in SysEngine.list(this)) {
            ids.add(SysEngine.PREFIX + e.pkg)
            names.add(SysEngine.pickerName(this, e))
        }
        if (ids.isEmpty()) {
            ids.add("")
            names.add(getString(R.string.no_voices))
        }
    }

    private fun addChooser(ll: LinearLayout, lang: String) {
        val ids = ArrayList<String>()
        val names = ArrayList<String>()
        chooserItems(lang, ids, names)
        val saved = Prefs.src(p, lang)
        // If the saved voice is not in the list yet because the catalog is still loading, the selection
        // callback below comes from setSelection, not from the user, and must not overwrite the setting.
        chooserHold[lang] = !ids.contains(saved) && !Catalog.warmed()
        val s = Spinner(this)
        val title = getString(if (lang == "ar") R.string.choose_ar else R.string.choose_en)
        val a = ArrayAdapter(this, android.R.layout.simple_spinner_item, names)
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        s.adapter = a
        s.setSelection(Math.max(0, ids.indexOf(saved)))
        s.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (chooserHold[lang] == true) return
                val list = chooserIds[lang] ?: return
                if (pos >= 0 && pos < list.size && list[pos].isNotEmpty()) {
                    val picked = list[pos]
                    p.edit().putString("src_$lang", picked).apply()
                    // load the engine as soon as the voice is picked, not when Speak is pressed
                    if (picked.startsWith("off:")) warm(picked.substring(4))
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        chooserSpinners[lang] = s
        chooserIds[lang] = ids
        chooserNames[lang] = names
        ll.addView(label(title, s))
        ll.addView(s)
    }

    /** The catalog arrived after this page was drawn: refill the two dropdowns and touch nothing else. */
    override fun onCatalogReady() {
        for (lang in arrayOf("ar", "en")) {
            val s = chooserSpinners[lang] ?: continue
            val ids = chooserIds[lang] ?: continue
            val names = chooserNames[lang] ?: continue
            chooserItems(lang, ids, names)
            (s.adapter as? ArrayAdapter<String>)?.notifyDataSetChanged()
            val saved = Prefs.src(p, lang)
            if (ids.contains(saved)) s.setSelection(ids.indexOf(saved))
            chooserHold[lang] = false
        }
    }

    private fun doSpeak() {
        val text = testField?.text?.toString() ?: ""
        if (text.trim().isEmpty()) { flash(status, getString(R.string.err_empty)); return }
        testStop = false
        speaking = true
        speakBtn?.text = getString(R.string.stop)
        flash(status, getString(R.string.working))
        val lang = Synth.langOfText(text)
        val app = applicationContext
        val out = Player.Stream()
        stream = out

        var announced = false
        Thread {
            try {
                Synth.speak(app, text, lang, 1f, 1f, object : Offline.Sink {
                    override fun start(rate: Int) { out.start(rate) }
                    override fun write(pcm: ByteArray, off: Int, len: Int) {
                        if (!announced) {
                            announced = true
                            runOnUiThread { if (!testStop) flash(status, getString(R.string.playing)) }
                        }
                        out.write(pcm, off, len)
                    }
                    override fun stopped(): Boolean = testStop
                    override fun speed(factor: Float): Boolean = out.speed(factor)
                })
                out.finish()
                runOnUiThread {
                    flash(status, getString(if (testStop) R.string.stopped else R.string.done_ok))
                    backToSpeak()
                }
            } catch (e: TtsException) {
                out.stopNow()
                runOnUiThread { flash(status, errorText(e), 15000, false); backToSpeak() }
            } catch (t: Throwable) {
                out.stopNow()
                runOnUiThread {
                    flash(status, getString(R.string.err_server) + ": " + t, 15000, false)
                    backToSpeak()
                }
            }
        }.start()
    }

    /** The same button stops the speech it started. */
    private fun stopSpeaking() {
        testStop = true
        TinyVoca.cancelStopped()
        stream?.stopNow()
        flash(status, getString(R.string.stopped))
        backToSpeak()
    }

    private fun backToSpeak() {
        speaking = false
        speakBtn?.text = getString(R.string.speak)
    }

    override fun onResume() {
        super.onResume()
        // never come back to a button stuck on Stop, whatever happened to the last request
        if (speaking) backToSpeak()
        // voices may have been downloaded or keys added in Settings
        if (!isFinishing) recreateIfVoicesChanged()
        warmChosenVoices()
    }

    /**
     * Loads the engine for the voices this screen will use while the person is still typing, so the
     * first press of Speak does not also pay for loading the model.
     */
    private fun warmChosenVoices() {
        for (lang in arrayOf("ar", "en")) {
            val src = Prefs.src(p, lang)
            if (src.startsWith("off:")) warm(src.substring(4))
        }
    }

    /** Loads one voice's engine in the background, once per screen. */
    private fun warm(id: String) {
        if (!warmed.add(id)) return
        val app = applicationContext
        val t = Thread({ Offline.warm(app, id) }, "warm-$id")
        t.isDaemon = true
        t.start()
    }

    private var sig: String? = null

    private fun recreateIfVoicesChanged() {
        val b = StringBuilder()
        b.append(p.getString(Prefs.K_KEY, "")!!.isEmpty())
        for (v in Catalog.ALL) if (ModelStore.installed(this, v.id)) b.append(v.id)
        b.append(SysEngine.signature(this))
        val s = b.toString()
        if (sig != null && sig != s) { sig = s; recreate(); return }
        sig = s
    }

    companion object {
        @JvmField
        val VOICES = arrayOf("Zephyr", "Puck", "Charon", "Kore", "Fenrir", "Leda",
                "Orus", "Aoede", "Callirrhoe", "Autonoe", "Enceladus", "Iapetus", "Umbriel", "Algieba",
                "Despina", "Erinome", "Algenib", "Rasalgethi", "Laomedeia", "Achernar", "Alnilam",
                "Schedar", "Gacrux", "Pulcherrima", "Achird", "Zubenelgenubi", "Vindemiatrix",
                "Sadachbia", "Sadaltager", "Sulafat")
    }
}
