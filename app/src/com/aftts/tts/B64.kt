package com.aftts.tts

import android.util.Base64

object B64 {
    @JvmStatic
    fun decode(s: String): ByteArray = Base64.decode(s, Base64.DEFAULT)
}
