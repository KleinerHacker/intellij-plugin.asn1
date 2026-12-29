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

import com.intellij.openapi.application.QueryExecutorBase
import com.intellij.psi.PsiReference
import com.intellij.psi.search.PsiSearchScopeUtil
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.Processor
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassFieldNameOwner
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectWord

/**
 * Adds the words of the `WITH SYNTAX` notation of objects (the `CODE` of `{ CODE 1 }`) to the usages of a class field.
 * The search of the platform looks for the name of the field and therefore never sees such a word, although it refers
 * to the field ([AsnObjectWordReference]).
 */
class AsnObjectWordReferencesSearcher : QueryExecutorBase<PsiReference, ReferencesSearch.SearchParameters>(true) {
    override fun processQuery(
        queryParameters: ReferencesSearch.SearchParameters,
        consumer: Processor<in PsiReference>,
    ) {
        val field = queryParameters.elementToSearch as? AsnClassFieldNameOwner ?: return
        val scope = queryParameters.effectiveSearchScope
        for (word in PsiTreeUtil.findChildrenOfType(field.containingFile, AsnObjectWord::class.java)) {
            if (!PsiSearchScopeUtil.isInScope(scope, word)) continue
            for (reference in word.references) {
                if (reference.isReferenceTo(field) && !consumer.process(reference)) return
            }
        }
    }
}
