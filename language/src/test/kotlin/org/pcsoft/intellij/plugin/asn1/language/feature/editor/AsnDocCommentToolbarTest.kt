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

import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle

/**
 * Tests for [AsnDocCommentToolbar]: when the formatting toolbar is wanted and where it stands.
 */
class AsnDocCommentToolbarTest : BasePlatformTestCase() {
    private fun toolbar(body: String): AsnDocCommentToolbar {
        myFixture.configureByText("M.asn", "M DEFINITIONS ::= BEGIN\n$body\nA ::= INTEGER\nEND")
        return checkNotNull(AsnDocCommentToolbar.of(myFixture.editor))
    }

    private fun moveTo(text: String) {
        myFixture.editor.caretModel.moveToOffset(myFixture.file.text.indexOf(text))
    }

    /**
     * Use case: the caret stands in a documentation comment, with and without a selection, also in a comment which is
     * still being typed.
     * Expected: the toolbar stands at the caret, with a selection at its start.
     */
    fun testWantedInADocumentationComment() {
        val atCaret = toolbar("/** a<caret> */")
        assertEquals(myFixture.caretOffset, atCaret.targetOffset())

        val atSelection = toolbar("/** <selection>word<caret></selection> */")
        assertEquals(myFixture.editor.document.text.indexOf("word"), atSelection.targetOffset())

        assertNotNull(toolbar("/** a <caret>").targetOffset())
    }

    /**
     * Use case: the caret stands in the code or in a block comment, or the file cannot be written.
     * Expected: there is no toolbar.
     */
    fun testNotWanted() {
        assertNull(toolbar("B ::= <caret>INTEGER").targetOffset())
        assertNull(toolbar("/* <caret> */").targetOffset())

        val readOnly = toolbar("/** <caret> */")
        myFixture.editor.document.setReadOnly(true)
        try {
            assertNull(readOnly.targetOffset())
        } finally {
            myFixture.editor.document.setReadOnly(false)
        }
    }

    /**
     * Use case: Escape is pressed in a documentation comment, the caret moves inside of it, leaves it and returns.
     * Expected: the toolbar stays away until the caret has left the comment.
     */
    fun testEscapeUntilTheCommentIsLeft() {
        val toolbar = toolbar("/** first<caret> second */")

        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_ESCAPE)

        assertNull(toolbar.targetOffset())
        moveTo("second")
        assertNull(toolbar.targetOffset())
        moveTo("INTEGER")
        assertNull(toolbar.targetOffset())
        moveTo("first")
        assertNotNull(toolbar.targetOffset())
    }

    /**
     * Use case: Escape is pressed in one comment, then the caret jumps into another one.
     * Expected: the other comment has its toolbar.
     */
    fun testEscapeHoldsForOneComment() {
        val toolbar = toolbar("/** first<caret> */\n/** second */")

        toolbar.dismiss()
        moveTo("second")

        assertNotNull(toolbar.targetOffset())
    }

    /**
     * Use case: the toolbar is placed for a line in the middle, at the top, at the right edge and scrolled out of view.
     * Expected: above the line, below it without room above, inside of the visible area, or not at all.
     */
    fun testPlace() {
        val visible = Rectangle(0, 100, 400, 200)
        val size = Dimension(100, 30)

        assertEquals(Point(20, 170), AsnDocCommentToolbar.place(Point(20, 200), 16, size, visible))
        assertEquals(Point(20, 121), AsnDocCommentToolbar.place(Point(20, 105), 16, size, visible))
        assertEquals(Point(300, 170), AsnDocCommentToolbar.place(Point(390, 200), 16, size, visible))
        assertNull(AsnDocCommentToolbar.place(Point(20, 50), 16, size, visible))
        assertNull(AsnDocCommentToolbar.place(Point(20, 300), 16, size, visible))
    }
}
