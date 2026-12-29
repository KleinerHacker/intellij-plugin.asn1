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

import com.intellij.lang.cacheBuilder.WordsScanner
import com.intellij.lang.findUsages.FindUsagesProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNameIdentifierOwner
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassAssignmentNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassFieldNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnEnumerationItemNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedBitNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectAssignmentNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetAssignmentNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignmentNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueAssignmentNameOwner

/**
 * Enables *Find Usages* for every ASN.1 declaration and names the kind of the declaration in its result.
 */
class AsnFindUsagesProvider : FindUsagesProvider {
    /** The default scanner of the platform, which splits the text into the same words a search looks for. */
    override fun getWordsScanner(): WordsScanner? = null

    override fun canFindUsagesFor(psiElement: PsiElement): Boolean = psiElement is PsiNameIdentifierOwner

    override fun getHelpId(psiElement: PsiElement): String? = null

    override fun getType(element: PsiElement): String = when (element) {
        is AsnTypeAssignmentNameOwner -> AsnBundle.message("usages.kind.type")
        is AsnValueAssignmentNameOwner -> AsnBundle.message("usages.kind.value")
        is AsnClassAssignmentNameOwner -> AsnBundle.message("usages.kind.class")
        is AsnObjectAssignmentNameOwner -> AsnBundle.message("usages.kind.object")
        is AsnObjectSetAssignmentNameOwner -> AsnBundle.message("usages.kind.object-set")
        is AsnClassFieldNameOwner -> AsnBundle.message("usages.kind.field")
        is AsnComponentTypeNameOwner -> AsnBundle.message("usages.kind.component")
        is AsnEnumerationItemNameOwner -> AsnBundle.message("usages.kind.enumeration-item")
        is AsnNamedBitNameOwner -> AsnBundle.message("usages.kind.named-bit")
        else -> ""
    }

    override fun getDescriptiveName(element: PsiElement): String = (element as? PsiNameIdentifierOwner)?.name.orEmpty()

    override fun getNodeText(element: PsiElement, useFullName: Boolean): String = getDescriptiveName(element)
}
