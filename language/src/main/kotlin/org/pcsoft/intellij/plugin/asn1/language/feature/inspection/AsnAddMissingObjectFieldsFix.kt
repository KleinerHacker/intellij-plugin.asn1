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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefaultValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Writes every one of [missingFields] into the body of [objectAssignment], behind its last setting. The notation the
 * object already uses is kept: in the raw notation each field is written as `&name value` (a type field as
 * `&Name INTEGER`) and separated by a comma, in the notation of `WITH SYNTAX` as the literal of the field followed by
 * its value, separated by a blank. A value field gets the placeholder of its type
 * ([AsnDefaultValueSupport.placeholderValueTextFor]). A field that cannot be written (no placeholder is known, or in
 * the notation of `WITH SYNTAX` no literal introduces it) is skipped, the annotator reports it again. Works on
 * incomplete trees: an invalid [objectAssignment] simply makes the fix unavailable.
 */
class AsnAddMissingObjectFieldsFix(
    private val objectAssignment: PsiElement,
    private val missingFields: List<PsiElement>,
) : IntentionAction {
    /**
     * The quickfix label, shown in the intention popup.
     */
    override fun getText(): String = AsnBundle.message("quickfix.object.add-missing-fields")

    /**
     * The intention family name, identical to [getText] since this fix has no further grouping.
     */
    override fun getFamilyName(): String = text

    /**
     * Available as long as [objectAssignment] is still part of a valid tree and an [editor] is given to insert into.
     */
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean =
        objectAssignment.isValid && editor != null

    /**
     * Inserts the missing fields behind the last setting of the body, or behind its opening brace if it is empty.
     */
    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        val document = editor?.document ?: return
        val body = AsnObjectSupport.bodyOf(objectAssignment) ?: return
        val classAssignment = AsnObjectSupport.classOf(objectAssignment) ?: return
        val layout = AsnObjectSupport.layoutOf(objectAssignment)
        val syntax = layout.mode == AsnObjectSupport.Mode.SYNTAX
        val entries = missingFields.filter { it.isValid }.mapNotNull { field ->
            val name = AsnClassSupport.nameOf(field) ?: return@mapNotNull null
            val value = if (AsnClassSupport.kindOf(field) == AsnClassSupport.FieldKind.TYPE) {
                "INTEGER"
            } else {
                AsnClassSupport.typeNotationOf(field)?.let { AsnDefaultValueSupport.placeholderValueTextFor(it) }
            } ?: return@mapNotNull null
            if (syntax) {
                AsnObjectSupport.literalFor(classAssignment, field)?.let { "$it $value" }
            } else {
                "&$name $value"
            }
        }
        if (entries.isEmpty()) return
        val separator = if (syntax) " " else ", "
        val last = body.children.lastOrNull()
        val lastIsComma = last != null && last.node?.elementType == AsnTypes.OBJECT_WORD &&
            last.firstChild?.node?.elementType == AsnTypes.COMMA
        val lastSetting = body.children.lastOrNull { it.node?.elementType != AsnTypes.OBJECT_WORD || it.firstChild?.node?.elementType != AsnTypes.COMMA }
        val offset: Int
        val insertion: String
        when {
            last == null -> {
                offset = body.node?.findChildByType(AsnTypes.LBRACE)?.psi?.textRange?.endOffset ?: return
                insertion = " " + entries.joinToString(separator)
            }
            lastIsComma && !syntax -> {
                offset = last.textRange.endOffset
                insertion = " " + entries.joinToString(separator)
            }
            else -> {
                offset = (lastSetting ?: last).textRange.endOffset
                insertion = (if (syntax) " " else ", ") + entries.joinToString(separator)
            }
        }
        document.insertString(offset, insertion)
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    /**
     * Runs inside a write action, like every intention action that mutates the document.
     */
    override fun startInWriteAction(): Boolean = true
}
