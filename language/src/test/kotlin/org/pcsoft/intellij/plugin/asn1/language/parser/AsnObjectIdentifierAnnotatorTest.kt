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
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests for [AsnObjectIdentifierAnnotator]: the parts of an object identifier that break the rules of ITU-T X.660 and
 * X.680 clause 32 are marked as error at the name or the number that is wrong, in the module header and in the value
 * of an `OBJECT IDENTIFIER`.
 */
class AsnObjectIdentifierAnnotatorTest : BasePlatformTestCase() {
    /** The marked text and the message of every error of [text]. */
    private fun errors(text: String): List<Pair<String, String?>> {
        myFixture.configureByText(AsnFileType, text)
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.ERROR }
            .sortedBy { it.startOffset }
            .map { text.substring(it.startOffset, it.endOffset) to it.description }
    }

    private fun header(oid: String) = errors("M $oid DEFINITIONS ::= BEGIN END")

    private fun value(oid: String, declaration: String = "") =
        errors("M DEFINITIONS ::= BEGIN $declaration o OBJECT IDENTIFIER ::= $oid END")

    /**
     * Use case: well-formed object identifiers in the module header, in every form of an arc.
     * Expected: nothing is marked.
     */
    fun testValidHeaderIsNotMarked() {
        assertEmpty(header("{ iso(1) identified-organization(3) dod(6) }"))
        assertEmpty(header("{ 1 3 6 }"))
        assertEmpty(header("{ iso identified-organization 6 }"))
        assertEmpty(header("{ itu-t(0) 5 }"))
        assertEmpty(header("{ joint-iso-itu-t(2) 100 }"))
        assertEmpty(header("{ iso(1) 39 }"))
    }

    /**
     * Use case: a first arc that is not `itu-t(0)`, `iso(1)` or `joint-iso-itu-t(2)`, as unknown name with number
     * (`itu(0)`), as number out of range and as name without number.
     * Expected: the error stands at the name of the first arc if the name is wrong, otherwise at its number.
     */
    fun testWrongRootArc() {
        val root = AsnBundle.message("oid.error.root")
        assertEquals(listOf("itu" to root), header("{ itu(0) 5 }"))
        assertEquals(listOf("3" to root), header("{ 3 1 }"))
        assertEquals(listOf("foo" to AsnBundle.message("oid.error.number-required", "foo")), header("{ foo 1 }"))
    }

    /**
     * Use case: the second arc below `itu-t(0)` and `iso(1)` is larger than 39; below `joint-iso-itu-t(2)` it is not
     * limited.
     * Expected: the number of the second arc is marked, exactly below the first two roots.
     */
    fun testSecondArcOutOfRange() {
        val second = AsnBundle.message("oid.error.second")
        assertEquals(listOf("40" to second), header("{ iso(1) 40 }"))
        assertEquals(listOf("40" to second), header("{ 0 40 }"))
        assertEmpty(header("{ 2 40 }"))
    }

    /**
     * Use case: a known name with the wrong number and a known number with a wrong name.
     * Expected: the number that contradicts the registry is marked, with the number it should have.
     */
    fun testNameAndNumberContradict() {
        assertEquals(
            listOf("2" to AsnBundle.message("oid.error.conflict", "iso", 1)),
            header("{ iso(2) }"),
        )
        assertEquals(
            listOf("3" to AsnBundle.message("oid.error.conflict", "member-body", 2)),
            header("{ iso(1) member-body(3) }"),
        )
    }

    /**
     * Use case: the object identifier value of a value assignment of type `OBJECT IDENTIFIER`.
     * Expected: the same errors as in the module header, marked at the wrong number.
     */
    fun testObjectIdentifierValue() {
        assertEmpty(value("{ iso(1) member-body(2) 840 }"))
        assertEquals(listOf("40" to AsnBundle.message("oid.error.second")), value("{ iso(1) 40 }"))
        assertEquals(listOf("itu" to AsnBundle.message("oid.error.root")), value("{ itu(0) 5 }"))
    }

    /**
     * Use case: a value of type `RELATIVE-OID` starts anywhere, so neither the first nor the second arc is checked.
     * Expected: nothing is marked.
     */
    fun testRelativeOidIsNotChecked() {
        assertEmpty(errors("M DEFINITIONS ::= BEGIN r RELATIVE-OID ::= { 40 99 } END"))
    }

    /**
     * Use case: an arc of an object identifier value refers to a value assignment of the module, as first arc and as
     * number.
     * Expected: the arc cannot be resolved, so it and everything behind it stay unchecked; the arcs in front are still
     * checked.
     */
    fun testValueAssignmentArcStopsTheCheck() {
        assertEmpty(value("{ base 99 }", "base OBJECT IDENTIFIER ::= { 1 3 }"))
        assertEmpty(value("{ 1 n }", "n INTEGER ::= 99"))
        assertEmpty(value("{ iso(n) 99 }", "n INTEGER ::= 1"))
        assertEquals(listOf("3" to AsnBundle.message("oid.error.root")), value("{ 3 n }", "n INTEGER ::= 99"))
    }

    /** The marked text of every weak warning about an arc that the registry does not know in [text]. */
    private fun unknownArcs(text: String): List<String> {
        myFixture.configureByText(AsnFileType, text)
        val prefix = AsnBundle.message("annotator.oid.arc-unknown", "\u0000").substringBefore('\u0000')
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WEAK_WARNING && it.description?.startsWith(prefix) == true }
            .sortedBy { it.startOffset }
            .map { text.substring(it.startOffset, it.endOffset) }
    }

    /**
     * Use case: an arc that follows the rules, but that the registry does not know at its position although it knows
     * other arcs there (`{ 1 30 }`, `{ iso(1) foo(5) }`), in the module header and in a value.
     * Expected: the whole arc is marked as weak warning (possible inaccuracy), not as error. An arc below an unknown
     * arc is not marked again, and known arcs, in every form, are not marked.
     */
    fun testUnknownArcIsWeakWarning() {
        assertEquals(listOf("30"), unknownArcs("M { 1 30 } DEFINITIONS ::= BEGIN END"))
        assertEquals(listOf("foo(5)"), unknownArcs("M { iso(1) foo(5) } DEFINITIONS ::= BEGIN END"))
        assertEquals(listOf("30"), unknownArcs("M { 1 30 99 } DEFINITIONS ::= BEGIN END"))
        assertEquals(listOf("30"), unknownArcs("M DEFINITIONS ::= BEGIN o OBJECT IDENTIFIER ::= { 1 30 } END"))
        assertEmpty(unknownArcs("M { iso(1) identified-organization(3) dod(6) } DEFINITIONS ::= BEGIN END"))
        assertEmpty(unknownArcs("M { 1 3 6 } DEFINITIONS ::= BEGIN END"))
        assertEmpty(unknownArcs("M { iso member-body 840 } DEFINITIONS ::= BEGIN END"))
        assertEmpty(errors("M { 1 30 } DEFINITIONS ::= BEGIN END"))
    }

    /**
     * Use case: an arc with an error ({ iso(1) 40 }) that the registry does not know either.
     * Expected: only the error is shown, no additional weak warning.
     */
    fun testErrorSuppressesUnknownArcWarning() {
        assertEmpty(unknownArcs("M { iso(1) 40 } DEFINITIONS ::= BEGIN END"))
    }

    /**
     * Use case: a number with a leading zero in an object identifier.
     * Expected: it is reported once, by the general check of numbers, not a second time by the object identifier.
     */
    fun testLeadingZeroIsReportedOnce() {
        assertEquals(listOf("03" to AsnBundle.message("annotator.number.leading-zero")), header("{ 1 03 }"))
    }

    /**
     * Use case: an object identifier that is not complete while the user is typing, every prefix of a complete one and
     * the text behind an open brace.
     * Expected: no exception, and no object identifier error for an incomplete object identifier.
     */
    fun testIncompleteObjectIdentifier() {
        val complete = "M { iso(1) member-body(2) 840 } DEFINITIONS ::= BEGIN o OBJECT IDENTIFIER ::= { iso(1) 3 6 } END"
        for (length in 0..complete.length) {
            val prefix = complete.substring(0, length)
            myFixture.configureByText(AsnFileType, prefix)
            myFixture.doHighlighting()
        }
        val oidErrors = listOf(
            AsnBundle.message("oid.error.root"), AsnBundle.message("oid.error.second"),
            AsnBundle.message("oid.error.number"), AsnBundle.message("oid.error.name"),
        )
        for (text in listOf("M { itu(", "M { iso(1) 40", "M DEFINITIONS ::= BEGIN o OBJECT IDENTIFIER ::= { itu(0) 40")) {
            assertEmpty(errors(text).filter { it.second in oidErrors })
        }
    }
}
