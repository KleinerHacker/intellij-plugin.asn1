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

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests for [AsnObjectSetAnnotator] and the colors of sets: the rules of X.681 clause 12 the grammar does not check
 * (the class exists, every element names an object or a set of the class, no cycle, the operators have their operands,
 * `ALL` is followed by `EXCEPT`, the extension marker stands once, at the top level and between commas, a group is
 * closed), the name space shared with the types, and the highlighting of the set name.
 */
class AsnObjectSetAnnotatorTest : BasePlatformTestCase() {
    private val full = "OP ::= CLASS { &code INTEGER UNIQUE } WITH SYNTAX { CODE &code } " +
        "OTHER ::= CLASS { &id INTEGER } " +
        "one OP ::= { CODE 1 } two OP ::= { CODE 2 } foreign OTHER ::= { &id 5 } plain INTEGER ::= 5"

    private fun highlight(body: String): List<HighlightInfo> {
        myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN $full $body END")
        return myFixture.doHighlighting()
    }

    private fun errors(body: String): List<String> =
        highlight(body).filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }

    private fun message(key: String, vararg args: Any) = AsnBundle.message(key, *args)

    /**
     * Use case: correct sets with every operator, the extension marker, a group, another set and an inline object.
     * Expected: not a single error.
     */
    fun testCorrectSets() {
        val body = "A OP ::= { one | two } B OP ::= { A ^ one } C OP ::= { A EXCEPT one } D OP ::= { ALL EXCEPT one } " +
            "E OP ::= { one, ... } F OP ::= { one, ..., two } G OP ::= { ... } H OP ::= { (one | two) UNION B } " +
            "I OP ::= { { CODE 9 } INTERSECTION C } J OP ::= { one INTERSECTION two EXCEPT A }"

        assertEquals(emptyList<String>(), errors(body))
    }

    /**
     * Use case: an element that nothing declares, one that is no object (a value assignment) and one of another class.
     * Expected: each is reported with its own message, the unknown names with the color of an unresolved reference.
     */
    fun testElements() {
        assertTrue(errors("S OP ::= { missing }").contains(message("annotator.object-set.element-unknown", "missing")))
        assertTrue(errors("S OP ::= { plain }").contains(message("annotator.object-set.element-unknown", "plain")))
        assertTrue(errors("S OP ::= { foreign }").contains(message("annotator.object-set.element-class", "foreign", "OTHER", "OP")))
        assertEquals(emptyList<String>(), errors("A OP ::= { one } S OP ::= { A | two }"))
    }

    /**
     * Use case: a set that contains itself, directly and through another set.
     * Expected: both are reported on the element that leads back.
     */
    fun testCycles() {
        assertTrue(errors("S OP ::= { S | one }").contains(message("annotator.object-set.element-cycle", "S")))
        val found = errors("A OP ::= { B } B OP ::= { A }")

        assertTrue(found.contains(message("annotator.object-set.element-cycle", "A")))
        assertTrue(found.contains(message("annotator.object-set.element-cycle", "B")))
    }

    /**
     * Use case: operators without operand, two operands without an operator, an `ALL` without `EXCEPT`, an empty body.
     * Expected: each is reported with its own message.
     */
    fun testOperators() {
        assertTrue(errors("S OP ::= { | one }").contains(message("annotator.object-set.operand-missing", "|")))
        assertTrue(errors("S OP ::= { one | }").contains(message("annotator.object-set.operand-missing", "|")))
        assertEquals(1, errors("S OP ::= { one EXCEPT }").count { it == message("annotator.object-set.operand-missing", "EXCEPT") })
        assertTrue(errors("S OP ::= { one | | two }").contains(message("annotator.object-set.operand-missing", "|")))
        assertTrue(errors("S OP ::= { one two }").contains(message("annotator.object-set.operator-missing")))
        assertTrue(errors("S OP ::= { ALL one }").contains(message("annotator.object-set.all-except")))
        assertTrue(errors("S OP ::= { }").contains(message("annotator.object-set.empty")))
    }

    /**
     * Use case: the extension marker twice, without commas, with a superfluous comma, inside a group, and a group that is
     * not closed.
     * Expected: each is reported with its own message, a correct use of the marker is not.
     */
    fun testExtensionAndGroups() {
        assertTrue(errors("S OP ::= { one, ..., ... }").contains(message("annotator.object-set.extension-twice")))
        assertTrue(errors("S OP ::= { one ... }").contains(message("annotator.object-set.extension-separator")))
        assertTrue(errors("S OP ::= { one, two }").contains(message("annotator.object-set.comma-unexpected")))
        assertTrue(errors("S OP ::= { (one, ...) }").contains(message("annotator.object-set.extension-misplaced")))
        assertTrue(errors("S OP ::= { (one }").contains(message("annotator.object-set.group-unclosed")))
        assertTrue(errors("S OP ::= { one 5 }").contains(message("annotator.object-set.item-unexpected")))
        assertEquals(emptyList<String>(), errors("S OP ::= { one, ..., two }"))
    }

    /**
     * Use case: a set of a class that another module declares, and two sets with the same name.
     * Expected: the unknown class and the duplicate name are reported.
     */
    fun testUnknownClassAndDuplicateName() {
        myFixture.configureByText(
            AsnFileType,
            "A DEFINITIONS ::= BEGIN OP ::= CLASS { &code INTEGER } END B DEFINITIONS ::= BEGIN S OP ::= { } END",
        )
        val found = myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }

        assertTrue(found.contains(message("annotator.object-set.class-unknown", "OP")))
        assertTrue(errors("S OP ::= { one } S OP ::= { two }").contains(message("annotator.type-assignment.name.duplicate")))
    }

    /**
     * Use case: a set that nothing refers to, and a set that is an element of another one.
     * Expected: only the first is shown as unused, as weak warning.
     */
    fun testUnusedSet() {
        val unused = message("annotator.object-set.unused", "A")
        val lonely = highlight("A OP ::= { one }")
        val used = highlight("A OP ::= { one } B OP ::= { A }")

        assertTrue(lonely.any { it.severity == HighlightSeverity.WEAK_WARNING && it.description == unused })
        assertFalse(used.any { it.description == unused })
    }

    /**
     * Use case: the colors of a set: its name, its class and its elements.
     * Expected: the name and a reference to the set have the key of sets, the class that of classes, an element that is
     * an object the key of objects.
     */
    fun testColors() {
        val text = "M DEFINITIONS ::= BEGIN $full A OP ::= { one } B OP ::= { A | two } END"
        myFixture.configureByText(AsnFileType, text)
        val colors = myFixture.doHighlighting().filter { it.forcedTextAttributesKey != null }
            .map { text.substring(it.startOffset, it.endOffset) to it.forcedTextAttributesKey.externalName }

        assertEquals(2, colors.count { it == ("A" to "ASN1_OBJECT_SET_NAME") })
        assertTrue(colors.toString(), ("B" to "ASN1_OBJECT_SET_NAME") in colors)
        assertTrue(colors.toString(), colors.count { it == ("two" to "ASN1_OBJECT_NAME") } >= 1)
        assertTrue(colors.toString(), colors.any { it.first == "OP" && it.second == "ASN1_CLASS_NAME" })
    }

    /**
     * Use case: the color key of a set and its default look in the bundled schemes of the light and the dark theme.
     * Expected: it is its own key `ASN1_OBJECT_SET_NAME` that falls back to the key of objects, and both bundled files
     * make it bold italic (`FONT_TYPE` 3).
     */
    fun testSetKeyIsBoldItalic() {
        assertEquals("ASN1_OBJECT_SET_NAME", AsnSyntaxHighlighter.OBJECT_SET_NAME.externalName)
        assertSame(AsnSyntaxHighlighter.OBJECT_NAME, AsnSyntaxHighlighter.OBJECT_SET_NAME.fallbackAttributeKey)
        for (scheme in listOf("/colorSchemes/ASN1.xml", "/colorSchemes/ASN1Darcula.xml")) {
            val xml = checkNotNull(javaClass.getResource(scheme)).readText()
            val entry = xml.substringAfter("ASN1_OBJECT_SET_NAME").substringBefore("</option>\n</attributes>")

            assertTrue(scheme, entry.contains("FONT_TYPE") && entry.contains("value=\"3\""))
        }
    }
}
