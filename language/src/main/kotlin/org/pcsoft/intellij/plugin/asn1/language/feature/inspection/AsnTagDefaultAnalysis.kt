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
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * What changing the tag default of [module] to [target] changes, worked out by [AsnTagDefaultRewriter.analyze] on the
 * tree before the change.
 *
 * @property module The `moduleDefinition` whose tag default changes.
 * @property target The new tag default, `null` if it is removed (then `EXPLICIT TAGS` applies).
 * @property tagsChangingMode The complete tags without `IMPLICIT`/`EXPLICIT` whose mode the new tag default changes.
 * @property listsLosingAutomaticTags The component lists that are tagged automatically now and no longer are.
 * @property listsGainingAutomaticTags The component lists without tags that the new tag default tags automatically.
 * @property modesBecomingRedundant The tags whose written `IMPLICIT`/`EXPLICIT` is necessary now and redundant by the
 * new tag default.
 */
class AsnTagDefaultAnalysis(
    val module: PsiElement,
    val target: AsnTagDefault?,
    val tagsChangingMode: List<PsiElement>,
    val listsLosingAutomaticTags: List<PsiElement>,
    val listsGainingAutomaticTags: List<PsiElement>,
    val modesBecomingRedundant: List<PsiElement>,
) {
    /**
     * Whether the user has to decide how the module is changed: the change touches the meaning of a tag or component
     * list, or makes a written mode redundant.
     */
    val needsDecision: Boolean
        get() = tagsChangingMode.isNotEmpty() || listsLosingAutomaticTags.isNotEmpty() ||
            listsGainingAutomaticTags.isNotEmpty() || modesBecomingRedundant.isNotEmpty()
}
