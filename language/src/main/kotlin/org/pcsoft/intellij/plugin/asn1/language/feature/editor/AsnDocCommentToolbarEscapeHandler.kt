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

import com.intellij.codeInsight.lookup.LookupManager
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.Caret
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.actionSystem.EditorActionHandler

/**
 * Hides the formatting toolbar of documentation comments on Escape and passes the key on to [original]. An open
 * completion list takes the key alone.
 */
class AsnDocCommentToolbarEscapeHandler(private val original: EditorActionHandler) : EditorActionHandler() {
    /** Dismisses the toolbar, then does what Escape does anyway. */
    override fun doExecute(editor: Editor, caret: Caret?, dataContext: DataContext) {
        if (isToolbarThere(editor)) AsnDocCommentToolbar.of(editor)?.dismiss()
        if (original.isEnabled(editor, caret, dataContext)) original.execute(editor, caret, dataContext)
    }

    /** Escape does something where the toolbar is or where it did something before. */
    override fun isEnabledForCaret(editor: Editor, caret: Caret, dataContext: DataContext): Boolean =
        isToolbarThere(editor) || original.isEnabled(editor, caret, dataContext)

    private fun isToolbarThere(editor: Editor): Boolean =
        LookupManager.getActiveLookup(editor) == null && AsnDocCommentToolbar.of(editor)?.targetOffset() != null
}
