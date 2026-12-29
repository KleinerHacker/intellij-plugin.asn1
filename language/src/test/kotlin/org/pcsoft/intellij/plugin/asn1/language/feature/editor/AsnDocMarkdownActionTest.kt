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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.actionSystem.Presentation
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnIcons

/**
 * Tests for the registered formatting actions of documentation comments, run in an editor.
 */
class AsnDocMarkdownActionTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN\n$body\nA ::= INTEGER\nEND"

    private fun run(id: String): Presentation =
        myFixture.testAction(ActionManager.getInstance().getAction("ASN1.DocComment.$id"))

    private fun assertChange(id: String, before: String, after: String) {
        myFixture.configureByText("M.asn", module(before))

        assertTrue(run(id).isEnabledAndVisible)

        myFixture.checkResult(module(after))
    }

    /**
     * Use case: the toolbar is built from the registered group.
     * Expected: every action is registered with its class, a text, a description and its icon.
     */
    fun testActionsAreRegistered() {
        val expected = listOf(
            "Bold" to AsnIcons.DOC_BOLD,
            "Italic" to AsnIcons.DOC_ITALIC,
            "Code" to AsnIcons.DOC_CODE,
            "Strikethrough" to AsnIcons.DOC_STRIKETHROUGH,
            "BulletList" to AsnIcons.DOC_BULLET_LIST,
            "NumberedList" to AsnIcons.DOC_NUMBERED_LIST,
            "Link" to AsnIcons.DOC_LINK,
        )
        for ((id, icon) in expected) {
            val action = ActionManager.getInstance().getAction("ASN1.DocComment.$id")

            assertEquals("AsnDoc${id}Action", action.javaClass.simpleName)
            assertFalse(action.templatePresentation.text.isNullOrBlank())
            assertFalse(action.templatePresentation.description.isNullOrBlank())
            assertSame(icon, action.templatePresentation.icon)
        }
        assertNotNull(ActionManager.getInstance().getAction("ASN1.DocComment.Formatting"))
    }

    /**
     * Use case: each action is used with a selection in a documentation comment.
     * Expected: the Markdown is written and the text stays selected.
     */
    fun testActionsWithSelection() {
        val before = "/** a <selection>word</selection> */"

        assertChange("Bold", before, "/** a **<selection>word</selection>** */")
        assertChange("Italic", before, "/** a *<selection>word</selection>* */")
        assertChange("Code", before, "/** a `<selection>word</selection>` */")
        assertChange("Strikethrough", before, "/** a ~~<selection>word</selection>~~ */")
        assertChange("Link", before, "/** a [word](<selection>url</selection>) */")
    }

    /**
     * Use case: actions are used without a selection.
     * Expected: the Markdown is written and the caret stands where the text belongs.
     */
    fun testActionsWithoutSelection() {
        assertChange("Bold", "/** a <caret> */", "/** a **<caret>** */")
        assertChange("Italic", "/** a <caret> */", "/** a *<caret>* */")
        assertChange("Link", "/** <caret> */", "/** [<caret>](url) */")
        assertChange("BulletList", "/**\n * o<caret>ne\n */", "/**\n * - o<caret>ne\n */")
        assertChange("NumberedList", "/**\n * o<caret>ne\n */", "/**\n * 1. o<caret>ne\n */")
    }

    /**
     * Use case: a format is written and undone.
     * Expected: one step of undo restores the comment.
     */
    fun testOneStepToUndo() {
        myFixture.configureByText("M.asn", module("/** <selection>word</selection> */"))
        run("Bold")

        myFixture.performEditorAction(IdeActions.ACTION_UNDO)

        myFixture.checkResult(module("/** word */"))
    }

    /**
     * Use case: the caret stands outside of a documentation comment: in the code, in a block comment, behind the end of
     * a documentation comment or inside of its opening.
     * Expected: no action is offered and nothing changes.
     */
    fun testNotOutsideOfADocumentationComment() {
        for (body in listOf("B ::= <caret>INTEGER", "/* <caret> */", "/** a */<caret>", "/<caret>** a */")) {
            myFixture.configureByText("M.asn", module(body))

            assertFalse(body, run("Bold").isVisible)

            myFixture.checkResult(module(body))
        }
    }

    /**
     * Use case: the file cannot be written, or a link is asked for a selection over two lines.
     * Expected: the action is not offered, the link action is disabled.
     */
    fun testNotAvailable() {
        myFixture.configureByText("M.asn", module("/** <caret> */"))
        myFixture.editor.document.setReadOnly(true)
        try {
            assertFalse(run("Bold").isVisible)
        } finally {
            myFixture.editor.document.setReadOnly(false)
        }

        myFixture.configureByText("M.asn", module("/**\n * <selection>a\n * b</selection>\n */"))

        val link = run("Link")

        assertTrue(link.isVisible)
        assertFalse(link.isEnabled)
    }
}
