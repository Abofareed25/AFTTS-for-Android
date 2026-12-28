package com.aftts.tts;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import java.util.ArrayList;

/**
 * Legacy probe activities that Android (and some OEM Settings builds and
 * accessibility apps) still fire at TTS engines:
 *  - android.speech.tts.engine.CHECK_TTS_DATA  -> report languages we support
 *  - android.speech.tts.engine.GET_SAMPLE_TEXT -> return a sample sentence
 *  - android.speech.tts.engine.INSTALL_TTS_DATA -> voices download inside the
 *    app, so there is nothing to install here; just close.
 * NoDisplay theme: nothing is ever shown on screen.
 */
public class EngineInfoActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String action = getIntent() != null ? getIntent().getAction() : null;
        if ("android.speech.tts.engine.CHECK_TTS_DATA".equals(action)) {
            ArrayList<String> available = new ArrayList<String>();
            available.add("ara");
            available.add("eng");
            Intent data = new Intent();
            data.putStringArrayListExtra(TextToSpeech.Engine.EXTRA_AVAILABLE_VOICES, available);
            data.putStringArrayListExtra(TextToSpeech.Engine.EXTRA_UNAVAILABLE_VOICES,
                    new ArrayList<String>());
            setResult(TextToSpeech.Engine.CHECK_VOICE_DATA_PASS, data);
        } else if ("android.speech.tts.engine.GET_SAMPLE_TEXT".equals(action)) {
            Intent data = new Intent();
            data.putExtra(TextToSpeech.Engine.EXTRA_SAMPLE_TEXT, getString(R.string.sample_text));
            setResult(RESULT_OK, data);
        } else {
            setResult(RESULT_OK);
        }
        finish();
    }
}
