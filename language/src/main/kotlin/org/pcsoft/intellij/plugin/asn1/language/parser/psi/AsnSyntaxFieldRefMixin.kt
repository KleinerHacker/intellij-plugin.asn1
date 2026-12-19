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

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.psi.ContributedReferenceHost
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.ReferenceProvidersRegistry

/**
 * Base class of the generated `syntaxFieldRef` PSI element: a reference, written in the `WITH SYNTAX` list of an
 * information object class, to a field of that class (X.681 clause 10.5, e.g. the `&code` of `CODE &code`). The
 * resolve target lookup itself is implemented by
 * [org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnClassFieldReference], contributed via
 * [org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnReferenceContributor]. Implements
 * [ContributedReferenceHost] so [getReferences] delegates to that contributed reference.
 */
abstract class AsnSyntaxFieldRefMixin(node: ASTNode) : ASTWrapperPsiElement(node), ContributedReferenceHost {
    override fun getReferences(): Array<PsiReference> = ReferenceProvidersRegistry.getReferencesFromProviders(this)
}
