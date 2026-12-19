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

import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * How far the reference chain of a type notation could be followed.
 */
enum class AsnTypeStatus {
    /** The chain ends in a type notation that is written out (a builtin type phrase or a structure). */
    RESOLVED,

    /** A `definedType` of the chain names no type assignment of the module. */
    UNRESOLVED,

    /** The chain leads back to a type notation that was already visited, e.g. `A ::= B` and `B ::= A`. */
    CYCLE,
}

/**
 * The result of following the references of a type notation.
 *
 * @property status How the chain ended.
 * @property target The type notation the chain ended in: the written out one if [status] is
 * [AsnTypeStatus.RESOLVED], otherwise the last one that was visited.
 * @property chain Every visited type notation, starting with the one asked for, ending with [target].
 */
class AsnResolvedType(val status: AsnTypeStatus, val target: PsiElement, val chain: List<PsiElement>)

/**
 * Follows the references of type notations (X.680 clause 16.1): the type notation `Alias` of `Alias ::= Color` is a
 * `definedType` naming `Color`, whose own type notation may be a reference again, and so on. A type notation that
 * names a value field of an information object class instead (X.681 clause 9.4, e.g. `Operation.&id` for
 * `&id INTEGER`) is followed to that field's own type notation the same way, so a value typed through such a field is
 * checked like any other; a type field (an open type with no type of its own, e.g. `Operation.&Argument`) ends the
 * chain where it stands, same as a type that is written out. The chain is followed in a loop, so no depth limit
 * exists and no recursion can overflow the stack, and a cycle is recognised instead of followed. Works on incomplete
 * trees: anything missing ends the chain as [AsnTypeStatus.UNRESOLVED].
 */
object AsnTypeResolver {
    /**
     * The `definedType` [typeNotation] is a reference with, or `null` if it is written out.
     */
    fun definedTypeOf(typeNotation: PsiElement): PsiElement? =
        typeNotation.node?.findChildByType(AsnTypes.DEFINED_TYPE)?.psi

    /**
     * Follows the references of [typeNotation]. The result is cached until the next change of the PSI.
     */
    fun resolve(typeNotation: PsiElement): AsnResolvedType {
        if (definedTypeOf(typeNotation) == null && AsnObjectClassFieldSupport.fixedTypeNotationOf(typeNotation) == null) {
            return AsnResolvedType(AsnTypeStatus.RESOLVED, typeNotation, listOf(typeNotation))
        }
        return CachedValuesManager.getCachedValue(typeNotation) {
            CachedValueProvider.Result.create(follow(typeNotation), PsiModificationTracker.MODIFICATION_COUNT)
        }
    }

    private fun follow(start: PsiElement): AsnResolvedType {
        val chain = ArrayList<PsiElement>()
        var current = start
        while (true) {
            if (chain.any { it === current }) return AsnResolvedType(AsnTypeStatus.CYCLE, current, chain)
            chain += current
            val definedType = definedTypeOf(current)
            if (definedType != null) {
                val next = AsnTypeAssignmentSupport.targetOf(definedType)?.let(AsnTypeAssignmentSupport::typeNotationOf)
                    ?: return AsnResolvedType(AsnTypeStatus.UNRESOLVED, current, chain)
                current = next
                continue
            }
            current = AsnObjectClassFieldSupport.fixedTypeNotationOf(current)
                ?: return AsnResolvedType(AsnTypeStatus.RESOLVED, current, chain)
        }
    }

    /**
     * The type notation that carries the builtin type phrase and the lists of the type [typeNotation] stands for: the
     * end of its reference chain, or [typeNotation] itself if it is written out or the chain cannot be resolved.
     */
    fun effective(typeNotation: PsiElement): PsiElement {
        val resolved = resolve(typeNotation)
        return if (resolved.status == AsnTypeStatus.RESOLVED) resolved.target else typeNotation
    }

    /**
     * The builtin type [typeNotation] stands for, or `null` if its phrase is no builtin type or the chain cannot be
     * resolved.
     */
    fun builtinTypeOf(typeNotation: PsiElement): AsnBuiltinType? =
        AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(effective(typeNotation)))

    /**
     * The type as it is written in [typeNotation]: the builtin type phrase, or the name of the referenced type;
     * empty if nothing is written yet.
     */
    fun writtenTypeOf(typeNotation: PsiElement): String {
        val phrase = AsnBuiltinType.phraseOf(typeNotation)
        return phrase.ifEmpty { definedTypeOf(typeNotation)?.text.orEmpty() }
    }

    /**
     * The constraints written along the whole chain of [typeNotation], the ones of [typeNotation] first. A value of
     * the type has to satisfy all of them.
     */
    fun constraintsAlongChain(typeNotation: PsiElement): List<PsiElement> =
        resolve(typeNotation).chain.flatMap(AsnConstraintSupport::constraintsOf)
}
