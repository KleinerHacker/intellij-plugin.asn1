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

import com.intellij.codeInsight.codeVision.CodeVisionRelativeOrdering
import com.intellij.codeInsight.hints.codeVision.ReferencesCodeVisionProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.search.LocalSearchScope
import com.intellij.psi.search.searches.ReferencesSearch
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFile

/**
 * The "n usages" line above a declaration, as known from Java: assignments, class fields, components, enumeration items
 * and named bits. A declaration nothing refers to has no line. A click shows the usages. The line is switched under
 * *Settings | Editor | Inlay Hints | Code vision | Usages*.
 *
 * References resolve inside their own file only, so the usages are searched there.
 */
class AsnUsagesCodeVisionProvider : ReferencesCodeVisionProvider() {
    override val id: String = ID

    override val relativeOrderings: List<CodeVisionRelativeOrdering> = emptyList()

    override fun acceptsFile(file: PsiFile): Boolean = file is AsnFile

    override fun acceptsElement(element: PsiElement): Boolean =
        element is PsiNameIdentifierOwner && element.nameIdentifier != null

    override fun getHint(element: PsiElement, file: PsiFile): String? {
        val count = ReferencesSearch.search(element, LocalSearchScope(file)).findAll().size
        return if (count == 0) null else AsnBundle.message("codevision.usages", count)
    }

    /**
     * Constants of the provider.
     */
    companion object {
        /**
         * The id of the provider.
         */
        const val ID: String = "asn1.usages"
    }
}
