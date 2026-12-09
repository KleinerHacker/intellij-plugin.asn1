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

    private val common
        get() = settings.getCommonSettings(AsnLanguage)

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
     * Use case: a line break behind `{` and in front of `}`, with and without a trailing space in front of the break.
     * Expected: the line breaks stay, no space is added at the end of a line.
     */
    fun testLineBreaksNextToBracesStay() {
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
     * the settings "space within braces" and "space before the braces of a value", written tight and written loose.
     * Expected: the space between the two opening and between the two closing braces is the one within braces, the
     * space before a brace never adds a second space.
     */
    fun testBracesInARowMatrix() {
        for (within in listOf(true, false)) {
            for (before in listOf(true, false)) {
                common.SPACE_WITHIN_BRACES = within
                custom.SPACE_BEFORE_VALUE_BRACES = before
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
     * Use case: an opening brace and a closing brace each at the start of a line, an opening brace at the end of a line
     * and a closing brace behind content, with every combination of the settings "space within braces" and "space
     * before the braces of a type".
     * Expected: the line breaks stay, a brace at the start of a line has no space in front of it (the indent is all
     * there is), no space stands at the end of a line, the space within the braces is only set on the same line.
     */
    fun testBracesAtTheStartOfALine() {
        for (within in listOf(true, false)) {
            for (before in listOf(true, false)) {
                common.SPACE_WITHIN_BRACES = within
                custom.SPACE_BEFORE_TYPE_BRACES = before
                val s = space(within)

                val result = format("M DEFINITIONS ::= BEGIN\nx SEQUENCE\n{a INTEGER\n} ::= {\na 1 }\nEND")

                assertEquals(
                    "$within $before",
                    "M DEFINITIONS ::= BEGIN\nx SEQUENCE\n{${s}a INTEGER\n} ::= {\na 1$s}\nEND",
                    withoutIndent(result),
                )
            }
        }
    }

    /**
     * Use case: two braces in a row, each at the start of its own line, in the list of two object identifiers, with the
     * setting "space within braces" on and off.
     * Expected: the line breaks stay, an opening and a closing brace at the start of a line have no space in front of
     * it, the braces inside the lines have their space within the braces.
     */
    fun testBracesInARowAtTheStartOfALine() {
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
     * Use case: the braces of a type (`SEQUENCE{`, `SEQUENCE {`), with the setting "space before the braces of a type"
     * on and off.
     * Expected: a space stands in front of the opening brace exactly if the setting is on; the braces of the value
     * behind `::=` are not affected.
     */
    fun testSpaceBeforeTypeBraces() {
        for (before in listOf(true, false)) {
            custom.SPACE_BEFORE_TYPE_BRACES = before

            for (input in listOf("x SEQUENCE{a INTEGER} ::= {a 1}", "x SEQUENCE   {a INTEGER} ::= {a 1}")) {
                assertEquals(
                    "$input $before",
                    "M DEFINITIONS ::= BEGIN\n    x SEQUENCE${space(before)}{ a INTEGER } ::= { a 1 }\nEND",
                    format("M DEFINITIONS ::= BEGIN $input END"),
                )
            }
        }
    }

    /**
     * Use case: the braces of a value that is not behind `::=` but behind the name of a component (`ids{1 2}`), with the
     * setting "space before the braces of a value" on and off.
     * Expected: a space stands in front of the opening brace exactly if the setting is on, the space behind `::=` is
     * the one around `::=`.
     */
    fun testSpaceBeforeValueBraces() {
        for (before in listOf(true, false)) {
            custom.SPACE_BEFORE_VALUE_BRACES = before

            val result = format("M DEFINITIONS ::= BEGIN x SEQUENCE {ids OBJECT IDENTIFIER} ::= {ids{1 2}} END")

            assertEquals(
                "$before",
                "M DEFINITIONS ::= BEGIN\n    x SEQUENCE { ids OBJECT IDENTIFIER } ::= { ids${space(before)}{ 1 2 } }\nEND",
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
     * Use case: a module with every kind of opening bracket is formatted twice, with every combination of the four
     * settings in front of an opening brace or parenthesis.
     * Expected: nothing changes any more.
     */
    fun testSpaceBeforeOpeningBracketsIsIdempotent() {
        val text = "M {iso (1) 3} DEFINITIONS ::= BEGIN x SEQUENCE{a INTEGER(1..2)} ::= {a 1} e ENUMERATED {red (0)} ::= red " +
            "p SEQUENCE OF OBJECT IDENTIFIER ::= {{1 2},{3}} END"
        for (type in listOf(true, false)) {
            for (value in listOf(true, false)) {
                for (constraint in listOf(true, false)) {
                    for (number in listOf(true, false)) {
                        custom.SPACE_BEFORE_TYPE_BRACES = type
                        custom.SPACE_BEFORE_VALUE_BRACES = value
                        custom.SPACE_BEFORE_CONSTRAINT_PARENTHESES = constraint
                        custom.SPACE_BEFORE_NUMBER_PARENTHESES = number

                        val once = format(text)
                        val twice = format(once)

                        assertEquals("$type $value $constraint $number", once, twice)
                    }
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
}
