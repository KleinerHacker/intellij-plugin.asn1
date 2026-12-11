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
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for `SEQUENCE OF`/`SET OF`: the element type, the value lists, their checks and incomplete input.
 */
class AsnCollectionTypeTest : BasePlatformTestCase() {
    // AUTOMATIC TAGS: components of the same type do not clash in their tags (X.680 (07/2002) 24.5.1, 26.3, 28.3).
    private fun module(body: String) = "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN $body END"

    private fun parse(body: String): PsiFile = myFixture.configureByText(AsnFileType, module(body))

    private fun elements(root: PsiElement, type: IElementType): List<PsiElement> =
        PsiTreeUtil.collectElements(root) { it.node?.elementType == type }.toList()

    private fun errors(body: String): List<String> {
        parse(body)
        return myFixture.doHighlighting()
            .filter { it.severity >= HighlightSeverity.ERROR }
            .map { it.description.orEmpty() }
    }

    private fun assertNoErrors(body: String) = assertEquals(body, emptyList<String>(), errors(body))

    /**
     * Use case: collections of simple, structured, enumerated, bit string and collection element types.
     * Expected: no error, and every braced value of a collection is a value list.
     */
    fun testElementTypes() {
        assertNoErrors("x SEQUENCE OF INTEGER ::= { 1, -2 }")
        assertNoErrors("x SET OF UTF8String ::= { \"a\" }")
        assertNoErrors("x SEQUENCE OF NULL ::= { NULL, NULL }")
        assertNoErrors("x SEQUENCE OF OCTET STRING ::= { 'FF'H }")
        assertNoErrors("x SEQUENCE OF SEQUENCE { n INTEGER } ::= { { n 1 }, { n 2 } }")
        assertNoErrors("x SET OF CHOICE { a INTEGER, b BOOLEAN } ::= { a: 1, b: TRUE }")
        assertNoErrors("x SEQUENCE OF ENUMERATED { off, on } ::= { off, on, off }")
        assertNoErrors("x SET OF BIT STRING { r(0), w(1) } ::= { { r, w }, { }, '1'B }")
        assertNoErrors("x SEQUENCE OF SEQUENCE OF SET OF INTEGER ::= { { { 1 }, { } }, { } }")
        assertNoErrors("x SEQUENCE OF OBJECT IDENTIFIER ::= { { 1 2 }, { iso standard } }")
        assertNoErrors("x SEQUENCE OF INTEGER ::= { }")
    }

    /**
     * Use case: braces that look like named bits or an object identifier value, in a collection and outside of one.
     * Expected: the declared type decides.
     */
    fun testDeclaredTypeDecidesTheMeaningOfBraces() {
        val list = parse("low INTEGER ::= 1 x SEQUENCE OF INTEGER ::= { low, low } y SET OF INTEGER ::= { 80 }")
        assertEquals(2, elements(list, AsnTypes.VALUE_LIST).size)
        assertEquals(0, elements(list, AsnTypes.NAMED_BIT_VALUE_LIST).size)
        assertEquals(0, elements(list, AsnTypes.OBJECT_IDENTIFIER_VALUE).size)

        val others = parse("x BIT STRING { a(0) } ::= { a } y OBJECT IDENTIFIER ::= { 80 }")
        assertEquals(0, elements(others, AsnTypes.VALUE_LIST).size)
        assertEquals(1, elements(others, AsnTypes.NAMED_BIT_VALUE_LIST).size)
        assertEquals(1, elements(others, AsnTypes.OBJECT_IDENTIFIER_VALUE).size)
    }

    /**
     * Use case: collections as a component type with `OPTIONAL`/`DEFAULT` and as a nested value.
     * Expected: `OPTIONAL`/`DEFAULT` belong to the component, also behind a named element type.
     */
    fun testCollectionAsComponentType() {
        val body = "x SEQUENCE { a SEQUENCE OF INTEGER OPTIONAL, b SET OF port INTEGER DEFAULT { port 1 }, " +
                "c SEQUENCE OF n INTEGER OPTIONAL } ::= { a { 1, 2 }, c { n 3 } }"
        assertNoErrors(body)
        val file = parse(body)
        assertEquals(3, elements(file, AsnTypes.COMPONENT_OPTIONALITY).size)
        assertTrue(elements(file, AsnTypes.COMPONENT_OPTIONALITY).all { it.parent.node.elementType == AsnTypes.COMPONENT_TYPE })
    }

    /**
     * Use case: element values that do not match the element type, at any depth.
     * Expected: a type mismatch, or the missing mandatory component of a structured element.
     */
    fun testElementValuesAreChecked() {
        val mismatch = AsnBundle.message("annotator.value.type-mismatch")
        assertEquals(listOf(mismatch), errors("x SEQUENCE OF INTEGER ::= { 1, \"two\" }"))
        assertEquals(listOf(mismatch), errors("x SEQUENCE OF SEQUENCE OF BOOLEAN ::= { { TRUE, 1 } }"))
        assertEquals(listOf(mismatch), errors("x SEQUENCE OF INTEGER ::= 5"))
        assertEquals(listOf(mismatch), errors("x SET OF port INTEGER ::= { port TRUE }"))
        assertEquals(
            listOf(AsnBundle.message("annotator.named-value-list.missing-mandatory", "b")),
            errors("x SEQUENCE OF SEQUENCE { a INTEGER, b INTEGER } ::= { { a 1 } }"),
        )
    }

    /**
     * Use case: a name in front of an element whose type has no name, and a wrong element name.
     * Expected: the former is an error, the latter an unresolved reference without error.
     */
    fun testElementNames() {
        assertEquals(
            listOf(AsnBundle.message("annotator.value-list.element-unnamed")),
            errors("x SEQUENCE OF INTEGER ::= { port 1 }"),
        )
        assertNoErrors("x SET OF port INTEGER ::= { prot 1 }")
        assertNull(myFixture.file.findReferenceAt(myFixture.file.text.indexOf("prot"))?.resolve())
        // The name may be left out
        assertNoErrors("x SET OF port INTEGER ::= { 1, 2 }")
    }

    /**
     * Use case: navigation from and rename of an element name.
     * Expected: the name in the value resolves to the element declaration and is renamed with it.
     */
    fun testElementNameReference() {
        myFixture.configureByText("test.asn", module("x SET OF port INTEGER ::= { po<caret>rt 80, port 443 }"))

        val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()
        assertEquals(AsnTypes.NAMED_TYPE, target?.node?.elementType)

        myFixture.renameElementAtCaret("number")
        myFixture.checkResult(module("x SET OF number INTEGER ::= { number 80, number 443 }"))
    }

    /**
     * Use case: a value of a collection type is referenced by name.
     * Expected: accepted for a compatible element type, an error otherwise.
     */
    fun testReferenceToCollectionValue() {
        val wrongKind = AsnBundle.message("annotator.value-reference.wrong-kind")
        assertNoErrors("a SEQUENCE OF IA5String ::= { } x SEQUENCE OF UTF8String ::= a")
        assertEquals(listOf(wrongKind), errors("a SEQUENCE OF INTEGER ::= { } x SEQUENCE OF BOOLEAN ::= a"))
        assertEquals(listOf(wrongKind), errors("a SET OF INTEGER ::= { } x SEQUENCE OF INTEGER ::= a"))
    }

    /**
     * Use case: a missing `,` between elements of every kind, a superfluous one and a trailing one.
     * Expected: one local error each, the following assignment stays intact.
     */
    fun testSeparators() {
        val missing = AsnBundle.message("parser.list.separator-missing")
        val extra = AsnBundle.message("parser.list.separator-extra")
        val next = " next INTEGER ::= 1"
        assertEquals(listOf(missing), errors("x SEQUENCE OF INTEGER ::= { 1 2 }$next"))
        assertEquals(listOf(missing), errors("x SEQUENCE OF UTF8String ::= { \"a\" \"b\" }$next"))
        assertEquals(listOf(missing), errors("x SEQUENCE OF SEQUENCE { n INTEGER } ::= { { n 1 } { n 2 } }$next"))
        assertEquals(listOf(missing), errors("x SEQUENCE OF SEQUENCE OF INTEGER ::= { { 1 } { 2 } }$next"))
        assertEquals(listOf(missing), errors("x SET OF port SEQUENCE OF INTEGER ::= { port { 1 } port { 2 } }$next"))
        assertEquals(listOf(extra), errors("x SEQUENCE OF INTEGER ::= { 1,, 2 }$next"))
        assertEquals(listOf(extra), errors("x SEQUENCE OF INTEGER ::= { 1, 2, }$next"))
    }

    /**
     * Use case: the element type is missing, in a value assignment and inside a component list.
     * Expected: an error right there, everything behind it is still parsed.
     */
    fun testMissingElementType() {
        val assignment = parse("x SEQUENCE OF ::= { } y INTEGER ::= 1")
        assertEquals(2, elements(assignment, AsnTypes.VALUE_ASSIGNMENT).size)
        assertEquals(1, PsiTreeUtil.findChildrenOfType(assignment, PsiErrorElement::class.java).size)

        val component = parse("x SEQUENCE { a SET OF, b INTEGER } ::= { b 1 }")
        assertEquals(2, elements(component, AsnTypes.COMPONENT_TYPE).size)
        assertEquals(1, PsiTreeUtil.findChildrenOfType(component, PsiErrorElement::class.java).size)
    }

    /**
     * Use case: the user types such declarations character by character, or only a part of them.
     * Expected: no exception and the tree always covers the whole text.
     */
    fun testIncompleteInput() {
        val text = module(
            "x SEQUENCE OF SEQUENCE { a SET OF port INTEGER DEFAULT { port 1 } } ::= { { a { port 2 } }, { } } /* c",
        )
        for (length in 0..text.length) {
            val prefix = text.substring(0, length)
            assertEquals(prefix, myFixture.configureByText(AsnFileType, prefix).text)
            myFixture.doHighlighting()
        }
        for (broken in listOf("OF", "x OF INTEGER ::= 1", "x SEQUENCE OF OF", "x SET OF a", "{ 1, 2 }", "x SET OF INTEGER ::= {")) {
            assertEquals(module(broken), parse(broken).text)
            myFixture.doHighlighting()
        }
    }

    /**
     * Use case: `OF` is highlighted and a longer word starting with it stays a type reference.
     * Expected: `OF` has its own keyword token.
     */
    fun testOfToken() {
        val file = parse("x SEQUENCE OF OFFSET ::= { }")
        val of = elements(file, AsnTypes.OF_KEYWORD)

        assertEquals(1, of.size)
        assertEquals(
            listOf(AsnSyntaxHighlighter.KEYWORD),
            AsnSyntaxHighlighter().getTokenHighlights(AsnTypes.OF_KEYWORD).toList(),
        )
    }
}
