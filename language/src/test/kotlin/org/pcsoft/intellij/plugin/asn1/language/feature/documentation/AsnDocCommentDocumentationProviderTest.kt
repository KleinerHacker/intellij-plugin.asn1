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

package org.pcsoft.intellij.plugin.asn1.language.feature.documentation

import com.intellij.lang.LanguageDocumentation
import com.intellij.lang.documentation.DocumentationMarkup
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnDocCommentDocumentationProvider]: the quick documentation of declarations.
 */
class AsnDocCommentDocumentationProviderTest : BasePlatformTestCase() {
    private val provider = AsnDocCommentDocumentationProvider()

    private val speed = """
        M DEFINITIONS ::= BEGIN
        /**
         * The **speed** of a *vehicle*, see @ref Level and `code`.
         *
         * - one
         * - two
         *
         * @category Kinematics
         * @field value: the measured speed
         * @note first remark
         * @unit metres per second
         * @see the standard
         * @revision second
         */
        Speed ::= SEQUENCE {
            value Level,
            /** Own comment. */
            confidence INTEGER,
            plain INTEGER
        }
        Level ::= INTEGER
        Vehicle ::= SEQUENCE { speed Speed }
        END
    """.trimIndent()

    /** The declaration the caret on the first [marked] of the sample stands on or refers to. */
    private fun elementAt(marked: String): PsiElement {
        myFixture.configureByText("M.asn", speed)
        myFixture.editor.caretModel.moveToOffset(speed.indexOf(marked) + 1)
        return myFixture.elementAtCaret
    }

    private fun docOf(element: PsiElement): String = provider.generateDoc(element, null).orEmpty()

    private fun docsOf(text: String): Map<String, String> {
        myFixture.configureByText("M.asn", text)
        return PsiTreeUtil.collectElements(myFixture.file) { AsnDocumentationSupport.isDocumentable(it) }
            .associate { AsnDocumentationSupport.headOf(it) to docOf(it) }
    }

    /**
     * Use case: Ctrl+Q on the name of a type with a documentation comment.
     * Expected: the declaration, its module, the formatted text and a section per tag; no tag and no Markdown
     * character is left.
     */
    fun testDocumentationOfAType() {
        val doc = docOf(elementAt("Speed ::="))

        assertTrue(doc, doc.contains("Speed ::= SEQUENCE<br/>M"))
        assertTrue(doc, Regex("<(b|strong)[^>]*>speed").containsMatchIn(doc))
        assertTrue(doc, Regex("<(i|em)[^>]*>vehicle").containsMatchIn(doc))
        assertTrue(doc, doc.contains("<li"))
        assertTrue(doc, doc.contains("href=\"psi_element://Level\""))
        assertTrue(doc, doc.contains("href=\"psi_element://.value\""))
        for (text in listOf("Fields", "the measured speed", "Category", "Kinematics", "Note", "first remark",
            "@unit", "metres per second", "See also", "the standard", "Revision", "second", "code")) {
            assertTrue("$text in $doc", doc.contains(text))
        }
        for (text in listOf("**", "`", "@ref", "@field", "@category", "@note", "@see", "@revision", "/*")) {
            assertFalse("$text in $doc", doc.contains(text))
        }
    }

    /**
     * Use case: Ctrl+Q at a place where the type is used.
     * Expected: the documentation of the type.
     */
    fun testDocumentationAtAUsage() {
        val doc = docOf(elementAt("Speed }"))

        assertTrue(doc, doc.contains("the measured speed"))
    }

    /**
     * Use case: a component with its own comment, one described by `@field` of its type and one without any.
     * Expected: the own comment, the text of the tag, only the declaration.
     */
    fun testDocumentationOfMembers() {
        val own = docOf(elementAt("confidence INTEGER"))
        assertTrue(own, own.contains("confidence INTEGER"))
        assertTrue(own, own.contains("Own comment."))

        val described = docOf(elementAt("value Level"))
        assertTrue(described, described.contains("value Level"))
        assertTrue(described, described.contains("the measured speed"))
        assertFalse(described, described.contains("first remark"))

        val plain = docOf(elementAt("plain INTEGER"))
        assertTrue(plain, plain.contains("plain INTEGER"))
        assertFalse(plain, plain.contains(DocumentationMarkup.CONTENT_START))
    }

    /**
     * Use case: every kind of declaration with a comment.
     * Expected: each is shown with its head and its text.
     */
    fun testEveryKindOfDeclaration() {
        val docs = docsOf(
            """
            /** The module text. */
            M DEFINITIONS ::= BEGIN
            /** A value text. */
            base INTEGER ::= 1
            /** A class text. */
            CLS ::= CLASS {
                /** A field text. */
                &id INTEGER
            }
            /** An object text. */
            obj CLS ::= { &id 1 }
            /** A set text. */
            Objs CLS ::= { obj }
            Colour ::= ENUMERATED {
                /** An item text. */
                red
            }
            Flags ::= BIT STRING {
                /** A bit text. */
                first(0)
            }
            END
            """.trimIndent(),
        )

        val expected = mapOf(
            "M DEFINITIONS" to "The module text.",
            "base INTEGER ::= 1" to "A value text.",
            "CLS ::= CLASS" to "A class text.",
            "&amp;id INTEGER" to "A field text.",
            "obj CLS ::= {…}" to "An object text.",
            "Objs CLS ::= {…}" to "A set text.",
            "red" to "An item text.",
            "first(0)" to "A bit text.",
        )
        for ((head, text) in expected) {
            val key = head.replace("&amp;", "&")
            val doc = docs[key]
            assertNotNull("$key in ${docs.keys}", doc)
            assertTrue(doc!!, doc.contains(head))
            assertTrue(doc, doc.contains(text))
        }
    }

    /**
     * Use case: the Markdown the toolbar cannot write: heading, table, code block and quote.
     * Expected: it is shown formatted.
     */
    fun testWholeMarkdown() {
        val doc = docsOf(
            """
            M DEFINITIONS ::= BEGIN
            /**
             * # Title
             *
             * | a | b |
             * |---|---|
             * | 1 | 2 |
             *
             * ```
             * sample
             * ```
             *
             * > quoted
             *
             * ~~old~~ and [site](https://example.org)
             */
            A ::= INTEGER
            END
            """.trimIndent(),
        ).getValue("A ::= INTEGER")

        assertTrue(doc, doc.contains("<h1"))
        assertTrue(doc, doc.contains("<table"))
        assertTrue(doc, doc.contains("sample"))
        assertTrue(doc, doc.contains("quoted"))
        assertTrue(doc, doc.contains("href=\"https://example.org\""))
        for (text in listOf("# Title", "|---|", "```", "~~")) {
            assertFalse("$text in $doc", doc.contains(text))
        }
    }

    /**
     * Use case: Ctrl+Q on the name of a module.
     * Expected: the comment in front of it, with links into the module.
     */
    fun testDocumentationOfAModule() {
        myFixture.configureByText("M.asn", "/** Starts with @ref A. */\nMo<caret>d DEFINITIONS ::= BEGIN A ::= INTEGER END")
        val leaf = myFixture.file.findElementAt(myFixture.caretOffset)
        val module = provider.getCustomDocumentationElement(myFixture.editor, myFixture.file, leaf, myFixture.caretOffset)

        assertNotNull(module)
        val doc = docOf(module!!)
        assertTrue(doc, doc.contains("Mod DEFINITIONS"))
        assertFalse(doc, doc.contains("<br/>"))
        assertTrue(doc, doc.contains("href=\"psi_element://A\""))
        assertEquals("A ::= INTEGER", provider.getDocumentationElementForLink(
            PsiManager.getInstance(project), "A", module)?.text)
    }

    /**
     * Use case: the links of a documentation are followed.
     * Expected: a definition of the module and a member of the documented definition are found, nothing else.
     */
    fun testLinks() {
        val type = elementAt("Speed ::=")

        assertEquals("Level ::= INTEGER", provider.getDocumentationElementForLink(
            PsiManager.getInstance(project), "Level", type)?.text)
        assertEquals("value Level", provider.getDocumentationElementForLink(
            PsiManager.getInstance(project), ".value", type)?.text)
        assertNull(provider.getDocumentationElementForLink(PsiManager.getInstance(project), "Missing", type))
        assertNull(provider.getDocumentationElementForLink(PsiManager.getInstance(project), ".missing", type))
        assertNull(provider.getDocumentationElementForLink(PsiManager.getInstance(project), null, type))
        assertNull(provider.getDocumentationElementForLink(PsiManager.getInstance(project), "Level", null))
    }

    /**
     * Use case: a tag in front of something where it is of no use and a `@field` which names no component.
     * Expected: the misplaced tag is not shown; the unknown name is shown without a link.
     */
    fun testMisplacedAndUnresolvedTags() {
        val docs = docsOf(
            "M DEFINITIONS ::= BEGIN\n/** @field x: gone */\na INTEGER ::= 1\n" +
                "/** @field nothing: kept */\nT ::= SEQUENCE { b INTEGER }\nEND",
        )

        assertFalse(docs.getValue("a INTEGER ::= 1").contains("gone"))
        val type = docs.getValue("T ::= SEQUENCE")
        assertTrue(type, type.contains("nothing"))
        assertTrue(type, type.contains("kept"))
        assertFalse(type, type.contains("psi_element://.nothing"))
    }

    /**
     * Use case: the mouse rests on a name while the navigation key is held.
     * Expected: the declaration in one line.
     */
    fun testQuickNavigateInfo() {
        val type = elementAt("Speed ::=")

        assertEquals("Speed ::= SEQUENCE", provider.getQuickNavigateInfo(type, null))
        assertNull(provider.getQuickNavigateInfo(null, null))
        assertNull(provider.generateDoc(null, null))
        assertNull(provider.generateDoc(myFixture.file, null))
    }

    /**
     * Use case: the documentation is asked for through the platform.
     * Expected: the provider is registered for the language.
     */
    fun testProviderIsRegistered() {
        val type = elementAt("Speed ::=")
        val registered = LanguageDocumentation.INSTANCE.forLanguage(type.language)

        assertTrue(registered?.generateDoc(type, null).orEmpty().contains("the measured speed"))
    }

    /**
     * Use case: comments and definitions which are still being typed, and types which refer to each other endlessly.
     * Expected: no failure.
     */
    fun testIncompleteAndCyclicText() {
        for (text in listOf(
            "M DEFINITIONS ::= BEGIN\n/** @ref\n * @field\n * `open [a](\n * ```\n */\nA ::=",
            "M DEFINITIONS ::= BEGIN\n/** @field x */ A ::= SEQUENCE OF A\nEND",
            "M DEFINITIONS ::= BEGIN\n/** text */ A ::= SEQUENCE { a",
            "/** text",
        )) {
            docsOf(text)
        }
    }

    /**
     * Use case: Ctrl+Q on a definition whose `@see` tags name another one and a web address.
     * Expected: both are links in the section "See also".
     */
    fun testLinksOfSee() {
        val doc = docsOf(
            "M DEFINITIONS ::= BEGIN\n/** @see B\n * @see https://example.org/x */\nA ::= INTEGER\nB ::= INTEGER\nEND",
        ).getValue("A ::= INTEGER")

        assertTrue(doc, doc.contains("href=\"psi_element://B\""))
        assertTrue(doc, doc.contains("href=\"https://example.org/x\""))
    }
}
