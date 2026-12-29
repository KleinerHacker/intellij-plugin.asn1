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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveTagClassFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveTagModeFix
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagClass
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagMode
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagValue

/**
 * Checks tagged types against ITU-T X.680 (07/2002) clause 30 and the distinct tags of component lists:
 * * clause 30.2: the number of a tag must not be negative,
 * * clause 30.4: the class `UNIVERSAL` is reserved for the types of X.680 itself (warning), with a quickfix removing
 *   it,
 * * clause 30.8: `IMPLICIT` must not stand in front of an untagged `CHOICE` or open type, with a quickfix removing it,
 * * clauses 26.3 and 28.3: the components of a `SET` and the alternatives of a `CHOICE` have distinct tags,
 * * clause 24.5.1: a run of `OPTIONAL`/`DEFAULT` components of a `SEQUENCE` and the component behind it have
 *   distinct tags.
 *
 * A component list that is tagged automatically (clauses 24.2 and 28.2) always has distinct tags. A component whose
 * tags cannot be determined (a type reference, an unknown tag number) is not compared. Works on incomplete trees.
 */
class AsnTagAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        when (element.node?.elementType) {
            AsnTypes.TAG -> {
                checkClass(element, holder)
                checkNumber(element, holder)
                checkWholeNumber(element, holder)
                checkImplicitOnChoice(element, holder)
                checkImplicitOnOpenType(element, holder)
            }

            AsnTypes.COMPONENT_TYPE_LIST -> checkDistinctTags(element, holder)
        }
    }

    private fun checkClass(tag: PsiElement, holder: AnnotationHolder) {
        if (AsnTagSupport.classOf(tag) != AsnTagClass.UNIVERSAL) return
        val classToken = AsnTagSupport.classTokenOf(tag) ?: return
        holder.newAnnotation(HighlightSeverity.WARNING, AsnBundle.message("annotator.tag.universal"))
            .range(classToken)
            .withFix(AsnRemoveTagClassFix(classToken))
            .create()
    }

    private fun checkWholeNumber(tag: PsiElement, holder: AnnotationHolder) {
        val real = tag.node?.findChildByType(AsnTypes.REAL_NUMBER)?.psi ?: return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.number.not-whole"))
            .range(real)
            .create()
    }

    private fun checkNumber(tag: PsiElement, holder: AnnotationHolder) {
        if (!AsnTagSupport.isNumberNegative(tag)) return
        val minus = AsnTagSupport.minusOf(tag)
        val number = AsnTagSupport.numberTokenOf(tag)
        val range = if (minus != null && number != null) {
            minus.textRange.union(number.textRange)
        } else {
            (AsnTagSupport.definedValueOf(tag) ?: return).textRange
        }
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.tag.number.negative"))
            .range(range)
            .create()
    }

    private fun checkImplicitOnChoice(tag: PsiElement, holder: AnnotationHolder) {
        if (!AsnTagSupport.isImplicitOnUntaggedChoice(tag)) return
        reportImplicit(tag, AsnBundle.message("annotator.tag.implicit-choice"), holder)
    }

    private fun checkImplicitOnOpenType(tag: PsiElement, holder: AnnotationHolder) {
        if (AsnTagSupport.writtenModeOf(tag) != AsnTagMode.IMPLICIT || !AsnTagSupport.isUntaggedOpenTypeBehind(tag)) return
        reportImplicit(tag, AsnBundle.message("annotator.tag.implicit-open-type"), holder)
    }

    private fun reportImplicit(tag: PsiElement, message: String, holder: AnnotationHolder) {
        val modeToken = AsnTagSupport.modeTokenOf(tag) ?: return
        holder.newAnnotation(HighlightSeverity.ERROR, message)
            .range(modeToken)
            .withFix(AsnRemoveTagModeFix(modeToken))
            .create()
    }

    private fun checkDistinctTags(componentTypeList: PsiElement, holder: AnnotationHolder) {
        val owner = componentTypeList.parent ?: return
        val ownerType = AsnConstraintSupport.builtinTypeOf(owner) ?: return
        if (AsnTagSupport.isAutomaticallyTagged(componentTypeList)) return
        val components = AsnComponentTypeSupport.componentTypesOf(componentTypeList)
        val tags = AsnTagSupport.componentTagsOf(componentTypeList)
        when (ownerType) {
            AsnBuiltinType.SET, AsnBuiltinType.CHOICE ->
                for (index in components.indices) {
                    reportClash(components, tags, index, (0 until index).toList(), holder)
                }

            AsnBuiltinType.SEQUENCE ->
                for (index in components.indices) {
                    reportClash(components, tags, index, optionalRunBefore(components, index), holder)
                }

            else -> Unit
        }
    }

    /**
     * The indices of the `OPTIONAL`/`DEFAULT` components directly in front of the component at [index]: those its tags
     * must differ from (X.680 (07/2002) clause 24.5.1).
     */
    private fun optionalRunBefore(components: List<PsiElement>, index: Int): List<Int> {
        val run = ArrayList<Int>()
        var previous = index - 1
        while (previous >= 0 && !AsnComponentTypeSupport.isMandatory(components[previous])) {
            run += previous
            previous--
        }
        return run.asReversed()
    }

    /**
     * Reports the component at [index] if one of its tags is also a tag of one of the components at [others].
     */
    private fun reportClash(
        components: List<PsiElement>,
        tags: List<Set<AsnTagValue>?>,
        index: Int,
        others: List<Int>,
        holder: AnnotationHolder,
    ) {
        val own = tags.getOrNull(index) ?: return
        for (other in others) {
            val clash = tags.getOrNull(other)?.firstOrNull { it in own } ?: continue
            val component = components[index]
            val target = AsnTagSupport.typeNotationOfComponent(component)?.let { AsnTagSupport.tagsOf(it).firstOrNull() }
                ?: component.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi
                ?: component
            val otherName = AsnComponentTypeSupport.nameOf(components[other]).orEmpty()
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.tag.duplicate", clash, otherName))
                .range(target)
                .create()
            return
        }
    }
}
