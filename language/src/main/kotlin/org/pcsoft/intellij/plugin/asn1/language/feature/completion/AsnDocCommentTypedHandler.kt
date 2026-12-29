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

package org.pcsoft.intellij.plugin.asn1.language.feature.completion

import com.intellij.codeInsight.AutoPopupController
import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.parser.AsnHighlightingLexer

private val TAG_WITH_NAME = Regex("""@(ref|field|param):?$""", RegexOption.IGNORE_CASE)

/**
 * Pops the completion list up automatically inside a documentation comment: behind "@" and behind the blank that
 * follows `@ref`, `@field` or `@param`, as far as the global "autopopup" setting of the IDE allows it.
 */
class AsnDocCommentTypedHandler : TypedHandlerDelegate() {
    override fun checkAutoPopup(charTyped: Char, project: Project, editor: Editor, file: PsiFile): Result {
        if (file.language != AsnLanguage || (charTyped != '@' && charTyped != ' ')) return Result.CONTINUE
        val offset = editor.caretModel.offset
        if (offset == 0) return Result.CONTINUE
        val highlighter = (editor as? EditorEx)?.highlighter ?: return Result.CONTINUE
        if (highlighter.createIterator(offset - 1).tokenType != AsnHighlightingLexer.DOC_COMMENT) return Result.CONTINUE
        if (charTyped == ' ') {
            val document = editor.document
            val lineStart = document.getLineStartOffset(document.getLineNumber(offset))
            val before = document.getText(TextRange(lineStart, offset)).trimEnd()
            if (!TAG_WITH_NAME.containsMatchIn(before)) return Result.CONTINUE
        }
        AutoPopupController.getInstance(project).scheduleAutoPopup(editor)
        return Result.STOP
    }
}
