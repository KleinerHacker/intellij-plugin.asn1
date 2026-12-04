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

/**
 * The builtin types of ASN.1 (ITU-T X.680, clauses 17 to 36), as the exact phrase a `typeNotation` is written
 * with. Used by the completion (offering the phrase) and by the annotator (recognising it to apply keyword
 * highlighting); a phrase not in this list is a user defined type or class reference and stays unhighlighted.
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
    DATE("DATE"),
    TIME_OF_DAY("TIME-OF-DAY"),
    DATE_TIME("DATE-TIME"),
    DURATION("DURATION"),
    OID_IRI("OID-IRI"),
    RELATIVE_OID_IRI("RELATIVE-OID-IRI"),
    ;

    companion object {
        /**
         * The builtin type whose [phrase] equals [text], or `null` if [text] is not a builtin type (a user
         * defined type or class reference).
         */
        fun ofPhrase(text: String): AsnBuiltinType? = entries.firstOrNull { it.phrase == text }
    }
}
