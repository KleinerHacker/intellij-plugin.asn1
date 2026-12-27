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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport

/**
 * Removes a tag of a documentation comment completely: the tag, its name and its description, which reaches up to the
 * next tag or the end of the comment. [comment] is the documentation comment, [tagStart] the offset of the tag inside
 * of it and [word] the tag as it is written.
 */
class AsnRemoveDocTagFix(private val comment: PsiElement, private val tagStart: Int, private val word: String) :
    IntentionAction {
    /** The quickfix label, shown in the intention popup. */
    override fun getText(): String = AsnBundle.message("quickfix.doc.tag.remove", word)

    /** The intention family name, common to all tags. */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.doc.tag.remove.family")

    /** Available as long as the comment is still part of a valid tree and an [editor] is given to change it. */
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean =
        comment.isValid && editor != null

    /** Writes the comment without the tag; does nothing if the tag is not there anymore. */
    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        val document = editor?.document ?: return
        val text = comment.text
        val tag = AsnDocCommentSupport.tagsOf(text).firstOrNull { it.tagRange.startOffset == tagStart } ?: return
        val range = comment.textRange
        document.replaceString(range.startOffset, range.endOffset, AsnDocCommentSupport.withoutTag(text, tag))
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    /** Runs inside a write action, like every intention action that mutates the document. */
    override fun startInWriteAction(): Boolean = true
}
