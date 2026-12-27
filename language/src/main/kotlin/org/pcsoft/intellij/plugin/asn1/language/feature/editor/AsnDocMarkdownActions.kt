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

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.DumbAware
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocListKind
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownEdit
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownFormat
import javax.swing.Icon

/**
 * An action which writes Markdown into the documentation comment at the caret. It is available only inside such a
 * comment of a writable editor, and each use is one step to undo.
 */
abstract class AsnDocMarkdownAction(icon: Icon) : AnAction(), DumbAware {
    init {
        templatePresentation.icon = icon
    }

    /** The editor is read on the event dispatch thread. */
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    /** Shows the action inside a documentation comment only. */
    override fun update(e: AnActionEvent) {
        val editor = e.getData(CommonDataKeys.EDITOR)
        val available = editor != null && isWritable(editor) && AsnDocCommentLocator.commentAt(editor) != null
        e.presentation.isVisible = available
        e.presentation.isEnabled = available && editor != null && isApplicable(editor)
    }

    /** Formats the selection, or the place of the caret, and moves the selection along. */
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val editor = e.getData(CommonDataKeys.EDITOR)?.takeIf(::isWritable) ?: return
        val comment = AsnDocCommentLocator.commentAt(editor) ?: return
        val document = editor.document
        val selection = editor.selectionModel
        val start = if (selection.hasSelection()) selection.selectionStart else editor.caretModel.offset
        val end = if (selection.hasSelection()) selection.selectionEnd else start
        val edit = transform(
            document.getText(comment),
            start - comment.startOffset,
            end - comment.startOffset,
        ) ?: return

        WriteCommandAction.runWriteCommandAction(project, templatePresentation.text.orEmpty(), null, {
            document.replaceString(comment.startOffset, comment.endOffset, edit.text)
            editor.caretModel.moveToOffset(comment.startOffset + edit.selectionEnd)
            if (edit.selectionStart == edit.selectionEnd) {
                selection.removeSelection()
            } else {
                selection.setSelection(comment.startOffset + edit.selectionStart, comment.startOffset + edit.selectionEnd)
            }
        })
    }

    /** Whether the action can do something with the selection of [editor]. */
    protected open fun isApplicable(editor: Editor): Boolean = true

    /** The new comment for the comment [text] with the selection from [start] to [end]; `null` to change nothing. */
    protected abstract fun transform(text: String, start: Int, end: Int): AsnDocMarkdownEdit?

    private fun isWritable(editor: Editor): Boolean = !editor.isViewer && editor.document.isWritable
}

/** Formats the text of a documentation comment as bold. */
class AsnDocBoldAction : AsnDocMarkdownAction(AsnIcons.DOC_BOLD) {
    override fun transform(text: String, start: Int, end: Int): AsnDocMarkdownEdit? =
        AsnDocMarkdownEditing.toggle(text, start, end, AsnDocMarkdownFormat.BOLD)
}

/** Formats the text of a documentation comment as italic. */
class AsnDocItalicAction : AsnDocMarkdownAction(AsnIcons.DOC_ITALIC) {
    override fun transform(text: String, start: Int, end: Int): AsnDocMarkdownEdit? =
        AsnDocMarkdownEditing.toggle(text, start, end, AsnDocMarkdownFormat.ITALIC)
}

/** Formats the text of a documentation comment as code. */
class AsnDocCodeAction : AsnDocMarkdownAction(AsnIcons.DOC_CODE) {
    override fun transform(text: String, start: Int, end: Int): AsnDocMarkdownEdit? =
        AsnDocMarkdownEditing.toggle(text, start, end, AsnDocMarkdownFormat.CODE)
}

/** Formats the text of a documentation comment as struck through. */
class AsnDocStrikethroughAction : AsnDocMarkdownAction(AsnIcons.DOC_STRIKETHROUGH) {
    override fun transform(text: String, start: Int, end: Int): AsnDocMarkdownEdit? =
        AsnDocMarkdownEditing.toggle(text, start, end, AsnDocMarkdownFormat.STRIKETHROUGH)
}

/** Formats the text of a documentation comment as a bullet list. */
class AsnDocBulletListAction : AsnDocMarkdownAction(AsnIcons.DOC_BULLET_LIST) {
    override fun transform(text: String, start: Int, end: Int): AsnDocMarkdownEdit? =
        AsnDocMarkdownEditing.toggleList(text, start, end, AsnDocListKind.BULLET)
}

/** Formats the text of a documentation comment as a numbered list. */
class AsnDocNumberedListAction : AsnDocMarkdownAction(AsnIcons.DOC_NUMBERED_LIST) {
    override fun transform(text: String, start: Int, end: Int): AsnDocMarkdownEdit? =
        AsnDocMarkdownEditing.toggleList(text, start, end, AsnDocListKind.NUMBERED)
}

/** Writes a link into a documentation comment; a selection over several lines cannot be its text. */
class AsnDocLinkAction : AsnDocMarkdownAction(AsnIcons.DOC_LINK) {
    override fun isApplicable(editor: Editor): Boolean =
        editor.selectionModel.selectedText?.contains('\n') != true

    override fun transform(text: String, start: Int, end: Int): AsnDocMarkdownEdit? =
        AsnDocMarkdownEditing.link(text, start, end)
}
