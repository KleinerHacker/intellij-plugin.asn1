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
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListGroup
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidWrap

/**
 * Robustness of the formatter against incomplete and invalid text, which is what the editor holds while the user types:
 * it must never throw and never change anything but whitespace. Slow (many formatting runs), so an integration test.
 */
class AsnFormatterRobustnessIT : BasePlatformTestCase() {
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

    private fun format(text: String): String {
        myFixture.configureByText(AsnFileType, text)
        WriteCommandAction.runWriteCommandAction(project) {
            CodeStyleManager.getInstance(project).reformat(myFixture.file)
        }
        return myFixture.file.text
    }

    private fun assertOnlyWhitespaceChanged(text: String) {
        val result = format(text)
        assertEquals("for '$text'", text.filterNot { it.isWhitespace() }, result.filterNot { it.isWhitespace() })
    }

    /**
     * Use case: the user is typing a module, every prefix of the badly formatted sample file is in the editor once.
     * Expected: formatting never throws, whatever the prefix ends in (module name, object identifier, string, comment,
     * structure), and the tokens stay exactly the same.
     */
    fun testEveryPrefixOfTheSampleFormats() {
        val sample = checkNotNull(javaClass.getResource("/formatting/AsnUnformatted.asn")).readText().replace("\r\n", "\n")

        for (length in 0..sample.length) {
            assertOnlyWhitespaceChanged(sample.substring(0, length))
        }
    }

    /**
     * Use case: incomplete and invalid texts: an empty file, a comment only, an opening brace only, a text ending in a
     * block comment, in a string and in the middle of a header, a module without `END`, stray tokens in the body and
     * text between modules.
     * Expected: none of them throws and only whitespace changes.
     */
    fun testIncompleteTexts() {
        val texts = listOf(
            "", "   ", "-- only a comment", "{", "}", "/* open comment", "M DEFINITIONS ::= BEGIN /* open",
            "M DEFINITIONS ::= BEGIN a UTF8String ::= \"open", "M {", "M { iso(", "M DEFINITIONS XER", "M DEFINITIONS ::=",
            "M DEFINITIONS ::= BEGIN", "M DEFINITIONS ::= BEGIN a INTEGER ::=", "M DEFINITIONS ::= BEGIN T ::= INTEGER END",
            "M DEFINITIONS ::= BEGIN ::= ::= END", "::= BEGIN END", "x y z", "A DEFINITIONS ::= BEGIN END junk B",
            "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER,", "M DEFINITIONS ::= BEGIN } { END",
        )

        for (text in texts) {
            assertOnlyWhitespaceChanged(text)
        }
    }

    /**
     * Use case: the same incomplete texts with every combination of the header options.
     * Expected: none of them throws and only whitespace changes.
     */
    fun testIncompleteTextsWithEveryOption() {
        val texts = listOf(
            "M { iso(1) DEFINITIONS XER INSTRUCTIONS AUTOMATIC", "M DEFINITIONS AUTOMATIC TAGS ::=",
            "M { iso(1) 3 } DEFINITIONS AUTOMATIC TAGS EXTENSIBILITY ::= BEGIN a INTEGER",
        )
        val custom = CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java)
        for (oid in AsnOidWrap.entries) {
            for (position in AsnOidPosition.entries) {
                for (definitions in AsnDefinitionsWrap.entries) {
                    for (begin in AsnBeginWrap.entries) {
                        custom.OID_WRAP = oid.id
                        custom.OID_POSITION = position.id
                        custom.DEFINITIONS_WRAP = definitions.id
                        custom.BEGIN_WRAP = begin.id
                        for (text in texts) {
                            assertOnlyWhitespaceChanged(text)
                        }
                    }
                }
            }
        }
    }

    /**
     * Use case: incomplete texts around `BEGIN` and `END` (comments in the line of `BEGIN`, no module body, no `END`,
     * stray blank lines) with every combination of the blank line options.
     * Expected: none of them throws and only whitespace changes.
     */
    fun testIncompleteTextsWithEveryBlankLineOption() {
        val texts = listOf(
            "M DEFINITIONS ::= BEGIN -- note", "M DEFINITIONS ::= BEGIN /* open", "M DEFINITIONS ::= BEGIN\n\n\n",
            "M DEFINITIONS ::= BEGIN\n\n\nEND", "M DEFINITIONS ::= BEGIN /* c */ a INTEGER ::=\n\nEND",
            "M DEFINITIONS ::= BEGIN -- c\n-- d\n\n\na INTEGER ::= 1 -- e\n\n\n-- f\nEND", "M DEFINITIONS ::= END",
            "BEGIN\n\nEND", "END",
        )
        val custom = CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java)
        for (after in listOf(-1, 0, 2, 99)) {
            for (before in listOf(-1, 0, 2, 99)) {
                for (keep in listOf(true, false)) {
                    custom.BLANK_LINES_AFTER_BEGIN = after
                    custom.BLANK_LINES_BEFORE_END = before
                    custom.KEEP_EXTRA_BLANK_LINES = keep
                    for (text in texts) {
                        assertOnlyWhitespaceChanged(text)
                    }
                }
            }
        }
    }

    /**
     * Use case: every prefix of a module with every kind of list, constraint operators, commas, colons and a minus sign,
     * with every layout of the lists (numbers 1 and 3) and the spaces around the operators switched on and off.
     * Expected: formatting never throws, whatever the prefix ends in (inside a list, a range, a binary value, behind a
     * minus sign), and only whitespace changes.
     */
    fun testEveryPrefixWithEveryListLayout() {
        val sample = "M DEFINITIONS ::= BEGIN a SEQUENCE { x INTEGER, y SEQUENCE { z INTEGER } } ::= { x 1, y { z -2 } } " +
            "b ENUMERATED { p, q, r, s } ::= p c BIT STRING { u(0), v(1), w(2), t(3) } ::= { u, v, w, t } " +
            "d OBJECT IDENTIFIER ::= { iso(1) 840 } e INTEGER (1..10 | 20<..30 ^ 25 ! 5) ::= 5 " +
            "f CHOICE { n INTEGER } ::= n: 1 g SEQUENCE OF INTEGER ::= { 1, 2 } h BIT STRING ::= '10 01'B " +
            "i SEQUENCE { n INTEGER } (WITH COMPONENTS { ..., n PRESENT }) ::= { n 1 } END"
        val custom = CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java)
        for (wrap in AsnListWrap.entries) {
            for (count in listOf(1, 3)) {
                for (group in AsnListGroup.entries) {
                    custom.setListWrap(group, wrap)
                    custom.setListWrapCount(group, count)
                }
                custom.SPACE_AROUND_RANGE = count == 1
                custom.SPACE_AROUND_SET_OPERATORS = count == 3
                custom.SPACE_AROUND_EXCEPTION_MARK = wrap.id % 2 == 0
                for (length in 0..sample.length) {
                    assertOnlyWhitespaceChanged(sample.substring(0, length))
                }
            }
        }
    }

    /**
     * Use case: incomplete lists and values, with a comment, a string and a binary value open at the end.
     * Expected: none of them throws and only whitespace changes, with every layout of the lists.
     */
    fun testIncompleteListsWithEveryLayout() {
        val texts = listOf(
            "M DEFINITIONS ::= BEGIN a SEQUENCE { x INTEGER, -- open", "M DEFINITIONS ::= BEGIN a SEQUENCE { ,, } ::= { , }",
            "M DEFINITIONS ::= BEGIN a INTEGER (1.. | ) ::= - ", "M DEFINITIONS ::= BEGIN a BIT STRING ::= '10", "M DEFINITIONS ::= BEGIN a CHOICE { x INTEGER } ::= x :",
            "M DEFINITIONS ::= BEGIN a OBJECT IDENTIFIER ::= { iso( 1", "M DEFINITIONS ::= BEGIN a SEQUENCE { x INTEGER } (WITH COMPONENTS { ..., ",
            "M DEFINITIONS ::= BEGIN a ENUMERATED { x, y ::= { } END",
        )
        val custom = CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java)
        for (wrap in AsnListWrap.entries) {
            for (group in AsnListGroup.entries) {
                custom.setListWrap(group, wrap)
            }
            for (text in texts) {
                assertOnlyWhitespaceChanged(text)
            }
        }
    }

    /**
     * Use case: every prefix of a module with structures, classes, `WITH SYNTAX`, objects in both notations and `WITH COMPONENTS`, whose parts have
     * different lengths, with every layout of the lists and the five switches of the alignment in columns all on or all off.
     * Expected: formatting never throws, whatever the prefix ends in (inside a row, behind a modifier, in a nested list),
     * and only whitespace changes.
     */
    fun testEveryPrefixWithEveryAlignmentSwitch() {
        val sample = "M DEFINITIONS ::= BEGIN a SEQUENCE { name UTF8String, age INTEGER OPTIONAL, n SEQUENCE { x INTEGER } DEFAULT { x 1 }, " +
            "z REAL DEFAULT 1 } ::= { name \"a\", age 1, n { x 2 } } " +
            "OP ::= CLASS { &code INTEGER UNIQUE, &Arg OPTIONAL, &Result DEFAULT INTEGER, &id INTEGER DEFAULT 3 } " +
            "WITH SYNTAX { CODE &code ARGUMENT TYPE &Arg, RESULT &Result [NAME &id] } " +
            "s OP ::= { CODE 1 ARGUMENT TYPE INTEGER, RESULT INTEGER NAME 2 } " +
            "r OP ::= { &code 2, &Arg INTEGER, &id 3, &nested { &x 1 } } " +
            "i SEQUENCE { n INTEGER, longer INTEGER } (WITH COMPONENTS { ..., n PRESENT, longer (1..5) ABSENT, k OPTIONAL }) ::= { n 1 } END"
        val custom = CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java)
        for (aligned in listOf(false, true)) {
            custom.ALIGN_STRUCTURES = aligned
            custom.ALIGN_CLASSES = aligned
            custom.ALIGN_OBJECT_RAW = aligned
            custom.ALIGN_OBJECT_SYNTAX = aligned
            custom.ALIGN_WITH_COMPONENTS = aligned
            for (wrap in AsnListWrap.entries) {
                for (group in AsnListGroup.entries) {
                    custom.setListWrap(group, wrap)
                    custom.setListWrapCount(group, 1)
                }
                for (group in listOf(AsnListGroup.OBJECT_RAW, AsnListGroup.OBJECT_SYNTAX)) {
                    custom.setObjectPhraseWrap(group, wrap)
                    custom.setObjectPhraseWrapCount(group, 1)
                }
                for (length in 0..sample.length) {
                    assertOnlyWhitespaceChanged(sample.substring(0, length))
                }
            }
        }
    }
}
