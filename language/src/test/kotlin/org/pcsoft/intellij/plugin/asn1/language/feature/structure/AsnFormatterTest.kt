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

package org.pcsoft.intellij.plugin.asn1.language.feature.structure

import com.intellij.application.options.CodeStyle
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnAssignPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListGroup
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidWrap

/**
 * Tests for [AsnFormattingModelBuilder]: the layout of the module header with every option of the code style
 * settings, the module body, the space around `::=`, comments and strings. Every test formats a text with
 * `CodeStyleManager.reformat`, on a copy of the code style settings that is dropped again afterwards. Every test
 * starts with `DEFINITIONS` in the line of the module name and `::=` behind the part in front of it (the default is a
 * new line for both, see [testDefinitionsInNewLineByDefault]) and without blank lines behind `BEGIN` and in front of
 * `END` and around structures (the default is one, see `AsnFormatterFileTest`), with the further blank lines removed
 * (the default is to keep them) and with every list between braces in one line (the default is wrapped for structures,
 * see `AsnFormatterFileTest`), so the expectations of the other options stay short.
 */
class AsnFormatterTest : BasePlatformTestCase() {
    private lateinit var settings: CodeStyleSettings

    override fun setUp() {
        super.setUp()
        settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        CodeStyle.setTemporarySettings(project, settings)
        custom.DEFINITIONS_POSITION = AsnDefinitionsPosition.SAME_LINE.id
        custom.ASSIGN_POSITION = AsnAssignPosition.SAME_LINE.id
        custom.BLANK_LINES_AFTER_BEGIN = 0
        custom.BLANK_LINES_BEFORE_END = 0
        custom.KEEP_EXTRA_BLANK_LINES = false
        for (group in AsnListGroup.entries) {
            custom.setListWrap(group, AsnListWrap.SINGLE_LINE)
            custom.setTypeBlankLines(group, 0)
        }
    }

    override fun tearDown() {
        try {
            CodeStyle.dropTemporarySettings(project)
        } finally {
            super.tearDown()
        }
    }

    private val custom: AsnCodeStyleSettings
        get() = settings.getCustomSettings(AsnCodeStyleSettings::class.java)

    private fun format(text: String): String {
        myFixture.configureByText("test.asn", text)
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(myFixture.file)
        }
        return myFixture.file.text
    }

    /**
     * Use case: the module header of the example, written in one line, with `::=` in a line of its own.
     * Expected: the object identifier and `DEFINITIONS` stay in the line of the module name, every one of the three
     * elements stands in a line of its own (indented), `::= BEGIN` stands in a line of its own, `END` in the last.
     */
    fun testHeaderWithThreeElementsIsWrappedByDefault() {
        custom.ASSIGN_POSITION = AsnAssignPosition.NEW_LINE.id

        val result = format(
            "Complete-Module { iso(1) identified-organization(3) dod 6 } DEFINITIONS XER INSTRUCTIONS " +
                "AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN END",
        )

        assertEquals(
            """
            Complete-Module { iso(1) identified-organization(3) dod 6 } DEFINITIONS
                XER INSTRUCTIONS
                AUTOMATIC TAGS
                EXTENSIBILITY IMPLIED
            ::= BEGIN
            END
            """.trimIndent(),
            result,
        )
    }

    /**
     * Use case: the module header of the example, written in one line, with `DEFINITIONS` in a new line and the
     * elements always wrapped.
     * Expected: exactly the layout of the example: the object identifier in the line of the module name, `DEFINITIONS`
     * in a line of its own, every element in a line of its own (indented), `::= BEGIN` in a line of its own.
     */
    fun testHeaderOfTheExample() {
        custom.DEFINITIONS_POSITION = AsnDefinitionsPosition.NEW_LINE.id
        custom.ASSIGN_POSITION = AsnAssignPosition.NEW_LINE.id

        val result = format(
            "Complete-Module { iso(1) identified-organization(3) dod 6 } DEFINITIONS XER INSTRUCTIONS " +
                "AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN END",
        )

        assertEquals(
            """
            Complete-Module { iso(1) identified-organization(3) dod 6 }
            DEFINITIONS
                XER INSTRUCTIONS
                AUTOMATIC TAGS
                EXTENSIBILITY IMPLIED
            ::= BEGIN
            END
            """.trimIndent(),
            result,
        )
    }

    /**
     * Use case: `DEFINITIONS` in a line of its own in the source, with the setting "in the line of the module
     * definition".
     * Expected: `DEFINITIONS` is joined to the line of the module name.
     */
    fun testDefinitionsInTheLineOfTheModuleIsJoined() {
        assertEquals(
            "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN\nEND",
            format("M\nDEFINITIONS AUTOMATIC TAGS ::= BEGIN\nEND"),
        )
    }

    /**
     * Use case: the code style settings of ASN.1 as they are delivered, without any change.
     * Expected: `DEFINITIONS` and `::=` stand in a line of their own, with three elements (wrapped, indented), with one
     * element and without any element (the elements in the line of `DEFINITIONS`).
     */
    fun testDefinitionsInNewLineByDefault() {
        custom.DEFINITIONS_POSITION = AsnCodeStyleSettings(settings).DEFINITIONS_POSITION
        custom.ASSIGN_POSITION = AsnCodeStyleSettings(settings).ASSIGN_POSITION

        assertEquals(
            "M\nDEFINITIONS\n    XER INSTRUCTIONS\n    AUTOMATIC TAGS\n::= BEGIN\nEND",
            format("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN END"),
        )
        assertEquals("M\nDEFINITIONS AUTOMATIC TAGS\n::= BEGIN\nEND", format("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN END"))
        assertEquals("M\nDEFINITIONS\n::= BEGIN\nEND", format("M DEFINITIONS ::= BEGIN END"))
    }

    /**
     * Use case: the setting "`::=` behind the preceding element" with wrapped elements, with the elements in one line and
     * without any element.
     * Expected: `::=` stands behind the last element, behind `DEFINITIONS` without elements; the layout of the elements
     * does not decide about it.
     */
    fun testAssignBehindThePrecedingElement() {
        custom.ASSIGN_POSITION = AsnAssignPosition.SAME_LINE.id

        assertEquals(
            "M DEFINITIONS\n    XER INSTRUCTIONS\n    AUTOMATIC TAGS ::= BEGIN\nEND",
            format("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN END"),
        )
        assertEquals("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN\nEND", format("M DEFINITIONS AUTOMATIC TAGS\n::=\nBEGIN\nEND"))
        assertEquals("M DEFINITIONS ::= BEGIN\nEND", format("M DEFINITIONS\n::= BEGIN END"))
    }

    /**
     * Use case: the setting "`::=` in a new line" with the elements in one line, with one element and without any
     * element.
     * Expected: `::=` starts a line in every case, without indent, `BEGIN` follows in its line.
     */
    fun testAssignInNewLine() {
        custom.ASSIGN_POSITION = AsnAssignPosition.NEW_LINE.id

        assertEquals("M DEFINITIONS AUTOMATIC TAGS\n::= BEGIN\nEND", format("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN END"))
        assertEquals("M DEFINITIONS\n::= BEGIN\nEND", format("M DEFINITIONS ::= BEGIN END"))

        custom.DEFINITIONS_WRAP = AsnDefinitionsWrap.SINGLE_LINE.id

        assertEquals(
            "M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS\n::= BEGIN\nEND",
            format("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN END"),
        )
    }

    /**
     * Use case: `::=` and `BEGIN` both in a line of their own.
     * Expected: `::=` and `BEGIN` stand in lines of their own, one below the other.
     */
    fun testAssignInNewLineAndBeginInNewLine() {
        custom.ASSIGN_POSITION = AsnAssignPosition.NEW_LINE.id
        custom.BEGIN_WRAP = AsnBeginWrap.NEW_LINE.id

        assertEquals("M DEFINITIONS\n::=\nBEGIN\nEND", format("M DEFINITIONS ::= BEGIN END"))
    }

    /**
     * Use case: a header is formatted twice, with every combination of the position of `DEFINITIONS`, the position of
     * `::=` and the layout of the elements.
     * Expected: nothing changes any more.
     */
    fun testAssignPositionIsIdempotent() {
        val text = "M { iso(1) 3 } DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN a INTEGER ::= 1 END"
        for (position in AsnDefinitionsPosition.entries) {
            for (assign in AsnAssignPosition.entries) {
                for (definitions in AsnDefinitionsWrap.entries) {
                    custom.DEFINITIONS_POSITION = position.id
                    custom.ASSIGN_POSITION = assign.id
                    custom.DEFINITIONS_WRAP = definitions.id

                    val once = format(text)
                    val twice = format(once)

                    assertEquals("$position $assign $definitions", once, twice)
                }
            }
        }
    }

    /**
     * Use case: the setting "DEFINITIONS in a new line", with a header of one element, of none and of three elements
     * that are all kept in the line of `DEFINITIONS`.
     * Expected: `DEFINITIONS` starts a line, the elements and `::= BEGIN` follow in its line unless they are wrapped; the
     * setting for the elements decides about them only.
     */
    fun testDefinitionsInNewLine() {
        custom.DEFINITIONS_POSITION = AsnDefinitionsPosition.NEW_LINE.id

        assertEquals("M\nDEFINITIONS AUTOMATIC TAGS ::= BEGIN\nEND", format("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN END"))
        assertEquals("M\nDEFINITIONS ::= BEGIN\nEND", format("M DEFINITIONS ::= BEGIN END"))

        custom.DEFINITIONS_WRAP = AsnDefinitionsWrap.SINGLE_LINE.id

        assertEquals(
            "M\nDEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN\nEND",
            format("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN END"),
        )
    }

    /**
     * Use case: the setting "DEFINITIONS in a new line" together with a wrapped object identifier.
     * Expected: `}` ends the object identifier in a line of its own, `DEFINITIONS` starts the next line.
     */
    fun testDefinitionsInNewLineWithWrappedObjectIdentifier() {
        custom.DEFINITIONS_POSITION = AsnDefinitionsPosition.NEW_LINE.id
        custom.OID_WRAP = AsnOidWrap.WRAPPED.id

        assertEquals(
            "M {\n    iso(1)\n    3\n}\nDEFINITIONS ::= BEGIN\nEND",
            format("M { iso(1) 3 } DEFINITIONS ::= BEGIN END"),
        )
    }

    /**
     * Use case: a header is formatted twice, with every combination of the position of `DEFINITIONS`, the layout of the
     * elements and the position of `BEGIN`.
     * Expected: nothing changes any more.
     */
    fun testDefinitionsPositionIsIdempotent() {
        val text = "M { iso(1) 3 } DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN a INTEGER ::= 1 END"
        for (position in AsnDefinitionsPosition.entries) {
            for (definitions in AsnDefinitionsWrap.entries) {
                for (begin in AsnBeginWrap.entries) {
                    custom.DEFINITIONS_POSITION = position.id
                    custom.DEFINITIONS_WRAP = definitions.id
                    custom.BEGIN_WRAP = begin.id

                    val once = format(text)
                    val twice = format(once)

                    assertEquals("$position $definitions $begin", once, twice)
                }
            }
        }
    }

    /**
     * Use case: a module header with a single element (only `AUTOMATIC TAGS`) that is spread over many lines.
     * Expected: with the default "in one line if only one element is set" it is joined to one line.
     */
    fun testHeaderWithOneElementIsJoinedByDefault() {
        val result = format("M\nDEFINITIONS\nAUTOMATIC TAGS\n::=\nBEGIN\nEND")

        assertEquals("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN\nEND", result)
    }

    /**
     * Use case: a module header without any element, spread over several lines.
     * Expected: it is written in one line, there is nothing to wrap, also with the setting "always wrapped".
     */
    fun testHeaderWithoutElementIsOneLineEvenIfAlwaysWrapped() {
        custom.DEFINITIONS_WRAP = AsnDefinitionsWrap.ALWAYS_WRAPPED.id

        assertEquals("M DEFINITIONS ::= BEGIN\nEND", format("M\nDEFINITIONS\n::=\nBEGIN\nEND"))
    }

    /**
     * Use case: option "always in one line" for the elements behind `DEFINITIONS`, a header of three elements.
     * Expected: everything from the module name to `BEGIN` is one line.
     */
    fun testAllElementsInOneLine() {
        custom.DEFINITIONS_WRAP = AsnDefinitionsWrap.SINGLE_LINE.id

        val result = format("M DEFINITIONS\n    XER INSTRUCTIONS\n    AUTOMATIC TAGS\n    EXTENSIBILITY IMPLIED\n::= BEGIN\nEND")

        assertEquals("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN\nEND", result)
    }

    /**
     * Use case: option "always wrapped" for the elements behind `DEFINITIONS`, a header with one element.
     * Expected: `DEFINITIONS` stays in the line of the module name, the element (indented) and `::= BEGIN` stand in
     * lines of their own.
     */
    fun testSingleElementIsWrappedIfAlwaysWrapped() {
        custom.DEFINITIONS_WRAP = AsnDefinitionsWrap.ALWAYS_WRAPPED.id
        custom.ASSIGN_POSITION = AsnAssignPosition.NEW_LINE.id

        assertEquals(
            "M DEFINITIONS\n    AUTOMATIC TAGS\n::= BEGIN\nEND",
            format("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN END"),
        )
    }

    /**
     * Use case: the object identifier in a line of its own, in one line and with one component per line, with
     * `DEFINITIONS` in the line of the module name.
     * Expected: the object identifier starts the line below the module name, without indent; the components stay
     * indented if they are wrapped; `DEFINITIONS` follows the closing brace.
     */
    fun testObjectIdentifierInNewLine() {
        custom.OID_POSITION = AsnOidPosition.NEW_LINE.id

        assertEquals(
            "M\n{ iso(1) 3 } DEFINITIONS ::= BEGIN\nEND",
            format("M { iso(1) 3 } DEFINITIONS ::= BEGIN END"),
        )

        custom.OID_WRAP = AsnOidWrap.WRAPPED.id

        assertEquals(
            "M\n{\n    iso(1)\n    3\n} DEFINITIONS ::= BEGIN\nEND",
            format("M { iso(1) 3 } DEFINITIONS ::= BEGIN END"),
        )
    }

    /**
     * Use case: the object identifier of a module header is in a line of its own in the source, with the default
     * setting (in the line of the module name), and a module without object identifier is formatted with the setting
     * "in a new line".
     * Expected: the object identifier is joined to the module name; without object identifier nothing is added.
     */
    fun testObjectIdentifierInTheLineOfTheModuleName() {
        assertEquals(
            "M { iso(1) 3 } DEFINITIONS ::= BEGIN\nEND",
            format("M\n{ iso(1) 3 }\nDEFINITIONS ::= BEGIN END"),
        )

        custom.OID_POSITION = AsnOidPosition.NEW_LINE.id

        assertEquals("M DEFINITIONS ::= BEGIN\nEND", format("M DEFINITIONS ::= BEGIN END"))
    }

    /**
     * Use case: the object identifier and `DEFINITIONS` both in a line of their own.
     * Expected: the module name, the object identifier and `DEFINITIONS` stand one below the other, all without indent.
     */
    fun testObjectIdentifierAndDefinitionsInNewLine() {
        custom.OID_POSITION = AsnOidPosition.NEW_LINE.id
        custom.DEFINITIONS_POSITION = AsnDefinitionsPosition.NEW_LINE.id

        assertEquals(
            "M\n{ iso(1) 3 }\nDEFINITIONS ::= BEGIN\nEND",
            format("M { iso(1) 3 } DEFINITIONS ::= BEGIN END"),
        )
    }

    /**
     * Use case: a comment between the module name and the object identifier, with the object identifier in a line of
     * its own.
     * Expected: the comment stays, nothing but whitespace changes, the result is stable.
     */
    fun testCommentBeforeTheObjectIdentifierInNewLine() {
        custom.OID_POSITION = AsnOidPosition.NEW_LINE.id

        val once = format("M -- name\n{ iso(1) 3 } DEFINITIONS ::= BEGIN END")

        assertTrue(once.contains("-- name"))
        assertEquals(once, format(once))
    }

    /**
     * Use case: a header is formatted twice, with every combination of the position and the layout of the object
     * identifier and the position of `DEFINITIONS`.
     * Expected: nothing changes any more.
     */
    fun testObjectIdentifierPositionIsIdempotent() {
        val text = "M { iso(1) 3 } DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN a INTEGER ::= 1 END"
        for (position in AsnOidPosition.entries) {
            for (wrap in AsnOidWrap.entries) {
                for (definitions in AsnDefinitionsPosition.entries) {
                    custom.OID_POSITION = position.id
                    custom.OID_WRAP = wrap.id
                    custom.DEFINITIONS_POSITION = definitions.id

                    val once = format(text)
                    val twice = format(once)

                    assertEquals("$position $wrap $definitions", once, twice)
                }
            }
        }
    }

    /**
     * Use case: option "one component per line" for the object identifier of the module header.
     * Expected: `{` ends the line of the module name, every component stands in a line of its own, indented, and `}`
     * starts a line, `DEFINITIONS` follows it.
     */
    fun testObjectIdentifierWrapped() {
        custom.OID_WRAP = AsnOidWrap.WRAPPED.id

        val result = format("M { iso(1) identified-organization(3) dod 6 } DEFINITIONS ::= BEGIN END")

        assertEquals(
            """
            M {
                iso(1)
                identified-organization(3)
                dod
                6
            } DEFINITIONS ::= BEGIN
            END
            """.trimIndent(),
            result,
        )
    }

    /**
     * Use case: the default object identifier layout for an object identifier written in several lines with odd
     * spaces, also between a name and its number.
     * Expected: it is joined to `{ iso(1) 3 dod 6 }`, a name and its number without a space in between.
     */
    fun testObjectIdentifierIsJoinedByDefault() {
        val result = format("M   {\n  iso (1)\n  3   dod\n 6 }  DEFINITIONS ::= BEGIN END")

        assertEquals("M { iso(1) 3 dod 6 } DEFINITIONS ::= BEGIN\nEND", result)
    }

    /**
     * Use case: option "in a new line after `::=`" with a header of one line.
     * Expected: `BEGIN` stands in a line of its own behind `::=`.
     */
    fun testBeginInNewLine() {
        custom.BEGIN_WRAP = AsnBeginWrap.NEW_LINE.id

        assertEquals(
            "M DEFINITIONS AUTOMATIC TAGS ::=\nBEGIN\nEND",
            format("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN END"),
        )
    }

    /**
     * Use case: option "in a new line after `::=`" together with a wrapped header.
     * Expected: `::=` and `BEGIN` stand in lines of their own, both without indent.
     */
    fun testBeginInNewLineWithWrappedHeader() {
        custom.BEGIN_WRAP = AsnBeginWrap.NEW_LINE.id
        custom.ASSIGN_POSITION = AsnAssignPosition.NEW_LINE.id

        assertEquals(
            "M DEFINITIONS\n    XER INSTRUCTIONS\n    AUTOMATIC TAGS\n::=\nBEGIN\nEND",
            format("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN END"),
        )
    }

    /**
     * Use case: the module body written in one line behind `BEGIN`.
     * Expected: every value assignment stands in a line of its own, indented by one indent (4 spaces), `END` in a line
     * of its own without indent.
     */
    fun testBodyIsIndentedAndOneAssignmentPerLine() {
        val result = format("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 b INTEGER ::= 2 END")

        assertEquals("M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\n    b INTEGER ::= 2\nEND", result)
    }

    /**
     * Use case: the indent size of the ASN.1 code style is changed to 2.
     * Expected: the value assignments are indented by 2 spaces.
     */
    fun testIndentSizeIsTaken() {
        settings.getCommonSettings(AsnLanguage).initIndentOptions().INDENT_SIZE = 2

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n  a INTEGER ::= 1\nEND",
            format("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 END"),
        )
    }

    /**
     * Use case: tab characters are switched on in the indent options.
     * Expected: the value assignments are indented with a tab.
     */
    fun testTabIndent() {
        val options = settings.getCommonSettings(AsnLanguage).initIndentOptions()
        options.USE_TAB_CHARACTER = true
        options.TAB_SIZE = 4
        options.INDENT_SIZE = 4

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n\ta INTEGER ::= 1\nEND",
            format("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 END"),
        )
    }

    /**
     * Use case: `::=` without any space around it, in the header and in a value assignment, with the default setting.
     * Expected: one space in front of and behind every `::=`.
     */
    fun testSpaceAroundAssignByDefault() {
        val result = format("M DEFINITIONS::=BEGIN a INTEGER::=1 END")

        assertEquals("M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\nEND", result)
    }

    /**
     * Use case: the setting "space around `::=`" is switched off.
     * Expected: no space around `::=` in the header and in a value assignment.
     */
    fun testNoSpaceAroundAssign() {
        custom.SPACE_AROUND_ASSIGN = false

        val result = format("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 END")

        assertEquals("M DEFINITIONS::=BEGIN\n    a INTEGER::=1\nEND", result)
    }

    /**
     * Use case: the setting "space around `::=`" is switched off and the header is wrapped, so `::=` starts a line.
     * Expected: `::=BEGIN` stands in the line of its own, no space before and none behind it.
     */
    fun testNoSpaceAroundAssignInWrappedHeader() {
        custom.SPACE_AROUND_ASSIGN = false
        custom.ASSIGN_POSITION = AsnAssignPosition.NEW_LINE.id

        val result = format("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN END")

        assertEquals("M DEFINITIONS\n    XER INSTRUCTIONS\n    AUTOMATIC TAGS\n::=BEGIN\nEND", result)
    }

    /**
     * Use case: a line comment between `DEFINITIONS` and the element behind it.
     * Expected: the comment stays in its line, nothing is joined to it (it would be part of the comment).
     */
    fun testLineCommentInHeaderKeepsLineBreak() {
        val result = format("M DEFINITIONS -- encoding\nAUTOMATIC TAGS ::= BEGIN END")

        assertEquals("M DEFINITIONS -- encoding\nAUTOMATIC TAGS ::= BEGIN\nEND", result)
    }

    /**
     * Use case: a line comment between the elements of a wrapped header.
     * Expected: the comment is indented like the elements and stays in its line.
     */
    fun testCommentsInWrappedHeader() {
        custom.ASSIGN_POSITION = AsnAssignPosition.NEW_LINE.id
        val result = format(
            "M DEFINITIONS XER INSTRUCTIONS\n-- tags\nAUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN END",
        )

        assertEquals(
            "M DEFINITIONS\n    XER INSTRUCTIONS\n    -- tags\n    AUTOMATIC TAGS\n    EXTENSIBILITY IMPLIED\n::= BEGIN\nEND",
            result,
        )
    }

    /**
     * Use case: comments in the module body: in a line of their own, behind a value assignment and in front of one.
     * Expected: they are indented like the value assignments and stay in their line.
     */
    fun testCommentsInBody() {
        val result = format(
            "M DEFINITIONS ::= BEGIN\n-- about a\na INTEGER ::= 1 -- trailing\n/* block */ b INTEGER ::= 2\nEND",
        )

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    -- about a\n    a INTEGER ::= 1 -- trailing\n    /* block */ b INTEGER ::= 2\nEND",
            result,
        )
    }

    /**
     * Use case: a string that spans two lines, with spaces inside, in the module body.
     * Expected: the string is not touched, only the value assignment around it is indented.
     */
    fun testStringIsNotChanged() {
        val result = format("M DEFINITIONS ::= BEGIN\na UTF8String ::= \"x   y\n     z  \"\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n    a UTF8String ::= \"x   y\n     z  \"\nEND", result)
    }

    /**
     * Use case: a `SEQUENCE` declaration and its value, spread over several lines without any indent, with the list of the
     * declaration always wrapped and the one of the value in one line.
     * Expected: the lines between the braces are indented by one more indent, the closing brace is not.
     */
    fun testBracesIndentTheirContent() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)

        val result = format("M DEFINITIONS ::= BEGIN\nx SEQUENCE {\na INTEGER,\nb INTEGER\n} ::= { a 1, b 2 }\nEND")

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    x SEQUENCE {\n        a INTEGER,\n        b INTEGER\n    } ::= { a 1, b 2 }\nEND",
            result,
        )
    }

    /**
     * Use case: three blank lines between two value assignments, with "keep blank lines" set to 1.
     * Expected: one blank line is left.
     */
    fun testBlankLinesAreLimited() {
        settings.getCommonSettings(AsnLanguage).KEEP_BLANK_LINES_IN_CODE = 1

        val result = format("M DEFINITIONS ::= BEGIN\na INTEGER ::= 1\n\n\n\nb INTEGER ::= 2\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\n\n    b INTEGER ::= 2\nEND", result)
    }

    /**
     * Use case: two modules written behind each other in one line.
     * Expected: every module starts in a line of its own.
     */
    fun testEveryModuleStartsInANewLine() {
        val result = format("A DEFINITIONS ::= BEGIN END B DEFINITIONS ::= BEGIN END")

        assertEquals("A DEFINITIONS ::= BEGIN\nEND\nB DEFINITIONS ::= BEGIN\nEND", result)
    }

    private val common
        get() = settings.getCommonSettings(AsnLanguage)

    /**
     * Use case: one blank line behind `BEGIN` and in front of `END`, written without any.
     * Expected: one blank line is inserted at both places, none inside the module body.
     */
    fun testBlankLineBehindBeginAndInFrontOfEnd() {
        custom.BLANK_LINES_AFTER_BEGIN = 1
        custom.BLANK_LINES_BEFORE_END = 1

        val result = format("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 b INTEGER ::= 2 END")

        assertEquals("M DEFINITIONS ::= BEGIN\n\n    a INTEGER ::= 1\n    b INTEGER ::= 2\n\nEND", result)
    }

    /**
     * Use case: a different number behind `BEGIN` than in front of `END` (2 and 3).
     * Expected: both numbers are taken, independently of each other.
     */
    fun testBlankLineCountsAreIndependent() {
        custom.BLANK_LINES_AFTER_BEGIN = 2
        custom.BLANK_LINES_BEFORE_END = 3

        val result = format("M DEFINITIONS ::= BEGIN\na INTEGER ::= 1\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n\n\n    a INTEGER ::= 1\n\n\n\nEND", result)
    }

    /**
     * Use case: 0 blank lines, written with some.
     * Expected: the blank lines are removed, `BEGIN` and `END` stand right at the module body.
     */
    fun testNoBlankLines() {
        val result = format("M DEFINITIONS ::= BEGIN\n\n\na INTEGER ::= 1\n\n\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\nEND", result)
    }

    /**
     * Use case: one blank line set, three written behind `BEGIN` and two in front of `END`, the switch for further
     * blank lines is off.
     * Expected: exactly one blank line is left at both places.
     */
    fun testFurtherBlankLinesAreRemovedIfSwitchedOff() {
        custom.KEEP_EXTRA_BLANK_LINES = false
        custom.BLANK_LINES_AFTER_BEGIN = 1
        custom.BLANK_LINES_BEFORE_END = 1

        val result = format("M DEFINITIONS ::= BEGIN\n\n\n\na INTEGER ::= 1\n\n\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n\n    a INTEGER ::= 1\n\nEND", result)
    }

    /**
     * Use case: one blank line set, three written behind `BEGIN` and two in front of `END`, the switch for further blank
     * lines is on.
     * Expected: the blank lines written stay as they are.
     */
    fun testFurtherBlankLinesAreKept() {
        custom.BLANK_LINES_AFTER_BEGIN = 1
        custom.BLANK_LINES_BEFORE_END = 1
        custom.KEEP_EXTRA_BLANK_LINES = true

        val result = format("M DEFINITIONS ::= BEGIN\n\n\n\na INTEGER ::= 1\n\n\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n\n\n\n    a INTEGER ::= 1\n\n\nEND", result)
    }

    /**
     * Use case: two blank lines set, one written behind `BEGIN` and none in front of `END`, the switch for further blank
     * lines is on.
     * Expected: the set number is the minimum: the missing blank lines are inserted.
     */
    fun testSetNumberIsTheMinimumIfFurtherBlankLinesAreKept() {
        custom.BLANK_LINES_AFTER_BEGIN = 2
        custom.BLANK_LINES_BEFORE_END = 2
        custom.KEEP_EXTRA_BLANK_LINES = true

        val result = format("M DEFINITIONS ::= BEGIN\n\na INTEGER ::= 1\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n\n\n    a INTEGER ::= 1\n\n\nEND", result)
    }

    /**
     * Use case: a number below 0 and a number above the limit of 10 in a settings file.
     * Expected: below 0 is taken as 0, above the limit as 10.
     */
    fun testBlankLineCountsAreLimited() {
        custom.BLANK_LINES_AFTER_BEGIN = -4
        custom.BLANK_LINES_BEFORE_END = 99

        val result = format("M DEFINITIONS ::= BEGIN\n\n\na INTEGER ::= 1\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\n" + "\n".repeat(10) + "END", result)
    }

    /**
     * Use case: a module without any value assignment, one blank line set behind `BEGIN` and in front of `END`.
     * Expected: `BEGIN` and `END` stand in lines of their own without a blank line between them: the numbers belong to
     * a module body.
     */
    fun testEmptyModuleHasNoBlankLine() {
        custom.BLANK_LINES_AFTER_BEGIN = 1
        custom.BLANK_LINES_BEFORE_END = 1

        assertEquals("M DEFINITIONS ::= BEGIN\nEND", format("M DEFINITIONS ::= BEGIN END"))
        assertEquals("M DEFINITIONS ::= BEGIN\nEND", format("M DEFINITIONS ::= BEGIN\n\n\nEND"))
    }

    /**
     * Use case: comments next to `BEGIN` and `END`: one in a line of its own behind `BEGIN`, one in front of `END`.
     * Expected: the blank line stands between `BEGIN` and the comment and between the comment and `END`; the comment
     * keeps its place in the body (indented like the value assignments).
     */
    fun testBlankLinesWithCommentsInLinesOfTheirOwn() {
        custom.BLANK_LINES_AFTER_BEGIN = 1
        custom.BLANK_LINES_BEFORE_END = 1

        val result = format("M DEFINITIONS ::= BEGIN\n-- first\na INTEGER ::= 1\n-- last\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN\n\n    -- first\n    a INTEGER ::= 1\n    -- last\n\nEND", result)
    }

    /**
     * Use case: a comment in the line of `BEGIN`.
     * Expected: the comment stays in the line of `BEGIN`, the blank line stands behind it.
     */
    fun testCommentInTheLineOfBeginStays() {
        custom.BLANK_LINES_AFTER_BEGIN = 1
        custom.BLANK_LINES_BEFORE_END = 1

        val result = format("M DEFINITIONS ::= BEGIN -- note\na INTEGER ::= 1\nEND")

        assertEquals("M DEFINITIONS ::= BEGIN -- note\n\n    a INTEGER ::= 1\n\nEND", result)
    }

    /**
     * Use case: `BEGIN` in a line of its own (option "in a new line after `::=`") with one blank line behind it.
     * Expected: the blank line stands behind `BEGIN`.
     */
    fun testBlankLineWithBeginInNewLine() {
        custom.BLANK_LINES_AFTER_BEGIN = 1
        custom.BEGIN_WRAP = AsnBeginWrap.NEW_LINE.id

        val result = format("M DEFINITIONS ::= BEGIN a INTEGER ::= 1 END")

        assertEquals("M DEFINITIONS ::=\nBEGIN\n\n    a INTEGER ::= 1\nEND", result)
    }

    /**
     * Use case: a module that is formatted already is formatted a second time, with 0 to 2 blank lines and the switch
     * for further blank lines on and off.
     * Expected: nothing changes any more.
     */
    fun testBlankLinesAreIdempotent() {
        val text = "M DEFINITIONS ::= BEGIN -- note\n\n\n-- first\na INTEGER ::= 1 -- trailing\n-- last\n\nEND"
        for (after in 0..2) {
            for (before in 0..2) {
                for (keep in listOf(true, false)) {
                    custom.BLANK_LINES_AFTER_BEGIN = after
                    custom.BLANK_LINES_BEFORE_END = before
                    custom.KEEP_EXTRA_BLANK_LINES = keep

                    val once = format(text)
                    val twice = format(once)

                    assertEquals("$after $before $keep", once, twice)
                }
            }
        }
    }

    /**
     * Use case: braces written without any space inside, in a structure and in its value, with the default settings.
     * Expected: a space stands behind every `{` and in front of every `}`.
     */
    fun testSpaceWithinBracesByDefault() {
        val result = format("M DEFINITIONS ::= BEGIN x SEQUENCE {a INTEGER} ::= {a 1} END")

        assertEquals("M DEFINITIONS ::= BEGIN\n    x SEQUENCE { a INTEGER } ::= { a 1 }\nEND", result)
    }

    /**
     * Use case: the setting "space within braces" is switched off, the object identifier of the header and a value
     * are written with spaces inside.
     * Expected: no space behind `{` and in front of `}`, in the header and in the body.
     */
    fun testNoSpaceWithinBraces() {
        common.SPACE_WITHIN_BRACES = false

        val result = format("M { iso(1) 3 } DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER } ::= { a 1 } END")

        assertEquals("M {iso(1) 3} DEFINITIONS ::= BEGIN\n    x SEQUENCE {a INTEGER} ::= {a 1}\nEND", result)
    }

    /**
     * Use case: parentheses written with spaces inside, in the module header and in a constraint, with the default
     * settings.
     * Expected: no space behind `(` and in front of `)`.
     */
    fun testNoSpaceWithinParenthesesByDefault() {
        val result = format("M { iso ( 1 ) 3 } DEFINITIONS ::= BEGIN k INTEGER ( 1..10 ) ::= 5 END")

        assertEquals("M { iso(1) 3 } DEFINITIONS ::= BEGIN\n    k INTEGER (1..10) ::= 5\nEND", result)
    }

    /**
     * Use case: the setting "space within parentheses" is switched on.
     * Expected: a space stands behind every `(` and in front of every `)`, also in the name and number form of the
     * object identifier (`iso( 1 )`) and in a constraint.
     */
    fun testSpaceWithinParentheses() {
        common.SPACE_WITHIN_PARENTHESES = true

        val result = format("M { iso(1) 3 } DEFINITIONS ::= BEGIN k INTEGER (1..10) ::= 5 END")

        assertEquals("M { iso( 1 ) 3 } DEFINITIONS ::= BEGIN\n    k INTEGER ( 1..10 ) ::= 5\nEND", result)
    }

    /**
     * Use case: two braces in a row, in the value of a list of structures, with the default settings.
     * Expected: they follow the space within braces, a space stands between `{ {` and between `} }`.
     */
    fun testBracesInARowFollowTheSpaceWithinBraces() {
        val result = format("M DEFINITIONS ::= BEGIN p SEQUENCE OF OBJECT IDENTIFIER ::= {{1 2}, {iso standard}} END")

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    p SEQUENCE OF OBJECT IDENTIFIER ::= { { 1 2 }, { iso standard } }\nEND",
            result,
        )
    }

    /**
     * Use case: two braces in a row, with the setting "space within braces" switched off.
     * Expected: no space between `{{` and between `}}`.
     */
    fun testBracesInARowWithoutSpace() {
        common.SPACE_WITHIN_BRACES = false

        val result = format("M DEFINITIONS ::= BEGIN p SEQUENCE OF OBJECT IDENTIFIER ::= { { 1 2 }, { iso standard } } END")

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    p SEQUENCE OF OBJECT IDENTIFIER ::= {{1 2}, {iso standard}}\nEND",
            result,
        )
    }

    /**
     * Use case: two parentheses in a row with the setting "space within parentheses" switched on, a brace and a
     * parenthesis in a row (`{ a INTEGER ( 1..2 ) }`) with both settings on.
     * Expected: the parentheses follow their own setting, `)` and `}` in a row follow the one of the outer brace.
     */
    fun testMixedBracketsFollowTheOuterOne() {
        common.SPACE_WITHIN_PARENTHESES = true

        val result = format("M DEFINITIONS ::= BEGIN x SEQUENCE {a INTEGER (1..2)} ::= {a 1} END")

        assertEquals("M DEFINITIONS ::= BEGIN\n    x SEQUENCE { a INTEGER ( 1..2 ) } ::= { a 1 }\nEND", result)
    }

    /**
     * Use case: empty braces written without and with a space, with the default settings.
     * Expected: a space stands between them, `{ }`.
     */
    fun testEmptyBracesHaveASpaceByDefault() {
        val result = format("M DEFINITIONS ::= BEGIN x SEQUENCE {} ::= {  } END")

        assertEquals("M DEFINITIONS ::= BEGIN\n    x SEQUENCE { } ::= { }\nEND", result)
    }

    /**
     * Use case: the setting "space within empty braces" is switched off while the space within braces stays on.
     * Expected: empty braces are `{}`, braces with content have their spaces; the setting for empty braces wins.
     */
    fun testEmptyBracesWithoutSpace() {
        custom.SPACE_IN_EMPTY_BRACES = false

        val result = format("M DEFINITIONS ::= BEGIN x SEQUENCE { } ::= {a 1} END")

        assertEquals("M DEFINITIONS ::= BEGIN\n    x SEQUENCE {} ::= { a 1 }\nEND", result)
    }

    /**
     * Use case: empty parentheses written with and without a space, with the default settings and with the setting
     * "space within parentheses" switched on.
     * Expected: no space between them, `()`, in both cases; the setting for empty parentheses wins.
     */
    fun testEmptyParenthesesHaveNoSpaceByDefault() {
        assertEquals("M DEFINITIONS ::= BEGIN\n    k INTEGER () ::= 5\nEND", format("M DEFINITIONS ::= BEGIN k INTEGER ( ) ::= 5 END"))

        common.SPACE_WITHIN_PARENTHESES = true

        assertEquals("M DEFINITIONS ::= BEGIN\n    k INTEGER () ::= 5\nEND", format("M DEFINITIONS ::= BEGIN k INTEGER ( ) ::= 5 END"))
    }

    /**
     * Use case: the setting "space within empty parentheses" is switched on.
     * Expected: empty parentheses are `( )`.
     */
    fun testEmptyParenthesesWithSpace() {
        custom.SPACE_IN_EMPTY_PARENTHESES = true

        assertEquals("M DEFINITIONS ::= BEGIN\n    k INTEGER ( ) ::= 5\nEND", format("M DEFINITIONS ::= BEGIN k INTEGER () ::= 5 END"))
    }

    /**
     * Use case: a line break behind `{` and in front of `}`, with and without a trailing space in front of the break, with
     * the lists of the structure and of its value always wrapped.
     * Expected: the line breaks stay, no space is added at the end of a line.
     */
    fun testLineBreaksNextToBracesStay() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        custom.setListWrap(AsnListGroup.STRUCTURE_VALUE, AsnListWrap.ALWAYS_WRAPPED)

        val result = format("M DEFINITIONS ::= BEGIN\nx SEQUENCE { \na INTEGER\n} ::= {\n a 1 \n}\nEND")

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    x SEQUENCE {\n        a INTEGER\n    } ::= {\n        a 1\n    }\nEND",
            result,
        )
    }

    /**
     * Use case: the object identifier of the module header is wrapped, the space within braces is switched on and off.
     * Expected: `{` ends its line and `}` starts one in both cases, no space stands at the end of the line.
     */
    fun testWrappedObjectIdentifierIgnoresTheSpaceWithinBraces() {
        custom.OID_WRAP = AsnOidWrap.WRAPPED.id
        val expected = "M {\n    iso(1)\n    3\n} DEFINITIONS ::= BEGIN\nEND"

        for (space in listOf(true, false)) {
            common.SPACE_WITHIN_BRACES = space

            assertEquals("$space", expected, format("M { iso(1) 3 } DEFINITIONS ::= BEGIN END"))
        }
    }

    /**
     * Use case: a block comment directly behind `{` and in front of `}`.
     * Expected: a space stands between the comment and the brace, the comment stays where it is.
     */
    fun testCommentNextToBraces() {
        common.SPACE_WITHIN_BRACES = false

        val result = format("M DEFINITIONS ::= BEGIN v T ::= {/* c */a 1/* d */} END")

        assertEquals("M DEFINITIONS ::= BEGIN\n    v T ::= { /* c */ a 1 /* d */ }\nEND", result)
    }

    private fun space(on: Boolean): String = if (on) " " else ""

    private fun withoutIndent(text: String): String = text.lines().joinToString("\n") { it.trimStart() }

    /**
     * Use case: single braces and parentheses, an opening and a closing one each, written tight and written with many
     * spaces inside, with every combination of the settings "space within braces" and "space within parentheses".
     * Expected: the result depends on the settings only, a space behind every opening and in front of every closing
     * brace or parenthesis exactly if the setting of its kind is on, never two.
     */
    fun testSimpleBracketsMatrix() {
        val tight = "M DEFINITIONS ::= BEGIN x SEQUENCE {a INTEGER (1..2)} ::= {a 1} END"
        val loose = "M DEFINITIONS ::= BEGIN x SEQUENCE {   a INTEGER (   1..2   )   } ::= {   a 1   } END"
        for (braces in listOf(true, false)) {
            for (parentheses in listOf(true, false)) {
                common.SPACE_WITHIN_BRACES = braces
                common.SPACE_WITHIN_PARENTHESES = parentheses
                val b = space(braces)
                val p = space(parentheses)
                val expected = "M DEFINITIONS ::= BEGIN\n    x SEQUENCE {${b}a INTEGER (${p}1..2${p})$b} ::= {${b}a 1$b}\nEND"

                assertEquals("tight $braces $parentheses", expected, format(tight))
                assertEquals("loose $braces $parentheses", expected, format(loose))
            }
        }
    }

    /**
     * Use case: two braces in a row (`{ {` and `} }`) in the list of two object identifiers, with every combination of
     * the settings "space within braces" and "space before braces", written tight and written loose.
     * Expected: the space between the two opening and between the two closing braces is the one within braces, the
     * space before a brace never adds a second space.
     */
    fun testBracesInARowMatrix() {
        for (within in listOf(true, false)) {
            for (before in listOf(true, false)) {
                common.SPACE_WITHIN_BRACES = within
                custom.SPACE_BEFORE_BRACES = before
                val s = space(within)
                fun brace(inner: String) = "{$s$inner$s}"
                val expected = "M DEFINITIONS ::= BEGIN\n    p SEQUENCE OF OBJECT IDENTIFIER ::= ${brace(brace("1 2") + ", " + brace("3"))}\nEND"

                for (input in listOf("{{1 2}, {3}}", "{ {  1 2  }, {  3  }   }")) {
                    assertEquals(
                        "$input $within $before",
                        expected,
                        format("M DEFINITIONS ::= BEGIN p SEQUENCE OF OBJECT IDENTIFIER ::= $input END"),
                    )
                }
            }
        }
    }

    /**
     * Use case: two parentheses in a row (`( (` and `) )`) in a constraint of two ranges, with every combination of the
     * settings "space within parentheses" and "space before the parentheses of a constraint", written tight and loose.
     * Expected: the space between the two opening and between the two closing parentheses is the one within
     * parentheses, the space before the constraint only stands in front of the outer parenthesis.
     */
    fun testParenthesesInARowMatrix() {
        for (within in listOf(true, false)) {
            for (before in listOf(true, false)) {
                common.SPACE_WITHIN_PARENTHESES = within
                custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES = before
                val s = space(within)
                val expected = "M DEFINITIONS ::= BEGIN\n    k INTEGER${space(before)}($s($s" + "1..2$s) | ($s" + "3..4$s)$s) ::= 1\nEND"

                for (input in listOf("k INTEGER((1..2) | (3..4)) ::= 1", "k INTEGER (  (  1..2  ) | (  3..4  )  ) ::= 1")) {
                    assertEquals("$input $within $before", expected, format("M DEFINITIONS ::= BEGIN $input END"))
                }
            }
        }
    }

    /**
     * Use case: an opening brace at the start of a line (behind the type) and a closing brace at the start of a line, in a
     * structure and in its value, both lists always wrapped, with the setting "space before braces" on and off.
     * Expected: the line break in front of the brace of the type stays, a brace at the start of a line has no space in front
     * of it (the indent is all there is), the content of both lists stands in lines of its own, no space stands at the end
     * of a line.
     */
    fun testBracesAtTheStartOfALine() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        custom.setListWrap(AsnListGroup.STRUCTURE_VALUE, AsnListWrap.ALWAYS_WRAPPED)
        for (before in listOf(true, false)) {
            custom.SPACE_BEFORE_BRACES = before

            val result = format("M DEFINITIONS ::= BEGIN\nx SEQUENCE\n{a INTEGER\n} ::= {\na 1 }\nEND")

            assertEquals(
                "$before",
                "M DEFINITIONS ::= BEGIN\nx SEQUENCE\n{\na INTEGER\n} ::= {\na 1\n}\nEND",
                withoutIndent(result),
            )
        }
    }

    /**
     * Use case: two braces in a row, each at the start of its own line, in the list of two object identifiers (always
     * wrapped, the object identifiers in one line), with the setting "space within braces" on and off.
     * Expected: the line breaks stay, an opening and a closing brace at the start of a line have no space in front of
     * it, the braces inside the lines have their space within the braces.
     */
    fun testBracesInARowAtTheStartOfALine() {
        custom.setListWrap(AsnListGroup.STRUCTURE_VALUE, AsnListWrap.ALWAYS_WRAPPED)
        for (within in listOf(true, false)) {
            common.SPACE_WITHIN_BRACES = within
            val s = space(within)

            val result = format("M DEFINITIONS ::= BEGIN\np SEQUENCE OF OBJECT IDENTIFIER ::= {\n{1 2},\n{3}\n}\nEND")

            assertEquals(
                "$within",
                "M DEFINITIONS ::= BEGIN\np SEQUENCE OF OBJECT IDENTIFIER ::= {\n{${s}1 2$s},\n{${s}3$s}\n}\nEND",
                withoutIndent(result),
            )
        }
    }

    /**
     * Use case: an opening and a closing parenthesis at the start of a line, an opening parenthesis at the end of a
     * line, with every combination of the settings "space within parentheses" and "space before the parentheses of a
     * constraint".
     * Expected: the line breaks stay, a parenthesis at the start of a line has no space in front of it, no space stands
     * at the end of a line, the space within the parentheses is only set on the same line.
     */
    fun testParenthesesAtTheStartOfALine() {
        for (within in listOf(true, false)) {
            for (before in listOf(true, false)) {
                common.SPACE_WITHIN_PARENTHESES = within
                custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES = before
                val p = space(within)

                val onNewLine = format("M DEFINITIONS ::= BEGIN\nk INTEGER\n(1..2\n) ::= 1\nEND")
                val inARow = format("M DEFINITIONS ::= BEGIN\nk INTEGER (\n(1..2) | (3..4)\n) ::= 1\nEND")

                assertEquals(
                    "$within $before",
                    "M DEFINITIONS ::= BEGIN\nk INTEGER\n($p" + "1..2\n) ::= 1\nEND",
                    withoutIndent(onNewLine),
                )
                assertEquals(
                    "$within $before",
                    "M DEFINITIONS ::= BEGIN\nk INTEGER" + space(before) + "(\n($p" + "1..2$p) | ($p" + "3..4$p)\n) ::= 1\nEND",
                    withoutIndent(inARow),
                )
            }
        }
    }

    /**
     * Use case: braces of a type (`SEQUENCE{`), of a value behind the name of a component (`ids{1 2}`) and of the object
     * identifier of the module header (`M{`), with the setting "space before braces" on and off.
     * Expected: braces behave the same everywhere, a space stands in front of every opening brace exactly if the
     * setting is on; the brace of the value behind `::=` is not affected, there the space around `::=` decides.
     */
    fun testSpaceBeforeBraces() {
        for (before in listOf(true, false)) {
            custom.SPACE_BEFORE_BRACES = before
            val s = space(before)

            val result = format("M{iso(1) 3} DEFINITIONS ::= BEGIN x SEQUENCE{ids OBJECT IDENTIFIER} ::= {ids{1 2}} END")

            assertEquals(
                "$before",
                "M$s{ iso(1) 3 } DEFINITIONS ::= BEGIN\n    x SEQUENCE$s{ ids OBJECT IDENTIFIER } ::= { ids$s{ 1 2 } }\nEND",
                result,
            )
        }
    }

    /**
     * Use case: the parentheses of a constraint (`INTEGER(1..10)`, `INTEGER (1..10)`), with the setting "space before the
     * parentheses of a constraint" on and off.
     * Expected: a space stands in front of the opening parenthesis exactly if the setting is on.
     */
    fun testSpaceBeforeConstraintParentheses() {
        for (before in listOf(true, false)) {
            custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES = before

            for (input in listOf("k INTEGER(1..10) ::= 5", "k INTEGER   (1..10) ::= 5")) {
                assertEquals(
                    "$input $before",
                    "M DEFINITIONS ::= BEGIN\n    k INTEGER${space(before)}(1..10) ::= 5\nEND",
                    format("M DEFINITIONS ::= BEGIN $input END"),
                )
            }
        }
    }

    /**
     * Use case: the parentheses of a name with its number (`iso(1)` in the object identifier of the module header,
     * `red(0)` in an enumeration), with the setting "space before the parentheses of a named number" on and off.
     * Expected: a space stands in front of the opening parenthesis exactly if the setting is on.
     */
    fun testSpaceBeforeNumberParentheses() {
        for (before in listOf(true, false)) {
            custom.SPACE_BEFORE_NUMBER_PARENTHESES = before
            val s = space(before)

            val result = format("M {iso(1) 3} DEFINITIONS ::= BEGIN e ENUMERATED {red (0), blue(1)} ::= red END")

            assertEquals(
                "$before",
                "M { iso$s(1) 3 } DEFINITIONS ::= BEGIN\n    e ENUMERATED { red$s(0), blue$s(1) } ::= red\nEND",
                result,
            )
        }
    }

    /**
     * Use case: the defaults of the four settings in front of an opening brace or parenthesis.
     * Expected: a space in front of the braces of a type and of a constraint, none in front of the parentheses of a
     * named number.
     */
    fun testSpaceBeforeOpeningBracketsByDefault() {
        val result = format("M DEFINITIONS ::= BEGIN x SEQUENCE{a INTEGER(1..2)} ::= {a 1} e ENUMERATED {red (0)} ::= red END")

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    x SEQUENCE { a INTEGER (1..2) } ::= { a 1 }\n    e ENUMERATED { red(0) } ::= red\nEND",
            result,
        )
    }

    /**
     * Use case: a module with every kind of opening bracket is formatted twice, with every combination of the three
     * settings in front of an opening brace or parenthesis.
     * Expected: nothing changes any more.
     */
    fun testSpaceBeforeOpeningBracketsIsIdempotent() {
        val text = "M {iso (1) 3} DEFINITIONS ::= BEGIN x SEQUENCE{a INTEGER(1..2)} ::= {a 1} e ENUMERATED {red (0)} ::= red " +
            "p SEQUENCE OF OBJECT IDENTIFIER ::= {{1 2},{3}} END"
        for (brace in listOf(true, false)) {
            for (constraint in listOf(true, false)) {
                for (number in listOf(true, false)) {
                    custom.SPACE_BEFORE_BRACES = brace
                    custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES = constraint
                    custom.SPACE_BEFORE_NUMBER_PARENTHESES = number

                    val once = format(text)
                    val twice = format(once)

                    assertEquals("$brace $constraint $number", once, twice)
                }
            }
        }
    }

    /**
     * Use case: a module with braces, parentheses and empty pairs is formatted twice, with every combination of the
     * four bracket options.
     * Expected: nothing changes any more.
     */
    fun testBracketFormattingIsIdempotent() {
        val text = "M {iso( 1 ) 3} DEFINITIONS ::= BEGIN a SEQUENCE {} ::= { } b INTEGER ( ) ::= 1 " +
            "c SEQUENCE {x INTEGER (1..2)} ::= {x 1} d SEQUENCE OF OBJECT IDENTIFIER ::= {{1 2}, {3}} END"
        for (braces in listOf(true, false)) {
            for (parentheses in listOf(true, false)) {
                for (emptyBraces in listOf(true, false)) {
                    for (emptyParentheses in listOf(true, false)) {
                        common.SPACE_WITHIN_BRACES = braces
                        common.SPACE_WITHIN_PARENTHESES = parentheses
                        custom.SPACE_IN_EMPTY_BRACES = emptyBraces
                        custom.SPACE_IN_EMPTY_PARENTHESES = emptyParentheses

                        val once = format(text)
                        val twice = format(once)

                        assertEquals("$braces $parentheses $emptyBraces $emptyParentheses", once, twice)
                    }
                }
            }
        }
    }

    /**
     * Use case: a module that is formatted already is formatted a second time, with every combination of the
     * header options.
     * Expected: nothing changes any more.
     */
    fun testFormattingIsIdempotent() {
        val text = "M { iso(1) 3 } DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN a INTEGER ::= 1 -- c\nEND"
        for (oid in AsnOidWrap.entries) {
            for (definitions in AsnDefinitionsWrap.entries) {
                for (begin in AsnBeginWrap.entries) {
                    for (space in listOf(true, false)) {
                        custom.OID_WRAP = oid.id
                        custom.DEFINITIONS_WRAP = definitions.id
                        custom.BEGIN_WRAP = begin.id
                        custom.SPACE_AROUND_ASSIGN = space

                        val once = format(text)
                        val twice = format(once)

                        assertEquals("$oid $definitions $begin $space", once, twice)
                    }
                }
            }
        }
    }

    private fun setWrap(group: AsnListGroup, wrap: AsnListWrap, count: Int = 3) {
        custom.setListWrap(group, wrap)
        custom.setListWrapCount(group, count)
    }

    private fun module(body: String): String = "M DEFINITIONS ::= BEGIN $body END"

    /**
     * Use case: the components of a `SEQUENCE` written in one line, the layout of the structures set to "always wrapped".
     * Expected: `{` ends the line, every component stands in a line of its own, indented, `}` starts a line; the value
     * behind `::=` stays in one line because its group is set to one line.
     */
    fun testStructureTypeAlwaysWrapped() {
        setWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)

        val result = format(module("x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 }"))

        assertEquals("M DEFINITIONS ::= BEGIN\n    x SEQUENCE {\n        a INTEGER,\n        b INTEGER\n    } ::= { a 1, b 2 }\nEND", result)
    }

    /**
     * Use case: `SEQUENCE`, `SET` and `CHOICE`, written in one line, with the layout "always wrapped".
     * Expected: all three are wrapped, they share one setting.
     */
    fun testStructureTypeCoversSequenceSetAndChoice() {
        setWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)

        val result = format(module("a SEQUENCE { x INTEGER } ::= { x 1 } b SET { x INTEGER } ::= { x 1 } c CHOICE { x INTEGER } ::= x: 1"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    a SEQUENCE {\n        x INTEGER\n    } ::= { x 1 }\n    b SET {\n        x INTEGER\n    } ::= { x 1 }\n" +
                "    c CHOICE {\n        x INTEGER\n    } ::= x: 1\nEND",
            result,
        )
    }

    /**
     * Use case: a `SEQUENCE` spread over many lines, with the layout "always in one line".
     * Expected: the whole structure, also the nested one, is joined to one line, with the spaces of the settings.
     */
    fun testStructureTypeSingleLineJoinsNestedLists() {
        val result = format(module("x SEQUENCE {\n a SEQUENCE {\n b INTEGER\n },\n c INTEGER\n} ::= {\n a {\n b 1\n },\n c 2\n}"))

        assertEquals("M DEFINITIONS ::= BEGIN\n    x SEQUENCE { a SEQUENCE { b INTEGER }, c INTEGER } ::= { a { b 1 }, c 2 }\nEND", result)
    }

    /**
     * Use case: a structure inside a structure, both wrapped, with the layout "always wrapped".
     * Expected: every list is wrapped and indented one more than the one around it.
     */
    fun testNestedStructuresAreWrapped() {
        setWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)

        val result = format(module("x SEQUENCE { a SEQUENCE { b INTEGER }, c INTEGER } ::= { a { b 1 }, c 2 }"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    x SEQUENCE {\n        a SEQUENCE {\n            b INTEGER\n        },\n        c INTEGER\n    } ::= { a { b 1 }, c 2 }\nEND",
            result,
        )
    }

    /**
     * Use case: lists with 2, 3 and 4 elements and the layout "wrap above 3 elements" (the number set).
     * Expected: the lists with 2 and 3 elements stay in one line, the one with 4 elements is wrapped (all of it).
     */
    fun testWrapAboveCountBoundaries() {
        setWrap(AsnListGroup.ENUMERATED_TYPE, AsnListWrap.WRAP_ABOVE_COUNT, 3)

        assertEquals("M DEFINITIONS ::= BEGIN\n    e ENUMERATED { a, b } ::= a\nEND", format(module("e ENUMERATED { a, b } ::= a")))
        assertEquals("M DEFINITIONS ::= BEGIN\n    e ENUMERATED { a, b, c } ::= a\nEND", format(module("e ENUMERATED { a, b, c } ::= a")))
        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    e ENUMERATED {\n        a,\n        b,\n        c,\n        d\n    } ::= a\nEND",
            format(module("e ENUMERATED { a, b, c, d } ::= a")),
        )
    }

    /**
     * Use case: the number above which a list is wrapped is 1, with a list of one and of two elements.
     * Expected: one element stays in the line, two are wrapped.
     */
    fun testWrapAboveOneElement() {
        setWrap(AsnListGroup.ENUMERATED_TYPE, AsnListWrap.WRAP_ABOVE_COUNT, 1)

        assertEquals("M DEFINITIONS ::= BEGIN\n    e ENUMERATED { a } ::= a\nEND", format(module("e ENUMERATED { a } ::= a")))
        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    e ENUMERATED {\n        a,\n        b\n    } ::= a\nEND",
            format(module("e ENUMERATED { a, b } ::= a")),
        )
    }

    /**
     * Use case: an empty list in every layout, also "always wrapped".
     * Expected: an empty list is never wrapped, it is `{ }`.
     */
    fun testEmptyListIsNeverWrapped() {
        for (wrap in AsnListWrap.entries) {
            setWrap(AsnListGroup.STRUCTURE_TYPE, wrap, 1)
            setWrap(AsnListGroup.STRUCTURE_VALUE, wrap, 1)

            assertEquals("$wrap", "M DEFINITIONS ::= BEGIN\n    x SEQUENCE { } ::= { }\nEND", format(module("x SEQUENCE {\n} ::= {\n}")))
        }
    }

    /**
     * Use case: the names of a `BIT STRING` and its value, 4 elements each, with the defaults of the plugin (wrapped above 3
     * elements) for both.
     * Expected: the type and the value are wrapped, their groups are set independently of each other.
     */
    fun testBitStringTypeAndValueAreWrappedByDefault() {
        setWrap(AsnListGroup.BIT_STRING_TYPE, AsnListWrap.WRAP_ABOVE_COUNT, 3)
        setWrap(AsnListGroup.BIT_STRING_VALUE, AsnListWrap.WRAP_ABOVE_COUNT, 3)

        val result = format(module("f BIT STRING { a(0), b(1), c(2), d(3) } ::= { a, b, c, d }"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    f BIT STRING {\n        a(0),\n        b(1),\n        c(2),\n        d(3)\n    } ::= {\n        a,\n        b,\n        c,\n        d\n    }\nEND",
            result,
        )
    }

    /**
     * Use case: the same `BIT STRING` with the type set to one line and the value set to always wrapped, and the other way
     * round.
     * Expected: every group follows its own setting.
     */
    fun testBitStringTypeAndValueAreIndependent() {
        setWrap(AsnListGroup.BIT_STRING_TYPE, AsnListWrap.SINGLE_LINE)
        setWrap(AsnListGroup.BIT_STRING_VALUE, AsnListWrap.ALWAYS_WRAPPED)

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    f BIT STRING { a(0), b(1) } ::= {\n        a,\n        b\n    }\nEND",
            format(module("f BIT STRING { a(0), b(1) } ::= { a, b }")),
        )

        setWrap(AsnListGroup.BIT_STRING_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        setWrap(AsnListGroup.BIT_STRING_VALUE, AsnListWrap.SINGLE_LINE)

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    f BIT STRING {\n        a(0),\n        b(1)\n    } ::= { a, b }\nEND",
            format(module("f BIT STRING { a(0), b(1) } ::= { a, b }")),
        )
    }

    /**
     * Use case: the object identifier value written tight and with odd spaces, with the default layout (one line).
     * Expected: one line, a space between the arcs, a name and its number without a space in between.
     */
    fun testObjectIdentifierValueIsOneLineByDefault() {
        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    p OBJECT IDENTIFIER ::= { iso(1) member-body(2) 840 }\nEND",
            format(module("p OBJECT IDENTIFIER ::= {iso (1)\n   member-body(2)   840}")),
        )
    }

    /**
     * Use case: the object identifier value with the layout "always wrapped".
     * Expected: one arc per line, indented, `}` in a line of its own; there are no commas between arcs.
     */
    fun testObjectIdentifierValueAlwaysWrapped() {
        setWrap(AsnListGroup.OID_VALUE, AsnListWrap.ALWAYS_WRAPPED)

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    p OBJECT IDENTIFIER ::= {\n        iso(1)\n        member-body(2)\n        840\n    }\nEND",
            format(module("p OBJECT IDENTIFIER ::= { iso(1) member-body(2) 840 }")),
        )
    }

    /**
     * Use case: the object identifier of the module header wrapped and the one of a value in one line, and the other way
     * round.
     * Expected: both are set independently of each other.
     */
    fun testObjectIdentifiersOfHeaderAndValueAreIndependent() {
        custom.OID_WRAP = AsnOidWrap.WRAPPED.id
        setWrap(AsnListGroup.OID_VALUE, AsnListWrap.SINGLE_LINE)

        assertEquals(
            "M {\n    iso(1)\n    3\n} DEFINITIONS ::= BEGIN\n    p OBJECT IDENTIFIER ::= { iso(1) 3 }\nEND",
            format("M { iso(1) 3 } DEFINITIONS ::= BEGIN p OBJECT IDENTIFIER ::= { iso(1) 3 } END"),
        )

        custom.OID_WRAP = AsnOidWrap.SINGLE_LINE.id
        setWrap(AsnListGroup.OID_VALUE, AsnListWrap.ALWAYS_WRAPPED)

        assertEquals(
            "M { iso(1) 3 } DEFINITIONS ::= BEGIN\n    p OBJECT IDENTIFIER ::= {\n        iso(1)\n        3\n    }\nEND",
            format("M { iso(1) 3 } DEFINITIONS ::= BEGIN p OBJECT IDENTIFIER ::= { iso(1) 3 } END"),
        )
    }

    /**
     * Use case: the values of a `SEQUENCE`, of a `SEQUENCE OF` and a value in a list, with the layout "always wrapped" for
     * values of structures.
     * Expected: every list of values is wrapped, the nested ones too; the entries of a `SEQUENCE OF` are one per line.
     */
    fun testStructureValuesAlwaysWrapped() {
        setWrap(AsnListGroup.STRUCTURE_VALUE, AsnListWrap.ALWAYS_WRAPPED)

        val result = format(module("s SEQUENCE { a INTEGER, b SEQUENCE OF INTEGER } ::= { a 1, b { 2, 3 } }"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    s SEQUENCE { a INTEGER, b SEQUENCE OF INTEGER } ::= {\n        a 1,\n        b {\n            2,\n            3\n        }\n    }\nEND",
            result,
        )
    }

    /**
     * Use case: a structure type and its value set differently: the type wrapped, the value in one line, and the other way
     * round.
     * Expected: every group follows its own setting.
     */
    fun testStructureTypeAndValueAreIndependent() {
        setWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.SINGLE_LINE)
        setWrap(AsnListGroup.STRUCTURE_VALUE, AsnListWrap.ALWAYS_WRAPPED)

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    x SEQUENCE { a INTEGER, b INTEGER } ::= {\n        a 1,\n        b 2\n    }\nEND",
            format(module("x SEQUENCE { a INTEGER, b INTEGER } ::= { a 1, b 2 }")),
        )
    }

    /**
     * Use case: values behind `DEFAULT` in a component list: a structure value, a bit string value and an empty value, with
     * the structure values always wrapped and the bit string values wrapped above 3 elements.
     * Expected: the values behind `DEFAULT` follow the group of their kind, as they do behind `::=`; the outer list is in
     * one line, so its wrapped values are indented relative to the value assignment.
     */
    fun testValuesBehindDefaultFollowTheirGroup() {
        setWrap(AsnListGroup.STRUCTURE_VALUE, AsnListWrap.ALWAYS_WRAPPED)
        setWrap(AsnListGroup.BIT_STRING_VALUE, AsnListWrap.WRAP_ABOVE_COUNT, 3)

        val result = format(
            module(
                "x SEQUENCE { s SEQUENCE { n INTEGER } DEFAULT { n 1 }, b BIT STRING { p(0), q(1), r(2), t(3) } DEFAULT { p, q, r, t }, " +
                    "e SEQUENCE { } DEFAULT { } } ::= { }",
            ),
        )

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    x SEQUENCE { s SEQUENCE { n INTEGER } DEFAULT {\n        n 1\n    }, " +
                "b BIT STRING { p(0), q(1), r(2), t(3) } DEFAULT {\n        p,\n        q,\n        r,\n        t\n    }, " +
                "e SEQUENCE { } DEFAULT { } } ::= { }\nEND",
            result,
        )
    }

    /**
     * Use case: a `WITH COMPONENTS` constraint with the layout "wrap above 1 element", with two
     * components and with `...` in front of them.
     * Expected: the list is wrapped, `...,` counts as an element and stands in a line of its own.
     */
    fun testWithComponentsIsWrappedAboveOneElement() {
        setWrap(AsnListGroup.WITH_COMPONENTS, AsnListWrap.WRAP_ABOVE_COUNT, 1)

        val result = format(module("t SEQUENCE { id INTEGER, note UTF8String } (WITH COMPONENTS { ..., id (0..9), note PRESENT }) ::= { id 1 }"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    t SEQUENCE { id INTEGER, note UTF8String } (WITH COMPONENTS {\n        ...,\n        id (0..9),\n        note PRESENT\n    }) ::= { id 1 }\nEND",
            result,
        )
    }

    /**
     * Use case: a `WITH COMPONENTS` constraint with a single component and the layout "wrap above 1 element", and with the
     * layout "always in one line" for a longer one.
     * Expected: one component stays in the line, the layout "always in one line" joins the list.
     */
    fun testWithComponentsWithOneElementAndSingleLine() {
        setWrap(AsnListGroup.WITH_COMPONENTS, AsnListWrap.WRAP_ABOVE_COUNT, 1)

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    t SEQUENCE { id INTEGER } (WITH COMPONENTS { id PRESENT }) ::= { id 1 }\nEND",
            format(module("t SEQUENCE { id INTEGER } (WITH COMPONENTS { id PRESENT }) ::= { id 1 }")),
        )

        setWrap(AsnListGroup.WITH_COMPONENTS, AsnListWrap.SINGLE_LINE)

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    t SEQUENCE { id INTEGER, n INTEGER } (WITH COMPONENTS { id PRESENT, n ABSENT }) ::= { id 1 }\nEND",
            format(module("t SEQUENCE { id INTEGER, n INTEGER } (WITH COMPONENTS {\n id PRESENT,\n n ABSENT\n}) ::= { id 1 }")),
        )
    }

    /**
     * Use case: a line comment behind a comma in a list that is set to one line.
     * Expected: the comment stays, the line break behind it stays (it would otherwise swallow the rest), the second
     * formatting changes nothing.
     */
    fun testLineCommentInOneLineListKeepsItsLineBreak() {
        val once = format(module("x SEQUENCE { a INTEGER, -- first\n b INTEGER } ::= { }"))

        assertTrue(once, once.contains("{ a INTEGER, -- first\n"))
        assertEquals(once, format(once))
    }

    /**
     * Use case: a line comment in a list that is always wrapped, behind `{` and behind the first element.
     * Expected: the comments stay in their lines, the elements stay one per line, the second formatting changes nothing.
     */
    fun testLineCommentsInWrappedListStay() {
        setWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)

        val once = format(module("x SEQUENCE { -- open\n a INTEGER, -- first\n b INTEGER } ::= { }"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    x SEQUENCE { -- open\n        a INTEGER, -- first\n        b INTEGER\n    } ::= { }\nEND",
            once,
        )
        assertEquals(once, format(once))
    }

    /**
     * Use case: a list with the layout "wrap if it does not fit", once with a short and once with a long text and a right
     * margin of 40.
     * Expected: the short list stays in the line, the long one is wrapped completely: every element in a line of its own and
     * `}` in a line of its own.
     */
    fun testWrapIfLong() {
        setWrap(AsnListGroup.ENUMERATED_TYPE, AsnListWrap.WRAP_IF_LONG)
        settings.setRightMargin(AsnLanguage, 40)

        assertEquals("M DEFINITIONS ::= BEGIN\n    e ENUMERATED { a, b } ::= a\nEND", format(module("e ENUMERATED { a, b } ::= a")))
        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    e ENUMERATED {\n        alpha,\n        beta,\n        gamma,\n        delta\n    } ::= alpha\nEND",
            format(module("e ENUMERATED { alpha, beta, gamma, delta } ::= alpha")),
        )
    }

    /**
     * Use case: a list that was wrapped because it was too long, formatted again with the layout "wrap if it does not fit".
     * Expected: nothing changes any more.
     */
    fun testWrapIfLongIsIdempotent() {
        setWrap(AsnListGroup.ENUMERATED_TYPE, AsnListWrap.WRAP_IF_LONG)
        settings.setRightMargin(AsnLanguage, 40)

        val once = format(module("e ENUMERATED { alpha, beta, gamma, delta } ::= alpha"))

        assertEquals(once, format(once))
    }

    /**
     * Use case: a module with every kind of list formatted twice, with every layout for all groups, the numbers 1 and 3 and
     * the right margin 40.
     * Expected: nothing changes any more.
     */
    fun testListLayoutsAreIdempotent() {
        val text = "M DEFINITIONS ::= BEGIN a SEQUENCE { x INTEGER, y SEQUENCE { z INTEGER } } ::= { x 1, y { z 2 } } " +
            "b ENUMERATED { p, q, r, s } ::= p c BIT STRING { u(0), v(1), w(2), t(3) } ::= { u, v, w, t } " +
            "d OBJECT IDENTIFIER ::= { iso(1) member-body(2) 840 } e SEQUENCE OF INTEGER ::= { 1, 2, 3, 4 } " +
            "f SEQUENCE { n INTEGER } (WITH COMPONENTS { ..., n PRESENT }) ::= { n 1 } END"
        settings.setRightMargin(AsnLanguage, 40)
        for (wrap in AsnListWrap.entries) {
            for (count in listOf(1, 3)) {
                for (group in AsnListGroup.entries) {
                    setWrap(group, wrap, count)
                }

                val once = format(text)
                val twice = format(once)

                assertEquals("$wrap $count", once, twice)
            }
        }
    }

    /**
     * Use case: several spaces and line breaks between the tokens of a value assignment, with the standard layout of the
     * lists.
     * Expected: exactly one space stands between two tokens of a line, a line break stays.
     */
    fun testOneSpaceBetweenTokens() {
        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    x SEQUENCE { a INTEGER OPTIONAL, b UTF8String DEFAULT \"s\" } ::= { a 1 }\nEND",
            format(module("x    SEQUENCE   {  a   INTEGER    OPTIONAL ,  b  UTF8String   DEFAULT   \"s\" }   ::=  { a   1 }")),
        )
        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    o OCTET STRING ::= 'A0'H\n    b BIT\n    STRING ::= '0'B\nEND",
            format(module("o   OCTET    STRING ::= 'A0'H b BIT\nSTRING ::= '0'B")),
        )
    }

    /**
     * Use case: a string and a binary value with spaces inside, in a module with many spaces between the other tokens.
     * Expected: the spaces inside the string and inside the binary value stay as they are.
     */
    fun testSpacesInsideStringsAndBinaryValuesStay() {
        val result = format(module("s   UTF8String  ::=   \"a    b\" b   BIT STRING  ::=  '10  01'B"))

        assertEquals("M DEFINITIONS ::= BEGIN\n    s UTF8String ::= \"a    b\"\n    b BIT STRING ::= '10  01'B\nEND", result)
    }

    /**
     * Use case: a minus sign with a space behind it, in a value and in a range of a constraint.
     * Expected: no space behind the minus sign.
     */
    fun testNoSpaceBehindMinus() {
        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    n INTEGER (-5..5) ::= -  3\nEND".replace("-  3", "-3"),
            format(module("n INTEGER (- 5 .. 5) ::= - 3")),
        )
    }

    /**
     * Use case: a range, a union and an exception in a constraint written with and without spaces, with the defaults.
     * Expected: no space around `..`, a space around `|` and around `!`.
     */
    fun testConstraintOperatorsByDefault() {
        for (input in listOf("k INTEGER (1..10|20..30!5) ::= 5", "k INTEGER (1 .. 10  |  20 .. 30 ! 5) ::= 5")) {
            assertEquals(
                input,
                "M DEFINITIONS ::= BEGIN\n    k INTEGER (1..10 | 20..30 ! 5) ::= 5\nEND",
                format(module(input)),
            )
        }
    }

    /**
     * Use case: the setting "space around `..`" is switched on, with a closed range and a range with open bounds.
     * Expected: a space stands around `..`; the `<` of an open bound belongs to it, no space between them.
     */
    fun testSpaceAroundRange() {
        custom.SPACE_AROUND_RANGE = true

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    k INTEGER (1 .. 10 | 20 <.. 30) ::= 5\nEND",
            format(module("k INTEGER (1..10|20<..30) ::= 5")),
        )
    }

    /**
     * Use case: the settings "space around `|` and `^`" and "space around `!`" switched off.
     * Expected: no space around them, the other spaces are as before.
     */
    fun testNoSpaceAroundSetOperatorsAndExceptionMark() {
        custom.SPACE_AROUND_SET_OPERATORS = false
        custom.SPACE_AROUND_EXCEPTION_MARK = false

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    k INTEGER ((1..10)^(5..8)|20..30!5) ::= 5\nEND",
            format(module("k INTEGER ((1..10) ^ (5..8) | 20..30 ! 5) ::= 5")),
        )
    }

    /**
     * Use case: the standard settings of the IDE for the space before and after a comma, in a list and in the extension of
     * a constraint, with every combination.
     * Expected: the space in front of and behind every comma is the one of the settings, a line break stays.
     */
    fun testSpaceAroundComma() {
        for (before in listOf(true, false)) {
            for (after in listOf(true, false)) {
                common.SPACE_BEFORE_COMMA = before
                common.SPACE_AFTER_COMMA = after
                val b = space(before)
                val a = space(after)

                assertEquals(
                    "$before $after",
                    "M DEFINITIONS ::= BEGIN\n    x SEQUENCE { a INTEGER$b,${a}b INTEGER } ::= { a 1$b,${a}b 2 }\n    k INTEGER (1..4$b,${a}... ! 5) ::= 2\nEND",
                    format(module("x SEQUENCE { a INTEGER  ,b INTEGER } ::= { a 1 ,  b 2 } k INTEGER (1..4,... ! 5) ::= 2")),
                )
            }
        }
    }

    /**
     * Use case: the standard settings of the IDE for the space before and after a colon, in the value of a `CHOICE`, with
     * every combination.
     * Expected: the space in front of and behind the colon is the one of the settings; the defaults are none in front of it
     * and one behind it.
     */
    fun testSpaceAroundColon() {
        for (before in listOf(true, false)) {
            for (after in listOf(true, false)) {
                common.SPACE_BEFORE_COLON = before
                common.SPACE_AFTER_COLON = after

                assertEquals(
                    "$before $after",
                    "M DEFINITIONS ::= BEGIN\n    c CHOICE { a INTEGER } ::= a${space(before)}:${space(after)}5\nEND",
                    format(module("c CHOICE { a INTEGER } ::= a  :5")),
                )
            }
        }
    }

    /**
     * Use case: a module with operators, commas, colons and ranges formatted twice, with every combination of the
     * settings for the operators.
     * Expected: nothing changes any more.
     */
    fun testOperatorFormattingIsIdempotent() {
        val text = "M DEFINITIONS ::= BEGIN k INTEGER (1..10|20<..30 ! 5) ::= 5 c CHOICE { a INTEGER } ::= a:5 " +
            "x SEQUENCE { a INTEGER, b INTEGER } ::= { a - 1, b 2 } e INTEGER (1..4, ... ! 5) ::= 2 END"
        for (range in listOf(true, false)) {
            for (set in listOf(true, false)) {
                for (exception in listOf(true, false)) {
                    for (comma in listOf(true, false)) {
                        custom.SPACE_AROUND_RANGE = range
                        custom.SPACE_AROUND_SET_OPERATORS = set
                        custom.SPACE_AROUND_EXCEPTION_MARK = exception
                        common.SPACE_BEFORE_COMMA = comma
                        common.SPACE_AFTER_COLON = comma

                        val once = format(text)
                        val twice = format(once)

                        assertEquals("$range $set $exception $comma", once, twice)
                    }
                }
            }
        }
    }
    /**
     * Use case: a structure between two other value assignments, one blank line set for structures.
     * Expected: one blank line stands before and one behind the structure, none between the other two assignments.
     */
    fun testBlankLinesAroundAStructure() {
        custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 1)

        val result = format(module("a INTEGER ::= 1 b INTEGER ::= 2 s SEQUENCE { x INTEGER } ::= { x 1 } c INTEGER ::= 3"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\n    b INTEGER ::= 2\n\n    s SEQUENCE { x INTEGER } ::= { x 1 }\n\n    c INTEGER ::= 3\nEND",
            result,
        )
    }

    /**
     * Use case: two structures in a row, with one blank line set and with two.
     * Expected: exactly the set number of blank lines stands between them, never the sum of "behind the first" and "before
     * the second".
     */
    fun testNoDoubleBlankLinesBetweenStructures() {
        for (count in 1..3) {
            custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, count)

            val result = format(module("a SEQUENCE { x INTEGER } ::= { x 1 } b CHOICE { y INTEGER } ::= y: 1"))

            assertEquals(
                "$count",
                "M DEFINITIONS ::= BEGIN\n    a SEQUENCE { x INTEGER } ::= { x 1 }\n" + "\n".repeat(count) + "    b CHOICE { y INTEGER } ::= y: 1\nEND",
                result,
            )
        }
    }

    /**
     * Use case: a structure with 1 blank line and an enumeration with 3 next to each other.
     * Expected: the greater number stands between them.
     */
    fun testGreaterNumberBetweenDifferentKinds() {
        custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 1)
        custom.setTypeBlankLines(AsnListGroup.ENUMERATED_TYPE, 3)

        val result = format(module("s SEQUENCE { x INTEGER } ::= { x 1 } e ENUMERATED { a, b } ::= a"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    s SEQUENCE { x INTEGER } ::= { x 1 }\n\n\n\n    e ENUMERATED { a, b } ::= a\nEND",
            result,
        )
    }

    /**
     * Use case: structures, enumerations and bit strings with their own numbers (1, 2 and 3), between plain assignments.
     * Expected: every kind has the blank lines of its own around it.
     */
    fun testEveryKindHasItsOwnBlankLines() {
        custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 1)
        custom.setTypeBlankLines(AsnListGroup.ENUMERATED_TYPE, 2)
        custom.setTypeBlankLines(AsnListGroup.BIT_STRING_TYPE, 3)

        val result = format(
            module("a INTEGER ::= 1 s SEQUENCE { x INTEGER } ::= { x 1 } b INTEGER ::= 2 e ENUMERATED { p } ::= p c INTEGER ::= 3 f BIT STRING { q(0) } ::= { q } d INTEGER ::= 4"),
        )

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\n\n    s SEQUENCE { x INTEGER } ::= { x 1 }\n\n    b INTEGER ::= 2\n\n\n" +
                "    e ENUMERATED { p } ::= p\n\n\n    c INTEGER ::= 3\n\n\n\n    f BIT STRING { q(0) } ::= { q }\n\n\n\n    d INTEGER ::= 4\nEND",
            result,
        )
    }

    /**
     * Use case: a `BIT STRING` without named bits, a `SEQUENCE OF` and a `SEQUENCE` without components, with 1 blank line set
     * everywhere.
     * Expected: only the declaration that has a list of components (here the empty `SEQUENCE { }`) gets blank lines; a
     * bit string without a list and a `SEQUENCE OF` are no structures.
     */
    fun testOnlyTypesWithAListGetBlankLines() {
        custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 1)
        custom.setTypeBlankLines(AsnListGroup.ENUMERATED_TYPE, 1)
        custom.setTypeBlankLines(AsnListGroup.BIT_STRING_TYPE, 1)

        val result = format(module("a BIT STRING ::= '0'B b SEQUENCE OF INTEGER ::= { 1, 2 } c SEQUENCE { } ::= { } d INTEGER ::= 1"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    a BIT STRING ::= '0'B\n    b SEQUENCE OF INTEGER ::= { 1, 2 }\n\n    c SEQUENCE { } ::= { }\n\n    d INTEGER ::= 1\nEND",
            result,
        )
    }

    /**
     * Use case: a structure with a trailing comment behind the assignment before it and a comment in a line of its own
     * above it.
     * Expected: the blank line stands behind the trailing comment and in front of the comment above the structure, the
     * comment stays attached to the structure.
     */
    fun testBlankLinesWithCommentsAroundAStructure() {
        custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 1)

        val result = format(module("a INTEGER ::= 1 -- trailing\n-- about s\ns SEQUENCE { x INTEGER } ::= { x 1 } -- after s\nb INTEGER ::= 2"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1 -- trailing\n\n    -- about s\n    s SEQUENCE { x INTEGER } ::= { x 1 } -- after s\n\n    b INTEGER ::= 2\nEND",
            result,
        )
    }

    /**
     * Use case: a structure that is the first and a structure that is the last assignment of the module, with the blank
     * lines behind `BEGIN` and in front of `END` set to 0 and the blank lines around structures set to 2.
     * Expected: the numbers behind `BEGIN` and in front of `END` decide there, so no blank line stands there.
     */
    fun testBeginAndEndDecideAtTheBorders() {
        custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 2)

        val result = format(module("s SEQUENCE { x INTEGER } ::= { x 1 } a INTEGER ::= 1 t SET { y INTEGER } ::= { y 1 }"))

        assertEquals(
            "M DEFINITIONS ::= BEGIN\n    s SEQUENCE { x INTEGER } ::= { x 1 }\n\n\n    a INTEGER ::= 1\n\n\n    t SET { y INTEGER } ::= { y 1 }\nEND",
            result,
        )
    }

    /**
     * Use case: three blank lines are written between two assignments, one of them a structure with 1 blank line set, with
     * the switch for further blank lines on and off.
     * Expected: on, the three stay; off, exactly one is left.
     */
    fun testFurtherBlankLinesAroundStructures() {
        custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, 1)
        val text = module("a INTEGER ::= 1\n\n\n\ns SEQUENCE { x INTEGER } ::= { x 1 }")

        custom.KEEP_EXTRA_BLANK_LINES = true
        assertEquals("M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\n\n\n\n    s SEQUENCE { x INTEGER } ::= { x 1 }\nEND", format(text))

        custom.KEEP_EXTRA_BLANK_LINES = false
        assertEquals("M DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\n\n    s SEQUENCE { x INTEGER } ::= { x 1 }\nEND", format(text))
    }

    /**
     * Use case: structures, other assignments and comments formatted twice, with 0 to 2 blank lines for every kind and the
     * switch for further blank lines on and off.
     * Expected: nothing changes any more.
     */
    fun testBlankLinesAroundStructuresAreIdempotent() {
        val text = module(
            "a INTEGER ::= 1 -- trailing\n-- about s\ns SEQUENCE { x INTEGER } ::= { x 1 }\nt SET { y INTEGER } ::= { y 1 } e ENUMERATED { p } ::= p\n" +
                "f BIT STRING { q(0) } ::= { q } -- last\nb INTEGER ::= 2",
        )
        for (count in 0..2) {
            for (keep in listOf(true, false)) {
                custom.setTypeBlankLines(AsnListGroup.STRUCTURE_TYPE, count)
                custom.setTypeBlankLines(AsnListGroup.ENUMERATED_TYPE, 2 - count)
                custom.setTypeBlankLines(AsnListGroup.BIT_STRING_TYPE, count)
                custom.KEEP_EXTRA_BLANK_LINES = keep

                val once = format(text)
                val twice = format(once)

                assertEquals("$count $keep", once, twice)
            }
        }
    }
}
