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
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnAssignPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListGroup
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListWrap

/**
 * Tests for the alignment in columns of the formatter: the elements of a wrapped list (the components of a structure,
 * the named values, the fields of a class, the phrases of `WITH SYNTAX` and the elements of `WITH COMPONENTS`) start
 * their type, their value, their constraint and their modifiers in the same column in every line of the list, as far as
 * the three switches of the code style say so.
 */
class AsnColumnFormatterTest : BasePlatformTestCase() {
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
        myFixture.configureByText(AsnFileType, text)
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(myFixture.file)
        }
        return myFixture.file.text
    }

    private fun formatBody(body: String): String =
        format("M DEFINITIONS ::= BEGIN $body END").removePrefix("M DEFINITIONS ::= BEGIN\n").removeSuffix("\nEND").lines()
            .joinToString("\n") { it.removeSuffix(" ") }

    private fun indented(text: String): String = text.trimIndent().lines().joinToString("\n") { "    $it" }

    /**
     * Use case: the components of a structure have names, types and modifiers of different length, the list is wrapped.
     * Expected: the types start in one column, the modifiers `OPTIONAL` and `DEFAULT` start in one column, the names are
     * not moved, a component without modifier ends behind its type.
     */
    fun testComponentsInColumns() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody("P ::= SEQUENCE { name UTF8String, age INTEGER OPTIONAL, x REAL DEFAULT 1 }")
        assertEquals(
            indented(
                """
                    P ::= SEQUENCE {
                        name UTF8String,
                        age  INTEGER OPTIONAL,
                        x    REAL    DEFAULT 1
                    }
                """,
            ),
            result,
        )
    }

    /**
     * Use case: the fields of a class stand far apart (e.g. aligned by an earlier version or by hand), some without a type.
     * Expected: the columns shrink to the widest name, the formatted text is the same as from a compact text and a second
     * run changes nothing.
     */
    fun testExtraSpacesDoNotWidenTheColumns() {
        custom.setListWrap(AsnListGroup.CLASS_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        val expected = indented(
            """
                OP ::= CLASS {
                    &code     INTEGER    UNIQUE,
                    &name     UTF8String OPTIONAL,
                    &Argument,
                    &Result   OPTIONAL,
                    &Fallback DEFAULT INTEGER
                }
            """,
        )
        val spread = "OP ::= CLASS {\n  &code                    INTEGER       UNIQUE,\n  &name              UTF8String   OPTIONAL,\n" +
            "  &Argument,\n  &Result                     OPTIONAL,\n  &Fallback            DEFAULT INTEGER\n}"
        val result = formatBody(spread)
        assertEquals(expected, result)
        assertEquals(expected, formatBody(result))
    }

    /**
     * Use case: the switch for structures is off.
     * Expected: one space between the parts, like before the columns existed.
     */
    fun testSwitchOffKeepsSingleSpaces() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        custom.ALIGN_STRUCTURES = false
        val result = formatBody("P ::= SEQUENCE { name   UTF8String, age INTEGER   OPTIONAL, x REAL DEFAULT 1 }")
        assertEquals(
            indented(
                """
                    P ::= SEQUENCE {
                        name UTF8String,
                        age INTEGER OPTIONAL,
                        x REAL DEFAULT 1
                    }
                """,
            ),
            result,
        )
    }

    /**
     * Use case: the list is laid out in one line, the switch is on.
     * Expected: the line is not changed, nothing is filled up with spaces.
     */
    fun testSingleLineListIsNotAligned() {
        val result = formatBody("P ::= SEQUENCE { name UTF8String, age INTEGER OPTIONAL }")
        assertEquals("    P ::= SEQUENCE { name UTF8String, age INTEGER OPTIONAL }", result)
    }

    /**
     * Use case: the value of a structure is wrapped, its named values have names of different length.
     * Expected: the values start in one column.
     */
    fun testNamedValuesInColumns() {
        custom.setListWrap(AsnListGroup.STRUCTURE_VALUE, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody("v SEQUENCE { name UTF8String, age INTEGER } ::= { name \"Max\", age 42 }")
        assertEquals(
            indented(
                """
                    v SEQUENCE { name UTF8String, age INTEGER } ::= {
                        name "Max",
                        age  42
                    }
                """,
            ),
            result,
        )
    }

    /**
     * Use case: the fields of a class, one of them without a type, with modifiers of both kinds.
     * Expected: the types start in one column, `UNIQUE` and `OPTIONAL` start in one column, the field without a type
     * leaves the column of the types empty (and does not widen it: a column is as wide as the parts that stand in it).
     */
    fun testClassFieldsInColumns() {
        custom.setListWrap(AsnListGroup.CLASS_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody("OP ::= CLASS { &code INTEGER UNIQUE, &Argument OPTIONAL, &id BOOLEAN }")
        assertEquals(
            indented(
                """
                    OP ::= CLASS {
                        &code     INTEGER UNIQUE,
                        &Argument OPTIONAL,
                        &id       BOOLEAN
                    }
                """,
            ),
            result,
        )
    }

    /**
     * Use case: a wrapped `WITH SYNTAX` list with phrases of two and three words.
     * Expected: the second word of every phrase starts in one column, the first word starts the line.
     */
    fun testSyntaxPhrasesInColumns() {
        custom.setListWrap(AsnListGroup.WITH_SYNTAX, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody("OP ::= CLASS { &code INTEGER, &Argument } WITH SYNTAX { CODE &code ARGUMENT TYPE &Argument }")
        assertEquals(
            indented(
                """
                    OP ::= CLASS { &code INTEGER, &Argument } WITH SYNTAX {
                        CODE     &code
                        ARGUMENT TYPE &Argument
                    }
                """,
            ),
            result,
        )
    }

    /**
     * Use case: the elements of a wrapped `WITH COMPONENTS` list, with the switch of its own on.
     * Expected: `PRESENT` and `ABSENT` start in one column; with the default (off) they do not.
     */
    fun testWithComponentsInColumns() {
        custom.setListWrap(AsnListGroup.WITH_COMPONENTS, AsnListWrap.ALWAYS_WRAPPED)
        val text = "P ::= SEQUENCE { a INTEGER, bbb INTEGER } (WITH COMPONENTS { a PRESENT, bbb ABSENT })"
        val unaligned = formatBody(text)
        assertTrue(unaligned, unaligned.contains("        a PRESENT,\n        bbb ABSENT\n"))
        custom.ALIGN_WITH_COMPONENTS = true
        val aligned = formatBody(text)
        assertTrue(aligned, aligned.contains("        a   PRESENT,\n        bbb ABSENT\n"))
    }

    /**
     * Use case: a structure, a class and a `WITH COMPONENTS` list are wrapped, the three switches are set in every
     * combination.
     * Expected: every switch aligns only the lists of its own groups.
     */
    fun testSwitchesAreIndependent() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        custom.setListWrap(AsnListGroup.CLASS_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        custom.setListWrap(AsnListGroup.WITH_COMPONENTS, AsnListWrap.ALWAYS_WRAPPED)
        val text = "S ::= SEQUENCE { sa INTEGER, sbbb BOOLEAN } " +
            "OP ::= CLASS { &ca INTEGER, &cbbb BOOLEAN } " +
            "C ::= INTEGER (WITH COMPONENTS { wa PRESENT, wbbb ABSENT })"
        for (structures in listOf(false, true)) {
            for (classes in listOf(false, true)) {
                for (withComponents in listOf(false, true)) {
                    custom.ALIGN_STRUCTURES = structures
                    custom.ALIGN_CLASSES = classes
                    custom.ALIGN_WITH_COMPONENTS = withComponents
                    val result = formatBody(text)
                    val message = "$structures $classes $withComponents\n$result"
                    assertEquals(message, structures, result.contains("sa   INTEGER,"))
                    assertEquals(message, classes, result.contains("&ca   INTEGER,"))
                    assertEquals(message, withComponents, result.contains("wa   PRESENT,"))
                }
            }
        }
    }

    /**
     * Use case: one component has a structure of its own as its type, wrapped over several lines, and a modifier behind it.
     * Expected: the row with the wrapped type is not moved at all (its inner lines would be indented from the moved
     * start), the modifier behind it stays behind its closing brace, the other rows start their parts in columns.
     */
    fun testWrappedTypeTakesTheRestOfItsRowOutOfTheColumns() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody("P ::= SEQUENCE { a INTEGER OPTIONAL, bb SEQUENCE { x INTEGER } OPTIONAL, ccc BOOLEAN OPTIONAL }")
        assertEquals(
            indented(
                """
                    P ::= SEQUENCE {
                        a   INTEGER OPTIONAL,
                        bb SEQUENCE {
                            x INTEGER
                        } OPTIONAL,
                        ccc BOOLEAN OPTIONAL
                    }
                """,
            ),
            result,
        )
    }

    /**
     * Use case: the list is wrapped only if it does not fit into the right margin.
     * Expected: the same text stays in one line with a wide margin and is wrapped and aligned with a narrow one.
     */
    fun testWrapIfLongAlignsOnlyWhenWrapped() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.WRAP_IF_LONG)
        val text = "P ::= SEQUENCE { a INTEGER, bbb INTEGER }"
        settings.setRightMargin(AsnLanguage, 80)
        assertEquals("    $text", formatBody(text))
        settings.setRightMargin(AsnLanguage, 30)
        assertEquals(
            indented(
                """
                    P ::= SEQUENCE {
                        a   INTEGER,
                        bbb INTEGER
                    }
                """,
            ),
            formatBody(text),
        )
    }

    /**
     * Use case: the list is wrapped above a number of elements.
     * Expected: aligned above the number, in one line and not aligned up to it.
     */
    fun testWrapAboveCountAlignsOnlyWhenWrapped() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.WRAP_ABOVE_COUNT)
        custom.setListWrapCount(AsnListGroup.STRUCTURE_TYPE, 2)
        assertEquals("    P ::= SEQUENCE { a INTEGER, bbb INTEGER }", formatBody("P ::= SEQUENCE { a INTEGER, bbb INTEGER }"))
        assertEquals(
            indented(
                """
                    P ::= SEQUENCE {
                        a   INTEGER,
                        bbb INTEGER,
                        cc  INTEGER
                    }
                """,
            ),
            formatBody("P ::= SEQUENCE { a INTEGER, bbb INTEGER, cc INTEGER }"),
        )
    }

    /**
     * Use case: a block comment stands between the name and the type of a component.
     * Expected: the type behind the comment is not moved into a column, the other rows are not disturbed.
     */
    fun testPartBehindACommentIsNotAligned() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody("P ::= SEQUENCE { a /* c */ INTEGER, bbb BOOLEAN }")
        assertEquals(
            indented(
                """
                    P ::= SEQUENCE {
                        a /* c */ INTEGER,
                        bbb BOOLEAN
                    }
                """,
            ),
            result,
        )
    }

    /**
     * Use case: empty lists and a list with one element.
     * Expected: nothing is filled up, the lists are laid out as without columns.
     */
    fun testEmptyAndSingleElementLists() {
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        assertEquals("    P ::= SEQUENCE { }", formatBody("P ::= SEQUENCE {}"))
        assertEquals(
            indented(
                """
                    P ::= SEQUENCE {
                        a INTEGER OPTIONAL
                    }
                """,
            ),
            formatBody("P ::= SEQUENCE { a INTEGER OPTIONAL }"),
        )
    }

    /**
     * Use case: no space is set in front of an opening brace and the type of a component is a nested structure.
     * Expected: the columns still work, the brace sticks to its keyword as set.
     */
    fun testWithoutSpaceBeforeBraces() {
        custom.SPACE_BEFORE_BRACES = false
        custom.setListWrap(AsnListGroup.STRUCTURE_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody("P ::= SEQUENCE { a INTEGER, bbb BOOLEAN }")
        assertEquals(
            indented(
                """
                    P ::= SEQUENCE{
                        a   INTEGER,
                        bbb BOOLEAN
                    }
                """,
            ),
            result,
        )
    }

    /**
     * Use case: badly formatted text is formatted twice, with every wrap option and every combination of the switches.
     * Expected: the second run changes nothing.
     */
    fun testFormattingIsIdempotent() {
        for (wrap in AsnListWrap.entries) {
            for (switches in listOf(false, true)) {
                for (group in AsnListGroup.entries) {
                    custom.setListWrap(group, wrap)
                    custom.setListWrapCount(group, 1)
                }
                custom.ALIGN_STRUCTURES = switches
                custom.ALIGN_CLASSES = switches
                custom.ALIGN_WITH_COMPONENTS = switches
                settings.setRightMargin(AsnLanguage, 50)
                val once = format(
                    "M DEFINITIONS ::= BEGIN\nP::=SEQUENCE{name UTF8String,age   INTEGER OPTIONAL,n SEQUENCE{x INTEGER}OPTIONAL,z REAL DEFAULT 1}" +
                        "\nOP::=CLASS{&code INTEGER UNIQUE,&Arg OPTIONAL}WITH SYNTAX{CODE &code[ARG &Arg [X &code]],Y &Arg}" +
                        "\nv P ::= {name \"a\",age 4}\nEND",
                )
                val twice = format(once)
                assertEquals("$wrap $switches", once, twice)
            }
        }
    }

    /**
     * Use case: incomplete and broken lists are formatted with every switch on and every list wrapped.
     * Expected: no exception, and the text only changes in its whitespace.
     */
    fun testBrokenListsDoNotFail() {
        for (group in AsnListGroup.entries) {
            custom.setListWrap(group, AsnListWrap.ALWAYS_WRAPPED)
        }
        custom.ALIGN_WITH_COMPONENTS = true
        for (body in listOf(
            "P ::= SEQUENCE {", "P ::= SEQUENCE { a", "P ::= SEQUENCE { a INTEGER OPTIONAL OPTIONAL, , b }",
            "P ::= SEQUENCE { a INTEGER -- c\n, b BOOLEAN }", "OP ::= CLASS { &a INTEGER UNIQUE UNIQUE, & }",
            "OP ::= CLASS { &a } WITH SYNTAX { A &a B [ C", "C ::= INTEGER (WITH COMPONENTS { ..., a PRESENT, b (1..2) ABSENT",
        )) {
            val before = "M DEFINITIONS ::= BEGIN\n$body\nEND"
            val after = format(before)
            assertEquals(before.filterNot { it.isWhitespace() }, after.filterNot { it.isWhitespace() })
        }
    }
}
