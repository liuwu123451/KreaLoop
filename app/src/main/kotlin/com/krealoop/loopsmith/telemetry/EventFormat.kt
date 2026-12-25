package com.krealoop.loopsmith.telemetry

/**
 * v3 event line: obfuscatedType_millis or obfuscatedType_millis_arg1,arg2.
 * Digits are inserted into the raw type until the type segment contains at least 5 digits.
 */
internal object EventFormat {
    private const val DIGITS = "93517"

    fun format(type: String, atMillis: Long, args: List<String>): String {
        val head = "${obfuscate(type)}_$atMillis"
        if (args.isEmpty()) return head
        return head + "_" + args.joinToString(",") { sanitize(it) }
    }

    fun obfuscate(type: String): String {
        val out = StringBuilder()
        var digitIndex = 0
        var digitCount = 0
        type.forEach { character ->
            out.append(DIGITS[digitIndex % DIGITS.length])
            digitIndex += 1
            digitCount += 1
            out.append(character)
        }
        while (digitCount < 5) {
            out.append(DIGITS[digitIndex % DIGITS.length])
            digitIndex += 1
            digitCount += 1
        }
        return out.toString()
    }

    private fun sanitize(value: String): String =
        value.replace(',', ' ').replace('\n', ' ').replace('\r', ' ').trim()
}
