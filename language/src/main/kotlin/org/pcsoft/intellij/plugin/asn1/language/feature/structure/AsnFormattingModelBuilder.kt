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

package org.pcsoft.intellij.plugin.asn1.language.feature.structure

import com.intellij.formatting.FormattingContext
import com.intellij.formatting.FormattingModel
import com.intellij.formatting.FormattingModelBuilder
import com.intellij.formatting.FormattingModelProvider
import com.intellij.formatting.Indent

/**
 * The code formatter of ASN.1 (Code > Reformat Code). It only changes whitespace: it lays out the module header as
 * chosen in the code style settings of ASN.1 (see `AsnCodeStyleSettings`), puts every value assignment in a line of
 * its own, indented by one indent, lays out the lists between braces (structures, enumerations, bit strings, object
 * identifier values and their values, `WITH COMPONENTS`) in one line or wrapped, sets the space around `::=`, braces,
 * parentheses, the operators of a constraint, the comma and the colon and keeps exactly one space between any other two
 * tokens of a line. The parts of the elements of a wrapped list (name, type or value, modifiers) are aligned in columns
 * as chosen in the code style settings. Strings and comments are never changed.
 *
 * ITU-T X.680 does not prescribe any layout (clause 5.6 and 11.1: layout is not significant), so the result is the
 * layout of this plugin. Works on incomplete text while it is typed: a part of the tree that is not known is left as
 * it is.
 */
class AsnFormattingModelBuilder : FormattingModelBuilder {
    /**
     * The formatting model of the file in [formattingContext]: one block per node of the tree, with the code style
     * settings of that file.
     */
    override fun createModel(formattingContext: FormattingContext): FormattingModel {
        val settings = formattingContext.codeStyleSettings
        val root = AsnFormattingBlock(formattingContext.node, Indent.getNoneIndent(), AsnFormattingOptions.of(settings))
        return FormattingModelProvider.createFormattingModelForPsiFile(formattingContext.containingFile, root, settings)
    }
}
