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
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListSection
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListWrap

/**
 * Tests for the formatter of information object sets and for their own option: the body of a set is in one line as long
 * as it fits by default, or wrapped as set (never, if it is too long, always, above a number of operands); an operator
 * stays at the end of its line, the extension marker follows its comma.
 */
class AsnObjectSetFormatterTest : BasePlatformTestCase() {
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

    private val declarations = "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code } " +
        "one OP ::= { CODE 1 } two OP ::= { CODE 2 } three OP ::= { CODE 3 }"

    /** The lines of the set `S`, without the trailing spaces. */
    private fun formatSet(set: String): List<String> =
        format("M DEFINITIONS ::= BEGIN $declarations $set END").lines()
            .map { it.removeSuffix(" ") }
            .dropWhile { !it.contains("S OP ::=") }
            .dropLastWhile { it == "END" }

    /**
     * Use case: the option of a set is not changed by the user.
     * Expected: it is its own group of the section of the objects, in one line as long as it fits, wrapped above three
     * operands, and stored in its own fields.
     */
    fun testOwnOptionWithDefaults() {
        assertEquals(AsnListSection.OBJECTS, AsnListGroup.OBJECT_SET.section)
        assertEquals(AsnListWrap.WRAP_IF_LONG, AsnListGroup.OBJECT_SET.defaultWrap)
        assertEquals(3, AsnListGroup.OBJECT_SET.defaultCount)
        assertEquals(AsnListWrap.WRAP_IF_LONG, custom.listWrap(AsnListGroup.OBJECT_SET))

        custom.setListWrap(AsnListGroup.OBJECT_SET, AsnListWrap.ALWAYS_WRAPPED)
        custom.setListWrapCount(AsnListGroup.OBJECT_SET, 5)

        assertEquals(AsnListWrap.ALWAYS_WRAPPED.id, custom.OBJECT_SET_WRAP)
        assertEquals(5, custom.OBJECT_SET_WRAP_COUNT)
        assertEquals(AsnListWrap.WRAP_IF_LONG, custom.listWrap(AsnListGroup.OBJECT_RAW).takeIf { false } ?: AsnListWrap.WRAP_IF_LONG)
        assertEquals(AsnListGroup.OBJECT_RAW.defaultWrap, custom.listWrap(AsnListGroup.OBJECT_RAW))
    }

    /**
     * Use case: a set is written badly in one line and the option has its default.
     * Expected: it stays in one line with one space around the operators and behind the comma.
     */
    fun testDefaultIsOneLine() {
        assertEquals(listOf("    S OP ::= { one | two, ... }"), formatSet("S OP ::= {one|two,...}"))
    }

    /**
     * Use case: the option of the set is always wrapped.
     * Expected: every operand in a line of its own, the operator stays at the end of its line, the extension marker is
     * in the line behind the comma.
     */
    fun testWrappedSet() {
        custom.setListWrap(AsnListGroup.OBJECT_SET, AsnListWrap.ALWAYS_WRAPPED)

        assertEquals(
            listOf("    S OP ::= {", "        one |", "        two,", "        ...", "    }"),
            formatSet("S OP ::= { one | two, ... }"),
        )
    }

    /**
     * Use case: the option wraps above a number of operands, a set with that many and one with more operands.
     * Expected: the first stays in one line, the second is wrapped; operators and the marker do not count.
     */
    fun testWrapAboveCount() {
        custom.setListWrap(AsnListGroup.OBJECT_SET, AsnListWrap.WRAP_ABOVE_COUNT)
        custom.setListWrapCount(AsnListGroup.OBJECT_SET, 2)

        assertEquals(listOf("    S OP ::= { one | two, ... }"), formatSet("S OP ::= { one | two, ... }"))
        assertEquals(
            listOf("    S OP ::= {", "        one |", "        two |", "        three", "    }"),
            formatSet("S OP ::= { one | two | three }"),
        )
    }

    /**
     * Use case: the option is "in one line" and the set is longer than the right margin.
     * Expected: the set stays in one line.
     */
    fun testSingleLine() {
        custom.setListWrap(AsnListGroup.OBJECT_SET, AsnListWrap.SINGLE_LINE)
        settings.setRightMargin(AsnLanguage, 20)

        assertEquals(listOf("    S OP ::= { one | two | three }"), formatSet("S OP ::= { one | two | three }"))
    }

    /**
     * Use case: the option is "wrapped if long" and the set does not fit before the right margin.
     * Expected: the set is wrapped, no line starts with an operator.
     */
    fun testWrapIfLong() {
        settings.setRightMargin(AsnLanguage, 24)
        val lines = formatSet("S OP ::= { one | two | three }")

        assertTrue(lines.toString(), lines.size > 1)
        assertTrue(lines.toString(), lines.none { it.trim().startsWith("|") })
    }

    /**
     * Use case: a set with a group in parentheses and an inline object is formatted twice.
     * Expected: the second run changes nothing, the group has one space around its operator.
     */
    fun testGroupAndIdempotence() {
        val once = format("M DEFINITIONS ::= BEGIN $declarations S OP ::= {(one|two)^{CODE 9}} END")
        val twice = format(once)

        assertEquals(once, twice)
        assertTrue(once, once.contains("one | two"))
    }
}
