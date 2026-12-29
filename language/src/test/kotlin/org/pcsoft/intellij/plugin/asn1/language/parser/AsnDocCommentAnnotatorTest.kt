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
     * Use case: a documentation comment and an ordinary block comment with Markdown.
     * Expected: the formats of the documentation comment are highlighted, nothing is reported.
     */
    fun testMarkdownIsHighlighted() {
        val infos = highlight("/** **b** *i* ~~s~~ `c` [l](u) */\n/* **no** */\nA ::= INTEGER")

        assertEquals(emptyList<String>(), errors(infos))
        assertEquals(listOf("**b**"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_BOLD))
        assertEquals(listOf("*i*"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_ITALIC))
        assertEquals(listOf("~~s~~"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_STRIKETHROUGH))
        assertEquals(listOf("`c`"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_CODE))
        assertEquals(listOf("[l](u)"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_LINK))
    }

    /**
     * Use case: `@field` in front of a `SEQUENCE OF` or `SET OF`, nested, with a named element, with a referenced element
     * type and behind a reference to the collection.
     * Expected: the members of the element type behind `OF` are found.
     */
    fun testFieldsOfTheElementType() {
        val infos = highlight(
            "Item ::= SEQUENCE { a INTEGER }\n" +
                "/** @field a */ Items ::= SEQUENCE OF Item\n" +
                "/** @field b */ Nested ::= SEQUENCE SIZE (1..2) OF SET OF SEQUENCE { b INTEGER }\n" +
                "/** @field c */ Named ::= SET OF entry CHOICE { c INTEGER }\n" +
                "/** @field red */ Colours ::= SEQUENCE OF ENUMERATED { red }\n" +
                "/** @field a */ Alias ::= Items",
        )

        assertEquals(emptyList<String>(), errors(infos))
        assertEquals(listOf("a", "b", "c", "red", "a"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE))
        assertFalse(infos.any { it.description == AsnBundle.message("annotator.doc.tag-misplaced", "field") })
    }

    /**
     * Use case: a `SEQUENCE OF` with elements without members, and collections which refer to each other endlessly.
     * Expected: the first is a misplaced tag; the others end without failure and are not called misplaced.
     */
    fun testCollectionsWithoutMembers() {
        val misplaced = AsnBundle.message("annotator.doc.tag-misplaced", "field")

        assertTrue(highlight("/** @field a */ A ::= SEQUENCE OF INTEGER").any { it.description == misplaced })
        assertFalse(highlight("/** @field a */ A ::= SEQUENCE OF A").any { it.description == misplaced })
        assertFalse(
            highlight("/** @field a */ A ::= SEQUENCE OF B\nB ::= SET OF A").any { it.description == misplaced },
        )
    }

    /**
     * Use case: `@field` and `@param` in front of a type without members, of an object, and with nothing behind them.
     * Expected: each tag is a warning and no error about its name.
     */
    fun testMemberTagsAtAWrongPlace() {
        val infos = highlight(
            "/** @field a */ A ::= INTEGER\n/** @param b */ b INTEGER ::= 1\n" +
                "C ::= CLASS { &c INTEGER }\n/** @field c */ o C ::= { &c 1 }\n/** @param d */",
        )

        assertEquals(
            listOf("field", "param", "field", "param").map { AsnBundle.message("annotator.doc.tag-misplaced", it) },
            infos.filter { it.severity == HighlightSeverity.WARNING && it.description?.contains("@") == true }
                .sortedBy { it.startOffset }
                .map { it.description },
        )
        assertEquals(emptyList<String>(), errors(infos))
    }

    /**
     * Use case: `@class`, `@category` and `@revision` in front of a type, a class, a value, a component and a module,
     * and with nothing behind them.
     * Expected: `@class` only fits a type or class, the other two every definition and a module.
     */
    fun testDefinitionTags() {
        val tags = "/**\n * @class C\n * @category c\n * @revision 1\n */"
        fun warnings(body: String) = highlight(body)
            .filter { it.severity == HighlightSeverity.WARNING && it.description?.contains("@") == true }
            .sortedBy { it.startOffset }
            .map { it.description }

        val wrongType = AsnBundle.message("annotator.doc.tag-misplaced-type", "class")
        val wrongDefinitions = listOf("category", "revision")
            .map { AsnBundle.message("annotator.doc.tag-misplaced-definition", it) }

        assertEquals(emptyList<String>(), warnings("$tags\nA ::= INTEGER"))
        assertEquals(emptyList<String>(), warnings("$tags\nC ::= CLASS { &c INTEGER }"))
        assertEquals(listOf(wrongType), warnings("$tags\na INTEGER ::= 1"))
        assertEquals(listOf(wrongType) + wrongDefinitions, warnings("A ::= SEQUENCE {\n$tags\na INTEGER }"))
        assertEquals(listOf(wrongType) + wrongDefinitions, warnings(tags))

        myFixture.configureByText("M.asn", "$tags\nM DEFINITIONS ::= BEGIN END")
        val module = myFixture.doHighlighting(HighlightSeverity.INFORMATION)
        assertEquals(
            listOf(wrongType),
            module.filter { it.severity == HighlightSeverity.WARNING && it.description?.contains("@") == true }
                .map { it.description },
        )
    }

    /**
     * Use case: `@param` is used like `@field`, and the documented type cannot be followed.
     * Expected: the name is checked like the one of `@field`; with an unknown type no tag is called misplaced.
     */
    fun testParamIsCheckedLikeField() {
        val infos = highlight("/** @param a\n * @param b */\nA ::= SEQUENCE { a INTEGER }\n/** @field c */ B ::= Missing")

        assertEquals(listOf("a"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE))
        assertTrue(errors(infos).contains(AsnBundle.message("annotator.doc.field-unresolved", "b")))
        assertFalse(infos.any { it.description == AsnBundle.message("annotator.doc.tag-misplaced", "field") })
    }

    /**
     * Use case: known tags stand in the middle of a text, also behind another tag; `@ref` does so, too.
     * Expected: each of them is warned as misplaced, `@ref` is not.
     */
    fun testTagsInARunningText() {
        val infos = highlight(
            "/** Text @field a and {@note b}, see {@ref A}.\n * @note fine, but @see x */\nA ::= SEQUENCE { a INTEGER }",
        )

        assertEquals(
            listOf("field", "note", "see").map { AsnBundle.message("annotator.doc.tag-inline", it) },
            infos.filter { it.severity == HighlightSeverity.WARNING && it.description?.contains("@") == true }
                .sortedBy { it.startOffset }
                .map { it.description },
        )
    }

    /**
     * Use case: tag words inside of code, in a fenced block of code, in an e-mail address and an unknown word behind "@"
     * in a running text.
     * Expected: nothing is warned or colored as a tag.
     */
    fun testAtSignsWhichAreNoTags() {
        val infos = highlight(
            "/**\n * `@note` and mail@see.org, @unit too\n * ```\n * @category in code\n * and @class too\n" +
                " * ```\n */\nA ::= INTEGER",
        )

        assertEquals(emptyList<String>(), messages(infos))
        assertEquals(emptyList<String>(), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG))
    }

    /**
     * Use case: the quick fix of a misplaced tag is applied.
     * Expected: the tag disappears with its description, the other tags of the comment stay.
     */
    fun testQuickFixRemovesTheTag() {
        myFixture.configureByText(
            "M.asn",
            "M DEFINITIONS ::= BEGIN\n/**\n * @param <caret>a: gone\n *   and gone\n * @note stays\n */\nA ::= INTEGER\nEND",
        )

        myFixture.launchAction(myFixture.findSingleIntention(AsnBundle.message("quickfix.doc.tag.remove", "param")))

        myFixture.checkResult("M DEFINITIONS ::= BEGIN\n/**\n * @note stays\n */\nA ::= INTEGER\nEND")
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

    /**
     * Use case: `@see` with a definition and with free text.
     * Expected: only the definition is colored as a name, nothing is reported.
     */
    fun testNameBehindSee() {
        val infos = highlight("/** @see B\n * @see Missing */\nA ::= INTEGER\nB ::= INTEGER")

        assertEquals(listOf("B"), colored(infos, AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE))
        assertEquals(emptyList<String>(), errors(infos))
    }
}
