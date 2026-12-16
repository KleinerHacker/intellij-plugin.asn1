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
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Tests for [AsnAnnotator]: colors of module name and object identifier arcs and the checks of the module header.
 */
class AsnAnnotatorTest : BasePlatformTestCase() {
    private fun colored(text: String): Map<String, TextAttributesKey> {
        myFixture.configureByText("test.asn", text)
        return myFixture.doHighlighting()
            .filter { it.forcedTextAttributesKey != null }
            .associate { myFixture.file.text.substring(it.startOffset, it.endOffset) to it.forcedTextAttributesKey }
    }

    private fun errors(text: String): List<String> {
        myFixture.configureByText("test.asn", text)
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.ERROR }
            .mapNotNull { it.description }
    }

    private fun weakWarnings(text: String): List<String> {
        myFixture.configureByText("test.asn", text)
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WEAK_WARNING }
            .mapNotNull { it.description }
    }

    /**
     * Use case: the module name of a module definition.
     * Expected: it is colored as module name, other upper case words are not.
     */
    fun testModuleNameIsColored() {
        val colors = colored("My-Module DEFINITIONS XER INSTRUCTIONS ::= BEGIN other OTHER-TYPE ::= 1 END")
        assertSame(AsnSyntaxHighlighter.MODULE_NAME, colors["My-Module"])
        assertNull(colors["XER"])
        // Not a builtin type: a reference to a type assignment the module does not declare.
        assertSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["OTHER-TYPE"])
    }

    /**
     * Use case: the object identifier `{ iso(1) identified-organization(3) dod(6) }` of a module identifier.
     * Expected: all names get the same arc name color, the root arc `iso` as well as the other names.
     */
    fun testObjectIdentifierArcsAreColored() {
        val colors = colored("M { iso(1) identified-organization(3) dod(6) } DEFINITIONS ::= BEGIN END")
        assertSame(AsnSyntaxHighlighter.OID_ARC_NAME, colors["iso"])
        assertSame(AsnSyntaxHighlighter.OID_ARC_NAME, colors["identified-organization"])
        assertSame(AsnSyntaxHighlighter.OID_ARC_NAME, colors["dod"])
    }

    /**
     * Use case: the three root arc names in name-only form and with number, and at any position.
     * Expected: the position and the root arc do not matter, every arc name has the same color.
     */
    fun testAllArcNamesHaveTheSameColor() {
        assertSame(
            AsnSyntaxHighlighter.OID_ARC_NAME,
            colored("M { joint-iso-itu-t 5 } DEFINITIONS ::= BEGIN END")["joint-iso-itu-t"],
        )
        assertSame(
            AsnSyntaxHighlighter.OID_ARC_NAME,
            colored("M { itu-t(0) 5 } DEFINITIONS ::= BEGIN END")["itu-t"],
        )
        assertSame(
            AsnSyntaxHighlighter.OID_ARC_NAME,
            colored("M { 1 iso } DEFINITIONS ::= BEGIN END")["iso"],
        )
    }

    /**
     * Use case: incomplete object identifiers while typing.
     * Expected: the typed names are colored, nothing fails.
     */
    fun testIncompleteObjectIdentifier() {
        assertSame(AsnSyntaxHighlighter.OID_ARC_NAME, colored("M { iso(")["iso"])
        assertSame(AsnSyntaxHighlighter.MODULE_NAME, colored("M { iso(1")["M"])
        // Without a module the braces belong to no object identifier: no arc color, only the stray token error.
        assertTrue(colored("{ iso").values.none { it === AsnSyntaxHighlighter.OID_ARC_NAME })
    }

    /**
     * Use case: the name of a value assignment, with an object identifier and with a tolerant placeholder value.
     * Expected: the name is colored as a value name, the arc names of its object identifier keep their own color.
     */
    fun testValueAssignmentNameIsColored() {
        val colors = colored("M DEFINITIONS ::= BEGIN myOid OBJECT IDENTIFIER ::= { iso(1) 3 } END")
        assertSame(AsnSyntaxHighlighter.VALUE_NAME, colors["myOid"])
        assertSame(AsnSyntaxHighlighter.OID_ARC_NAME, colors["iso"])

        assertSame(
            AsnSyntaxHighlighter.VALUE_NAME,
            colored("M DEFINITIONS ::= BEGIN myInt INTEGER ::= 42 END")["myInt"],
        )
    }

    /**
     * Use case: every builtin type of a value assignment, and a name that is not a builtin type.
     * Expected: every builtin type phrase is colored as keyword, the non-builtin type is a reference to a type
     * assignment, which is no keyword and, since the module declares none, shown as unresolved reference.
     */
    fun testBuiltinTypesAreColoredAsKeyword() {
        for (type in AsnBuiltinType.entries) {
            val colors = colored("M DEFINITIONS ::= BEGIN x ${type.phrase} ::= 1 END")
            for (word in type.phrase.split(" ")) {
                assertSame("'${type.phrase}' in '${type.phrase}'", AsnSyntaxHighlighter.KEYWORD, colors[word])
            }
        }

        val colors = colored("M DEFINITIONS ::= BEGIN x MyOwnType ::= 1 END")
        assertSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["MyOwnType"])
    }

    /**
     * Use case: a `BIT STRING` type with a named bit list attached.
     * Expected: `BIT` and `STRING` are colored as keyword, the named bit list itself (its names and numbers) is
     * not colored as keyword.
     */
    fun testNamedBitListDoesNotGetKeywordColor() {
        val colors = colored("M DEFINITIONS ::= BEGIN x BIT STRING { urgent(0) } ::= { urgent } END")
        assertSame(AsnSyntaxHighlighter.KEYWORD, colors["BIT"])
        assertSame(AsnSyntaxHighlighter.KEYWORD, colors["STRING"])
        assertSame(AsnSyntaxHighlighter.CONSTANT_NAME, colors["urgent"])
    }

    /**
     * Use case: a number, string, boolean, `NULL` and binary value that matches its declared type.
     * Expected: no type mismatch is reported. The colors of these literal tokens come from the lexer based
     * [AsnSyntaxHighlighter], not from the annotator, and are covered by [AsnSyntaxHighlighterTest] instead.
     */
    fun testMatchingSimpleValuesReportNoMismatch() {
        val message = AsnBundle.message("annotator.value.type-mismatch")
        assertFalse(errors("M DEFINITIONS ::= BEGIN x REAL ::= -3.14 END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x UTF8String ::= \"Hello\" END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x BOOLEAN ::= TRUE END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x NULL ::= NULL END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x OCTET STRING ::= 'A0'H END").contains(message))
    }

    /**
     * Use case: the value of a value assignment does not match the value category of its builtin type: a string
     * for a number type, a number for a string type, a number/string for `OBJECT IDENTIFIER`, and `OBJECT
     * IDENTIFIER` for a number type.
     * Expected: the mismatch is reported for every case, a matching value is not.
     */
    fun testValueTypeMismatchIsReported() {
        val message = AsnBundle.message("annotator.value.type-mismatch")

        assertTrue(errors("M DEFINITIONS ::= BEGIN x INTEGER ::= \"abc\" END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x IA5String ::= 42 END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x INTEGER ::= { 1 2 } END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER ::= 42 END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x BOOLEAN ::= 1 END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x NULL ::= TRUE END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x BIT STRING ::= 42 END").contains(message))

        assertFalse(errors("M DEFINITIONS ::= BEGIN x INTEGER ::= 42 END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x IA5String ::= \"abc\" END").contains(message))
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN x OBJECT IDENTIFIER ::= { iso(1) 3 } END").contains(message),
        )
    }

    /**
     * Use case: a builtin type without a value category (e.g. `EXTERNAL`) and a user defined type.
     * Expected: no type mismatch is reported, any placeholder value is accepted. `CHOICE`/`SET`/`SEQUENCE` are
     * no longer examples of this: they have a real value category now, see [AsnAnnotatorTest] value notation
     * tests further below.
     */
    fun testToleratedTypesReportNoValueMismatch() {
        val message = AsnBundle.message("annotator.value.type-mismatch")
        assertFalse(errors("M DEFINITIONS ::= BEGIN x EXTERNAL ::= 1 END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x MyOwnType ::= \"abc\" END").contains(message))
    }

    /**
     * Use case: an `ENUMERATED` type without its enumeration item list, and one with it (X.680 clause 20.1
     * requires the braced `Enumerations` unconditionally, unlike e.g. `BIT STRING`'s optional named bit list).
     * Expected: the missing list is reported as an error, a declared list is not.
     */
    fun testMissingEnumerationItemListIsReported() {
        val message = AsnBundle.message("annotator.enumeration-item.list-missing")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x ENUMERATED ::= a END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { a } ::= a END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x BIT STRING ::= '0'B END").contains(message))
    }

    /**
     * Use case: an `ENUMERATED` type with an empty enumeration item list (`{ }`), and one with at least one item.
     * Expected: the empty list is reported as an error, a list with an item is not.
     */
    fun testEmptyEnumerationItemListIsReported() {
        val message = AsnBundle.message("annotator.enumeration-item.list-empty")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { } ::= a END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { a } ::= a END").contains(message))
    }

    /**
     * Use case: an `ENUMERATED` value matching one of its enumeration items, and a value that does not (a number).
     * Expected: the matching value is not reported, the mismatching one is.
     */
    fun testEnumeratedValueTypeMismatchIsReported() {
        val message = AsnBundle.message("annotator.value.type-mismatch")
        assertFalse(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { yes, no } ::= no END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { yes, no } ::= 1 END").contains(message))
    }

    /**
     * Use case: a number with a leading zero.
     * Expected: an error is reported; a plain `0` and numbers without leading zero are fine.
     */
    fun testLeadingZeroNumber() {
        assertEquals(
            listOf(AsnBundle.message("annotator.number.leading-zero")),
            errors("M { 1 007 } DEFINITIONS ::= BEGIN END").filter { it == AsnBundle.message("annotator.number.leading-zero") },
        )
        assertTrue(errors("M { 0 10 } DEFINITIONS ::= BEGIN END").isEmpty())
    }

    /**
     * Use case: module defaults in the wrong order.
     * Expected: the default that comes too late is reported as wrong order.
     */
    fun testWrongOrderOfDefaults() {
        val message = AsnBundle.message("annotator.module.default.order")
        assertTrue(errors("M DEFINITIONS EXTENSIBILITY IMPLIED AUTOMATIC TAGS ::= BEGIN END").contains(message))
        assertTrue(errors("M DEFINITIONS AUTOMATIC TAGS XER INSTRUCTIONS ::= BEGIN END").contains(message))
        assertFalse(
            errors("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN END").contains(message),
        )
    }

    /**
     * Use case: the same module default is written twice.
     * Expected: the second one is reported as duplicate.
     */
    fun testDuplicateDefaults() {
        val message = AsnBundle.message("annotator.module.default.duplicate")
        assertTrue(errors("M DEFINITIONS AUTOMATIC TAGS IMPLICIT TAGS ::= BEGIN END").contains(message))
        assertFalse(errors("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN END").contains(message))
    }

    /**
     * Use case: a module name starting with a lowercase letter (X.680 12.3 requires an uppercase start).
     * Expected: it is reported as an error, but still colored as a module name like a correctly cased one.
     */
    fun testLowercaseModuleNameIsReported() {
        val message = AsnBundle.message("annotator.module.name.lowercase")
        assertTrue(errors("myModule DEFINITIONS ::= BEGIN END").contains(message))
        assertFalse(errors("MyModule DEFINITIONS ::= BEGIN END").contains(message))
        assertSame(AsnSyntaxHighlighter.MODULE_NAME, colored("myModule DEFINITIONS ::= BEGIN END")["myModule"])
    }

    /**
     * Use case: a single stray token in front of a module and between two modules.
     * Expected: it is reported as unexpected token, the modules themselves are not.
     */
    fun testStrayTokenIsReported() {
        val message = AsnBundle.message("annotator.unexpected-token")
        assertEquals(listOf(message), errors("1 M DEFINITIONS ::= BEGIN END"))
        assertEquals(listOf(message), errors("A DEFINITIONS ::= BEGIN END ) B DEFINITIONS ::= BEGIN END"))
        assertFalse(errors("A DEFINITIONS ::= BEGIN END B DEFINITIONS ::= BEGIN END").contains(message))
    }

    /**
     * Use case: a single stray token inside a module body, between two value assignments or in front of the
     * first one, e.g. a stray `,` (the parser accepts it leniently as `assignmentJunk`, so one is needed here).
     * Expected: it is reported as unexpected token, the value assignments themselves are not.
     */
    fun testStrayTokenInModuleBodyIsReported() {
        val message = AsnBundle.message("annotator.unexpected-token")
        assertEquals(listOf(message), errors("M DEFINITIONS ::= BEGIN , END"))
        assertEquals(listOf(message), errors("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 , b INTEGER ::= 2 END"))
        assertFalse(errors("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 b INTEGER ::= 2 END").contains(message))
    }

    /**
     * Use case: a file with nothing but incomplete text.
     * Expected: the annotator does not fail on any of these inputs.
     */
    fun testIncompleteTextDoesNotFail() {
        listOf(
            "", "M", "M DEFINITIONS", "M DEFINITIONS EXPLICIT", "{", "( ) }", "/* open",
            "M DEFINITIONS ::= BEGIN x BIT STRING {",
            "M DEFINITIONS ::= BEGIN x ENUMERATED { a",
            "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER",
            "M DEFINITIONS ::= BEGIN a INTEGER ::=",
        ).forEach {
            myFixture.configureByText("test.asn", it)
            assertNotNull(myFixture.doHighlighting())
        }
    }

    /**
     * Use case: a named bit list with a name declared twice.
     * Expected: the second occurrence is reported as a duplicate name, a list with unique names is not.
     */
    fun testDuplicateNamedBitNameIsReported() {
        val message = AsnBundle.message("annotator.named-bit.name.duplicate")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x BIT STRING { a(0), a(1) } ::= '0'B END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x BIT STRING { a(0), b(1) } ::= '0'B END").contains(message))
    }

    /**
     * Use case: a named bit list with a bit number assigned twice.
     * Expected: the second occurrence is reported as a duplicate number, a list with unique numbers is not.
     */
    fun testDuplicateNamedBitNumberIsReported() {
        val message = AsnBundle.message("annotator.named-bit.number.duplicate")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x BIT STRING { a(0), b(0) } ::= '0'B END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x BIT STRING { a(0), b(1) } ::= '0'B END").contains(message))
    }

    /**
     * Use case: a named bit value list used on a type that is not `BIT STRING`.
     * Expected: it is reported as the wrong kind of reference, with the default error underline.
     */
    fun testNamedBitValueRefOnWrongTypeIsReported() {
        val message = AsnBundle.message("annotator.named-bit.wrong-kind")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x OCTET STRING ::= { a } END").contains(message))
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN x BIT STRING { a(0) } ::= { a } END").contains(message),
        )
    }

    /**
     * Use case: a named bit value that is not declared in the named bit list of its own type, and one that is.
     * Expected: the unresolved name is colored as an unresolved reference, the resolved one as a constant.
     */
    fun testUnresolvedNamedBitValueIsColored() {
        val colors = colored("M DEFINITIONS ::= BEGIN x BIT STRING { a(0) } ::= { a, unknown } END")
        assertSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["unknown"])
        assertSame(AsnSyntaxHighlighter.CONSTANT_NAME, colors["a"])
    }

    /**
     * Use case: a named bit's bit position given as a `definedValue` that is not declared anywhere in the module,
     * and one that is declared as an `INTEGER` value assignment.
     * Expected: the unresolved name is colored as an unresolved reference; the resolved one is not - regardless of
     * the unrelated `VALUE_NAME` coloring its own declaration gets elsewhere in the module (the declaration and
     * the reference share the literal text "maxBit", so `colors["maxBit"]` may reflect either one, not
     * specifically the reference checked here).
     */
    fun testUnresolvedDefinedValueIsColored() {
        val colors = colored("M DEFINITIONS ::= BEGIN maxBit INTEGER ::= 3 x BIT STRING { a(maxBit), b(unknown) } ::= '0'B END")
        assertSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["unknown"])
        assertNotSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["maxBit"])
    }

    /**
     * Use case: a named bit's bit position given as a `definedValue` that resolves to a value assignment whose
     * declared type is not `INTEGER` (X.680 clauses 19.5/22.3/32.3 require `INTEGER`).
     * Expected: it is reported as the wrong kind of reference, a reference to an `INTEGER` value assignment is not.
     */
    fun testDefinedValueOnWrongTargetTypeIsReported() {
        val message = AsnBundle.message("annotator.defined-value.wrong-kind")
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN notANumber REAL ::= 3.14 x BIT STRING { a(notANumber) } ::= '0'B END")
                .contains(message),
        )
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN maxBit INTEGER ::= 3 x BIT STRING { a(maxBit) } ::= '0'B END")
                .contains(message),
        )
    }

    /**
     * Use case: a value whose brackets are the tolerant `objectIdentifierValue` fallback (e.g. `{ name(x) }`
     * written as the value of a `BIT STRING`, not valid named bit value syntax), containing an unresolved
     * `definedValue` of its own.
     * Expected: the unresolved reference is colored as such, without the surrounding value also being flagged as
     * a type mismatch - the more specific reference diagnostic takes precedence over the generic one, and a
     * reference that is merely unresolved never gets an additional error underline.
     */
    fun testUnresolvedReferenceInsideMismatchedValueIsNotAlsoFlaggedAsMismatch() {
        val text = "M DEFINITIONS ::= BEGIN y BIT STRING ::= { name(x) } END"
        val message = AsnBundle.message("annotator.value.type-mismatch")
        assertFalse(errors(text).contains(message))
        assertSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colored(text)["x"])
    }

    /**
     * Use case: an enumeration item list with a name declared twice.
     * Expected: the second occurrence is reported as a duplicate name, a list with unique names is not.
     */
    fun testDuplicateEnumerationItemNameIsReported() {
        val message = AsnBundle.message("annotator.enumeration-item.name.duplicate")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { a, a } ::= a END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { a, b } ::= a END").contains(message))
    }

    /**
     * Use case: an enumeration item list with an explicit value assigned twice.
     * Expected: the second occurrence is reported as a duplicate value, a list with unique values is not.
     */
    fun testDuplicateEnumerationItemValueIsReported() {
        val message = AsnBundle.message("annotator.enumeration-item.value.duplicate")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { a(0), b(0) } ::= a END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { a(0), b(1) } ::= a END").contains(message))
    }

    /**
     * Use case: enumeration items without an explicit value, which are assigned a value automatically.
     * Expected: no duplicate value is reported, since items without an explicit value never collide with one
     * another or with an explicit value (X.680 clause 20).
     */
    fun testEnumerationItemsWithoutValueReportNoDuplicate() {
        val message = AsnBundle.message("annotator.enumeration-item.value.duplicate")
        assertFalse(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { a, b, c } ::= a END").contains(message))
    }

    /**
     * Use case: a bare name value referencing a value assignment of an incompatible type, compared with an
     * enumeration item and a value reference of a fitting type.
     * Expected: only the incompatible reference is reported, with the default error underline.
     */
    fun testValueReferenceOfWrongTypeIsReported() {
        val message = AsnBundle.message("annotator.value-reference.wrong-kind")
        assertTrue(errors("M DEFINITIONS ::= BEGIN a BOOLEAN ::= TRUE x OCTET STRING ::= a END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 x ENUMERATED { b } ::= a END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x ENUMERATED { a } ::= a END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 x INTEGER ::= a END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN a IA5String ::= \"a\" x UTF8String ::= a END").contains(message))
    }

    /**
     * Use case: an enumerated value that is not declared in the enumeration item list of its own type, and one
     * that is.
     * Expected: the unresolved name is colored as an unresolved reference, the resolved one is not.
     */
    fun testUnresolvedEnumeratedValueIsColored() {
        val colors = colored("M DEFINITIONS ::= BEGIN x ENUMERATED { a } ::= unknown END")
        assertSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["unknown"])
    }

    /**
     * Use case: `OPTIONAL` and `DEFAULT` used on a component of a `CHOICE` type (X.680 clause 29.1 allows
     * neither).
     * Expected: both are reported as an error.
     */
    fun testOptionalityNotAllowedInChoiceIsReported() {
        val message = AsnBundle.message("annotator.component-type.optionality-not-allowed-in-choice")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x CHOICE { a INTEGER OPTIONAL } ::= 1 END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x CHOICE { a INTEGER DEFAULT 1 } ::= 1 END").contains(message))
    }

    /**
     * Use case: `OPTIONAL` and `DEFAULT` used on a component of a `SEQUENCE`/`SET` type (X.680 clause 25.1
     * allows both).
     * Expected: neither is reported as an error.
     */
    fun testOptionalityAllowedInSequenceAndSet() {
        val message = AsnBundle.message("annotator.component-type.optionality-not-allowed-in-choice")
        assertFalse(errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER OPTIONAL } ::= 1 END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x SET { a INTEGER DEFAULT 1 } ::= 1 END").contains(message))
    }

    /**
     * Use case: a `DEFAULT` value given on a `SEQUENCE`/`SET` component whose value does not match the
     * component's own declared type (X.680 clauses 25.1/26.1 require a `DEFAULT` value to be a value of the
     * component type), and one whose value matches it. The top level value of each case gives its one component
     * a value of its own (`-1`/`TRUE`, both unambiguous `namedValueList` entries per `isNamedValueListStart`,
     * see [AsnParserUtil.isNamedValueListStart]) so the test exercises only the `DEFAULT` value's own check,
     * never the ambiguous empty `{ }` case covered separately by [testEmptySequenceAndSetAreNotReported].
     * Expected: the mismatch is reported on the `DEFAULT` value, the same check as a value assignment's top
     * level value; a matching value is not reported. `OPTIONAL`, which carries no value at all, is not reported
     * either.
     */
    fun testComponentDefaultValueTypeMismatchIsReported() {
        val message = AsnBundle.message("annotator.value.type-mismatch")
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER DEFAULT \"text\" } ::= { a -1 } END")
                .contains(message),
        )
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN x SET { a BOOLEAN DEFAULT 1 } ::= { a TRUE } END").contains(message),
        )
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER DEFAULT 1 } ::= { a -1 } END").contains(message),
        )
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN x SET { a BOOLEAN DEFAULT TRUE } ::= { a TRUE } END").contains(message),
        )
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER OPTIONAL } ::= { a -1 } END").contains(message),
        )
    }

    /**
     * Use case: a literal empty brace pair (`{ }`) as the value of a `SEQUENCE`/`SET` whose only component is
     * `OPTIONAL`/`DEFAULT` and omitted (X.680 clauses 25.8/26.6: the value notation lists only present
     * components, so none present means `{ }`), and as the value of a `BIT STRING` (clause 22.9's own literal
     * empty form, syntactically identical to a `SEQUENCE`/`SET`'s empty named value list, see
     * [AsnValueAssignmentParserTest.testEmptyBraceChosenAsNamedValueList]/
     * [AsnValueAssignmentParserTest.testEmptyBitStringBraceChosenAsNamedValueList]).
     * Expected: no type mismatch is reported for either.
     */
    fun testEmptyBraceValueAcceptedForSequenceSetAndBitString() {
        val message = AsnBundle.message("annotator.value.type-mismatch")
        assertFalse(errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER OPTIONAL } ::= { } END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x SET { a INTEGER DEFAULT 1 } ::= { } END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x SEQUENCE ::= { } END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x BIT STRING ::= { } END").contains(message))
    }

    /**
     * Use case: a `CHOICE` type with no component list at all, and one with an empty component list (`{ }`);
     * X.680 clause 29.1 requires at least one alternative unconditionally.
     * Expected: both are reported as an error, a `CHOICE` with at least one component is not.
     */
    fun testEmptyChoiceIsReported() {
        val message = AsnBundle.message("annotator.component-type.choice-empty")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x CHOICE ::= 1 END").contains(message))
        assertTrue(errors("M DEFINITIONS ::= BEGIN x CHOICE { } ::= 1 END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x CHOICE { a INTEGER } ::= 1 END").contains(message))
    }

    /**
     * Use case: a `SEQUENCE`/`SET` type with no component list at all, and one with an empty component list
     * (`{ }`) - unlike `CHOICE`, genuinely optional.
     * Expected: neither is reported as an error.
     */
    fun testEmptySequenceAndSetAreNotReported() {
        val message = AsnBundle.message("annotator.component-type.choice-empty")
        assertFalse(errors("M DEFINITIONS ::= BEGIN x SEQUENCE ::= 1 END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x SEQUENCE { } ::= 1 END").contains(message))
        assertFalse(errors("M DEFINITIONS ::= BEGIN x SET { } ::= 1 END").contains(message))
    }

    /**
     * Use case: a component list with a name declared twice.
     * Expected: the second occurrence is reported as a duplicate name, a list with unique names is not.
     */
    fun testDuplicateComponentNameIsReported() {
        val message = AsnBundle.message("annotator.component-type.name.duplicate")
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, a UTF8String } ::= 1 END").contains(message),
        )
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b UTF8String } ::= 1 END").contains(message),
        )
    }

    /**
     * Use case: a `SEQUENCE` containing a `CHOICE` component, which itself contains a nested `SEQUENCE`
     * component - a component's type recurses back into `typeNotation`.
     * Expected: no error is reported for this valid, nested structure.
     */
    fun testNestedStructuredTypesReportNoError() {
        val text = "M DEFINITIONS ::= BEGIN " +
            "x SEQUENCE { a CHOICE { b SEQUENCE { c INTEGER, e INTEGER } } } ::= { a b: { c 1, e 2 } } END"
        assertTrue(errors(text).isEmpty())
    }

    /**
     * Use case: a `namedValue` name (X.680 clauses 25.8/26.6) that is not declared in the componentTypeList of
     * the value's own `SEQUENCE`/`SET` type.
     * Expected: it is shown in red letters, like an unresolved symbol; a declared name is not.
     */
    fun testUnresolvedNamedValueIsUnresolvedReference() {
        val colors = colored("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, zzz 2 } END")
        assertSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["zzz"])
        assertNotSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["a"])
    }

    /**
     * Use case: a `namedValueList` with a name declared twice.
     * Expected: the second occurrence is reported as a duplicate name, a list with unique names is not.
     */
    fun testDuplicateNamedValueNameIsReported() {
        val message = AsnBundle.message("annotator.named-value.name.duplicate")
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, a 2 } END").contains(message),
        )
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 } END").contains(message),
        )
    }

    /**
     * Use case: a value shaped like a `namedValueList` (`{ name value, name value }`) on a type that is neither
     * `SEQUENCE` nor `SET` - `isNamedValueListStart` only looks at the shape of the value, not the declared type.
     * Expected: reported as an error.
     */
    fun testNamedValueWrongKindIsReported() {
        val message = AsnBundle.message("annotator.named-value.wrong-kind")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x INTEGER ::= { a 1, b 2 } END").contains(message))
    }

    /**
     * Use case: a `choiceValueRef` name (X.680 clause 29.6) that is not declared in the componentTypeList of the
     * value's own `CHOICE` type.
     * Expected: it is shown in red letters, like an unresolved symbol.
     */
    fun testUnresolvedChoiceValueIsUnresolvedReference() {
        val colors = colored("M DEFINITIONS ::= BEGIN x CHOICE { a INTEGER } ::= zzz: 1 END")
        assertSame(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE, colors["zzz"])
    }

    /**
     * Use case: a value shaped like a `choiceValue` (`identifier: value`) on a type that is not `CHOICE` -
     * `choiceValueGuard` only looks at the shape of the value, not the declared type.
     * Expected: reported as an error.
     */
    fun testChoiceValueWrongKindIsReported() {
        val message = AsnBundle.message("annotator.choice-value.wrong-kind")
        assertTrue(errors("M DEFINITIONS ::= BEGIN x INTEGER ::= a: 1 END").contains(message))
    }

    /**
     * Use case: a `namedValue`/`choiceValue` whose name resolves, but whose own value does not match the
     * resolved component's declared type.
     * Expected: the type mismatch is reported on each one's own value, the same check as a value assignment's
     * top level value; a matching value is not reported.
     */
    fun testNamedValueAndChoiceValueTypeMismatchIsReported() {
        val message = AsnBundle.message("annotator.value.type-mismatch")
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a \"text\", b 2 } END")
                .contains(message),
        )
        assertTrue(errors("M DEFINITIONS ::= BEGIN x CHOICE { a INTEGER } ::= a: \"text\" END").contains(message))
        assertFalse(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 } END").contains(message),
        )
        assertFalse(errors("M DEFINITIONS ::= BEGIN x CHOICE { a INTEGER } ::= a: 1 END").contains(message))
    }

    /**
     * Use case: a `SEQUENCE`/`SET` value missing one or more mandatory components (no `OPTIONAL`/`DEFAULT`,
     * X.680 clauses 25.1/26.1), one giving every mandatory component a value, and one omitting only an
     * `OPTIONAL`/`DEFAULT` component.
     * Expected: the missing mandatory component(s) are reported by name, in declaration order; a value giving
     * every mandatory component, or omitting only an optional/default one, is not reported at all.
     */
    fun testMissingMandatoryComponentIsReported() {
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a -1 } END")
                .contains(AsnBundle.message("annotator.named-value-list.missing-mandatory", "b")),
        )
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN x SET { a INTEGER, b INTEGER } ::= { } END")
                .contains(AsnBundle.message("annotator.named-value-list.missing-mandatory", "a, b")),
        )
        assertTrue(errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 } END").isEmpty())
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER OPTIONAL } ::= { a -1 } END").isEmpty(),
        )
    }

    /**
     * Use case: a `SEQUENCE` whose only component is itself a nested `SEQUENCE` with a mandatory component that
     * is missing from the inner value, while the outer value does give its own (only) component a value.
     * Expected: the missing mandatory component is reported on the inner `namedValueList`, independently of the
     * outer one.
     */
    fun testMissingMandatoryComponentInNestedSequenceIsReportedSeparately() {
        val text = "M DEFINITIONS ::= BEGIN " +
            "x SEQUENCE { inner SEQUENCE { a INTEGER, b INTEGER } } ::= { inner { a -1 } } END"
        assertTrue(
            errors(text).contains(AsnBundle.message("annotator.named-value-list.missing-mandatory", "b")),
        )
    }

    /**
     * Use case: a module body declaring two value assignments with the same name.
     * Expected: the second declaration is reported as a duplicate; two distinct names are not reported.
     */
    fun testDuplicateValueAssignmentNameInModuleIsReported() {
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 a INTEGER ::= 2 END")
                .contains(AsnBundle.message("annotator.value-assignment.name.duplicate")),
        )
        assertTrue(
            errors("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 b INTEGER ::= 2 END").isEmpty(),
        )
    }

    /**
     * Use case: a module body declaring the same value assignment name three times.
     * Expected: the second and third declaration are each reported, exactly two diagnostics in total.
     */
    fun testRepeatedValueAssignmentNameIsReportedForEveryRepetition() {
        val text = "M DEFINITIONS ::= BEGIN a INTEGER ::= 1 a INTEGER ::= 2 a INTEGER ::= 3 END"
        assertEquals(
            2,
            errors(text).count { it == AsnBundle.message("annotator.value-assignment.name.duplicate") },
        )
    }

    /**
     * Use case: a module body declaring a value assignment that is referenced as a named bit's bit position
     * elsewhere in the same module, and one that is never referenced at all.
     * Expected: the referenced value assignment is not reported as unused, the unreferenced one is.
     */
    fun testUnusedValueAssignmentIsReported() {
        assertFalse(
            weakWarnings("M DEFINITIONS ::= BEGIN maxBit INTEGER ::= 3 x BIT STRING { a(maxBit) } ::= '0'B END")
                .contains(AsnBundle.message("annotator.value-assignment.unused", "maxBit")),
        )
        assertTrue(
            weakWarnings("M DEFINITIONS ::= BEGIN unused INTEGER ::= 3 x BIT STRING { a(0) } ::= '0'B END")
                .contains(AsnBundle.message("annotator.value-assignment.unused", "unused")),
        )
    }

    /**
     * Use case: a named bit list with one bit chosen in the value assignment's own value, and one that is never
     * chosen anywhere.
     * Expected: the chosen named bit is not reported as unused, the unchosen one is.
     */
    fun testUnusedNamedBitIsReported() {
        val text = "M DEFINITIONS ::= BEGIN x BIT STRING { a(0), b(1) } ::= { a } END"
        assertFalse(weakWarnings(text).contains(AsnBundle.message("annotator.named-bit.unused", "a")))
        assertTrue(weakWarnings(text).contains(AsnBundle.message("annotator.named-bit.unused", "b")))
    }

    /**
     * Use case: an enumeration item list with one item chosen as the value assignment's own value, and one that
     * is never chosen anywhere.
     * Expected: the chosen item is not reported as unused, the unchosen one is.
     */
    fun testUnusedEnumerationItemIsReported() {
        val text = "M DEFINITIONS ::= BEGIN x ENUMERATED { yes, no } ::= yes END"
        assertFalse(weakWarnings(text).contains(AsnBundle.message("annotator.enumeration-item.unused", "yes")))
        assertTrue(weakWarnings(text).contains(AsnBundle.message("annotator.enumeration-item.unused", "no")))
    }

    /**
     * Use case: a `SEQUENCE` component referenced by a `namedValueRef` in its value, and one that is never given
     * a value at all (left `OPTIONAL` so it is not also reported as a missing mandatory component); a `CHOICE`
     * alternative chosen by a `choiceValueRef`, and one that is never chosen.
     * Expected: the referenced component/alternative is not reported as unused, the unreferenced one is.
     */
    fun testUnusedComponentTypeIsReported() {
        val sequenceText = "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER OPTIONAL } ::= { a -1 } END"
        assertFalse(weakWarnings(sequenceText).contains(AsnBundle.message("annotator.component-type.unused", "a")))
        assertTrue(weakWarnings(sequenceText).contains(AsnBundle.message("annotator.component-type.unused", "b")))

        val choiceText = "M DEFINITIONS ::= BEGIN x CHOICE { a INTEGER, b BOOLEAN } ::= a: 1 END"
        assertFalse(weakWarnings(choiceText).contains(AsnBundle.message("annotator.component-type.unused", "a")))
        assertTrue(weakWarnings(choiceText).contains(AsnBundle.message("annotator.component-type.unused", "b")))
    }

    /**
     * Use case: a `SEQUENCE` component declared inside a nested `SEQUENCE` whose own `DEFAULT` value already
     * gives every inner component a value, so the value assignment's own top level value can stay empty (`{ }`).
     * Expected: the inner component is not reported as unused, since its usage sits inside the outer component's
     * own `DEFAULT` value, which the unused check must scan in addition to the top level value.
     */
    fun testUnusedComponentTypeNotReportedWhenUsedInNestedDefaultValue() {
        val text = "M DEFINITIONS ::= BEGIN x SEQUENCE { inner SEQUENCE { a INTEGER } DEFAULT { a -1 } } ::= { } END"
        assertFalse(weakWarnings(text).contains(AsnBundle.message("annotator.component-type.unused", "a")))
    }
}
