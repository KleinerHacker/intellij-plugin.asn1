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

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValue

/**
 * Finds the type assignments that have no finite value (X.680 clause 3.6.55), e.g. `A ::= SEQUENCE { next A }`.
 *
 * A type has a finite value if all mandatory components of a `SEQUENCE`/`SET` have one, if one alternative of a
 * `CHOICE` has one, if a `SEQUENCE OF`/`SET OF` may be empty or its element type has one, and always otherwise. What
 * cannot be judged (an unresolved or cyclic reference, incomplete text) counts as finite. The answer is the least set
 * closed under these rules, computed with a worklist, so no recursion can overflow the stack. Works on incomplete
 * trees.
 */
object AsnFiniteValueSupport {
    /**
     * What a type notation needs to have a finite value: a finite value of every one of [parts], or of one of them if
     * [anyPart]. Without parts it has one.
     */
    private class Requirement(val parts: List<PsiElement>, val anyPart: Boolean = false)

    private val NOTHING = Requirement(emptyList())

    /**
     * Whether [typeAssignment] has a finite value. The result of a whole module is cached until the next change of the
     * PSI.
     */
    fun hasFiniteValue(typeAssignment: PsiElement): Boolean {
        val moduleBody = typeAssignment.parent ?: return true
        val withoutFiniteValue = CachedValuesManager.getCachedValue(moduleBody) {
            CachedValueProvider.Result.create(withoutFiniteValue(moduleBody), PsiModificationTracker.MODIFICATION_COUNT)
        }
        return typeAssignment !in withoutFiniteValue
    }

    private fun withoutFiniteValue(moduleBody: PsiElement): Set<PsiElement> {
        val roots = AsnTypeAssignmentSupport.typeAssignmentsOf(moduleBody).mapNotNull { assignment ->
            AsnTypeAssignmentSupport.typeNotationOf(assignment)?.let { assignment to it }
        }
        val requirements = HashMap<PsiElement, Requirement>()
        val pending = ArrayDeque(roots.map { it.second })
        while (pending.isNotEmpty()) {
            ProgressManager.checkCanceled()
            val notation = pending.removeLast()
            if (notation in requirements) continue
            val requirement = requirementOf(notation)
            requirements[notation] = requirement
            pending.addAll(requirement.parts)
        }
        val finite = finiteOf(requirements)
        return roots.filter { it.second !in finite }.mapTo(HashSet()) { it.first }
    }

    /** The type notations of [requirements] that have a finite value. */
    private fun finiteOf(requirements: Map<PsiElement, Requirement>): Set<PsiElement> {
        val dependents = HashMap<PsiElement, MutableList<PsiElement>>()
        val missing = HashMap<PsiElement, Int>()
        val ready = ArrayDeque<PsiElement>()
        for ((notation, requirement) in requirements) {
            requirement.parts.forEach { dependents.getOrPut(it) { ArrayList() }.add(notation) }
            if (requirement.parts.isEmpty()) {
                ready.add(notation)
            } else {
                missing[notation] = if (requirement.anyPart) 1 else requirement.parts.size
            }
        }
        val finite = HashSet<PsiElement>()
        while (ready.isNotEmpty()) {
            ProgressManager.checkCanceled()
            val notation = ready.removeLast()
            if (!finite.add(notation)) continue
            for (dependent in dependents[notation].orEmpty()) {
                val left = (missing[dependent] ?: continue) - 1
                missing[dependent] = left
                if (left == 0) ready.add(dependent)
            }
        }
        return finite
    }

    private fun requirementOf(typeNotation: PsiElement): Requirement {
        val resolved = AsnTypeResolver.resolve(typeNotation)
        if (resolved.status != AsnTypeStatus.RESOLVED) return NOTHING
        val target = resolved.target
        return when (val type = AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(target))) {
            AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET ->
                Requirement(componentTypeNotationsOf(target, AsnComponentTypeSupport::isMandatory))

            AsnBuiltinType.CHOICE -> Requirement(componentTypeNotationsOf(target) { true }, anyPart = true)

            AsnBuiltinType.SEQUENCE_OF, AsnBuiltinType.SET_OF ->
                if (mayBeEmpty(type, typeNotation, target)) {
                    NOTHING
                } else {
                    Requirement(listOfNotNull(AsnCollectionTypeSupport.elementTypeNotationOf(target)))
                }

            else -> NOTHING
        }
    }

    private fun componentTypeNotationsOf(typeNotation: PsiElement, counts: (PsiElement) -> Boolean): List<PsiElement> {
        val list = typeNotation.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return emptyList()
        return AsnComponentTypeSupport.componentTypesOf(list).filter(counts)
            .mapNotNull { it.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi }
    }

    /**
     * Whether the collection [typeNotation] of the builtin type [type] may have no element: no constraint written along
     * its reference chain, which ends in [target], rules out the empty value (e.g. `SIZE (1..MAX)`).
     */
    private fun mayBeEmpty(type: AsnBuiltinType, typeNotation: PsiElement, target: PsiElement): Boolean {
        val empty = AsnValue.Items(emptyList())
        val governor = AsnGovernor(type, target, typeNotation)
        return AsnTypeResolver.constraintsAlongChain(typeNotation)
            .none { AsnConstraintEvaluator.evaluate(empty, it, governor) == AsnConstraintResult.VIOLATED }
    }
}
