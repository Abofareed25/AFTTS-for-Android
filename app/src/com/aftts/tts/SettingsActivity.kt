package com.aftts.tts

import android.content.Intent
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner

class SettingsActivity : Base() {
    override fun onCreate(saved: android.os.Bundle?) {
        super.onCreate(saved)
        val sv = arrayOfNulls<ScrollView>(1)
        val ll = page(sv)
        addBack(ll)
        ll.addView(heading(getString(R.string.settings_section)))

        // app language and theme, each a dropdown that shows the current choice while closed
        ll.addView(section(getString(R.string.app_section)))
        val langIds = listOf("ar", "en", "system")
        val langNames = listOf(getString(R.string.ui_lang_ar), getString(R.string.ui_lang_en), getString(R.string.system_default))
        val curLang = p.getString(Prefs.K_UI_LANG, "system") ?: "system"
        addChoice(ll, R.string.language, langIds, langNames, curLang) { v ->
            if (v != curLang) {
                p.edit().putString(Prefs.K_UI_LANG, v).apply()
                recreate()
            }
        }
        val themeIds = listOf("light", "dark", "amoled", "system")
        val themeNames = listOf(getString(R.string.ui_theme_light), getString(R.string.ui_theme_dark),
                getString(R.string.ui_theme_amoled), getString(R.string.system_default))
        val curTheme = Prefs.theme(p)
        addChoice(ll, R.string.ui_theme, themeIds, themeNames, curTheme) { v ->
            if (v != curTheme) {
                p.edit().putString(Prefs.K_THEME, v).apply()
                recreate()
            }
        }

        // 3. online voice (Gemini)
        ll.addView(section(getString(R.string.online_voice)))
        val gem = button("Gemini (" + getString(R.string.online) + ")")
        gem.setOnClickListener { startActivity(Intent(this, ProviderActivity::class.java).putExtra("provider", "Gemini")) }
        ll.addView(gem)

        // 3b. download voices (all offline providers live inside)
        val dv = button(getString(R.string.download_voices))
        dv.setOnClickListener { startActivity(Intent(this, DownloadVoicesActivity::class.java)) }
        ll.addView(dv)

        // 3c. manage downloaded voices
        val mv = button(getString(R.string.manage_voices))
        mv.setOnClickListener { startActivity(Intent(this, ManageVoicesActivity::class.java)) }
        ll.addView(mv)

        // 3d. reading preferences
        ll.addView(section(getString(R.string.reading_prefs)))
        ll.addView(text(getString(R.string.rp_note), 16, 4))
        addVoicePicker(ll, Prefs.K_RP_EMOJI, R.string.rp_emoji_voice)
        addVoicePicker(ll, Prefs.K_RP_NUMBER, R.string.rp_number_voice)
        addVoicePicker(ll, Prefs.K_RP_PUNCT, R.string.rp_punct_voice)
        val levelIds = listOf("all", "some", "none")
        val levelNames = listOf(getString(R.string.rp_level_all), getString(R.string.rp_level_some), getString(R.string.rp_level_none))
        addChoice(ll, R.string.rp_level, levelIds, levelNames, Prefs.punctLevel(p)) { v ->
            p.edit().putString(Prefs.K_RP_LEVEL, v).apply()
        }
        ll.addView(text(getString(R.string.rp_level_note), 15, 4))

        // 3e. Arabic vowel marks (tashkeel) for the Arabic Fasih voices
        ll.addView(section(getString(R.string.diac_section)))
        ll.addView(text(getString(R.string.diac_note), 16, 4))
        val diacIds = listOf(Diacritizer.COMBINED, Diacritizer.BARQ, Diacritizer.RAWI, Diacritizer.BASIC)
        val diacNames = listOf(getString(R.string.diac_combined), getString(R.string.diac_barq),
                getString(R.string.diac_rawi), getString(R.string.diac_basic))
        val curDiac = Diacritizer.mode(this)
        addChoice(ll, R.string.diac_label, diacIds, diacNames, curDiac) { m ->
            if (m != curDiac) {
                p.edit().putString(Diacritizer.K_DIAC, m).putBoolean(Diacritizer.K_DIAC_USER, true).apply()
                if (m != Diacritizer.BASIC) Diacritizer.warm(this)
            }
        }
        ll.addView(text(getString(R.string.diac_license), 15, 4))

        // 3e2. consonant repair (Fasih), Arabic world voices
        ll.addView(section(getString(R.string.repair_title)))
        ll.addView(text(getString(R.string.repair_note), 16, 4))
        val rep = CheckBox(this)
        rep.setText(getString(R.string.repair_title))
        rep.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f)
        rep.isChecked = Repair.on(this)
        target48(rep)
        rep.setOnCheckedChangeListener { _, on ->
            p.edit().putBoolean(Repair.KEY, on).apply()
            val cx = applicationContext
            Thread { Repair.apply(cx, on) }.start()
        }
        ll.addView(rep)

        // 4. shortcuts
        ll.addView(section(getString(R.string.shortcuts)))
        val tts = button(getString(R.string.open_tts_settings))
        tts.setOnClickListener {
            try {
                startActivity(Intent("com.android.settings.TTS_SETTINGS"))
            } catch (e: Exception) {
                try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (e2: Exception) {}
            }
        }
        ll.addView(tts)
        val acc = button(getString(R.string.open_accessibility))
        acc.setOnClickListener {
            try { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (e: Exception) {}
        }
        ll.addView(acc)
        setContentView(sv[0])
    }

    /**
     * One dropdown for a small set of choices. While closed it shows the option in use, and TalkBack
     * reads the field label together with that option as one control; tapping it opens the rest.
     * A choice equal to the saved one does nothing, which also absorbs the callback the spinner
     * fires when it is first attached.
     */
    private fun addChoice(ll: LinearLayout, titleRes: Int, ids: List<String>, names: List<String>, current: String, onPick: (String) -> Unit) {
        val title = getString(titleRes)
        val sp = Spinner(this)
        val a = ArrayAdapter(this, android.R.layout.simple_spinner_item, names)
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        sp.adapter = a
        sp.setSelection(Math.max(0, ids.indexOf(current)))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (pos >= 0 && pos < ids.size) onPick(ids[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        ll.addView(label(title, sp))
        ll.addView(sp)
    }

    private fun voiceSig(): String {
        val b = StringBuilder()
        b.append(p.getString(Prefs.K_KEY, "")!!.trim().isEmpty())
        for (v in Catalog.ALL) if (ModelStore.installed(this, v.id)) b.append(v.id)
        b.append(SysEngine.signature(this))
        return b.toString()
    }

    private var sig: String? = null

    override fun onResume() {
        super.onResume()
        // voices may have been downloaded or deleted since this page was built
        val now = voiceSig()
        if (sig != null && sig != now && !isFinishing) { sig = now; recreate(); return }
        sig = now
    }

    /** A spinner with "automatic" (same voice as the surrounding text language), Gemini if a key exists, and every downloaded voice. */
    // Built from the voices known when the page opens, refilled when the catalog finishes loading.
    private val pickerSpinners = HashMap<String, Spinner>()
    private val pickerIds = HashMap<String, ArrayList<String>>()
    private val pickerNames = HashMap<String, ArrayList<String>>()
    private val pickerHold = HashMap<String, Boolean>()

    private fun pickerItems(key: String, ids: ArrayList<String>, names: ArrayList<String>) {
        ids.clear()
        names.clear()
        val saved = Prefs.rpVoice(p, key)
        if (RemovedVoice.source(saved)) {
            ids.add(saved)
            names.add(getString(R.string.removed_reading_voice))
        }
        ids.add("auto")
        names.add(getString(R.string.rp_auto))
        if (p.getString(Prefs.K_KEY, "")!!.trim().isNotEmpty()) {
            ids.add("gemini")
            names.add(getString(R.string.src_gemini) + " - " + p.getString(Prefs.K_VOICE, "Leda"))
        }
        for (v in Catalog.ALL) if (ModelStore.installed(this, v.id)) {
            ids.add("off:" + v.id)
            names.add(Prefs.displayName(p, v) + " (" + Catalog.langName(this, v.lang) + ", " + Catalog.providerOf(v) + ")")
        }
        for (e in SysEngine.list(this)) {
            ids.add(SysEngine.PREFIX + e.pkg)
            names.add(SysEngine.pickerName(this, e))
        }
    }

    private fun addVoicePicker(ll: LinearLayout, key: String, titleRes: Int) {
        val ids = ArrayList<String>()
        val names = ArrayList<String>()
        pickerItems(key, ids, names)
        val saved = Prefs.rpVoice(p, key)
        // The saved voice can be missing while the catalog is loading; the selection callback then comes
        // from setSelection rather than from the user, so it must not be saved.
        pickerHold[key] = !ids.contains(saved) && !Catalog.warmed()
        val sp = Spinner(this)
        val a = ArrayAdapter(this, android.R.layout.simple_spinner_item, names)
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        sp.adapter = a
        sp.setSelection(Math.max(0, ids.indexOf(saved)))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (pickerHold[key] == true) return
                val list = pickerIds[key] ?: return
                if (pos >= 0 && pos < list.size) p.edit().putString(key, list[pos]).apply()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        pickerSpinners[key] = sp
        pickerIds[key] = ids
        pickerNames[key] = names
        val title = getString(titleRes)
        ll.addView(label(title, sp))
        ll.addView(sp)
    }

    /** The catalog arrived after this page was drawn: refill the three voice dropdowns only. */
    override fun onCatalogReady() {
        for ((key, sp) in pickerSpinners) {
            val ids = pickerIds[key] ?: continue
            val names = pickerNames[key] ?: continue
            pickerItems(key, ids, names)
            (sp.adapter as? ArrayAdapter<String>)?.notifyDataSetChanged()
            val saved = Prefs.rpVoice(p, key)
            if (ids.contains(saved)) sp.setSelection(ids.indexOf(saved))
            pickerHold[key] = false
        }
    }

    companion object {
        @JvmField
        val PROVIDERS = arrayOf("Gemini", "Fasih", "RH Voice", "Fasih Neural", "Tiny Voca", "Phonon", "Cadence", "eSpeak", "Piper", "Kokoro", "Kitten", "Matcha", "MMS", "Nabra", "Clarity Synth", "VITS", "Melo TTS", "Coqui", "Supertonic", "PocketTTS")
    }
}
