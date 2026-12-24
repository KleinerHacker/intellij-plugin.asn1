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
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiWhiteSpace
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnAddAmpersandFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveFieldTypeFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveUniqueFix
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Checks the information object class assignments (X.681 clauses 9 and 10, e.g.
 * `OPERATION ::= CLASS { &code INTEGER UNIQUE, &Argument } WITH SYNTAX { CODE &code ARGUMENT &Argument }`). The parser
 * accepts every field in any spelling, with or without its ampersand and its type (skill `parser`); this is where the
 * rules are checked: a field is written with an ampersand, a value field (`&name`) has a type, a type field (`&Name`)
 * has none and cannot be `UNIQUE`, the field names are unique, and the `WITH SYNTAX` list refers to fields of the class
 * only. Works on incomplete trees: whatever is missing is simply skipped.
 */
class AsnClassAnnotator : Annotator, DumbAware {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        when (element.node?.elementType) {
            AsnTypes.CLASS_ASSIGNMENT -> checkClassAssignment(element, holder)
            AsnTypes.CLASS_FIELD_LIST -> checkDuplicateFields(element, holder)
            AsnTypes.CLASS_FIELD -> checkClassField(element, holder)
            AsnTypes.CLASS_FIELD_OPTIONALITY -> checkFieldDefault(element, holder)
            AsnTypes.SYNTAX_FIELD_REF -> checkSyntaxFieldRef(element, holder)
            AsnTypes.SYNTAX_WORD -> checkSyntaxWord(element, holder)
            else -> checkSyntaxJunk(element, holder)
        }
    }

    /**
     * Checks that a class declares its field list and that `WITH SYNTAX` is followed by its list.
     */
    private fun checkClassAssignment(classAssignment: PsiElement, holder: AnnotationHolder) {
        if (AsnClassSupport.fieldListOf(classAssignment) == null) {
            val keyword = classAssignment.node?.findChildByType(AsnTypes.CLASS_KEYWORD)?.psi ?: classAssignment
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-assignment.field-list-missing"))
                .range(keyword)
                .create()
        }
        val clause = classAssignment.node?.findChildByType(AsnTypes.WITH_SYNTAX_CLAUSE)?.psi ?: return
        if (clause.node?.findChildByType(AsnTypes.SYNTAX_LIST) == null) {
            val keyword = clause.node?.findChildByType(AsnTypes.SYNTAX_KEYWORD)?.psi ?: clause
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-assignment.syntax-list-missing"))
                .range(keyword)
                .create()
        }
    }

    /**
     * Checks that every field of [fieldList] has a unique name; the same pattern as the duplicate check of the
     * components of a structured type.
     */
    private fun checkDuplicateFields(fieldList: PsiElement, holder: AnnotationHolder) {
        val seen = mutableSetOf<String>()
        for (field in fieldList.children.filter { it.node?.elementType == AsnTypes.CLASS_FIELD }) {
            val name = AsnClassSupport.nameElementOf(field) ?: continue
            if (!seen.add(name.text)) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.name.duplicate"))
                    .range(name)
                    .create()
            }
        }
    }

    /**
     * Checks one field: the ampersand, the type of a value field, the missing type of a type field and `UNIQUE`.
     */
    private fun checkClassField(field: PsiElement, holder: AnnotationHolder) {
        val name = AsnClassSupport.nameElementOf(field)
        if (name == null) {
            val ampersand = field.node?.findChildByType(AsnTypes.AMPERSAND)?.psi ?: return
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.name-missing"))
                .range(ampersand)
                .create()
            return
        }
        checkRepeatedParts(field, holder)
        if (!AsnClassSupport.hasAmpersand(field)) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.ampersand-missing"))
                .range(name)
                .withFix(AsnAddAmpersandFix(name))
                .create()
        }
        val type = AsnClassSupport.typeNotationOf(field)
        when (AsnClassSupport.kindOf(field)) {
            AsnClassSupport.FieldKind.VALUE -> if (type == null) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.type-missing"))
                    .range(name)
                    .create()
            }

            AsnClassSupport.FieldKind.TYPE -> {
                if (type != null) {
                    holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.type-not-allowed"))
                        .range(type)
                        .withFix(AsnRemoveFieldTypeFix(type))
                        .create()
                }
                val unique = AsnClassSupport.uniqueOf(field)
                if (unique != null) {
                    holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.unique-not-allowed"))
                        .range(unique)
                        .withFix(AsnRemoveUniqueFix(unique))
                        .create()
                }
            }

            null -> Unit
        }
    }

    /**
     * Checks the keywords behind the type of a field: `UNIQUE` is written once and in front of `OPTIONAL` or `DEFAULT`,
     * and there is one `OPTIONAL` or `DEFAULT`. Every part that is superfluous is reported, the grammar accepts them all.
     */
    private fun checkRepeatedParts(field: PsiElement, holder: AnnotationHolder) {
        var unique = false
        var optionality = false
        var child = field.node?.firstChildNode
        while (child != null) {
            when (child.elementType) {
                AsnTypes.UNIQUE_KEYWORD -> {
                    if (unique || optionality) reportRepeated(child.psi, holder)
                    unique = true
                }

                AsnTypes.CLASS_FIELD_OPTIONALITY -> {
                    if (optionality) reportRepeated(child.psi, holder)
                    optionality = true
                }
            }
            child = child.treeNext
        }
    }

    private fun reportRepeated(element: PsiElement, holder: AnnotationHolder) {
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.keyword-repeated"))
            .range(element)
            .create()
    }

    /**
     * Checks the `DEFAULT` of a field: the one of a value field is a value (that it fits the type of the field is
     * checked by [AsnAnnotator] like the `DEFAULT` of a component), the one of a type field is a type.
     */
    private fun checkFieldDefault(optionality: PsiElement, holder: AnnotationHolder) {
        val field = optionality.parent ?: return
        val type = optionality.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
        val value = optionality.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi
        when (AsnClassSupport.kindOf(field)) {
            AsnClassSupport.FieldKind.VALUE -> if (type != null) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.default-value-expected"))
                    .range(type)
                    .create()
            }

            AsnClassSupport.FieldKind.TYPE -> if (value != null) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.class-field.default-type-expected"))
                    .range(value)
                    .create()
            }

            null -> Unit
        }
    }

    /**
     * Checks a field reference of the `WITH SYNTAX` list: it is written with an ampersand and names a field of the
     * class; an unknown field is shown in red letters like an unresolved reference.
     */
    private fun checkSyntaxFieldRef(ref: PsiElement, holder: AnnotationHolder) {
        val name = AsnClassSupport.nameElementOfRef(ref) ?: return
        if (!AsnClassSupport.hasAmpersandRef(ref)) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.syntax.ampersand-missing"))
                .range(name)
                .withFix(AsnAddAmpersandFix(name))
                .create()
        }
        if (AsnClassSupport.resolveRef(ref) == null) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.syntax.field-unknown", name.text))
                .range(ref)
                .textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
                .create()
        }
    }

    /**
     * Checks a literal of the `WITH SYNTAX` list: a lone ampersand lacks the name behind it, and a word that is the
     * name of a type field is that field written without its ampersand.
     */
    private fun checkSyntaxWord(word: PsiElement, holder: AnnotationHolder) {
        val leaf = word.firstChild ?: return
        when (leaf.node?.elementType) {
            AsnTypes.AMPERSAND ->
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.syntax.field-name-missing"))
                    .range(leaf)
                    .create()

            AsnTypes.UPPER_REFERENCE -> {
                val classAssignment = AsnClassSupport.ownerClassOf(word) ?: return
                val field = AsnClassSupport.fieldByName(classAssignment, leaf.text) ?: return
                if (AsnClassSupport.kindOf(field) != AsnClassSupport.FieldKind.TYPE) return
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.syntax.ampersand-missing"))
                    .range(leaf)
                    .withFix(AsnAddAmpersandFix(leaf))
                    .create()
            }
        }
    }

    /**
     * Reports a token that is no element of the `WITH SYNTAX` list: the parser takes it as it is, so the list
     * around it stays intact.
     */
    private fun checkSyntaxJunk(element: PsiElement, holder: AnnotationHolder) {
        if (element.firstChild != null || element is PsiWhiteSpace || element is PsiComment || element is PsiErrorElement) return
        val parent = element.parent?.node?.elementType
        val type = element.node?.elementType
        val allowed = when (parent) {
            AsnTypes.SYNTAX_LIST -> type == AsnTypes.LBRACE || type == AsnTypes.RBRACE
            AsnTypes.SYNTAX_GROUP -> type == AsnTypes.LBRACKET || type == AsnTypes.RBRACKET
            else -> return
        }
        if (allowed) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.syntax.unexpected"))
            .range(element)
            .create()
    }
}
