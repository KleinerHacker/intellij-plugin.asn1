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

package org.pcsoft.intellij.plugin.asn1.language.types

import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace

/**
 * The kind of value notation a builtin type's value must use ([AsnBuiltinType.valueCategory]), used by the
 * annotator to pick the PSI element type a value assignment's value must have.
 */
enum class AsnValueCategory {
    NUMBER,
    STRING,
    BOOLEAN,
    NULL,
    BINARY,
    BIT_STRING,
    OBJECT_IDENTIFIER,
    ENUMERATED,
    NAMED_VALUE_LIST,
    CHOICE,
    VALUE_LIST,
}

/**
 * The builtin types of ASN.1 (ITU-T X.680, clauses 17 to 36), as the exact phrase a `typeNotation` is written
 * with. Used by the completion (offering the phrase) and by the annotator (recognising it to apply keyword
 * highlighting and to check the value of a value assignment); a phrase not in this list is a user defined type
 * or class reference and stays unhighlighted and unchecked.
 *
 * @property phrase The exact token sequence of the type, e.g. `"OBJECT IDENTIFIER"` or `"INTEGER"`.
 */
enum class AsnBuiltinType(val phrase: String) {
    BOOLEAN("BOOLEAN"),
    INTEGER("INTEGER"),
    ENUMERATED("ENUMERATED"),
    REAL("REAL"),
    BIT_STRING("BIT STRING"),
    OCTET_STRING("OCTET STRING"),
    NULL("NULL"),
    OBJECT_IDENTIFIER("OBJECT IDENTIFIER"),
    RELATIVE_OID("RELATIVE-OID"),
    SEQUENCE("SEQUENCE"),
    SEQUENCE_OF("SEQUENCE OF"),
    SET("SET"),
    SET_OF("SET OF"),
    CHOICE("CHOICE"),
    EXTERNAL("EXTERNAL"),
    EMBEDDED_PDV("EMBEDDED PDV"),
    CHARACTER_STRING("CHARACTER STRING"),
    UTF8_STRING("UTF8String"),
    NUMERIC_STRING("NumericString"),
    PRINTABLE_STRING("PrintableString"),
    TELETEX_STRING("TeletexString"),
    VIDEOTEX_STRING("VideotexString"),
    IA5_STRING("IA5String"),
    GRAPHIC_STRING("GraphicString"),
    VISIBLE_STRING("VisibleString"),
    GENERAL_STRING("GeneralString"),
    UNIVERSAL_STRING("UniversalString"),
    BMP_STRING("BMPString"),
    OBJECT_DESCRIPTOR("ObjectDescriptor"),
    GENERALIZED_TIME("GeneralizedTime"),
    UTC_TIME("UTCTime"),
    TIME("TIME"),
    DATE("DATE"),
    TIME_OF_DAY("TIME-OF-DAY"),
    DATE_TIME("DATE-TIME"),
    DURATION("DURATION"),
    OID_IRI("OID-IRI"),
    RELATIVE_OID_IRI("RELATIVE-OID-IRI"),
    ;

    /**
     * The kind of value notation the value of this type must use, or `null` if the value of this type is not
     * checked (accepted as written, without any structural check).
     */
    val valueCategory: AsnValueCategory?
        get() = when (this) {
            INTEGER, REAL -> AsnValueCategory.NUMBER

            UTF8_STRING, NUMERIC_STRING, PRINTABLE_STRING, TELETEX_STRING, VIDEOTEX_STRING, IA5_STRING,
            GRAPHIC_STRING, VISIBLE_STRING, GENERAL_STRING, UNIVERSAL_STRING, BMP_STRING, OBJECT_DESCRIPTOR,
            -> AsnValueCategory.STRING

            BOOLEAN -> AsnValueCategory.BOOLEAN
            NULL -> AsnValueCategory.NULL
            BIT_STRING -> AsnValueCategory.BIT_STRING
            OCTET_STRING -> AsnValueCategory.BINARY
            OBJECT_IDENTIFIER -> AsnValueCategory.OBJECT_IDENTIFIER
            ENUMERATED -> AsnValueCategory.ENUMERATED
            SEQUENCE, SET -> AsnValueCategory.NAMED_VALUE_LIST
            CHOICE -> AsnValueCategory.CHOICE
            SEQUENCE_OF, SET_OF -> AsnValueCategory.VALUE_LIST
            else -> null
        }

    /**
     * Whether this is a restricted character string type (X.680 clause 41).
     */
    val isRestrictedString: Boolean
        get() = valueCategory == AsnValueCategory.STRING && this != OBJECT_DESCRIPTOR

    /**
     * Whether this is `TIME` or one of the types derived from it by subtyping (X.680 clause 38).
     */
    val isTimeType: Boolean
        get() = this == TIME || this == DATE || this == TIME_OF_DAY || this == DATE_TIME || this == DURATION

    /**
     * Whether this is `SEQUENCE OF` or `SET OF`, whose element type follows the type phrase.
     */
    val isCollection: Boolean
        get() = this == SEQUENCE_OF || this == SET_OF

    /**
     * The number of the universal class tag of this type (X.680 (07/2002) clause 8.4, table 1), or `null` for `CHOICE`,
     * which has no tag of its own: its tags are those of its alternatives (X.680 (07/2002) clause 28.3).
     */
    val universalTagNumber: Int?
        get() = when (this) {
            BOOLEAN -> 1
            INTEGER -> 2
            BIT_STRING -> 3
            OCTET_STRING -> 4
            NULL -> 5
            OBJECT_IDENTIFIER -> 6
            OBJECT_DESCRIPTOR -> 7
            EXTERNAL -> 8
            REAL -> 9
            ENUMERATED -> 10
            EMBEDDED_PDV -> 11
            UTF8_STRING -> 12
            RELATIVE_OID -> 13
            TIME -> 14
            SEQUENCE, SEQUENCE_OF -> 16
            SET, SET_OF -> 17
            NUMERIC_STRING -> 18
            PRINTABLE_STRING -> 19
            TELETEX_STRING -> 20
            VIDEOTEX_STRING -> 21
            IA5_STRING -> 22
            UTC_TIME -> 23
            GENERALIZED_TIME -> 24
            GRAPHIC_STRING -> 25
            VISIBLE_STRING -> 26
            GENERAL_STRING -> 27
            UNIVERSAL_STRING -> 28
            CHARACTER_STRING -> 29
            BMP_STRING -> 30
            DATE -> 31
            TIME_OF_DAY -> 32
            DATE_TIME -> 33
            DURATION -> 34
            OID_IRI -> 35
            RELATIVE_OID_IRI -> 36
            CHOICE -> null
        }

    /**
     * Whether a value declared as [actual] may be used where a value of this type is required: both are the same
     * type, or both are character string types.
     */
    fun isAssignableFrom(actual: AsnBuiltinType): Boolean =
        actual == this ||
                (valueCategory == AsnValueCategory.STRING && actual.valueCategory == AsnValueCategory.STRING)

    companion object {
        /**
         * The builtin type whose [phrase] equals [text], or `null` if [text] is not a builtin type (a user
         * defined type or class reference).
         */
        fun ofPhrase(text: String): AsnBuiltinType? = entries.firstOrNull { it.phrase == text }

        /**
         * The phrase a `typeNotation` PSI element [typeNotation] is written with, e.g. `"OBJECT IDENTIFIER"`:
         * every non whitespace, non comment, leaf child joined with a single space. A structural child such as
         * the optional named bit list is not a leaf and is therefore excluded, it is no part of the phrase itself.
         */
        fun phraseOf(typeNotation: PsiElement): String =
            typeTokensOf(typeNotation).joinToString(" ") { it.text }

        /**
         * Every leaf token of [typeNotation] that is part of the type's own phrase (e.g. `BIT`, `STRING`), in
         * order. Used both to build the phrase and to highlight exactly these tokens as a keyword.
         */
        fun typeTokensOf(typeNotation: PsiElement): List<PsiElement> =
            generateSequence(typeNotation.firstChild) { it.nextSibling }
                // An empty leaf is the error of a missing part, e.g. of the element type behind "SEQUENCE OF".
                .filter { it !is PsiWhiteSpace && it !is PsiComment && it.firstChild == null && it.textLength > 0 }
                .toList()
    }
}
