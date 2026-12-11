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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.CONTAINED_SUBTYPE
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.CONTENTS
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.MULTIPLE_INNER
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.PATTERN
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.PERMITTED_ALPHABET
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.SETTINGS
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.SINGLE_INNER
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.SINGLE_VALUE
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.SIZE
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.USER_DEFINED
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind.VALUE_RANGE

/**
 * The complete matrix of builtin types and constraint kinds: [EXPECTED] is transcribed from ITU-T X.680 tables 11 and
 * 12 (plus the constraints of X.682) independently of the production code, and checked against both
 * [AsnConstraintKind.appliesTo] and what the editor reports.
 */
class AsnConstraintApplicabilityTest : BasePlatformTestCase() {
    /**
     * How a builtin type is written, with a value of it.
     */
    private class Sample(val declaration: String, val value: String)

    private fun sampleOf(type: AsnBuiltinType): Sample = when (type) {
        AsnBuiltinType.BOOLEAN -> Sample("BOOLEAN", "TRUE")
        AsnBuiltinType.INTEGER -> Sample("INTEGER", "1")
        AsnBuiltinType.ENUMERATED -> Sample("ENUMERATED { a, b }", "a")
        AsnBuiltinType.REAL -> Sample("REAL", "1.5")
        AsnBuiltinType.BIT_STRING -> Sample("BIT STRING", "'1'B")
        AsnBuiltinType.OCTET_STRING -> Sample("OCTET STRING", "'00'H")
        AsnBuiltinType.NULL -> Sample("NULL", "NULL")
        AsnBuiltinType.OBJECT_IDENTIFIER -> Sample("OBJECT IDENTIFIER", "{ 1 2 }")
        AsnBuiltinType.RELATIVE_OID -> Sample("RELATIVE-OID", "{ 1 2 }")
        AsnBuiltinType.SEQUENCE -> Sample("SEQUENCE { a INTEGER }", "{ a 1 }")
        AsnBuiltinType.SEQUENCE_OF -> Sample("SEQUENCE OF INTEGER", "{ 1 }")
        AsnBuiltinType.SET -> Sample("SET { a INTEGER }", "{ a 1 }")
        AsnBuiltinType.SET_OF -> Sample("SET OF INTEGER", "{ 1 }")
        AsnBuiltinType.CHOICE -> Sample("CHOICE { a INTEGER }", "a: 1")
        AsnBuiltinType.NUMERIC_STRING -> Sample("NumericString", "\"1\"")
        else -> Sample(type.phrase, "\"1\"")
    }

    private fun constraintOf(kind: AsnConstraintKind, sample: Sample): String = when (kind) {
        SINGLE_VALUE -> "(${sample.value})"
        CONTAINED_SUBTYPE -> "(INCLUDES ${sample.declaration})"
        VALUE_RANGE -> "(MIN..MAX)"
        SIZE -> "(SIZE (1))"
        PERMITTED_ALPHABET -> "(FROM (\"1\"))"
        PATTERN -> "(PATTERN \"1\")"
        SINGLE_INNER -> "(WITH COMPONENT (1))"
        MULTIPLE_INNER -> "(WITH COMPONENTS { ..., a })"
        SETTINGS -> "(SETTINGS \"Basic=Date\")"
        CONTENTS -> "(CONTAINING INTEGER)"
        USER_DEFINED -> "(CONSTRAINED BY { })"
    }

    /** The constrained type: the constraint of a collection stands in front of `OF`. */
    private fun constrained(type: AsnBuiltinType, kind: AsnConstraintKind): String {
        val sample = sampleOf(type)
        val constraint = constraintOf(kind, sample)
        return if (type.isCollection) {
            sample.declaration.replace(" OF ", " $constraint OF ")
        } else {
            "${sample.declaration} $constraint"
        }
    }

    /** The errors reported per line of [lines], which are written as the lines of one module. */
    private fun errorsPerLine(lines: List<String>): Map<Int, List<String>> {
        val body = lines.joinToString(",\n")
        myFixture.configureByText("test.asn", "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN x SEQUENCE {\n$body\n} ::= { }\nEND")
        val document = myFixture.editor.document
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.ERROR }
            .groupBy({ document.getLineNumber(it.startOffset) - 1 }, { it.description.orEmpty() })
    }

    /**
     * Use case: the table covers every type.
     * Expected: no builtin type is missing, so a new type has to be added to the table.
     */
    fun testTableIsComplete() {
        assertEquals(AsnBuiltinType.entries.toSet(), EXPECTED.keys)
    }

    /**
     * Use case: every combination of type and constraint kind is asked for its applicability.
     * Expected: the answer is the one of the table.
     */
    fun testApplicabilityMatrix() {
        for ((type, allowed) in EXPECTED) {
            for (kind in AsnConstraintKind.entries) {
                assertEquals("${type.phrase}: ${kind.label}", kind in allowed, kind.appliesTo(type))
            }
        }
    }

    /**
     * Use case: every constraint kind is written behind every type, with a fitting value where one is needed.
     * Expected: an applicable combination has no error at all, every other one exactly the "not applicable" error.
     */
    fun testEditorReportsExactlyTheInapplicableCombinations() {
        val kinds = AsnConstraintKind.entries
        for ((type, allowed) in EXPECTED) {
            val errors = errorsPerLine(kinds.mapIndexed { index, kind -> "c$index ${constrained(type, kind)} OPTIONAL" })
            for ((index, kind) in kinds.withIndex()) {
                val expected = if (kind in allowed) {
                    emptyList()
                } else {
                    listOf(AsnBundle.message("annotator.constraint.not-applicable", kind.label, type.phrase))
                }
                assertEquals(constrained(type, kind), expected, errors[index].orEmpty())
            }
        }
    }

    /**
     * Use case: every kind that can be an element of a set is written inside a permitted alphabet.
     * Expected: single value, contained subtype, value range and `SIZE` are accepted, every other kind is reported.
     */
    fun testKindsInsidePermittedAlphabet() {
        val elements = mapOf(
            SINGLE_VALUE to "\"a\"",
            CONTAINED_SUBTYPE to "INCLUDES IA5String",
            VALUE_RANGE to "\"a\"..\"z\"",
            SIZE to "SIZE (1)",
            PERMITTED_ALPHABET to "FROM (\"a\")",
            PATTERN to "PATTERN \"a\"",
            SINGLE_INNER to "WITH COMPONENT (1)",
            MULTIPLE_INNER to "WITH COMPONENTS { ..., a }",
            SETTINGS to "SETTINGS \"Basic=Date\"",
        )
        val allowed = setOf(SINGLE_VALUE, CONTAINED_SUBTYPE, VALUE_RANGE, SIZE)
        val errors = errorsPerLine(
            elements.values.mapIndexed { index, element -> "c$index IA5String (FROM ($element)) OPTIONAL" },
        )
        for ((index, kind) in elements.keys.withIndex()) {
            val expected = if (kind in allowed) {
                emptyList()
            } else {
                listOf(AsnBundle.message("annotator.constraint.not-in-alphabet", kind.label))
            }
            assertEquals(kind.label, expected, errors[index].orEmpty())
        }
    }

    private companion object {
        val BASE = setOf(SINGLE_VALUE, CONTAINED_SUBTYPE, USER_DEFINED)

        // Table 11: no contained subtype for these.
        val NOT_CONTAINABLE = setOf(SINGLE_VALUE, USER_DEFINED, MULTIPLE_INNER)

        val RESTRICTED_STRING = BASE + SIZE + PERMITTED_ALPHABET + PATTERN

        // Table 12; inner subtyping only for durations, which TIME and DURATION may be.
        val TIME_BASE = BASE + VALUE_RANGE + SETTINGS

        val EXPECTED: Map<AsnBuiltinType, Set<AsnConstraintKind>> = mapOf(
            AsnBuiltinType.BOOLEAN to BASE,
            AsnBuiltinType.INTEGER to BASE + VALUE_RANGE,
            AsnBuiltinType.ENUMERATED to BASE,
            AsnBuiltinType.REAL to BASE + VALUE_RANGE + MULTIPLE_INNER,
            AsnBuiltinType.BIT_STRING to BASE + SIZE + CONTENTS,
            AsnBuiltinType.OCTET_STRING to BASE + SIZE + CONTENTS,
            AsnBuiltinType.NULL to BASE,
            AsnBuiltinType.OBJECT_IDENTIFIER to BASE,
            AsnBuiltinType.RELATIVE_OID to BASE,
            AsnBuiltinType.SEQUENCE to BASE + MULTIPLE_INNER,
            AsnBuiltinType.SEQUENCE_OF to BASE + SIZE + SINGLE_INNER,
            AsnBuiltinType.SET to BASE + MULTIPLE_INNER,
            AsnBuiltinType.SET_OF to BASE + SIZE + SINGLE_INNER,
            AsnBuiltinType.CHOICE to BASE + MULTIPLE_INNER,
            AsnBuiltinType.EXTERNAL to NOT_CONTAINABLE,
            AsnBuiltinType.EMBEDDED_PDV to NOT_CONTAINABLE,
            AsnBuiltinType.CHARACTER_STRING to NOT_CONTAINABLE + SIZE,
            AsnBuiltinType.UTF8_STRING to RESTRICTED_STRING,
            AsnBuiltinType.NUMERIC_STRING to RESTRICTED_STRING,
            AsnBuiltinType.PRINTABLE_STRING to RESTRICTED_STRING,
            AsnBuiltinType.TELETEX_STRING to RESTRICTED_STRING,
            AsnBuiltinType.VIDEOTEX_STRING to RESTRICTED_STRING,
            AsnBuiltinType.IA5_STRING to RESTRICTED_STRING,
            AsnBuiltinType.GRAPHIC_STRING to RESTRICTED_STRING,
            AsnBuiltinType.VISIBLE_STRING to RESTRICTED_STRING,
            AsnBuiltinType.GENERAL_STRING to RESTRICTED_STRING,
            AsnBuiltinType.UNIVERSAL_STRING to RESTRICTED_STRING,
            AsnBuiltinType.BMP_STRING to RESTRICTED_STRING,
            AsnBuiltinType.OBJECT_DESCRIPTOR to BASE + SIZE + PERMITTED_ALPHABET,
            AsnBuiltinType.GENERALIZED_TIME to BASE,
            AsnBuiltinType.UTC_TIME to BASE,
            AsnBuiltinType.TIME to TIME_BASE + MULTIPLE_INNER,
            AsnBuiltinType.DATE to TIME_BASE,
            AsnBuiltinType.TIME_OF_DAY to TIME_BASE,
            AsnBuiltinType.DATE_TIME to TIME_BASE,
            AsnBuiltinType.DURATION to TIME_BASE + MULTIPLE_INNER,
            AsnBuiltinType.OID_IRI to BASE,
            AsnBuiltinType.RELATIVE_OID_IRI to BASE,
        )
    }
}
