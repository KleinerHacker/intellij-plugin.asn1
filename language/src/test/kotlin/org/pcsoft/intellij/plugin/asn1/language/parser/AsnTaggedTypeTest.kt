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
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Tests for the syntax of tagged types (ITU-T X.680 (07/2002) clause 30.1): every form of a tag, tags in every type
 * position, the type phrase and the value behind a tag, and incomplete input. Every prefix and suffix of tagged text
 * is covered by [AsnParserRobustnessTest].
 */
class AsnTaggedTypeTest : BasePlatformTestCase() {
    private fun module(body: String, header: String = "") = "M DEFINITIONS $header::= BEGIN $body END"

    private fun parse(body: String, header: String = ""): PsiFile =
        myFixture.configureByText(AsnFileType, module(body, header))

    private fun elements(root: PsiElement, type: IElementType): List<PsiElement> =
        PsiTreeUtil.collectElements(root) { it.node?.elementType == type }.toList()

    private fun parserErrors(file: PsiFile): List<String> =
        PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).map { it.errorDescription }

    private fun errors(body: String, header: String = ""): List<String> {
        parse(body, header)
        return myFixture.doHighlighting()
            .filter { it.severity >= HighlightSeverity.ERROR }
            .map { it.description.orEmpty() }
    }

    private fun assertNoErrors(body: String, header: String = "") =
        assertEquals(body, emptyList<String>(), errors(body, header))

    /**
     * Use case: tags of every class, with and without a mode, with a literal and a referenced number.
     * Expected: no parser error, one `tag` element each, the type phrase behind the tag is still recognised.
     */
    fun testEveryFormOfTag() {
        val bodies = listOf(
            "x [0] INTEGER ::= 1",
            "x [APPLICATION 5] IMPLICIT INTEGER ::= 1",
            "x [PRIVATE 1] EXPLICIT INTEGER ::= 1",
            "x [UNIVERSAL 2] INTEGER ::= 1",
            "n INTEGER ::= 3 x [n] INTEGER ::= 1",
            "n INTEGER ::= 3 x [APPLICATION n] IMPLICIT INTEGER ::= 1",
        )
        for (body in bodies) {
            val file = parse(body)
            assertEquals(body, emptyList<String>(), parserErrors(file))
            val typeNotation = elements(file, AsnTypes.TYPE_NOTATION).last()
            assertEquals(body, 1, elements(typeNotation, AsnTypes.TAG).size)
            assertEquals(body, AsnBuiltinType.INTEGER.phrase, AsnBuiltinType.phraseOf(typeNotation))
        }
    }

    /**
     * Use case: several tags in front of one type, the example of X.680 (07/2002) clause 30 with two explicit tags.
     * Expected: both tags are children of the same type notation, in order, and the value `1` is an `INTEGER`.
     */
    fun testNestedTags() {
        val file = parse("x [10] EXPLICIT [11] EXPLICIT INTEGER ::= 1")
        assertEquals(emptyList<String>(), parserErrors(file))
        val typeNotation = elements(file, AsnTypes.TYPE_NOTATION).single()
        assertEquals(listOf("[10] EXPLICIT", "[11] EXPLICIT"), elements(typeNotation, AsnTypes.TAG).map { it.text })
        assertNoErrors("x [10] EXPLICIT [11] EXPLICIT INTEGER ::= 1")
        assertNoErrors("x [10] EXPLICIT [11] EXPLICIT INTEGER ::= 1", "IMPLICIT TAGS ")
        assertNoErrors("x [10] EXPLICIT [11] EXPLICIT INTEGER ::= 1", "AUTOMATIC TAGS ")
    }

    /**
     * Use case: tags in front of the components of structures, the element type of collections, behind a constraint
     * and in front of structured types with values.
     * Expected: no error at all, the values are checked against the type behind the tags.
     */
    fun testTagsInEveryTypePosition() {
        assertNoErrors("x SEQUENCE { a [0] INTEGER, b [1] IMPLICIT BOOLEAN OPTIONAL } ::= { a 1, b TRUE }")
        assertNoErrors("x SET { a [0] INTEGER, b [1] UTF8String } ::= { a 1, b \"t\" }")
        assertNoErrors("x CHOICE { a [0] INTEGER, b [1] BOOLEAN } ::= b: TRUE")
        assertNoErrors("x SEQUENCE OF [0] INTEGER ::= { 1, 2 }")
        assertNoErrors("x SET OF item [APPLICATION 2] INTEGER ::= { item 1, item 2 }")
        assertNoErrors("x [0] INTEGER (0..9) ::= 4")
        assertNoErrors("x [0] SEQUENCE { a INTEGER } ::= { a 1 }")
        assertNoErrors("x [1] SEQUENCE OF [2] SEQUENCE { a [3] INTEGER } ::= { { a 1 } }")
        assertNoErrors("x [0] ENUMERATED { on, off } ::= on")
        assertNoErrors("x [0] BIT STRING { r(0) } ::= { r }")
        assertNoErrors("x SEQUENCE { a [0] INTEGER DEFAULT 5 } ::= { }")
    }

    /**
     * Use case: a value that does not match the type behind the tag.
     * Expected: the mismatch is reported exactly as without a tag.
     */
    fun testValueIsCheckedAgainstTaggedType() {
        assertTrue(errors("x [0] INTEGER ::= TRUE").isNotEmpty())
        assertTrue(errors("x [0] BOOLEAN ::= 5").isNotEmpty())
    }

    /**
     * Use case: a tag is typed but the type behind it is still missing.
     * Expected: the tag stays in the tree and the missing type is reported, the next assignment is not swallowed.
     */
    fun testMissingTypeBehindTag() {
        val file = parse("x [0] ::= 1 y INTEGER ::= 2")
        assertFalse(parserErrors(file).isEmpty())
        assertEquals(1, elements(file, AsnTypes.TAG).size)
        assertTrue(elements(file, AsnTypes.VALUE_ASSIGNMENT).any { it.text == "y INTEGER ::= 2" })
    }

    /**
     * Use case: incomplete tags: `[` alone, without `]`, without number and with a class only.
     * Expected: an error is reported and the type behind it is still parsed as such.
     */
    fun testIncompleteTags() {
        for (body in listOf("x [ INTEGER ::= 1", "x [0 INTEGER ::= 1", "x [] INTEGER ::= 1", "x [APPLICATION] INTEGER ::= 1")) {
            val file = parse(body)
            assertFalse(body, parserErrors(file).isEmpty())
            assertEquals(body, 1, elements(file, AsnTypes.TAG).size)
            assertTrue(body, elements(file, AsnTypes.TYPE_NOTATION).any { AsnBuiltinType.phraseOf(it) == "INTEGER" })
        }
    }

    /**
     * Use case: tags in front of the type of a value assignment, a component and a collection element.
     * Expected: the expected type of the value is found behind the tags by the token scanner, so braces are read as
     * the right kind of value (value list, named value list).
     */
    fun testValueKindBehindTags() {
        val file = parse(
            "a [0] SEQUENCE OF INTEGER ::= { 1 } b [0] IMPLICIT SEQUENCE { age INTEGER } ::= { age 42 } " +
                "c SET OF item [1] INTEGER ::= { item 1 }",
        )
        assertEquals(2, elements(file, AsnTypes.VALUE_LIST).size)
        assertEquals(1, elements(file, AsnTypes.NAMED_VALUE_LIST).size)
        assertEquals(0, elements(file, AsnTypes.OBJECT_IDENTIFIER_VALUE).size)
    }
}
