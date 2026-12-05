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

package org.pcsoft.intellij.plugin.asn1.language.feature.reference

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.impl.source.tree.LeafPsiElement
import com.intellij.util.IncorrectOperationException
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves a `definedValue` (X.680 clause 13.9, e.g. the "x" in "name(x)") to the `valueAssignment` of the same
 * name declared in the same module. Works on incomplete trees: a missing or non matching value assignment
 * simply resolves to `null` instead of failing.
 */
class AsnDefinedValueReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? {
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(element) ?: return null
        return AsnDefinedValueSupport.valueAssignmentByName(moduleBody, element.text)
    }

    override fun getVariants(): Array<Any> {
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(element) ?: return emptyArray()
        return AsnDefinedValueSupport.valueAssignmentsOf(moduleBody)
            .mapNotNull { AsnDefinedValueSupport.nameOf(it) }
            .toTypedArray()
    }

    /**
     * Whether the resolved `valueAssignment`'s declared type is `INTEGER`, as X.680 requires for a `DefinedValue`
     * used as a bit position or an object identifier arc number. `true` when unresolved: an unresolved name is
     * reported on its own (shown in red letters), not additionally as the wrong kind.
     */
    fun isTargetInteger(): Boolean {
        val target = resolve() ?: return true
        return AsnDefinedValueSupport.isInteger(target)
    }

    override fun handleElementRename(newElementName: String): PsiElement {
        val identifier = element.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi as? LeafPsiElement
            ?: throw IncorrectOperationException("definedValue has no IDENTIFIER leaf")
        identifier.replaceWithText(newElementName)
        return element
    }
}
