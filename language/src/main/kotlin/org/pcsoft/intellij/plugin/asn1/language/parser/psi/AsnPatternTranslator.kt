/*
 * Copyright (c) KleinerHacker alias Pfeiffer C Soft 2026.
 * This work is licensed under the Apache License, Version 2.0.
 * You may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, this software is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and limitations.
 */

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

/**
 * The translation of an ASN.1 regular expression.
 */
sealed interface AsnPattern {
    /** A valid expression that can be matched with [regex], which has to match a string as a whole. */
    class Valid(val regex: Regex) : AsnPattern

    /** A valid expression using a notation that is not evaluated: `\N{...}` or a `{reference}`. */
    data object Unsupported : AsnPattern

    /** No ASN.1 regular expression. */
    data object Invalid : AsnPattern
}

/**
 * Translates ASN.1 regular expressions (ITU-T X.680 annex A) into Kotlin regular expressions.
 */
object AsnPatternTranslator {
    private const val NEWLINES = "\\n\\x0B\\f\\r"
    private val QUADRUPLE = Regex("""\{\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})\s*}""")
    private val REFERENCE = Regex("""\{[A-Za-z][A-Za-z0-9-]*}""")
    private val NAMED = Regex("""N\{[A-Za-z][A-Za-z0-9-]*}""")
    private val REPETITION = Regex("""#(?:(\d)|\((\d{1,6})\)|\((\d{0,6}),(\d{0,6})\))""")

    private class Translation(val pattern: String) {
        var position = 0
        var supported = true
        val regex = StringBuilder()
    }

    /** Translates [pattern], the characters of the string behind `PATTERN`. */
    fun translate(pattern: String): AsnPattern {
        val translation = Translation(pattern)
        if (!translate(translation)) return AsnPattern.Invalid
        if (!translation.supported) return AsnPattern.Unsupported
        return runCatching { Regex(translation.regex.toString()) }
            .fold({ AsnPattern.Valid(it) }, { AsnPattern.Invalid })
    }

    private fun translate(translation: Translation): Boolean {
        val pattern = translation.pattern
        var depth = 0
        // Whether the last item may be repeated: neither the start, an operator nor another repetition.
        var repeatable = false
        while (translation.position < pattern.length) {
            val character = pattern[translation.position]
            when (character) {
                '*', '+', '?' -> {
                    if (!repeatable) return false
                    translation.regex.append(character)
                    translation.position++
                    repeatable = false
                }

                '#' -> {
                    if (!repeatable || !repetition(translation)) return false
                    repeatable = false
                }

                '|' -> {
                    if (translation.position == pattern.length - 1) return false
                    translation.regex.append('|')
                    translation.position++
                    repeatable = false
                }

                '(' -> {
                    if (pattern.startsWith("()", translation.position)) return false
                    depth++
                    translation.regex.append("(?:")
                    translation.position++
                    repeatable = false
                }

                ')' -> {
                    if (depth-- == 0) return false
                    translation.regex.append(')')
                    translation.position++
                    repeatable = true
                }

                '[' -> {
                    if (!characterClass(translation)) return false
                    repeatable = true
                }

                '\\' -> {
                    if (!escape(translation, inClass = false)) return false
                    repeatable = true
                }

                '{' -> {
                    val quadruple = QUADRUPLE.matchAt(pattern, translation.position)
                    val reference = REFERENCE.matchAt(pattern, translation.position)
                    if (quadruple != null) {
                        if (!append(translation, quadruple)) return false
                    } else if (reference != null) {
                        translation.supported = false
                        translation.position += reference.value.length
                    } else {
                        return false
                    }
                    repeatable = true
                }

                '.' -> {
                    translation.regex.append("[^$NEWLINES]")
                    translation.position++
                    repeatable = true
                }

                else -> {
                    val codePoint = pattern.codePointAt(translation.position)
                    translation.regex.append(literal(codePoint))
                    translation.position += Character.charCount(codePoint)
                    repeatable = true
                }
            }
        }
        return depth == 0
    }

    private fun literal(codePoint: Int): String =
        if (Character.isLetterOrDigit(codePoint)) String(Character.toChars(codePoint)) else "\\x{%X}".format(codePoint)

    private fun append(translation: Translation, quadruple: MatchResult): Boolean {
        val (group, plane, row, cell) = quadruple.groupValues.drop(1).map { it.toInt() }
        if (group > 127 || plane > 255 || row > 255 || cell > 255) return false
        val codePoint = (group shl 24) or (plane shl 16) or (row shl 8) or cell
        if (!Character.isValidCodePoint(codePoint)) return false
        translation.regex.append("\\x{%X}".format(codePoint))
        translation.position += quadruple.value.length
        return true
    }

    private fun repetition(translation: Translation): Boolean {
        val match = REPETITION.matchAt(translation.pattern, translation.position) ?: return false
        val (digit, exactly, from, to) = match.destructured
        val quantifier = when {
            digit.isNotEmpty() -> "{$digit}"
            exactly.isNotEmpty() -> "{$exactly}"
            from.isEmpty() && to.isEmpty() -> return false
            to.isNotEmpty() && from.isNotEmpty() && from.toInt() > to.toInt() -> return false
            else -> "{${from.ifEmpty { "0" }},$to}"
        }
        translation.regex.append(quantifier)
        translation.position += match.value.length
        return true
    }

    private fun escape(translation: Translation, inClass: Boolean): Boolean {
        val pattern = translation.pattern
        val next = pattern.getOrNull(translation.position + 1) ?: return false
        val named = NAMED.matchAt(pattern, translation.position + 1)
        if (named != null) {
            translation.supported = false
            translation.position += 1 + named.value.length
            return true
        }
        val replacement = when (next) {
            'd' -> if (inClass) "0-9" else "[0-9]"
            'w' -> if (inClass) "a-zA-Z0-9" else "[a-zA-Z0-9]"
            't' -> "\\t"
            'r' -> "\\r"
            'n' -> if (inClass) NEWLINES else "[$NEWLINES]"
            's' -> if (inClass) "\\t $NEWLINES" else "[\\t $NEWLINES]"
            'b' -> if (inClass) return false else "\\b"
            else -> literal(next.code)
        }
        translation.regex.append(replacement)
        translation.position += 2
        return true
    }

    private fun characterClass(translation: Translation): Boolean {
        val pattern = translation.pattern
        translation.regex.append('[')
        translation.position++
        if (pattern.getOrNull(translation.position) == '^') {
            translation.regex.append('^')
            translation.position++
        }
        var first = true
        while (translation.position < pattern.length) {
            val character = pattern[translation.position]
            val quadruple = QUADRUPLE.matchAt(pattern, translation.position)
            when {
                // A "]" is a literal if it comes first.
                character == ']' && !first -> {
                    translation.regex.append(']')
                    translation.position++
                    return true
                }

                character == '\\' -> if (!escape(translation, inClass = true)) return false
                quadruple != null -> if (!append(translation, quadruple)) return false
                character == '-' && !first && pattern.getOrNull(translation.position + 1) != ']' -> {
                    translation.regex.append('-')
                    translation.position++
                }

                else -> {
                    val codePoint = pattern.codePointAt(translation.position)
                    translation.regex.append(literal(codePoint))
                    translation.position += Character.charCount(codePoint)
                }
            }
            first = false
        }
        return false
    }
}
