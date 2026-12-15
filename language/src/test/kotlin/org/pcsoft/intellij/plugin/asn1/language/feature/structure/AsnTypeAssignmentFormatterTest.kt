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
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListGroup
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListWrap

/**
 * Tests for the formatter of type assignments (`Name ::= Type`): they are laid out 1:1 like the type of a value
 * assignment. For every kind of type, with every wrap option of its list group, the lines inside of the type of a
 * type assignment equal the lines inside of the type of a value assignment; every assignment stands in a line of its
 * own with one indent, and formatting twice changes nothing more.
 */
class AsnTypeAssignmentFormatterTest : BasePlatformTestCase() {
    /** A written type with the list group whose options lay it out, `null` if it has no list. */
    private data class Kind(val type: String, val group: AsnListGroup?)

    private val kinds = listOf(
        Kind("INTEGER", null),
        Kind("INTEGER(0..9)", null),
        Kind("SEQUENCE{a INTEGER,b BOOLEAN OPTIONAL,c UTF8String DEFAULT \"x\"}", AsnListGroup.entries.first()),
        Kind("SET{a INTEGER,b BOOLEAN}", AsnListGroup.entries.first()),
        Kind("CHOICE{a INTEGER,b BOOLEAN}", AsnListGroup.entries.first()),
        Kind("ENUMERATED{red,green(5),blue}", AsnListGroup.entries.first()),
        Kind("BIT STRING{read(0),write(1)}", AsnListGroup.entries.first()),
        Kind("SEQUENCE OF SEQUENCE{a INTEGER,b BOOLEAN}", AsnListGroup.entries.first()),
        Kind("[APPLICATION 3]IMPLICIT INTEGER", null),
        Kind("SEQUENCE{a [0]INTEGER,b[1] EXPLICIT BOOLEAN}", AsnListGroup.entries.first()),
    )

    override fun setUp() {
        super.setUp()
        CodeStyle.setTemporarySettings(project, CodeStyle.createTestSettings(CodeStyle.getSettings(project)))
    }

    override fun tearDown() {
        try {
            CodeStyle.dropTemporarySettings(project)
        } finally {
            super.tearDown()
        }
    }

    private val custom: AsnCodeStyleSettings
        get() = CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java)

    private fun format(text: String): String {
        myFixture.configureByText(AsnFileType, text)
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(myFixture.file)
        }
        return myFixture.file.text
    }

    private fun indentOf(line: String): Int = line.length - line.trimStart().length

    /** The lines between the first line and the last line of the assignment at [name], the body of its type. */
    private fun inner(formatted: String, name: String): List<String> {
        val lines = formatted.lines()
        val start = lines.indexOfFirst { it.trim().startsWith(name) }
        val end = lines.drop(start + 1).indexOfFirst { it.isNotBlank() && indentOf(it) <= indentOf(lines[start]) }
        val last = if (end < 0) lines.size else start + 1 + end
        return lines.subList(start + 1, last).filter { it.isNotBlank() }
    }

    /**
     * Use case: every kind of type, once as the type of a value assignment and once as a type assignment, with the
     * code style defaults.
     * Expected: the lines inside the type are equal, whatever the kind of type is.
     */
    fun testLayoutOfTypeEqualsLayoutOfValueAssignment() {
        for (kind in kinds) {
            val formatted = format(
                "M DEFINITIONS ::= BEGIN\nvalue ${kind.type} ::= 1\nTypeName ::= ${kind.type}\nEND",
            )
            assertEquals(kind.type, inner(formatted, "value"), inner(formatted, "TypeName"))
        }
    }

    /**
     * Use case: every kind of type with a list, with each wrap option of the list group set in the code style.
     * Expected: the lines inside the type of a type assignment equal the ones of a value assignment for every
     * option, so the options act on type assignments exactly as on value assignments.
     */
    fun testEveryWrapOptionActsAlike() {
        for (wrap in AsnListWrap.entries) {
            for (group in AsnListGroup.entries) custom.setListWrap(group, wrap)
            for (kind in kinds.filter { it.group != null }) {
                val formatted = format(
                    "M DEFINITIONS ::= BEGIN\nvalue ${kind.type} ::= 1\nTypeName ::= ${kind.type}\nEND",
                )
                assertEquals("$wrap ${kind.type}", inner(formatted, "value"), inner(formatted, "TypeName"))
            }
        }
    }

    /**
     * Use case: the blank lines around structures are set to a number, for every list group.
     * Expected: they apply to a type assignment like to a value assignment, in front of and behind it.
     */
    fun testBlankLinesAroundStructuresActAlike() {
        for (count in 0..2) {
            for (group in AsnListGroup.entries) custom.setTypeBlankLines(group, count)
            val formatted = format(
                "M DEFINITIONS ::= BEGIN\nfirst INTEGER ::= 1\nvalue SEQUENCE{a INTEGER} ::= {a 1}\n" +
                    "second INTEGER ::= 2\nTypeName ::= SEQUENCE{a INTEGER}\nthird INTEGER ::= 3\nEND",
            )
            val lines = formatted.lines()
            fun indexOf(name: String) = lines.indexOfFirst { it.trim().startsWith(name) }
            fun blanksBefore(index: Int) = lines.subList(0, index).reversed().takeWhile { it.isBlank() }.size
            assertEquals("before, count $count", blanksBefore(indexOf("value")), blanksBefore(indexOf("TypeName")))
            assertEquals("after, count $count", blanksBefore(indexOf("second")), blanksBefore(indexOf("third")))
        }
    }

    /**
     * Use case: badly formatted type assignments, several in one line, with comments in between.
     * Expected: every type assignment stands in a line of its own, all with the same indent, and the comment stays.
     */
    fun testEveryAssignmentInLineOfItsOwn() {
        val formatted = format(
            "M DEFINITIONS ::= BEGIN A ::= INTEGER B::=A -- note\n   C ::=   SEQUENCE{a B} x C ::= {a 1} END",
        )
        val lines = formatted.lines().filter { it.isNotBlank() }
        val assignments = lines.filter { Regex("""^\s*([ABCx])\b""").containsMatchIn(it) }
        assertEquals(4, assignments.size)
        assertEquals(1, assignments.map(::indentOf).toSet().size)
        assertTrue(indentOf(assignments.first()) > 0)
        assertTrue(formatted.contains("-- note"))
        assertTrue(lines.single { it.trim().startsWith("B") }.contains("::="))
    }

    /**
     * Use case: the space around `::=` of a type assignment.
     * Expected: one space on each side, like in a value assignment, whatever the text had before.
     */
    fun testSpaceAroundAssign() {
        val formatted = format("M DEFINITIONS ::= BEGIN\nA::=INTEGER\nB   ::=    A\nEND")
        val lines = formatted.lines().map { it.trim() }
        assertTrue(lines.contains("A ::= INTEGER"))
        assertTrue(lines.contains("B ::= A"))
    }

    /**
     * Use case: formatted text of every kind of type assignment is formatted again.
     * Expected: nothing changes, and the text stays parsable without a change of its non whitespace characters.
     */
    fun testFormattingIsIdempotentAndKeepsText() {
        for (kind in kinds) {
            val source = "M DEFINITIONS ::= BEGIN\nTypeName ::= ${kind.type}\nEND"
            val once = format(source)
            assertEquals(kind.type, once, format(once))
            assertEquals(kind.type, source.filterNot { it.isWhitespace() }, once.filterNot { it.isWhitespace() })
        }
    }

    /**
     * Use case: the user formats incomplete type assignments while typing.
     * Expected: no exception for any prefix of a complete example, the non whitespace text is kept.
     */
    fun testFormattingIncompleteTypeAssignments() {
        val text = "M DEFINITIONS ::= BEGIN A ::= INTEGER B ::= SEQUENCE{a A,b [0]A OPTIONAL} x B ::= {a 1} END"
        for (length in 0..text.length step 3) {
            val source = text.substring(0, length)
            assertEquals(source.filterNot { it.isWhitespace() }, format(source).filterNot { it.isWhitespace() })
        }
    }
}
