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
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedTypeReference
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests of the three stage tolerance model (skill `parser`) at the names of declarations: the parser accepts a name of
 * a value assignment, a component, an enumeration item and a named bit with ANY first letter, and a reference to a type
 * assignment whose name starts with a lowercase letter, and builds the complete tree with the same token types for
 * every spelling; only the annotator reports the spelling. Every spelling is crossed with every place of a name.
 */
class AsnNameSpellingTest : BasePlatformTestCase() {
    private val wrongNames = listOf("Limit", "L", "Max-Value", "LIMIT")
    private val uppercase get() = AsnBundle.message("annotator.name.uppercase")
    private val lowercaseType get() = AsnBundle.message("annotator.type-assignment.name.lowercase")

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun parse(text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)

    private fun all(file: PsiFile, type: IElementType): List<PsiElement> =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == type }.toList()

    private fun errors(text: String): List<String> {
        myFixture.configureByText(AsnFileType, text)
        return myFixture.doHighlighting().filter { it.severity == HighlightSeverity.ERROR }.mapNotNull { it.description }
    }

    private fun assertComplete(text: String) {
        val file = parse(text)
        assertEquals(text, file.text)
        assertFalse("Parser error in: $text", PsiTreeUtil.hasErrorElements(file))
    }

    private fun nameLeaf(declaration: PsiElement): PsiElement? = (declaration as PsiNameIdentifierOwner).nameIdentifier

    /**
     * Use case: a value assignment whose name starts with an uppercase letter, for every spelling and several types
     * and values, followed by a type assignment and another value assignment.
     * Expected: no parser error, both value assignments and the type assignment are in the tree, the name is an
     * `IDENTIFIER` as any value name, and the annotator reports exactly the spelling of that one name.
     */
    fun testValueAssignmentWithUppercaseName() {
        val values = listOf(
            "INTEGER" to "5", "OCTET STRING" to "'AB'H", "UTF8String" to "\"x\"", "BOOLEAN" to "TRUE",
            "SEQUENCE OF INTEGER" to "{ 1, 2 }", "INTEGER (1..9)" to "5",
        )
        for (name in wrongNames) {
            for ((type, value) in values) {
                val text = module("$name $type ::= $value Next ::= INTEGER v Next ::= 5")
                val message = "'$name $type ::= $value'"
                assertComplete(text)
                val file = parse(text)
                assertEquals(message, 2, all(file, AsnTypes.VALUE_ASSIGNMENT).size)
                assertEquals(message, 1, all(file, AsnTypes.TYPE_ASSIGNMENT).size)
                val leaf = nameLeaf(all(file, AsnTypes.VALUE_ASSIGNMENT).first())
                assertEquals(message, name, leaf?.text)
                assertEquals(message, AsnTypes.IDENTIFIER, leaf?.node?.elementType)
                assertEquals(message, listOf(uppercase), errors(text))
            }
        }
    }

    /**
     * Use case: such a value assignment stands directly behind a type assignment of every kind of type, with a builtin
     * type, a reference, a two word type and a structure.
     * Expected: the type of the type assignment ends in front of the name, it does not swallow it, and the type assignment
     * keeps exactly its own type.
     */
    fun testValueAssignmentBehindATypeAssignment() {
        for (name in wrongNames) {
            for (type in listOf("INTEGER", "Other", "OCTET STRING", "SEQUENCE { a INTEGER }", "INTEGER (1..9)")) {
                val text = module("T ::= $type $name INTEGER ::= 5 Other ::= BOOLEAN")
                val message = "'T ::= $type $name INTEGER ::= 5'"
                assertComplete(text)
                val file = parse(text)
                assertEquals(message, 2, all(file, AsnTypes.TYPE_ASSIGNMENT).size)
                assertEquals(message, 1, all(file, AsnTypes.VALUE_ASSIGNMENT).size)
                assertEquals(message, type, all(file, AsnTypes.TYPE_ASSIGNMENT).first().lastChild.text)
                assertEquals(message, name, nameLeaf(all(file, AsnTypes.VALUE_ASSIGNMENT).single())?.text)
                assertEquals(message, listOf(uppercase), errors(text))
            }
        }
    }

    /**
     * Use case: such a value assignment behind a type assignment, typed with a reference to a type assignment.
     * Expected: the last word in front of the type is the name, the word in front of it stays the type of the type assignment.
     */
    fun testValueAssignmentOfAReferencedTypeBehindATypeAssignment() {
        for (name in wrongNames) {
            val text = module("T ::= Other $name Other ::= TRUE Other ::= BOOLEAN")
            assertComplete(text)
            val file = parse(text)
            assertEquals(name, "Other", all(file, AsnTypes.TYPE_ASSIGNMENT).first().lastChild.text)
            assertEquals(name, name, nameLeaf(all(file, AsnTypes.VALUE_ASSIGNMENT).single())?.text)
            assertEquals(name, listOf(uppercase), errors(text))
        }
    }

    /**
     * Use case: components of a `SEQUENCE` and a `CHOICE` whose name starts with an uppercase letter, with a builtin and
     * a referenced type.
     * Expected: both components of each list are in the tree with an `IDENTIFIER` name; exactly the wrong name is reported.
     */
    fun testComponentWithUppercaseName() {
        for (name in wrongNames) {
            for (list in listOf("SEQUENCE { $name INTEGER, b BOOLEAN OPTIONAL }", "CHOICE { $name Other, b BOOLEAN }")) {
                val text = module("S ::= $list Other ::= INTEGER")
                assertComplete(text)
                val file = parse(text)
                assertEquals(list, 2, all(file, AsnTypes.COMPONENT_TYPE).size)
                val leaf = nameLeaf(all(file, AsnTypes.COMPONENT_TYPE).first())
                assertEquals(list, name, leaf?.text)
                assertEquals(list, AsnTypes.IDENTIFIER, leaf?.node?.elementType)
                assertEquals(list, listOf(uppercase), errors(text))
            }
        }
    }

    /**
     * Use case: enumeration items whose name starts with an uppercase letter, at every position of the list, with and
     * without a value.
     * Expected: every item is in the tree, exactly the wrong name is reported.
     */
    fun testEnumerationItemWithUppercaseName() {
        for (name in wrongNames) {
            for (list in listOf("{ $name, green(1) }", "{ red, $name(2) }", "{ $name }", "{ $name(0) }")) {
                val text = module("E ::= ENUMERATED $list")
                assertComplete(text)
                val file = parse(text)
                assertEquals(list, list.count { it == ',' } + 1, all(file, AsnTypes.ENUMERATION_ITEM).size)
                assertTrue(list, all(file, AsnTypes.ENUMERATION_ITEM).any { nameLeaf(it)?.text == name })
                assertEquals(list, listOf(uppercase), errors(text))
            }
        }
    }

    /**
     * Use case: named bits whose name starts with an uppercase letter.
     * Expected: every named bit is in the tree, exactly the wrong name is reported.
     */
    fun testNamedBitWithUppercaseName() {
        for (name in wrongNames) {
            for (list in listOf("{ $name(0), b(1) }", "{ a(0), $name(1) }")) {
                val text = module("B ::= BIT STRING $list")
                assertComplete(text)
                val file = parse(text)
                assertEquals(list, 2, all(file, AsnTypes.NAMED_BIT).size)
                assertTrue(list, all(file, AsnTypes.NAMED_BIT).any { nameLeaf(it)?.text == name })
                assertEquals(list, listOf(uppercase), errors(text))
            }
        }
    }

    /**
     * Use case: a type assignment whose name starts with a lowercase letter is referenced as the type of a value, of a
     * component, of a collection element and of another type assignment.
     * Expected: every reference is a type reference that resolves to the declaration; only the declaration is reported.
     */
    fun testReferenceToALowercaseTypeName() {
        for (name in listOf("person", "p", "person-type", "pERSON")) {
            for (use in listOf(
                "x $name ::= 5", "S ::= SEQUENCE { a $name }", "S ::= SEQUENCE OF $name", "S ::= $name",
                "S ::= SEQUENCE { a $name OPTIONAL, b BOOLEAN }",
            )) {
                val text = module("$name ::= INTEGER $use")
                assertComplete(text)
                val file = parse(text)
                val references = all(file, AsnTypes.DEFINED_TYPE)
                assertEquals(use, 1, references.size)
                assertEquals(use, name, references.single().text)
                assertEquals(use, all(file, AsnTypes.TYPE_ASSIGNMENT).first(), AsnDefinedTypeReference(references.single()).resolve())
                assertEquals(use, listOf(lowercaseType), errors(text))
            }
        }
    }

    /**
     * Use case: the value behind a reference to a lowercase type name does not fit the type.
     * Expected: the type is really followed: besides the spelling of the declaration, the value is reported.
     */
    fun testValueIsCheckedThroughALowercaseTypeName() {
        val errors = errors(module("person ::= INTEGER x person ::= TRUE"))
        assertEquals(2, errors.size)
        assertTrue(errors.contains(lowercaseType))
    }

    /**
     * Use case: a lowercase word that is no declared type stands where a type is expected.
     * Expected: it stays what it was, a value name; nothing is taken for a type.
     */
    fun testUndeclaredLowercaseWordIsNoType() {
        val file = parse(module("T ::= INTEGER x INTEGER ::= 5"))
        assertEquals(0, all(file, AsnTypes.DEFINED_TYPE).size)
        assertEquals(1, all(file, AsnTypes.VALUE_ASSIGNMENT).size)
    }

    /**
     * Use case: every prefix of a text with wrongly spelled names at every place, as typed.
     * Expected: no exception, the tree covers exactly the typed text.
     */
    fun testEveryPrefixOfWronglySpelledNames() {
        val text = module(
            "person ::= SEQUENCE { Name UTF8String, Age INTEGER OPTIONAL } " +
                "E ::= ENUMERATED { Red, Green(1) } B ::= BIT STRING { Urgent(0) } Limit person ::= { Name \"x\" }",
        )
        for (length in 0..text.length) {
            val prefix = text.substring(0, length)
            val file = parse(prefix)
            assertEquals("Tree does not cover: '$prefix'", prefix, file.text)
            assertEquals(prefix.length, file.node.textLength)
        }
    }
}
