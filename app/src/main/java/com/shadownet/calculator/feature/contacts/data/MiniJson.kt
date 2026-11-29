package com.shadownet.calculator.feature.contacts.data

/**
 * Minimal self-contained JSON codec for SecureStore payloads.
 *
 * The project has no JSON/serialization dependency and feature agents may not edit
 * Gradle files, so each feature package carries a small internal codec for its own
 * flat record shapes. Supports objects, arrays, strings (with escapes), numbers,
 * booleans and null. It is intentionally strict: malformed input throws
 * [MiniJson.ParseException] and callers must fail closed.
 */
internal object MiniJson {

    /** Sentinel for JSON null (Kotlin null also means "key absent"). */
    object JsonNull

    class ParseException(message: String) : Exception(message)

    private class Parser(private val text: String) {
        private var pos = 0

        fun parseValue(): Any? {
            ws()
            if (eof()) throw ParseException("Unexpected end of input")
            return when (val c = text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", JsonNull)
                '-', in '0'..'9' -> parseNumber()
                else -> throw ParseException("Unexpected character '$c' at $pos")
            }
        }

        fun finish() {
            ws()
            if (!eof()) throw ParseException("Trailing data at $pos")
        }

        private fun eof() = pos >= text.length

        private fun ws() {
            while (!eof() && text[pos].isWhitespace()) pos++
        }

        private fun expect(c: Char) {
            ws()
            if (eof() || text[pos] != c) throw ParseException("Expected '$c' at $pos")
            pos++
        }

        private fun literal(word: String, value: Any): Any {
            if (!text.startsWith(word, pos)) throw ParseException("Bad literal at $pos")
            pos += word.length
            return value
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val out = LinkedHashMap<String, Any?>()
            ws()
            if (!eof() && text[pos] == '}') { pos++; return out }
            while (true) {
                ws()
                if (eof() || text[pos] != '"') throw ParseException("Expected key at $pos")
                val key = parseString() as String
                expect(':')
                out[key] = parseValue()
                ws()
                when {
                    eof() -> throw ParseException("Unterminated object")
                    text[pos] == ',' -> pos++
                    text[pos] == '}' -> { pos++; return out }
                    else -> throw ParseException("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val out = ArrayList<Any?>()
            ws()
            if (!eof() && text[pos] == ']') { pos++; return out }
            while (true) {
                out.add(parseValue())
                ws()
                when {
                    eof() -> throw ParseException("Unterminated array")
                    text[pos] == ',' -> pos++
                    text[pos] == ']' -> { pos++; return out }
                    else -> throw ParseException("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                if (eof()) throw ParseException("Unterminated string")
                when (val c = text[pos++]) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (eof()) throw ParseException("Unterminated escape")
                        when (val e = text[pos++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) throw ParseException("Bad unicode escape")
                                sb.append(text.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw ParseException("Bad escape '\\$e'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun parseNumber(): Any {
            val start = pos
            if (text[pos] == '-') pos++
            while (!eof() && text[pos].isDigit()) pos++
            var isDouble = false
            if (!eof() && text[pos] == '.') {
                isDouble = true
                pos++
                while (!eof() && text[pos].isDigit()) pos++
            }
            if (!eof() && (text[pos] == 'e' || text[pos] == 'E')) {
                isDouble = true
                pos++
                if (!eof() && (text[pos] == '+' || text[pos] == '-')) pos++
                while (!eof() && text[pos].isDigit()) pos++
            }
            val raw = text.substring(start, pos)
            return try {
                if (isDouble) raw.toDouble() else raw.toLong()
            } catch (e: NumberFormatException) {
                throw ParseException("Bad number '$raw'")
            }
        }
    }

    fun parse(text: String): Any? {
        val parser = Parser(text)
        val value = parser.parseValue()
        parser.finish()
        return value
    }

    @Suppress("UNCHECKED_CAST")
    fun encode(value: Any?): String = when (value) {
        null, JsonNull -> "null"
        is String -> quote(value)
        is Boolean -> value.toString()
        is Int, is Long, is Short, is Byte -> value.toString()
        is Float, is Double -> value.toString()
        is Map<*, *> -> {
            val sb = StringBuilder("{")
            var first = true
            for ((k, v) in value) {
                if (!first) sb.append(',')
                first = false
                sb.append(quote(k.toString())).append(':').append(encode(v))
            }
            sb.append('}').toString()
        }
        is Iterable<*> -> {
            val sb = StringBuilder("[")
            var first = true
            for (v in value) {
                if (!first) sb.append(',')
                first = false
                sb.append(encode(v))
            }
            sb.append(']').toString()
        }
        else -> throw IllegalArgumentException("Unsupported JSON value: ${value::class}")
    }

    private fun quote(s: String): String {
        val sb = StringBuilder(s.length + 2).append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '' -> sb.append("\\f")
                else -> if (c < ' ') {
                    sb.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(c)
                }
            }
        }
        return sb.append('"').toString()
    }
}

// --- Typed accessors used by repository codecs (internal to this package) ---

internal fun Any?.asJsonMap(): Map<String, Any?> = this as? Map<String, Any?>
    ?: throw MiniJson.ParseException("Expected JSON object")

internal fun Any?.asJsonList(): List<Any?> = this as? List<Any?>
    ?: throw MiniJson.ParseException("Expected JSON array")

internal fun Map<String, Any?>.jsonStr(key: String): String =
    this[key] as? String ?: throw MiniJson.ParseException("Missing/invalid string field '$key'")

internal fun Map<String, Any?>.jsonStrOrNull(key: String): String? = this[key] as? String

internal fun Map<String, Any?>.jsonLong(key: String): Long = when (val v = this[key]) {
    is Long -> v
    is Int -> v.toLong()
    is Double -> v.toLong()
    else -> throw MiniJson.ParseException("Missing/invalid numeric field '$key'")
}
