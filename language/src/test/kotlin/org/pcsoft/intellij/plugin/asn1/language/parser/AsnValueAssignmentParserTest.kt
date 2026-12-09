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

import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Tests for the module body as a sequence of value assignments (ITU-T X.680, clause 16.2): `name type ::= value`.
 * Only `OBJECT IDENTIFIER` has a real value notation for now, every other type accepts a tolerant placeholder
 * value, see `.claude/plans/features/FP-001-Assignments.md`.
 */
class AsnValueAssignmentParserTest : BasePlatformTestCase() {
    private fun parse(text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("test.asn", AsnFileType, text)

    private fun count(file: PsiFile, type: IElementType): Int =
        PsiTreeUtil.collectElements(file) { it.node?.elementType == type }.size

    private fun assertValid(text: String) {
        val file = parse(text)
        assertEquals(text, file.text)
        assertFalse("Unexpected error in: $text", PsiTreeUtil.hasErrorElements(file))
    }

    private fun assertBroken(text: String) {
        val file = parse(text)
        assertEquals(text, file.text)
        assertTrue("Error expected in: $text", PsiTreeUtil.hasErrorElements(file))
    }

    /**
     * Use case: a value assignment of an object identifier, the only type with a real value notation.
     * Expected: no error, the name, the type and the object identifier value are found in the tree.
     */
    fun testObjectIdentifierValueAssignment() {
        val text = "M DEFINITIONS ::= BEGIN myOid OBJECT IDENTIFIER ::= { iso(1) 3 6 } END"
        assertValid(text)
        val file = parse(text)
        assertEquals(1, count(file, AsnTypes.VALUE_ASSIGNMENT))
        assertEquals(1, count(file, AsnTypes.TYPE_NOTATION))
        assertEquals(1, count(file, AsnTypes.OBJECT_IDENTIFIER_VALUE))
    }

    /**
     * Use case: several value assignments one after another, with comments and line breaks between them.
     * Expected: no error, every value assignment is found.
     */
    fun testSeveralValueAssignments() {
        val text = """
            M DEFINITIONS ::= BEGIN
            firstOid OBJECT IDENTIFIER ::= { iso(1) 3 }
            -- a comment
            secondOid OBJECT IDENTIFIER ::= { firstOid 6 }
            END
        """.trimIndent()
        assertValid(text)
        assertEquals(2, count(parse(text), AsnTypes.VALUE_ASSIGNMENT))
    }

    /**
     * Use case: a value assignment of every builtin type other than `OBJECT IDENTIFIER`, with a value that is not
     * an object identifier structure. `SEQUENCE OF`/`SET OF` are given their element type.
     * Expected: no error element; the value is accepted as a tolerant placeholder.
     */
    fun testNonObjectIdentifierTypesAreTolerant() {
        for (type in AsnBuiltinType.entries) {
            if (type == AsnBuiltinType.OBJECT_IDENTIFIER) continue
            val notation = if (type.isCollection) "${type.phrase} INTEGER" else type.phrase
            assertValid("M DEFINITIONS ::= BEGIN x $notation ::= 1 END")
        }
    }

    /**
     * Use case: a user defined type (not a builtin type) in a value assignment.
     * Expected: the generic type notation accepts it like any other type, no error.
     */
    fun testUserDefinedTypeIsAccepted() {
        assertValid("M DEFINITIONS ::= BEGIN x MyOwnType ::= 1 END")
    }

    /**
     * Use case: only a name, and a name with a type but no `::=`.
     * Expected: a lone name is accepted as tolerant junk; with a type it is an unfinished value assignment, whose
     * missing `::=` is reported.
     */
    fun testNameWithoutAssign() {
        assertValid("M DEFINITIONS ::= BEGIN x END")
        assertBroken("M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER END")
    }

    /**
     * Use case: `::=` is present but the value behind it is missing.
     * Expected: an error is reported, the already typed name and type stay in the tree.
     */
    fun testMissingValueIsReported() {
        assertBroken("M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER ::= END")
        assertBroken("M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER ::=")
    }

    /**
     * Use case: unrelated or malformed text in the module body, e.g. a type assignment (not yet supported) or
     * stray tokens.
     * Expected: no exception and no error; the text is accepted as tolerant junk.
     */
    fun testUnsupportedBodyConstructsAreTolerant() {
        assertValid("M DEFINITIONS ::= BEGIN Foo ::= SEQUENCE { a INTEGER } END")
        assertValid(
            "M DEFINITIONS ::= BEGIN Foo ::= SEQUENCE { a INTEGER OPTIONAL, b BOOLEAN DEFAULT TRUE, " +
                    "c INTEGER (0..9), d SEQUENCE OF e INTEGER, f [0] EXPLICIT INTEGER } END",
        )
        assertValid("M DEFINITIONS ::= BEGIN ) ( END")
    }

    /**
     * Use case: a value assignment of `INTEGER` or `REAL`, positive and negative, integer and real.
     * Expected: no error, the value is found as a `NUMBER_VALUE`.
     */
    fun testNumberValueAssignment() {
        for (text in listOf(
            "M DEFINITIONS ::= BEGIN x INTEGER ::= 42 END",
            "M DEFINITIONS ::= BEGIN x INTEGER ::= -42 END",
            "M DEFINITIONS ::= BEGIN x REAL ::= 3.14 END",
            "M DEFINITIONS ::= BEGIN x REAL ::= -3.14 END",
            "M DEFINITIONS ::= BEGIN x REAL ::= 1.5e10 END",
        )) {
            assertValid(text)
            assertEquals(text, 1, count(parse(text), AsnTypes.NUMBER_VALUE))
        }
    }

    /**
     * Use case: a value assignment of `UTF8String`, empty and with an escaped quote (`""`).
     * Expected: no error, the value is found as a `STRING_VALUE`.
     */
    fun testStringValueAssignment() {
        for (text in listOf(
            "M DEFINITIONS ::= BEGIN x UTF8String ::= \"Hello\" END",
            "M DEFINITIONS ::= BEGIN x UTF8String ::= \"\" END",
            "M DEFINITIONS ::= BEGIN x UTF8String ::= \"a\"\"b\" END",
        )) {
            assertValid(text)
            assertEquals(text, 1, count(parse(text), AsnTypes.STRING_VALUE))
        }
    }

    /**
     * Use case: a string value with an escaped quote (`""`) inside it.
     * Expected: no error, the escape is found as its own `STRING_ESCAPE` token within the `STRING_VALUE`.
     */
    fun testStringValueEscapeIsItsOwnToken() {
        val text = "M DEFINITIONS ::= BEGIN x UTF8String ::= \"a\"\"b\" END"
        assertValid(text)
        assertEquals(1, count(parse(text), AsnTypes.STRING_ESCAPE))
    }

    /**
     * Use case: a value assignment of `BOOLEAN` (`TRUE` and `FALSE`) and of `NULL`.
     * Expected: no error, the value is found as a `BOOLEAN_VALUE` resp. `NULL_VALUE`.
     */
    fun testBooleanAndNullValueAssignment() {
        assertValid("M DEFINITIONS ::= BEGIN x BOOLEAN ::= TRUE END")
        assertValid("M DEFINITIONS ::= BEGIN x BOOLEAN ::= FALSE END")
        assertEquals(1, count(parse("M DEFINITIONS ::= BEGIN x BOOLEAN ::= TRUE END"), AsnTypes.BOOLEAN_VALUE))

        assertValid("M DEFINITIONS ::= BEGIN x NULL ::= NULL END")
        assertEquals(1, count(parse("M DEFINITIONS ::= BEGIN x NULL ::= NULL END"), AsnTypes.NULL_VALUE))
    }

    /**
     * Use case: a value assignment of `BIT STRING` and `OCTET STRING` in the simple literal form.
     * Expected: no error, the value is found as a `BINARY_VALUE`.
     */
    fun testBinaryValueAssignment() {
        assertValid("M DEFINITIONS ::= BEGIN x BIT STRING ::= '101'B END")
        assertValid("M DEFINITIONS ::= BEGIN x OCTET STRING ::= 'A0'H END")
        assertEquals(1, count(parse("M DEFINITIONS ::= BEGIN x BIT STRING ::= '101'B END"), AsnTypes.BINARY_VALUE))
    }

    /**
     * Use case: a `SEQUENCE` component has a `DEFAULT` without a value, directly followed by the comma to the
     * next component or the closing brace of the component list - and the module continues with a second,
     * well-formed value assignment behind it.
     * Expected: the missing value is reported as a single, local error; it must not swallow the comma/brace as a
     * bogus value and desync everything behind it - the second value assignment still parses as its own, error
     * free `VALUE_ASSIGNMENT`.
     */
    fun testIncompleteDefaultDoesNotDesyncFollowingAssignment() {
        val commaText = "M DEFINITIONS ::= BEGIN " +
            "x SEQUENCE { age INTEGER DEFAULT, name UTF8String } ::= 1 " +
            "y INTEGER ::= 2 END"
        val file = parse(commaText)
        assertEquals(commaText, file.text)
        assertEquals(2, count(file, AsnTypes.VALUE_ASSIGNMENT))
        assertEquals(2, count(file, AsnTypes.COMPONENT_TYPE))

        val braceText = "M DEFINITIONS ::= BEGIN " +
            "x SEQUENCE { age INTEGER DEFAULT } ::= 1 " +
            "y INTEGER ::= 2 END"
        val file2 = parse(braceText)
        assertEquals(braceText, file2.text)
        assertEquals(2, count(file2, AsnTypes.VALUE_ASSIGNMENT))
        assertEquals(1, count(file2, AsnTypes.COMPONENT_TYPE))
    }

    /**
     * Use case: a SEQUENCE/SET value with more than one named value, so a comma sits at the outer brace level.
     * Expected: `isNamedValueListStart` recognises the comma unambiguously; the value parses as `namedValueList`,
     * never as `objectIdentifierValue`, even though the first entry's own value is a bare number (which alone
     * would be ambiguous, see [testSingleAmbiguousEntryFallsBackToObjectIdentifier]).
     */
    fun testNamedValueListChosenWithComma() {
        val text = "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 } END"
        assertValid(text)
        val file = parse(text)
        assertEquals(1, count(file, AsnTypes.NAMED_VALUE_LIST))
        assertEquals(0, count(file, AsnTypes.OBJECT_IDENTIFIER_VALUE))
    }

    /**
     * Use case: a SEQUENCE value with a single named value whose own value is a bare number, with no comma to
     * disambiguate it from two bare `objIdComponents` by token type alone.
     * Expected: the declared type decides; the value parses as `namedValueList`, not `objectIdentifierValue`.
     */
    fun testSingleAmbiguousEntryIsDecidedByDeclaredType() {
        val text = "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER } ::= { a 1 } END"
        assertValid(text)
        val file = parse(text)
        assertEquals(1, count(file, AsnTypes.NAMED_VALUE_LIST))
        assertEquals(0, count(file, AsnTypes.OBJECT_IDENTIFIER_VALUE))
    }

    /**
     * Use case: a SEQUENCE value with a single named value whose own value is a string, which can never be part
     * of an `objIdComponents` list.
     * Expected: unambiguous even with a single entry; the value parses as `namedValueList`.
     */
    fun testSingleUnambiguousEntryChosenAsNamedValueList() {
        val text = "M DEFINITIONS ::= BEGIN x SEQUENCE { a UTF8String } ::= { a \"Max\" } END"
        assertValid(text)
        assertEquals(1, count(parse(text), AsnTypes.NAMED_VALUE_LIST))
    }

    /**
     * Use case: a SEQUENCE/SET value written as a literal empty brace pair (`{ }`), with no entries at all - the
     * value of a component list whose components are all `OPTIONAL`/`DEFAULT` and omitted (X.680 clauses
     * 25.8/26.6), or of a `SEQUENCE`/`SET` with no components at all.
     * Expected: the value parses as an (empty) `namedValueList`, never as `objectIdentifierValue` - clause
     * 32.3's `ObjIdComponentsList` can never itself be empty, so there is nothing to be ambiguous with.
     */
    fun testEmptyBraceChosenAsNamedValueList() {
        val text = "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER OPTIONAL } ::= { } END"
        assertValid(text)
        val file = parse(text)
        assertEquals(1, count(file, AsnTypes.NAMED_VALUE_LIST))
        assertEquals(0, count(file, AsnTypes.OBJECT_IDENTIFIER_VALUE))
    }

    /**
     * Use case: a `BIT STRING` value written as a literal empty brace pair (`{ }`, X.680 clause 22.9's own
     * empty form, syntactically identical to a SEQUENCE/SET's empty named value list).
     * Expected: the value parses the same way, as an (empty) `namedValueList`, never as `namedBitValueList` -
     * `namedBitValueListGuard` requires an `IDENTIFIER` right behind the opening brace, which an empty `{ }`
     * never has; which of the two the empty node actually means is for the annotator to decide once the
     * declared type is known, see [AsnAnnotatorTest].
     */
    fun testEmptyBitStringBraceChosenAsNamedValueList() {
        val text = "M DEFINITIONS ::= BEGIN x BIT STRING ::= { } END"
        assertValid(text)
        val file = parse(text)
        assertEquals(1, count(file, AsnTypes.NAMED_VALUE_LIST))
        assertEquals(0, count(file, AsnTypes.NAMED_BIT_VALUE_LIST))
    }

    /**
     * Use case: a CHOICE value choosing one of its alternatives.
     * Expected: the value parses as `choiceValue`, not as a bare `enumeratedValueRef`.
     */
    fun testChoiceValueChosenWithColon() {
        val text = "M DEFINITIONS ::= BEGIN x CHOICE { a INTEGER } ::= a: 1 END"
        assertValid(text)
        assertEquals(1, count(parse(text), AsnTypes.CHOICE_VALUE))
    }

    /**
     * Use case: the comma between two entries of a `namedBitValueList` is missing, with both entries bare
     * names - unlike the other four comma separated lists, a `namedBitValueList` entry carries no value of
     * its own that could disambiguate it from `OBJECT IDENTIFIER`'s own bare `nameForm` component the way
     * e.g. a string value does for `namedValueList` ([AsnParserUtil.isNamedValueListStart]); `namedBitValueList`
     * only disambiguates via a comma right behind the first entry (`namedBitValueListGuard`), so with no comma
     * anywhere this stays genuinely ambiguous.
     * Expected: parsed as an `objectIdentifierValue` instead, with no error - the same pre-existing, documented
     * ambiguity `namedBitValueListGuard` already has for a single bare name with no comma at all, not something
     * this change resolves.
     */
    fun testMissingCommaBetweenNamedBitValuesStaysAmbiguousWithObjectIdentifier() {
        val text = "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0), active(1) } ::= { urgent active } END"
        val file = parse(text)
        assertEquals(text, file.text)
        assertEquals(1, count(file, AsnTypes.OBJECT_IDENTIFIER_VALUE))
        assertEquals(0, count(file, AsnTypes.NAMED_BIT_VALUE_LIST))
        assertEquals(0, count(file, com.intellij.psi.TokenType.ERROR_ELEMENT))
    }

    /**
     * Use case: a superfluous comma directly in front of the closing brace of a `namedBitValueList`.
     * Expected: exactly one error (the trailing separator), both entries still parse, the whole text is
     * covered.
     */
    fun testTrailingCommaInNamedBitValueList() {
        val text = "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0), active(1) } ::= { urgent, active, } END"
        val file = parse(text)
        assertEquals(text, file.text)
        assertEquals(2, count(file, AsnTypes.NAMED_BIT_VALUE_REF))
        assertEquals(1, count(file, com.intellij.psi.TokenType.ERROR_ELEMENT))
    }

    /**
     * Use case: several commas in a row between two entries of a `namedBitValueList`.
     * Expected: one error per superfluous comma beyond the first, both entries still parse, the whole text
     * is covered.
     */
    fun testMultipleCommasInARowInNamedBitValueList() {
        val text = "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0), active(1) } ::= { urgent, , , active } END"
        val file = parse(text)
        assertEquals(text, file.text)
        assertEquals(2, count(file, AsnTypes.NAMED_BIT_VALUE_REF))
        assertEquals(2, count(file, com.intellij.psi.TokenType.ERROR_ELEMENT))
    }

    /**
     * Use case: several commas in a row directly in front of the closing brace of a `namedBitValueList`.
     * Expected: one error per trailing comma, both entries still parse, the whole text is covered.
     */
    fun testMultipleTrailingCommasInNamedBitValueList() {
        val text = "M DEFINITIONS ::= BEGIN flags BIT STRING { urgent(0), active(1) } ::= " +
            "{ urgent, active, , , } END"
        val file = parse(text)
        assertEquals(text, file.text)
        assertEquals(2, count(file, AsnTypes.NAMED_BIT_VALUE_REF))
        assertEquals(3, count(file, com.intellij.psi.TokenType.ERROR_ELEMENT))
    }
}
