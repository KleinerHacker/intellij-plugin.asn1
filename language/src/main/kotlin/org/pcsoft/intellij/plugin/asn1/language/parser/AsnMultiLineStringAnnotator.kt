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
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnJoinMultiLineStringFix
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnStringSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Warns about a character string (`"..."`) that spans several lines. The line break and the spaces around it are no
 * part of the value (X.680 clause 11.14.1), so the string does not contain what it looks like, and the code formatter
 * cannot wrap it either. A quickfix writes the string in one line again, with exactly the same value. Bit strings and
 * octet strings are not checked, their whitespace has no meaning anyway. Works on incomplete trees: an unterminated
 * string is not reported.
 */
class AsnMultiLineStringAnnotator : Annotator, DumbAware {
    /**
     * Reports [element] if it is a multi-line character string.
     */
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element.node?.elementType != AsnTypes.STRING_VALUE || !AsnStringSupport.isMultiLine(element)) return
        holder.newAnnotation(HighlightSeverity.WARNING, AsnBundle.message("annotator.string.multi-line"))
            .range(element)
            .withFix(AsnJoinMultiLineStringFix(element))
            .create()
    }
}
