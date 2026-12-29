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

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.util.TextRange
import org.pcsoft.intellij.plugin.asn1.language.parser.AsnHighlightingLexer

/**
 * Finds the documentation comment at the caret of an editor. It asks the highlighting of the editor, which follows
 * every typed character at once.
 */
object AsnDocCommentLocator {
    /**
     * The documentation comment the selection of [editor] stands in, or without a selection the one the caret stands
     * inside of; `null` if there is none.
     */
    fun commentAt(editor: Editor): TextRange? {
        val highlighter = (editor as? EditorEx)?.highlighter ?: return null
        val selection = editor.selectionModel
        val selected = selection.hasSelection()
        val start = if (selected) selection.selectionStart else editor.caretModel.offset
        val length = editor.document.textLength
        if (length == 0 || (!selected && start == 0)) return null

        // Without a selection the character in front of the caret decides, so the end of a comment being typed counts.
        val iterator = highlighter.createIterator(if (selected) start else start - 1)
        if (iterator.atEnd() || iterator.tokenType != AsnHighlightingLexer.DOC_COMMENT) return null
        val comment = TextRange(iterator.start, iterator.end)
        val inside = if (selected) {
            selection.selectionEnd <= comment.endOffset
        } else {
            val terminated = editor.document.charsSequence.subSequence(comment.startOffset, comment.endOffset)
                .endsWith("*/")
            start >= comment.startOffset + 3 && start <= comment.endOffset - if (terminated) 2 else 0
        }
        return comment.takeIf { inside }
    }
}
