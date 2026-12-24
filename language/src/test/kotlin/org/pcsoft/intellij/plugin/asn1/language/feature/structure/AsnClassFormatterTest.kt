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
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListGroup
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListWrap

/**
 * Tests for the formatter of information object classes: the fields are laid out like the components of a `SEQUENCE`,
 * the `WITH SYNTAX` list in phrases, the ampersand sticks to its name, and the brackets of an optional group have the
 * options of the parentheses (within, within empty, in front of) without touching the brackets of a tag.
 */
class AsnClassFormatterTest : BasePlatformTestCase() {
    private lateinit var settings: CodeStyleSettings

    override fun setUp() {
        super.setUp()
        settings = CodeStyle.createTestSettings(CodeStyle.getSettings(project))
        CodeStyle.setTemporarySettings(project, settings)
        custom.DEFINITIONS_POSITION = org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsPosition.SAME_LINE.id
        custom.ASSIGN_POSITION = org.pcsoft.intellij.plugin.asn1.language.settings.AsnAssignPosition.SAME_LINE.id
        custom.BLANK_LINES_AFTER_BEGIN = 0
        custom.BLANK_LINES_BEFORE_END = 0
        custom.KEEP_EXTRA_BLANK_LINES = false
        // The alignment in columns has its own tests (AsnColumnFormatterTest); here every part is one space apart.
        custom.ALIGN_CLASSES = false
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

    private val common
        get() = settings.getCommonSettings(AsnLanguage)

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

    private val compact = "OP ::= CLASS { &code INTEGER UNIQUE, &Arg OPTIONAL } WITH SYNTAX { CODE &code [ARG &Arg] }"

    /**
     * Use case: a class written without any space around its tokens, without space behind the ampersand.
     * Expected: one line with one space between the tokens, the braces as set, no space behind an ampersand, the
     * assignment indented by one indent.
     */
    fun testBadlySpacedClass() {
        val result = formatBody("OP::=CLASS{&code INTEGER UNIQUE,&Arg OPTIONAL}WITH SYNTAX{CODE &code[ARG &Arg]}")
        assertEquals("    $compact", result)
    }

    /**
     * Use case: an ampersand written apart from its name, in the field list and in `WITH SYNTAX`.
     * Expected: the name sticks to the ampersand.
     */
    fun testAmpersandSticksToName() {
        val result = formatBody("OP ::= CLASS { &  code INTEGER } WITH SYNTAX { CODE &   code }")
        assertEquals("    OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code }", result)
    }

    /**
     * Use case: the field list and the `WITH SYNTAX` list are always wrapped, the default of both.
     * Expected: every field in a line of its own, every phrase of `WITH SYNTAX` in a line of its own, the words in front of
     * a field stay in its line, the braces as in a `SEQUENCE`.
     */
    fun testAlwaysWrapped() {
        custom.setListWrap(AsnListGroup.CLASS_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        custom.setListWrap(AsnListGroup.WITH_SYNTAX, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody(compact)
        assertEquals(
            """
                OP ::= CLASS {
                    &code INTEGER UNIQUE,
                    &Arg OPTIONAL
                } WITH SYNTAX {
                    CODE &code
                    [ARG &Arg]
                }
            """.trimIndent().lines().joinToString("\n") { "    $it" },
            result,
        )
    }

    /**
     * Use case: a comma between phrases of the `WITH SYNTAX` list and a group over several words, wrapped.
     * Expected: the comma stays at its phrase, a phrase ends behind it, a group stays one phrase.
     */
    fun testCommaWordsAndGroupsInWrappedSyntax() {
        custom.setListWrap(AsnListGroup.WITH_SYNTAX, AsnListWrap.ALWAYS_WRAPPED)
        val result = formatBody("OP ::= CLASS { &a INTEGER, &b INTEGER } WITH SYNTAX { A &a , B &b [C D &a , E &b] }")
        assertEquals(
            """
                OP ::= CLASS { &a INTEGER, &b INTEGER } WITH SYNTAX {
                    A &a,
                    B &b
                    [C D &a, E &b]
                }
            """.trimIndent().lines().joinToString("\n") { "    $it" },
            result,
        )
    }

    /**
     * Use case: the list is wrapped above a number of phrases, and the number is counted in phrases, not in words.
     * Expected: two phrases stay in one line for the limit 2, three phrases are wrapped.
     */
    fun testWrapAboveCountCountsPhrases() {
        custom.setListWrap(AsnListGroup.WITH_SYNTAX, AsnListWrap.WRAP_ABOVE_COUNT)
        custom.setListWrapCount(AsnListGroup.WITH_SYNTAX, 2)
        val two = formatBody("OP ::= CLASS { &a INTEGER, &b INTEGER } WITH SYNTAX { THE FIRST &a THE SECOND &b }")
        assertEquals("    OP ::= CLASS { &a INTEGER, &b INTEGER } WITH SYNTAX { THE FIRST &a THE SECOND &b }", two)
        val three = formatBody("OP ::= CLASS { &a INTEGER, &b INTEGER } WITH SYNTAX { A &a B &b [C &a] }")
        assertTrue(three, three.lines().size > 2)
    }

    /**
     * Use case: the list is only wrapped if it does not fit before the right margin.
     * Expected: a short list stays in one line, a list that is longer than the margin is wrapped phrase by phrase, never word by word.
     */
    fun testWrapIfLongDoesNotBreakPhrases() {
        custom.setListWrap(AsnListGroup.WITH_SYNTAX, AsnListWrap.WRAP_IF_LONG)
        settings.setRightMargin(AsnLanguage, 60)
        val short = formatBody("OP ::= CLASS { &a INTEGER } WITH SYNTAX { A &a }")
        assertEquals("    OP ::= CLASS { &a INTEGER } WITH SYNTAX { A &a }", short)
        val long = formatBody("OP ::= CLASS { &a INTEGER, &b INTEGER } WITH SYNTAX { FIRST WORDS &a SECOND WORDS &b [THIRD WORDS &a] }")
        val lines = long.lines()
        assertTrue(long, lines.size > 2)
        assertTrue(long, lines.any { it.trim() == "FIRST WORDS &a" })
        assertTrue(long, lines.any { it.trim() == "SECOND WORDS &b" })
    }

    /**
     * Use case: the options of the brackets of a group: space within, within empty brackets and in front of the group.
     * Expected: every combination is laid out as set, the empty pair is decided before the space within.
     */
    fun testBracketOptionsMatrix() {
        for (within in listOf(false, true)) {
            for (empty in listOf(false, true)) {
                for (before in listOf(false, true)) {
                    common.SPACE_WITHIN_BRACKETS = within
                    custom.SPACE_IN_EMPTY_BRACKETS = empty
                    custom.SPACE_BEFORE_BRACKETS = before
                    val result = formatBody("OP ::= CLASS { &a INTEGER } WITH SYNTAX { A &a[B &a][ ][C [D &a]] }")
                    val gap = if (before) " " else ""
                    val inside = if (within) " " else ""
                    val emptyPair = if (empty) "[ ]" else "[]"
                    val expected = "    OP ::= CLASS { &a INTEGER } WITH SYNTAX { A &a" +
                        "$gap[${inside}B &a$inside]" +
                        "$gap$emptyPair" +
                        "$gap[${inside}C$gap[${inside}D &a$inside]$inside] }"
                    assertEquals("within=$within empty=$empty before=$before", expected, result)
                }
            }
        }
    }

    /**
     * Use case: the space within brackets is switched on, and a tag with square brackets is written as well.
     * Expected: the brackets of a tag keep their rule (no space inside), only the groups follow the option.
     */
    fun testTagBracketsAreNotAffected() {
        common.SPACE_WITHIN_BRACKETS = true
        custom.SPACE_BEFORE_BRACKETS = true
        val result = formatBody("x [0] INTEGER ::= 1 OP ::= CLASS { &a [1] INTEGER } WITH SYNTAX { A &a [B &a] }")
        assertTrue(result, result.contains("x [0] INTEGER ::= 1"))
        assertTrue(result, result.contains("&a [1] INTEGER"))
        assertTrue(result, result.contains("[ B &a ]"))
    }

    /**
     * Use case: a group that already spans several lines, with its nested group.
     * Expected: the line breaks stay, the content is indented by one indent inside its brackets, the closing bracket is not.
     */
    fun testGroupKeepsItsLineBreaks() {
        val result = format(
            "M DEFINITIONS ::= BEGIN\nOP ::= CLASS { &a INTEGER } WITH SYNTAX { A &a [\nB\n[\nC &a\n]\n] }\nEND",
        )
        assertTrue(result, result.contains("[\n"))
        val lines = result.lines()
        val outer = lines.indexOfFirst { it.trimEnd().endsWith("[") }
        val inner = lines.indexOfFirst { it.trim() == "[" }
        assertTrue(result, lines[outer + 1].length - lines[outer + 1].trimStart().length > lines[outer].length - lines[outer].trimStart().length)
        assertTrue(result, inner > outer)
        assertEquals(result, 2, lines.count { it.trim().startsWith("]") })
    }

    /**
     * Use case: blank lines around a class with the number set per group (0, 1, 2), between other assignments.
     * Expected: the set number of blank lines stands in front of and behind the class, once between two structures.
     */
    fun testBlankLinesAroundClass() {
        for (count in 0..2) {
            custom.setTypeBlankLines(AsnListGroup.CLASS_TYPE, count)
            val result = formatBody("a INTEGER ::= 1 OP ::= CLASS { &a INTEGER } b INTEGER ::= 2")
            val lines = result.lines()
            val index = lines.indexOfFirst { it.trim().startsWith("OP ::=") }
            val before = lines.subList(0, index).reversed().takeWhile { it.isBlank() }.size
            val after = lines.subList(index + 1, lines.size).takeWhile { it.isBlank() }.size
            assertEquals("before, count $count", count, before)
            assertEquals("after, count $count", count, after)
        }
    }

    /**
     * Use case: an empty field list and an empty `WITH SYNTAX` list, with the space in empty braces on and off.
     * Expected: `{ }` or `{}` as set, never wrapped.
     */
    fun testEmptyLists() {
        custom.setListWrap(AsnListGroup.CLASS_TYPE, AsnListWrap.ALWAYS_WRAPPED)
        custom.setListWrap(AsnListGroup.WITH_SYNTAX, AsnListWrap.ALWAYS_WRAPPED)
        custom.SPACE_IN_EMPTY_BRACES = true
        assertEquals("    OP ::= CLASS { } WITH SYNTAX { }", formatBody("OP ::= CLASS {} WITH SYNTAX {}"))
        custom.SPACE_IN_EMPTY_BRACES = false
        assertEquals("    OP ::= CLASS {} WITH SYNTAX {}", formatBody("OP ::= CLASS { } WITH SYNTAX { }"))
    }

    /**
     * Use case: a badly formatted class is formatted twice, with every wrap option for both lists.
     * Expected: the second run changes nothing.
     */
    fun testFormattingIsIdempotent() {
        for (wrap in AsnListWrap.entries) {
            custom.setListWrap(AsnListGroup.CLASS_TYPE, wrap)
            custom.setListWrap(AsnListGroup.WITH_SYNTAX, wrap)
            val once = format("M DEFINITIONS ::= BEGIN\nOP::=CLASS{&code INTEGER UNIQUE,&Arg OPTIONAL}WITH SYNTAX{CODE &code[ARG &Arg [X &code]],Y &Arg}\nEND")
            val twice = format(once)
            assertEquals(wrap.name, once, twice)
        }
    }

    /**
     * Use case: incomplete and broken classes are formatted.
     * Expected: no exception, and the text only changes in its whitespace.
     */
    fun testBrokenClassesDoNotFail() {
        for (body in listOf(
            "OP ::= CLASS {", "OP ::= CLASS { &a INTEGER", "OP ::= CLASS { & } WITH SYNTAX { & [ & ] }", "OP ::= CLASS { &a } WITH SYNTAX { [ [",
            "OP ::= CLASS { code INTEGER, Arg } WITH SYNTAX { CODE code ARG Arg ] }", "OP ::= CLASS WITH SYNTAX",
        )) {
            val before = "M DEFINITIONS ::= BEGIN\n$body\nEND"
            val after = format(before)
            assertEquals(before.filterNot { it.isWhitespace() }, after.filterNot { it.isWhitespace() })
        }
    }
}
