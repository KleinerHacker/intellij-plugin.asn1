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
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidWrap

/**
 * Tests for [AsnFormattingModelBuilder]: the layout of the module header with every option of the code style
 * settings, the module body, the space around `::=`, comments and strings. Every test formats a text with
 * `CodeStyleManager.reformat`, on a copy of the code style settings that is dropped again afterwards.
 */
class AsnFormatterTest : BasePlatformTestCase() {
    private lateinit var settings: CodeStyleSettings

    override fun setUp() {
        super.setUp()
        settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        CodeStyle.setTemporarySettings(project, settings)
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
     * Use case: the module header of the example, written in one line, with the default settings.
     * Expected: the object identifier stays in the line of the module name, `DEFINITIONS` and every one of the three
     * elements stand in a line of their own (indented), `::= BEGIN` stands in a line of its own, `END` in the last.
     */
    fun testHeaderWithThreeElementsIsWrappedByDefault() {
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
     * Expected: `DEFINITIONS`, the element (indented) and `::= BEGIN` stand in lines of their own.
     */
    fun testSingleElementIsWrappedIfAlwaysWrapped() {
        custom.DEFINITIONS_WRAP = AsnDefinitionsWrap.ALWAYS_WRAPPED.id

        assertEquals(
            "M\nDEFINITIONS\n    AUTOMATIC TAGS\n::= BEGIN\nEND",
            format("M DEFINITIONS AUTOMATIC TAGS ::= BEGIN END"),
        )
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

        assertEquals(
            "M\nDEFINITIONS\n    XER INSTRUCTIONS\n    AUTOMATIC TAGS\n::=\nBEGIN\nEND",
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

        val result = format("M DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS ::= BEGIN END")

        assertEquals("M\nDEFINITIONS\n    XER INSTRUCTIONS\n    AUTOMATIC TAGS\n::=BEGIN\nEND", result)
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
        val result = format(
            "M DEFINITIONS XER INSTRUCTIONS\n-- tags\nAUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN END",
        )

        assertEquals(
            "M\nDEFINITIONS\n    XER INSTRUCTIONS\n    -- tags\n    AUTOMATIC TAGS\n    EXTENSIBILITY IMPLIED\n::= BEGIN\nEND",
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
     * Use case: a `SEQUENCE` declaration and its value, spread over several lines without any indent.
     * Expected: the lines between the braces are indented by one more indent, the closing brace is not.
     */
    fun testBracesIndentTheirContent() {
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
}
