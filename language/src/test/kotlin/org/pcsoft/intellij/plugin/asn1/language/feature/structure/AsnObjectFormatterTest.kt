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
 * Tests for the formatter of information objects: the body is laid out in phrases like the `WITH SYNTAX` list of a
 * class (a setting of the raw notation, or the words and values from a word of the class's syntax up to the next one),
 * every phrase in a line of its own while the body is wrapped. The parts of one phrase are in one line, wrapped if they
 * do not fit, always wrapped, or wrapped above a number of parts, as set.
 */
class AsnObjectFormatterTest : BasePlatformTestCase() {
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
        // The alignment in columns has its own tests below; here every part is one space apart.
        custom.ALIGN_OBJECTS = false
        for (group in AsnListGroup.entries) {
            custom.setListWrap(group, AsnListWrap.SINGLE_LINE)
            custom.setTypeBlankLines(group, 0)
        }
        custom.setListWrap(AsnListGroup.OBJECT, AsnListWrap.ALWAYS_WRAPPED)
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

    /** The text of the objects behind the class, as lines without the indent of the assignment and trailing spaces. */
    private fun formatObjects(objects: String): List<String> =
        format("M DEFINITIONS ::= BEGIN $declarations $objects END").lines()
            .map { it.removeSuffix(" ") }
            .dropWhile { !it.contains("a OP ::=") }
            .dropLastWhile { it == "END" }

    private val declarations = "Level ::= INTEGER OP ::= CLASS { &code INTEGER, &Arg } WITH SYNTAX { CODE &code ARG &Arg }"

    /**
     * Use case: an object in the raw notation written in one line, the default of the body (always wrapped).
     * Expected: every setting in a line of its own, the comma stays at the end of its line, the ampersand sticks to its
     * name, the braces are laid out as in a `SEQUENCE`.
     */
    fun testRawBodyIsWrapped() {
        val result = formatObjects("a OP ::= {&  code 1 , &Arg Level}")
        assertEquals(listOf("    a OP ::= {", "        &code 1,", "        &Arg Level", "    }"), result)
    }

    /**
     * Use case: an object in the notation of `WITH SYNTAX`, wrapped.
     * Expected: every phrase (from a word of the class's syntax up to the next one) in a line of its own, the words and
     * values of a phrase stay in its line.
     */
    fun testSyntaxBodyIsWrapped() {
        val result = formatObjects("a OP ::= { CODE 1 ARG Level }")
        assertEquals(listOf("    a OP ::= {", "        CODE 1", "        ARG Level", "    }"), result)
    }

    /**
     * Use case: the body is set to one line, wrapped above a number of phrases, or wrapped if it does not fit.
     * Expected: one line for [AsnListWrap.SINGLE_LINE]; a body with two phrases stays in one line above a count of 2 and is
     * wrapped above a count of 1; with a narrow right margin the body is wrapped phrase by phrase.
     */
    fun testBodyLayouts() {
        custom.setListWrap(AsnListGroup.OBJECT, AsnListWrap.SINGLE_LINE)
        assertEquals(listOf("    a OP ::= { CODE 1 ARG Level }"), formatObjects("a OP ::= {\n CODE 1\n ARG Level\n}"))

        custom.setListWrap(AsnListGroup.OBJECT, AsnListWrap.WRAP_ABOVE_COUNT)
        custom.setListWrapCount(AsnListGroup.OBJECT, 2)
        assertEquals(listOf("    a OP ::= { CODE 1 ARG Level }"), formatObjects("a OP ::= { CODE 1 ARG Level }"))
        custom.setListWrapCount(AsnListGroup.OBJECT, 1)
        assertEquals(4, formatObjects("a OP ::= { CODE 1 ARG Level }").size)

        custom.setListWrap(AsnListGroup.OBJECT, AsnListWrap.WRAP_IF_LONG)
        settings.setRightMargin(AsnLanguage, 24)
        val lines = formatObjects("a OP ::= { CODE 1 ARG Level }")
        assertTrue(lines.toString(), lines.size > 1)
        assertTrue(lines.toString(), lines.any { it.trim() == "CODE 1" })
    }

    /**
     * Use case: the parts of one phrase are set to be forced into one line, written over several lines.
     * Expected: every phrase is joined to one line, in both notations, even if the body is wrapped.
     */
    fun testPhraseForcedIntoOneLine() {
        custom.setObjectPhraseWrap(AsnListWrap.SINGLE_LINE)
        settings.setRightMargin(AsnLanguage, 20)

        assertEquals(
            listOf("    a OP ::= {", "        CODE 1", "        ARG Level", "    }"),
            formatObjects("a OP ::= {\n CODE\n   1\n ARG\n   Level\n}"),
        )
        assertEquals(
            listOf("    a OP ::= {", "        &code 1,", "        &Arg Level", "    }"),
            formatObjects("a OP ::= {\n &code\n   1,\n &Arg\n   Level\n}"),
        )
    }

    /**
     * Use case: the phrase is set to be wrapped only if it does not fit, the default, with a short and with a narrow margin.
     * Expected: a phrase that fits stays in one line, a phrase that does not fit puts its parts behind the first one into
     * lines of their own, indented.
     */
    fun testPhraseWrappedIfLong() {
        assertEquals(AsnListWrap.WRAP_IF_LONG, custom.objectPhraseWrap())
        assertEquals(
            listOf("    a OP ::= {", "        CODE 1", "        ARG Level", "    }"),
            formatObjects("a OP ::= { CODE 1 ARG Level }"),
        )

        settings.setRightMargin(AsnLanguage, 10)
        val lines = formatObjects("a OP ::= { CODE 1 ARG Level }")
        assertTrue(lines.toString(), lines.any { it.trim() == "CODE" })
        assertTrue(lines.toString(), lines.any { it.trim() == "1" })
        assertTrue(lines.toString(), lines.any { it.trim() == "ARG" })
        assertTrue(lines.toString(), lines.any { it.trim() == "Level" })
    }

    /**
     * Use case: the phrase is set to be always wrapped, in both notations.
     * Expected: the first part stays at the start of the line, every further part is in a line of its own, indented
     * deeper than the phrase.
     */
    fun testPhraseAlwaysWrapped() {
        custom.setObjectPhraseWrap(AsnListWrap.ALWAYS_WRAPPED)

        val syntax = formatObjects("a OP ::= { CODE 1 ARG Level }")
        assertEquals(listOf("    a OP ::= {", "        CODE", "1", "        ARG", "Level", "    }").map { it.trim() }, syntax.map { it.trim() })
        assertTrue(syntax.toString(), syntax[2].length - syntax[2].trimStart().length > syntax[1].length - syntax[1].trimStart().length)

        val raw = formatObjects("a OP ::= { &code 1, &Arg Level }")
        assertEquals(listOf("a OP ::= {", "&code", "1,", "&Arg", "Level", "}"), raw.map { it.trim() })
        assertTrue(raw.toString(), raw[2].length - raw[2].trimStart().length > raw[1].length - raw[1].trimStart().length)
    }

    /**
     * Use case: the phrase is set to be wrapped above a number of parts.
     * Expected: a phrase with up to that number of parts stays in one line, a phrase with more parts has every part in a
     * line of its own.
     */
    fun testPhraseWrappedAboveCount() {
        custom.setObjectPhraseWrap(AsnListWrap.WRAP_ABOVE_COUNT)
        custom.setObjectPhraseWrapCount(2)
        assertEquals(
            listOf("    a OP ::= {", "        CODE 1", "        ARG Level", "    }"),
            formatObjects("a OP ::= { CODE 1 ARG Level }"),
        )

        custom.setObjectPhraseWrapCount(1)
        val lines = formatObjects("a OP ::= { CODE 1 ARG Level }")
        assertEquals(listOf("a OP ::= {", "CODE", "1", "ARG", "Level", "}"), lines.map { it.trim() })
    }

    /**
     * Use case: the settings and phrases of an object are aligned in columns while the body is wrapped.
     * Expected: the values of the raw notation start in the same column; the words of the phrases of `WITH SYNTAX` too;
     * with the switch off every value is one space apart.
     */
    fun testColumns() {
        custom.ALIGN_OBJECTS = true
        val raw = formatObjects("a OP ::= { &code 1, &Arg Level }")
        assertEquals(raw.toString(), raw[1].indexOf("1"), raw[2].indexOf("Level"))

        val syntax = formatObjects("a OP ::= { CODE 1 ARG Level }")
        assertEquals(syntax.toString(), syntax[1].indexOf("1"), syntax[2].indexOf("Level"))

        custom.ALIGN_OBJECTS = false
        assertEquals("        &code 1,", formatObjects("a OP ::= { &code 1, &Arg Level }")[1])
    }

    /**
     * Use case: the body is empty, the object has no class, the body is nested, or the text is not complete.
     * Expected: nothing is thrown, no text is lost or added besides blanks and line breaks, the empty body is laid out as
     * the setting for empty braces says.
     */
    fun testIncompleteAndUnknown() {
        assertEquals(listOf("    a OP ::= { }"), formatObjects("a OP ::= {}"))

        val unknown = format("M DEFINITIONS ::= BEGIN b Unknown ::= { X 1 Y 2 } END")
        assertEquals("b Unknown ::= { X 1 Y 2 }".replace(" ", ""), unknown.removePrefix("M DEFINITIONS ::= BEGIN").removeSuffix("END").replace(Regex("\\s"), ""))

        val incomplete = format("M DEFINITIONS ::= BEGIN $declarations a OP ::= { CODE 1 ARG")
        assertEquals(
            "$declarations a OP ::= { CODE 1 ARG".replace(Regex("\\s"), ""),
            incomplete.removePrefix("M DEFINITIONS ::= BEGIN").replace(Regex("\\s"), ""),
        )
    }

    /**
     * Use case: a nested body as the value of a setting.
     * Expected: the nested body is laid out like a body of its own, the outer phrase keeps its value.
     */
    fun testNestedBody() {
        val lines = formatObjects("a OP ::= { &code 1, &Arg Level, &sub { &x 1 } }")
        assertEquals("&code 1,", lines[1].trim())
        assertTrue(lines.toString(), lines.any { it.trim().startsWith("&sub {") })
    }

    /**
     * Use case: an object is formatted twice, with every combination of the layout of the body and of the phrase.
     * Expected: the second formatting does not change the text of the first one.
     */
    fun testFormattingIsIdempotent() {
        settings.setRightMargin(AsnLanguage, 30)
        for (body in listOf(AsnListWrap.SINGLE_LINE, AsnListWrap.WRAP_IF_LONG, AsnListWrap.ALWAYS_WRAPPED)) {
            for (phrase in AsnListWrap.entries) {
                for (aligned in listOf(false, true)) {
                    custom.setListWrap(AsnListGroup.OBJECT, body)
                    custom.setObjectPhraseWrap(phrase)
                    custom.setObjectPhraseWrapCount(2)
                    custom.ALIGN_OBJECTS = aligned
                    for (text in listOf("a OP ::= { CODE 1 ARG Level }", "a OP ::= { &code 1, &Arg Level }")) {
                        val once = format("M DEFINITIONS ::= BEGIN $declarations $text END")
                        val twice = format(once)
                        assertEquals("$body $phrase $aligned $text", once, twice)
                    }
                }
            }
        }
    }
}
