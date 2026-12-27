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

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for [AsnDocCommentAnnotator]: the colors of the tags of a documentation comment and what it reports.
 */
class AsnDocCommentAnnotatorTest : BasePlatformTestCase() {
    private fun highlight(body: String): List<HighlightInfo> {
        myFixture.configureByText("M.asn", "M DEFINITIONS ::= BEGIN\n$body\nEND")
        return myFixture.doHighlighting(HighlightSeverity.INFORMATION)
    }

    private fun colored(infos: List<HighlightInfo>, key: TextAttributesKey): List<String> =
        infos.filter { it.forcedTextAttributesKey == key }
            .sortedBy { it.startOffset }
            .map { myFixture.file.text.substring(it.startOffset, it.endOffset) }

    private fun messages(infos: List<HighlightInfo>): List<String> =
        infos.filter { it.severity >= HighlightSeverity.WEAK_WARNING && it.description?.contains("@") == true }
            .mapNotNull { it.description }

    private fun errors(infos: List<HighlightInfo>): List<String> =
        infos.filter { it.severity >= HighlightSeverity.ERROR }.mapNotNull { it.description }

    /**
     * Use case: a documentation comment with tags which all name something that exists.
     * Expected: the tags and the names are colored, nothing is reported.
     */
    fun testTagsAndValuesAreColored() {
        val infos = highlight(
            "Level ::= INTEGER\n/** Uses @ref Level.\n * @field a: first\n * @note text\n */\n" +
                "A ::= SEQUENCE { a Level }",
        )

        assertEquals(listOf("@ref", "@field", "@note"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG))
        assertEquals(listOf("Level", "a"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE))
        assertEquals(emptyList<String>(), errors(infos))
        assertEquals(emptyList<String>(), messages(infos))
    }

    /**
     * Use case: a tag the plugin does not know.
     * Expected: it is colored as a tag and reported as a weak warning which says it can only be shown natively.
     */
    fun testUnknownTagIsAWeakWarning() {
        val infos = highlight("/** @unit metre */ A ::= INTEGER")

        val warning = infos.single { it.description == AsnBundle.message("annotator.doc.tag-unknown", "unit") }
        assertEquals(HighlightSeverity.WEAK_WARNING, warning.severity)
        assertEquals("@unit", myFixture.file.text.substring(warning.startOffset, warning.endOffset))
        assertEquals(listOf("@unit"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG))
    }

    /**
     * Use case: `@ref` names no definition of the module and `@field` no component of the documented type.
     * Expected: both names are errors and not colored as values.
     */
    fun testUnresolvedNames() {
        val infos = highlight("/** @ref Missing\n * @field b */\nA ::= SEQUENCE { a INTEGER }")

        assertEquals(
            setOf(
                AsnBundle.message("annotator.doc.ref-unresolved", "Missing"),
                AsnBundle.message("annotator.doc.field-unresolved", "b"),
            ),
            errors(infos).toSet(),
        )
        assertEquals(emptyList<String>(), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE))
    }

    /**
     * Use case: the documented type is a reference to another one, an enumeration, named bits or a class.
     * Expected: `@field` finds the names of the type at the end of the chain.
     */
    fun testFieldsOfEveryKindOfDefinition() {
        val infos = highlight(
            "S ::= SEQUENCE { a INTEGER }\n" +
                "/** @field a */ T ::= S\n" +
                "/** @field red */ E ::= ENUMERATED { red }\n" +
                "/** @field on */ B ::= BIT STRING { on(0) }\n" +
                "/** @field &code\n * @field Type */ C ::= CLASS { &code INTEGER, &Type }\n" +
                "O ::= CHOICE {\n/** @field x */ inner SEQUENCE { x INTEGER } }",
        )

        assertEquals(emptyList<String>(), errors(infos))
        assertEquals(
            listOf("a", "red", "on", "code", "Type", "x"),
            colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE),
        )
    }

    /**
     * Use case: `@field` in a comment with nothing behind it, or in front of a type without components.
     * Expected: the name is reported as unresolved.
     */
    fun testFieldWithoutDocumentedMembers() {
        val infos = highlight("/** @field a */ A ::= INTEGER\n/** @field b */")

        assertEquals(2, errors(infos).size)
    }

    /**
     * Use case: a comment in front of a module refers to a definition of this module.
     * Expected: it is found.
     */
    fun testCommentInFrontOfTheModule() {
        myFixture.configureByText("M.asn", "/** Starts with @ref A. */\nM DEFINITIONS ::= BEGIN A ::= INTEGER END")

        assertEquals(emptyList<String>(), errors(myFixture.doHighlighting(HighlightSeverity.INFORMATION)))
    }

    /**
     * Use case: the same text in an ordinary comment.
     * Expected: nothing is colored or reported.
     */
    fun testOrdinaryCommentIsIgnored() {
        val infos = highlight("/* @ref Missing @unit */\n-- @field b\nA ::= INTEGER")

        assertEquals(emptyList<String>(), errors(infos))
        assertEquals(emptyList<String>(), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG))
    }

    /**
     * Use case: a definition which is only named in a documentation comment.
     * Expected: it is still reported as unused.
     */
    fun testDocumentationReferenceIsNoUse() {
        val infos = highlight("/** @ref B */ A ::= INTEGER\nB ::= INTEGER")

        assertTrue(infos.any { it.description == AsnBundle.message("annotator.type-assignment.unused", "B") })
    }

    /**
     * Use case: a documentation comment with tags is typed character by character in front of a definition.
     * Expected: no annotator fails on any beginning of it.
     */
    fun testEveryPrefixIsAnnotated() {
        val comment = "/** @ref A\n * @field a: x */"
        for (end in 1..comment.length) {
            highlight("${comment.substring(0, end)}\nA ::= SEQUENCE { a INTEGER }")
        }
    }
}
