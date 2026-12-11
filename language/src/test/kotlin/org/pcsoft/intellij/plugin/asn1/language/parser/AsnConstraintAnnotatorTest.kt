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

/**
 * Tests for [AsnConstraintAnnotator]: whether constraints fit their type, whether the values written in them are
 * correct and whether values satisfy them.
 */
class AsnConstraintAnnotatorTest : BasePlatformTestCase() {
    private fun findings(body: String, severity: HighlightSeverity): List<Pair<String, String>> {
        myFixture.configureByText("test.asn", "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN $body END")
        return myFixture.doHighlighting()
            .filter { it.severity == severity }
            .map { it.text to it.description.orEmpty() }
    }

    private fun errors(body: String): List<String> = findings(body, HighlightSeverity.ERROR).map { it.first }

    private fun assertValid(vararg bodies: String) {
        for (body in bodies) {
            assertEquals(body, emptyList<Pair<String, String>>(), findings(body, HighlightSeverity.ERROR))
        }
    }

    private fun assertError(body: String, text: String, key: String, vararg parameters: Any) {
        assertEquals(
            body,
            listOf(text to AsnBundle.message(key, *parameters)),
            findings(body, HighlightSeverity.ERROR),
        )
    }

    private fun assertViolated(body: String, value: String, constraint: String) =
        assertError(body, value, "annotator.constraint.violated", constraint)

    /** The expected error [key] around [text], in the markup of the platform's highlighting check. */
    private fun marked(text: String, key: String, vararg parameters: Any): String {
        val description = AsnBundle.message(key, *parameters).replace("\"", "\\\"")
        return "<error descr=\"$description\">$text</error>"
    }

    /**
     * Checks that exactly the errors marked in [body] are reported, each at its exact place and with its exact
     * message. Type constraints are written on an `OPTIONAL` component without value, so no value adds an error.
     */
    private fun checkErrors(body: String) {
        myFixture.configureByText("test.asn", "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN $body END")
        myFixture.checkHighlighting(false, false, false)
    }

    private fun component(type: String) = "x SEQUENCE { c $type OPTIONAL } ::= { }"

    /**
     * Use case: every kind of constraint on a type it fits, with matching values.
     * Expected: nothing is reported.
     */
    fun testApplicableConstraints() {
        assertValid(
            "x INTEGER (0..9 | 20) ::= 20",
            "x REAL (0.5..1.5) ::= 1.0",
            "x BOOLEAN (TRUE | FALSE) ::= TRUE",
            "x NULL (NULL) ::= NULL",
            "x ENUMERATED { a, b } (a) ::= a",
            "x BIT STRING (SIZE (3)) ::= '101'B",
            "x OCTET STRING (SIZE (1..2)) ::= 'F'H",
            "x IA5String (FROM (\"a\"..\"c\") ^ SIZE (2)) ::= \"ab\"",
            "x NumericString (PATTERN \"\\d#2\") ::= \"12\"",
            "x SEQUENCE SIZE (1) OF INTEGER ::= { 5 }",
            "x OCTET STRING (CONTAINING INTEGER) ::= '00'H",
            "x INTEGER (CONSTRAINED BY { }) ::= 1",
            "x TIME (SETTINGS \"Basic=Date\") ::= \"2026\"",
            "x DATE (\"2026-01-01\"..\"2026-12-31\") ::= \"2026-05-05\"",
        )
    }

    /**
     * Use case: values inside constraints that do not match the required type.
     * Expected: the value is reported with the required type.
     */
    fun testConstraintValueTypes() {
        val key = "annotator.constraint.value.type-mismatch"
        assertError("x INTEGER (\"a\") ::= 1", "\"a\"", key, "INTEGER")
        assertError("x INTEGER (0..1.5) ::= 1", "1.5", key, "INTEGER")
        assertError("x UTF8String (SIZE (\"a\")) ::= \"\"", "\"a\"", key, "INTEGER")
        assertError("x IA5String (FROM (1)) ::= \"\"", "1", key, "IA5String")
        assertError("x UTF8String (PATTERN 1) ::= \"\"", "1", key, "UTF8String")
        assertError("x INTEGER (1 ! TRUE) ::= 1", "TRUE", key, "INTEGER")
        assertError("x SEQUENCE (WITH COMPONENT (1)) OF BOOLEAN ::= { }", "1", key, "BOOLEAN")
    }

    /**
     * Use case: a special real value or a fraction used for an `INTEGER`.
     * Expected: a type mismatch, while `REAL` accepts both.
     */
    fun testIntegerValues() {
        assertError("x INTEGER ::= 1.5", "1.5", "annotator.value.type-mismatch")
        assertError("x INTEGER ::= PLUS-INFINITY", "PLUS-INFINITY", "annotator.value.type-mismatch")
        assertValid("x REAL ::= 1.5", "x REAL ::= NOT-A-NUMBER", "x REAL ::= MINUS-INFINITY")
    }

    /**
     * Use case: ranges containing no value, for numbers and for characters.
     * Expected: exactly one error on the range.
     */
    fun testEmptyRanges() {
        val key = "annotator.constraint.range.empty"
        checkErrors(component("INTEGER (${marked("2..1", key)})"))
        checkErrors(component("INTEGER (${marked("1<..1", key)})"))
        checkErrors(component("INTEGER (${marked("1..<1", key)})"))
        checkErrors(component("REAL (${marked("1.5..-1.5", key)})"))
        checkErrors(component("IA5String (FROM (${marked("\"b\"..\"a\"", key)}))"))
        checkErrors(component("INTEGER (1..1)"))
        checkErrors(component("IA5String (FROM (\"a\"..\"a\"))"))
    }

    /**
     * Use case: a negative size and character ranges whose ends are no single characters.
     * Expected: exactly one error each.
     */
    fun testSizeAndCharacterRangeValues() {
        val negative = "annotator.constraint.size.negative"
        checkErrors(component("UTF8String (SIZE (${marked("-1", negative)}..2))"))
        checkErrors(component("UTF8String (SIZE (${marked("-2", negative)}))"))
        val character = "annotator.constraint.range.not-a-character"
        checkErrors(component("IA5String (FROM (${marked("\"ab\"..\"z\"", character)}))"))
        checkErrors(component("IA5String (FROM (${marked("\"a\"..\"\"", character)}))"))
    }

    /**
     * Use case: a later constraint names a value an earlier one excluded, as single value and as end of a range.
     * Expected: exactly that value is reported as not part of the parent type.
     */
    fun testValueOutsideParentType() {
        val key = "annotator.constraint.value.not-in-parent"
        checkErrors(component("INTEGER (0..10) (${marked("20", key)})"))
        checkErrors(component("INTEGER (0..10) (5..${marked("11", key)})"))
        checkErrors(component("INTEGER (0..10) (5)"))
        checkErrors(component("INTEGER (0..10, ...) (20)"))
    }

    /**
     * Use case: a contained subtype of another builtin type, and one of a user defined type.
     * Expected: the first is reported, the unknown type is accepted.
     */
    fun testContainedSubtype() {
        assertError(
            "x INTEGER (INCLUDES REAL) ::= 1",
            "REAL",
            "annotator.constraint.contained.type-mismatch",
            "INTEGER",
        )
        assertValid("x INTEGER (INCLUDES Small) ::= 100")
        assertViolated("x INTEGER (INCLUDES INTEGER (0..5)) ::= 9", "9", "(INCLUDES INTEGER (0..5))")
    }

    /**
     * Use case: numbers against single values, ranges and set arithmetic.
     * Expected: exactly the values outside the effective set are reported.
     */
    fun testNumberValues() {
        assertViolated("x INTEGER (0..9) ::= 10", "10", "(0..9)")
        assertViolated("x INTEGER (0<..9) ::= 0", "0", "(0<..9)")
        assertViolated("x INTEGER (0..<9) ::= 9", "9", "(0..<9)")
        assertViolated("x INTEGER (0..9 EXCEPT 5) ::= 5", "5", "(0..9 EXCEPT 5)")
        assertViolated("x INTEGER (ALL EXCEPT 5) ::= 5", "5", "(ALL EXCEPT 5)")
        assertViolated("x INTEGER ((0..9) ^ (5..20)) ::= 1", "1", "((0..9) ^ (5..20))")
        assertViolated("x INTEGER (MIN..0) (-5..MAX) ::= -6", "-6", "(-5..MAX)")
        assertViolated("x REAL (MIN..1.0) ::= NOT-A-NUMBER", "NOT-A-NUMBER", "(MIN..1.0)")
        assertValid("x INTEGER (MIN..0 | 5) ::= 5", "x INTEGER ((0..9) ^ (5..20)) ::= 7")
    }

    /**
     * Use case: a value outside the root of an extensible constraint, and one of its additions.
     * Expected: a warning for the first, nothing for the addition.
     */
    fun testExtensibleConstraint() {
        val body = "x INTEGER (0..9, ...) ::= 10"
        assertEquals(emptyList<String>(), errors(body))
        assertEquals(
            listOf("10" to AsnBundle.message("annotator.constraint.outside-root", "(0..9, ...)")),
            findings(body, HighlightSeverity.WARNING),
        )
        assertEquals(
            emptyList<Pair<String, String>>(),
            findings("x INTEGER (0..9, ..., 20) ::= 20", HighlightSeverity.WARNING),
        )
    }

    /**
     * Use case: sizes of strings, bit strings, octet strings and lists.
     * Expected: the size is counted in the unit of the type.
     */
    fun testSizes() {
        assertViolated("x UTF8String (SIZE (2)) ::= \"abc\"", "\"abc\"", "(SIZE (2))")
        assertViolated("x BIT STRING (SIZE (4)) ::= 'F0'H", "'F0'H", "(SIZE (4))")
        assertViolated("x OCTET STRING (SIZE (1)) ::= 'FFF'H", "'FFF'H", "(SIZE (1))")
        assertViolated("x SEQUENCE SIZE (2) OF INTEGER ::= { 1 }", "{ 1 }", "SIZE (2)")
        assertViolated("x SET (SIZE (0)) OF INTEGER ::= { 1 }", "{ 1 }", "(SIZE (0))")
        assertViolated("x SEQUENCE OF INTEGER (0..9) ::= { 1, 10 }", "10", "(0..9)")
        // The named bit form may be padded with zeros, its size is not determined.
        assertValid("x BIT STRING { a(0) } (SIZE (8)) ::= { a }")
    }

    /**
     * Use case: permitted alphabets and patterns.
     * Expected: strings with other characters or another shape are reported.
     */
    fun testAlphabetAndPattern() {
        assertViolated("x IA5String (FROM (\"ab\")) ::= \"abc\"", "\"abc\"", "(FROM (\"ab\"))")
        assertViolated("x IA5String (FROM (\"a\"..\"c\")) ::= \"d\"", "\"d\"", "(FROM (\"a\"..\"c\"))")
        assertViolated("x IA5String (PATTERN \"a+b\") ::= \"b\"", "\"b\"", "(PATTERN \"a+b\")")
        assertValid(
            "x IA5String (FROM (\"ab\" | \"c\")) ::= \"cab\"",
            "x IA5String (PATTERN \"\\N{BasicLatin}\") ::= \"anything\"",
        )
        assertError("x IA5String (PATTERN \"(a\") ::= \"\"", "PATTERN \"(a\"", "annotator.constraint.pattern.invalid")
    }

    /**
     * Use case: `DEFAULT` values, nested values and referenced values against constraints.
     * Expected: all of them are checked; a cycle of references is not.
     */
    fun testNestedAndReferencedValues() {
        assertViolated("x SEQUENCE { a INTEGER (0..9) DEFAULT 10 } ::= { }", "10", "(0..9)")
        assertViolated("x SEQUENCE { a INTEGER (0..9) } ::= { a 10 }", "10", "(0..9)")
        assertViolated("x CHOICE { a INTEGER (0..9) } ::= a: 10", "10", "(0..9)")
        assertViolated("big INTEGER ::= 100 x INTEGER (0..9) ::= big", "big", "(0..9)")
        assertViolated("top INTEGER ::= 9 x INTEGER (0..top) ::= 10", "10", "(0..top)")
        assertValid(
            "a INTEGER (0..9) ::= b b INTEGER ::= a",
            "x INTEGER (0..missing) ::= 10",
        )
    }

    /**
     * Use case: values of structured types against single values.
     * Expected: another value is reported, the same one is not.
     */
    fun testStructuredSingleValues() {
        assertViolated("x SEQUENCE ({ 1, 2 }) OF INTEGER ::= { 1 }", "{ 1 }", "({ 1, 2 })")
        assertViolated("x OBJECT IDENTIFIER ({ 1 2 }) ::= { 1 3 }", "{ 1 3 }", "({ 1 2 })")
        assertViolated("x ENUMERATED { a, b } (a) ::= b", "b", "(a)")
        assertValid(
            "x SEQUENCE { a INTEGER } ({ a 1 }) ::= { a 1 }",
            "x OBJECT IDENTIFIER ({ 1 2 }) ::= { 1 2 }",
        )
    }

    /**
     * Use case: a value of another type is written for a constrained type.
     * Expected: only the type mismatch is reported, not a violated constraint on top.
     */
    fun testNoViolationOnTypeMismatch() {
        assertError("x INTEGER (0..9) ::= \"a\"", "\"a\"", "annotator.value.type-mismatch")
    }

    /**
     * Use case: a value reference of the wrong type inside `SIZE`.
     * Expected: it is reported, although the type `INTEGER` is only implied.
     */
    fun testReferenceOfWrongTypeInSize() {
        assertError(
            "name UTF8String ::= \"a\" x UTF8String (SIZE (name)) ::= \"\"",
            "name",
            "annotator.value-reference.wrong-kind",
        )
    }

    /**
     * Use case: presence constraints on the components of a `SEQUENCE` and a `CHOICE`.
     * Expected: values breaking them are reported, including the implied ones without `...`.
     */
    fun testComponentConstraintValues() {
        val type = "x SEQUENCE { a INTEGER, b INTEGER OPTIONAL, c INTEGER OPTIONAL }"
        val present = "(WITH COMPONENTS { ..., b PRESENT })"
        assertViolated("$type $present ::= { a 1 }", "{ a 1 }", present)
        val absent = "(WITH COMPONENTS { ..., b ABSENT })"
        assertViolated("$type $absent ::= { a 1, b 1 }", "{ a 1, b 1 }", absent)
        val full = "(WITH COMPONENTS { a, b })"
        assertViolated("$type $full ::= { a 1, b 1, c 1 }", "{ a 1, b 1, c 1 }", full)
        assertViolated("$type $full ::= { a 1 }", "{ a 1 }", full)
        val inner = "(WITH COMPONENTS { ..., a (0..9) })"
        assertViolated("$type $inner ::= { a 10 }", "{ a 10 }", inner)
        val choice = "(WITH COMPONENTS { a })"
        assertViolated("x CHOICE { a INTEGER, b INTEGER } $choice ::= b: 1", "b: 1", choice)
        assertValid("$type $full ::= { a 1, b 1 }")
    }

    /**
     * Use case: unknown, repeated and misordered component names inside `WITH COMPONENTS`.
     * Expected: exactly one error on the offending name.
     */
    fun testComponentConstraintNames() {
        val sequence = "SEQUENCE { a INTEGER, b INTEGER OPTIONAL }"
        val unknown = marked("z", "annotator.constraint.component.unknown", "z")
        checkErrors(component("$sequence (WITH COMPONENTS { ..., $unknown })"))
        val duplicate = marked("a", "annotator.constraint.component.duplicate")
        checkErrors(component("$sequence (WITH COMPONENTS { ..., a, $duplicate })"))
        val order = marked("a", "annotator.constraint.component.order")
        checkErrors(component("$sequence (WITH COMPONENTS { ..., b, $order })"))
        // Only a SEQUENCE has an order.
        checkErrors(component("SET { a INTEGER, b INTEGER } (WITH COMPONENTS { ..., b, a })"))
        checkErrors(component("CHOICE { a INTEGER, b INTEGER } (WITH COMPONENTS { b, a })"))
    }

    /**
     * Use case: presence constraints that are not allowed (X.680 clause 51.8.10).
     * Expected: exactly one error on the presence keyword.
     */
    fun testPresenceConstraintDeclarations() {
        val sequence = "SEQUENCE { a INTEGER, b INTEGER OPTIONAL, c INTEGER DEFAULT 1 }"
        val notOptional = "annotator.constraint.presence.not-optional"
        for (presence in listOf("PRESENT", "ABSENT", "OPTIONAL")) {
            checkErrors(component("$sequence (WITH COMPONENTS { ..., a ${marked(presence, notOptional)} })"))
            checkErrors(component("$sequence (WITH COMPONENTS { ..., c ${marked(presence, notOptional)} })"))
            checkErrors(component("$sequence (WITH COMPONENTS { ..., b $presence })"))
        }
        val choice = "CHOICE { a INTEGER, b INTEGER }"
        val optional = marked("OPTIONAL", "annotator.constraint.presence.optional-in-choice")
        checkErrors(component("$choice (WITH COMPONENTS { a $optional })"))
        val second = marked("PRESENT", "annotator.constraint.presence.second-present")
        checkErrors(component("$choice (WITH COMPONENTS { a PRESENT, b $second })"))
        checkErrors(component("$choice (WITH COMPONENTS { a ABSENT, b ABSENT })"))
    }

    /**
     * Use case: `SETTINGS` with unknown, repeated or prohibited properties.
     * Expected: the offending part is named.
     */
    fun testSettings() {
        for ((settings, part) in listOf(
            "Basic=Nothing" to "Basic=Nothing",
            "Basic=Date Basic=Time" to "Basic=Time",
            "Basic=Date Midnight=End" to "Midnight=End",
        )) {
            assertError(
                "x TIME (SETTINGS \"$settings\") ::= \"1\"",
                "SETTINGS \"$settings\"",
                "annotator.constraint.settings.invalid",
                part,
            )
        }
    }
}
