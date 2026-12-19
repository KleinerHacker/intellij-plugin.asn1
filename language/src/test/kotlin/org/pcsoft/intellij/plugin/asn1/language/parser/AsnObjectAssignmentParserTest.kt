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

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests the parsing of information object assignments (X.681 clause 11): the parser is tolerant, it accepts the raw
 * notation, the notation of `WITH SYNTAX` and every mistake in them without an error element; the mistakes are
 * reported by the annotator only (skill `parser`).
 */
class AsnObjectAssignmentParserTest : BasePlatformTestCase() {
    private val classText = "OP ::= CLASS { &code INTEGER UNIQUE, &name UTF8String OPTIONAL, &Arg } " +
        "WITH SYNTAX { CODE &code [NAME &name] ARG &Arg }"

    private fun parse(body: String) = PsiFileFactory.getInstance(project).createFileFromText(
        "Sample.asn", AsnFileType, "M DEFINITIONS ::= BEGIN\n    $classText\n    $body\nEND",
    )

    private fun objects(body: String) = PsiTreeUtil.findChildrenOfType(parse(body), PsiElement::class.java)
        .filter { it.node?.elementType == AsnTypes.OBJECT_ASSIGNMENT }

    private fun errors(body: String) = PsiTreeUtil.findChildrenOfType(parse(body), PsiErrorElement::class.java).toList()

    /**
     * Use case: an object is written in the raw notation.
     * Expected: it is an object assignment of the class `OP` with its settings, no error element, and the layout reads
     * both fields.
     */
    fun testRawNotation() {
        val found = objects("read OP ::= { &code 1, &Arg INTEGER }")

        assertEquals(1, found.size)
        assertEquals(emptyList<PsiErrorElement>(), errors("read OP ::= { &code 1, &Arg INTEGER }"))
        val layout = AsnObjectSupport.layoutOf(found.single())
        assertEquals(AsnObjectSupport.Mode.RAW, layout.mode)
        assertEquals(listOf("code", "Arg"), layout.entries.map { it.name.text })
        assertTrue(layout.entries.all { it.field != null })
    }

    /**
     * Use case: an object is written in the notation of the `WITH SYNTAX` list, with an optional group left out.
     * Expected: no error element; the words of the list start the settings, the type of the type field has two words.
     */
    fun testSyntaxNotation() {
        val body = "read OP ::= { CODE 1 ARG OCTET STRING }"
        val layout = AsnObjectSupport.layoutOf(objects(body).single())

        assertEquals(emptyList<PsiErrorElement>(), errors(body))
        assertEquals(AsnObjectSupport.Mode.SYNTAX, layout.mode)
        assertEquals(listOf("CODE", "ARG"), layout.entries.map { it.name.text })
        assertEquals(listOf("OCTET", "STRING"), layout.entries[1].values.map { it.text })
        assertTrue(layout.strays.isEmpty())
    }

    /**
     * Use case: a type field is given an `objectClassFieldType` (X.681 clause 14, e.g. `OP.&code`) in the notation
     * of the `WITH SYNTAX` list. Without special handling the "." behind the class name would be swallowed and the
     * "&" behind it would start an unrelated field setting of its own, see [testRawNotationWithObjectClassFieldType]
     * for why that does not happen in the raw notation.
     * Expected: no error element; the type is read as the single value of the field, not split into several items or
     * mistaken for a stray.
     */
    fun testSyntaxNotationWithObjectClassFieldType() {
        val body = "read OP ::= { CODE 1 ARG OP.&code }"
        val layout = AsnObjectSupport.layoutOf(objects(body).single())

        assertEquals(emptyList<PsiErrorElement>(), errors(body))
        assertEquals(AsnObjectSupport.Mode.SYNTAX, layout.mode)
        assertEquals(listOf("CODE", "ARG"), layout.entries.map { it.name.text })
        assertEquals(listOf("OP.&code"), layout.entries[1].values.map { it.text })
        assertEquals(AsnTypes.OBJECT_CLASS_FIELD_TYPE, layout.entries[1].values.single().node?.elementType)
        assertTrue(layout.entries.all { it.field != null })
        assertTrue(layout.strays.isEmpty())
    }

    /**
     * Use case: a type field is given an `objectClassFieldType` in the raw notation. The "." and the "&" behind it
     * are read inside the nested `typeNotation` of the setting itself, so the flat loop of the body never even sees
     * them, unlike in the notation of `WITH SYNTAX` ([testSyntaxNotationWithObjectClassFieldType]).
     * Expected: no error element; both fields resolve.
     */
    fun testRawNotationWithObjectClassFieldType() {
        val body = "read OP ::= { &code 1, &Arg OP.&code }"
        val layout = AsnObjectSupport.layoutOf(objects(body).single())

        assertEquals(emptyList<PsiErrorElement>(), errors(body))
        assertEquals(AsnObjectSupport.Mode.RAW, layout.mode)
        assertEquals(listOf("code", "Arg"), layout.entries.map { it.name.text })
        assertTrue(layout.entries.all { it.field != null })
    }

    /**
     * Use case: a word in front of `::= {` that is no class stays a value assignment.
     * Expected: no object assignment.
     */
    fun testUndeclaredClassIsNoObject() {
        assertTrue(objects("read OTHER ::= { 1 2 }").isEmpty())
    }

    /**
     * Use case: objects with every kind of mistake of the content are parsed.
     * Expected: no error element for any of them; the text stays complete.
     */
    fun testMistakesAreNoParserErrors() {
        val bodies = listOf(
            "a OP ::= { }",
            "a OP ::= { &code }",
            "a OP ::= { &Arg }",
            "a OP ::= { &unknown 1 }",
            "a OP ::= { &code 1 &Arg INTEGER }",
            "a OP ::= { &code 1,, &Arg INTEGER, }",
            "a OP ::= { CODE 1 BOGUS ARG INTEGER }",
            "a OP ::= { & }",
            "a OP ::= { 1 2 \"x\" TRUE NULL }",
            "a OP ::= { &code { 1 2 } }",
            "a OP ::= { CODE { x { y } } ARG INTEGER }",
            "a OP ::= { [ ] ( ) : - }",
            "a OP ::= { CODE 1 ARG OP. }",
            "a OP ::= { CODE 1 ARG OP.&unknown }",
        )
        for (body in bodies) {
            assertEquals(body, emptyList<PsiErrorElement>(), errors(body))
            assertTrue(body, parse(body).text.contains(body))
        }
    }

    /**
     * Use case: the file is cut at every character, as while typing an object.
     * Expected: the parser never throws and the tree covers the text.
     */
    fun testEveryPrefixIsCovered() {
        val text = "M DEFINITIONS ::= BEGIN\n    $classText\n    read OP ::= { &code 1, &Arg INTEGER }\n    s OP ::= { CODE 1 ARG INTEGER }\nEND"
        for (end in 0..text.length) {
            val prefix = text.substring(0, end)
            assertEquals(prefix, PsiFileFactory.getInstance(project).createFileFromText("S.asn", AsnFileType, prefix).text)
        }
    }

    /**
     * Use case: an object is not closed and the next assignment follows.
     * Expected: the next assignment is parsed as an assignment of its own, it is not swallowed by the object.
     */
    fun testUnclosedObjectDoesNotSwallowNextAssignment() {
        val found = objects("a OP ::= { CODE 1\n    b OP ::= { CODE 2 ARG INTEGER }")

        assertEquals(2, found.size)
    }
}
