package com.aftts.tts

class TtsException(@JvmField val code: Int, detail: String?) : Exception(detail) {
    companion object {
        const val NO_KEY = 1
        const val NETWORK = 2
        const val BAD_KEY = 3
        const val QUOTA = 4
        const val SERVER = 5
        const val NO_VOICE = 6
        const val TRANSCRIPT = 7
        const val ACCESS = 8
        const val MODEL = 9
        const val REQUEST = 10
    }
}
