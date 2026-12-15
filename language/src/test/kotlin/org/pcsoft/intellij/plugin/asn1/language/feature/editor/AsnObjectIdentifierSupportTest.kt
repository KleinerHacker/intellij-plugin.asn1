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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import junit.framework.TestCase
import org.pcsoft.intellij.plugin.asn1.language.types.AsnOidNode
import org.pcsoft.intellij.plugin.asn1.language.types.AsnOidRegistry

/**
 * Tests for [AsnObjectIdentifierSupport]: parsing, suggestions, open arcs, the result text and the X.660 checks.
 */
class AsnObjectIdentifierSupportTest : TestCase() {
    private val registry = AsnOidRegistry(
        listOf(
            AsnOidNode("itu-t", 0),
            AsnOidNode(
                "iso", 1, children = listOf(
                    AsnOidNode(
                        "identified-organization", 3, children = listOf(
                            AsnOidNode("dod", 6, children = listOf(AsnOidNode("internet", 1))),
                        ),
                    ),
                ),
            ),
            AsnOidNode("joint-iso-itu-t", 2),
        ),
    )

    private fun arcs(text: String) = AsnObjectIdentifierSupport.parse(text)

    private fun errors(text: String) = AsnObjectIdentifierSupport.errors(registry, arcs(text))

    /**
     * Use case: an object identifier text is read into arcs and written back.
     * Expected: name and number, name only and number only are kept; braces are tolerated; open arcs end the text.
     */
    fun testParseAndFormat() {
        val arcs = arcs("{ iso(1) identified-organization 6 }")
        assertEquals(listOf(AsnOidArc("iso", "1"), AsnOidArc("identified-organization", ""), AsnOidArc("", "6")), arcs)
        assertEquals("iso(1) identified-organization 6", AsnObjectIdentifierSupport.format(arcs))
        assertEquals("iso(1)", AsnObjectIdentifierSupport.format(listOf(AsnOidArc("iso", "1"), AsnOidArc(), AsnOidArc("", "6"))))
        assertTrue(arcs("").isEmpty())
    }

    /**
     * Use case: the dialog asks which arcs are known at a position.
     * Expected: the three roots first, then the children of the arc named by name or by number; unknown paths and
     * open arcs give nothing.
     */
    fun testSiblings() {
        assertEquals(listOf("itu-t", "iso", "joint-iso-itu-t"), AsnObjectIdentifierSupport.siblings(registry, emptyList()).map { it.name })
        assertEquals(listOf("identified-organization"), AsnObjectIdentifierSupport.siblings(registry, arcs("iso(1)")).map { it.name })
        assertEquals(listOf("identified-organization"), AsnObjectIdentifierSupport.siblings(registry, arcs("1")).map { it.name })
        assertEquals(listOf("dod"), AsnObjectIdentifierSupport.siblings(registry, arcs("iso identified-organization")).map { it.name })
        assertTrue(AsnObjectIdentifierSupport.siblings(registry, arcs("unknown(7)")).isEmpty())
        assertTrue(AsnObjectIdentifierSupport.siblings(registry, listOf(AsnOidArc())).isEmpty())
    }

    /**
     * Use case: arcs are partly open or given by name only.
     * Expected: the result ends in front of the first open arc, a known name gets its registered number, the open
     * arcs are counted.
     */
    fun testResultWithOpenArcs() {
        val arcs = listOf(AsnOidArc("iso", ""), AsnOidArc("identified-organization", "3"), AsnOidArc(), AsnOidArc("", "9"))
        assertEquals("iso(1) identified-organization(3)", AsnObjectIdentifierSupport.result(registry, arcs))
        assertEquals(2, AsnObjectIdentifierSupport.openCount(arcs))
        assertEquals("", AsnObjectIdentifierSupport.result(registry, listOf(AsnOidArc())))
    }

    /**
     * Use case: valid arcs are typed, also below arcs the registry does not know.
     * Expected: no error.
     */
    fun testValidArcs() {
        assertTrue(errors("iso(1) identified-organization(3) dod(6) internet(1) private(4) 99999").all { it == null })
        assertTrue(errors("2 100 3").all { it == null })
        assertTrue(errors("itu-t(0) 39").all { it == null })
        assertTrue(errors("iso").all { it == null })
    }

    /**
     * Use case: wrong form of name or number.
     * Expected: an upper case name, a double hyphen, a negative or leading-zero number and a too large number are
     * reported at their arc.
     */
    fun testFormErrors() {
        assertNotNull(errors("Iso(1)")[0])
        assertNotNull(errors("iso(1) a--b(2)")[1])
        assertNotNull(errors("iso(1) 03")[1])
        assertNotNull(errors("iso(1) -4")[1])
        assertNotNull(errors("iso(1) 99999999999999999999")[1])
    }

    /**
     * Use case: the first arc breaks the rules of X.660.
     * Expected: only itu-t(0), iso(1) and joint-iso-itu-t(2) are accepted; a root arc with other name is rejected.
     */
    fun testRootArc() {
        assertNotNull(errors("3")[0])
        assertNotNull(errors("foo(1)")[0])
        assertNotNull(errors("iso(2)")[0])
        assertNull(errors("joint-iso-itu-t(2)")[0])
    }

    /**
     * Use case: the second arc below itu-t or iso is larger than 39, or a name is typed with the wrong number.
     * Expected: the arc is rejected; below joint-iso-itu-t(2) every number is accepted; a name with the number of
     * another arc is rejected, an unknown name without number needs a number.
     */
    fun testSecondArcAndConflicts() {
        assertNotNull(errors("iso(1) 40")[1])
        assertNotNull(errors("0 40")[1])
        assertNull(errors("2 40")[1])
        assertNotNull(errors("iso(1) identified-organization(4)")[1])
        assertNotNull(errors("iso(1) madeup")[1])
    }

    /**
     * Use case: an arc is typed behind an open arc.
     * Expected: the arc behind the gap is rejected, the open arc itself is no error.
     */
    fun testGap() {
        val errors = AsnObjectIdentifierSupport.errors(registry, listOf(AsnOidArc("iso", "1"), AsnOidArc(), AsnOidArc("", "5")))
        assertNull(errors[0])
        assertNull(errors[1])
        assertNotNull(errors[2])
    }

    /**
     * Use case: arcs with different mistakes are checked for the input (name or number) the error belongs to, so a
     * dialog can show the error directly at that box.
     * Expected: a wrong name is reported at the name, a wrong or missing number and a second arc out of range at
     * the number, an unknown name with a number at the name, an arc behind a gap at the input that is filled; the
     * messages are the same as the ones of [AsnObjectIdentifierSupport.errors].
     */
    fun testFieldOfError() {
        fun field(text: String, index: Int) = AsnObjectIdentifierSupport.fieldErrors(registry, arcs(text))[index]?.field

        assertEquals(AsnOidArcField.NAME, field("iso(1) Bad", 1))
        assertEquals(AsnOidArcField.NUMBER, field("iso(1) madeup", 1))
        assertEquals(AsnOidArcField.NUMBER, field("iso(1) 40", 1))
        assertEquals(AsnOidArcField.NUMBER, field("iso(1) 01", 1))
        assertEquals(AsnOidArcField.NUMBER, field("iso(1) identified-organization(4)", 1))
        assertEquals(AsnOidArcField.NUMBER, field("7", 0))
        assertEquals(AsnOidArcField.NAME, field("madeup(1)", 0))
        assertNull(field("iso(1) identified-organization(3)", 1))

        val gap = listOf(AsnOidArc("iso", "1"), AsnOidArc(), AsnOidArc("", "5"), AsnOidArc("name", ""))
        val errors = AsnObjectIdentifierSupport.fieldErrors(registry, gap)
        assertEquals(AsnOidArcField.NUMBER, errors[2]?.field)
        assertEquals(AsnOidArcField.NAME, errors[3]?.field)
        assertEquals(AsnObjectIdentifierSupport.errors(registry, gap), errors.map { it?.message })
    }
}
