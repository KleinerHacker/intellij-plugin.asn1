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

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.util.PsiTreeUtil

/**
 * Renames the name of a declaration together with every reference to it in the same file, the common part of the
 * quickfixes that correct the spelling of a name ([AsnCapitalizeTypeNameFix], [AsnLowercaseNameFix]).
 */
internal object AsnNameRenaming {
    /**
     * Renames the declaration whose name token is [nameElement] to [newName]: first every reference to the declaration
     * is rebound, then the declaration itself is renamed. Does nothing for a name token without a named parent.
     */
    fun rename(nameElement: PsiElement, newName: String) {
        val declaration = nameElement.parent as? PsiNamedElement ?: return
        val references = PsiTreeUtil.collectElements(nameElement.containingFile) { true }
            .flatMap { it.references.asList() }
            .filter { it.isReferenceTo(declaration) }
        references.forEach { it.handleElementRename(newName) }
        declaration.setName(newName)
    }
}
