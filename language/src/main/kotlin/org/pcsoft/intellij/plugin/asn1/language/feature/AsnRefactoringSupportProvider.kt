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

package org.pcsoft.intellij.plugin.asn1.language.feature

import com.intellij.lang.refactoring.RefactoringSupportProvider
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignmentNameOwner

/**
 * Enables the in place rename (the name is edited right in the editor) for a type assignment, which the extraction of
 * a type ([org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnExtractTypeIntention]) relies on. Every
 * other element keeps the rename dialog.
 */
class AsnRefactoringSupportProvider : RefactoringSupportProvider() {
    /**
     * In place rename is available for the name of a type assignment only.
     */
    override fun isMemberInplaceRenameAvailable(element: PsiElement, context: PsiElement?): Boolean =
        element is AsnTypeAssignmentNameOwner
}
