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
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnAddAmpersandFix
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectClassFieldSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Checks an `objectClassFieldType` (X.681 clause 14, e.g. `OPERATION.&ArgumentType`): the class named in front of
 * the "." is declared, the field behind it is written with an ampersand and is a field of that class. Works on
 * incomplete trees: whatever is missing is simply skipped.
 */
class AsnObjectClassFieldTypeAnnotator : Annotator, DumbAware {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element.node?.elementType != AsnTypes.OBJECT_CLASS_FIELD_TYPE) return
        val definedClass = element.node?.findChildByType(AsnTypes.DEFINED_CLASS)?.psi ?: return
        val classAssignment = AsnObjectSupport.classOfDefinedClass(definedClass)
        if (classAssignment == null) {
            holder.newAnnotation(
                HighlightSeverity.ERROR,
                AsnBundle.message("annotator.object-class-field.class-unknown", definedClass.text),
            ).range(definedClass).textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE).create()
            return
        }
        val ref = element.node?.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_REF)?.psi ?: return
        val name = AsnClassSupport.nameElementOfRef(ref)
        if (name == null) return
        if (!AsnClassSupport.hasAmpersandRef(ref)) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object-class-field.ampersand-missing"))
                .range(name)
                .withFix(AsnAddAmpersandFix(name))
                .create()
        }
        if (AsnObjectClassFieldSupport.resolveFieldRef(ref) == null) {
            holder.newAnnotation(
                HighlightSeverity.ERROR,
                AsnBundle.message("annotator.object-class-field.field-unknown", name.text),
            ).range(ref).textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE).create()
        }
    }
}
