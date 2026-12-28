package com.aftts.tts

/** Spells numbers out in English or Arabic (Modern Standard Arabic, masculine form). Pure Kotlin. */
object Words {
    private val EN_ONES = arrayOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
            "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val EN_TENS = arrayOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    private val AR_ONES = arrayOf("صفر", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة",
            "عشرة", "أحد عشر", "اثنا عشر", "ثلاثة عشر", "أربعة عشر", "خمسة عشر", "ستة عشر", "سبعة عشر", "ثمانية عشر", "تسعة عشر")
    private val AR_TENS = arrayOf("", "", "عشرون", "ثلاثون", "أربعون", "خمسون", "ستون", "سبعون", "ثمانون", "تسعون")
    private val AR_HUND = arrayOf("", "مائة", "مائتان", "ثلاثمائة", "أربعمائة", "خمسمائة", "ستمائة", "سبعمائة", "ثمانمائة", "تسعمائة")

    /** Maps Arabic-Indic and Persian digits to ASCII; other characters are kept. */
    @JvmStatic
    fun asciiDigits(s: String): String {
        val b = StringBuilder()
        for (i in 0 until s.length) {
            val c = s[i]
            if (c >= '\u0660' && c <= '\u0669') b.append(('0' + (c - '\u0660')))
            else if (c >= '\u06F0' && c <= '\u06F9') b.append(('0' + (c - '\u06F0')))
            else if (c == '\u066B') b.append('.')
            else if (c == '\u066C') b.append(',')
            else b.append(c)
        }
        return b.toString()
    }

    private fun digit(c: Char, ar: Boolean): String {
        val d = c - '0'
        return if (ar) AR_ONES[d] else EN_ONES[d]
    }

    private fun digitByDigit(ds: String, ar: Boolean): String {
        val b = StringBuilder()
        for (i in 0 until ds.length) {
            val c = ds[i]
            if (c < '0' || c > '9') continue
            if (b.isNotEmpty()) b.append(' ')
            b.append(digit(c, ar))
        }
        return b.toString()
    }

    /** raw may contain digits (any script), thousands separators, one decimal separator, and a leading minus. */
    @JvmStatic
    fun say(raw: String, lang: String): String {
        val ar = lang == "ar"
        var s = asciiDigits(raw.trim())
        var neg = false
        if (s.startsWith("-") || s.startsWith("\u2212")) { neg = true; s = s.substring(1) }
        var intPart = s
        var frac: String? = null
        val dot = lastDecimalDot(s)
        if (dot >= 0) { intPart = s.substring(0, dot); frac = s.substring(dot + 1) }
        val hadSep = intPart.indexOf(',') >= 0
        intPart = intPart.replace(",", "")
        val out = StringBuilder()
        if (neg) out.append(if (ar) "سالب " else "minus ")
        val spell = intPart.length > 12 || (!hadSep && intPart.length > 9) || (intPart.length > 1 && intPart[0] == '0')
        if (intPart.isEmpty()) out.append(if (ar) "صفر" else "zero")
        else if (spell) out.append(digitByDigit(intPart, ar))
        else out.append(if (ar) arabic(intPart.toLong()) else english(intPart.toLong()))
        if (frac != null && frac.isNotEmpty()) {
            out.append(if (ar) " فاصلة " else " point ").append(digitByDigit(frac, ar))
        }
        return out.toString()
    }

    private fun lastDecimalDot(s: String): Int = s.lastIndexOf('.')

    @JvmStatic
    fun english(n: Long): String {
        if (n < 20) return EN_ONES[n.toInt()]
        if (n < 100) return EN_TENS[(n / 10).toInt()] + (if (n % 10 > 0) "-" + EN_ONES[(n % 10).toInt()] else "")
        if (n < 1000) return EN_ONES[(n / 100).toInt()] + " hundred" + (if (n % 100 > 0) " " + english(n % 100) else "")
        val names = arrayOf("thousand", "million", "billion", "trillion")
        val base = longArrayOf(1000L, 1000000L, 1000000000L, 1000000000000L)
        for (i in 3 downTo 0) {
            if (n >= base[i]) {
                return english(n / base[i]) + " " + names[i] + (if (n % base[i] > 0) " " + english(n % base[i]) else "")
            }
        }
        return n.toString()
    }

    private fun arBelow1000(n: Int): String {
        val parts = ArrayList<String>()
        val h = n / 100
        val r = n % 100
        if (h > 0) parts.add(AR_HUND[h])
        if (r > 0) {
            if (r < 20) parts.add(AR_ONES[r])
            else if (r % 10 == 0) parts.add(AR_TENS[r / 10])
            else parts.add(AR_ONES[r % 10] + " و" + AR_TENS[r / 10])
        }
        return join(parts)
    }

    private fun join(parts: List<String>): String {
        val b = StringBuilder()
        for (i in parts.indices) {
            if (i > 0) b.append(" و")
            b.append(parts[i])
        }
        return b.toString()
    }

    private fun arScale(n: Long, one: String, two: String, few: String, many: String): String {
        if (n == 1L) return one
        if (n == 2L) return two
        if (n in 3L..10L) return arBelow1000(n.toInt()) + " " + few
        return arBelow1000(n.toInt()) + " " + many
    }

    @JvmStatic
    fun arabic(n: Long): String {
        if (n == 0L) return AR_ONES[0]
        val parts = ArrayList<String>()
        val billions = n / 1000000000L
        val millions = (n / 1000000L) % 1000
        val thousands = (n / 1000L) % 1000
        val rest = n % 1000
        if (billions > 0) parts.add(arScale(billions, "مليار", "ملياران", "مليارات", "مليار"))
        if (millions > 0) parts.add(arScale(millions, "مليون", "مليونان", "ملايين", "مليون"))
        if (thousands > 0) parts.add(arScale(thousands, "ألف", "ألفان", "آلاف", "ألف"))
        if (rest > 0) parts.add(arBelow1000(rest.toInt()))
        return join(parts)
    }
}
