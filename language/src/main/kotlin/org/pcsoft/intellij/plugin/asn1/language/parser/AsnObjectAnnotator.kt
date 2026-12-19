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
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnAddMissingObjectFieldsFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveUnusedDeclarationFix
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeResolver
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Checks the information object assignments (X.681 clause 11, e.g. `read OPERATION ::= { CODE 1 ARGUMENT INTEGER }`).
 * The parser accepts the body of an object as a flat sequence of items in any order and any notation (skill `parser`);
 * this is where the rules are checked, against the class the object is an instance of: the class exists, every field
 * written exists and is set once, every mandatory field is set, a value field has a value and a type field a type, a
 * word of the `WITH SYNTAX` notation is a word of the class, the settings of the raw notation are separated by commas,
 * the value of a field has the form its type requires, and the value of a `UNIQUE` field is not used by another
 * object of the class. An object that nothing refers to is shown as unused. Works on incomplete trees: whatever is
 * missing is simply skipped.
 */
class AsnObjectAnnotator : Annotator, DumbAware {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element.node?.elementType == AsnTypes.OBJECT_WORD) {
            colorBuiltinWord(element, holder)
            return
        }
        if (element.node?.elementType != AsnTypes.OBJECT_ASSIGNMENT) return
        checkNameDuplicate(element, holder)
        checkUnused(element, holder)
        val classAssignment = AsnObjectSupport.classOf(element)
        if (classAssignment == null) {
            val definedClass = AsnObjectSupport.definedClassOf(element) ?: return
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.class-unknown", definedClass.text))
                .range(definedClass)
                .textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
                .create()
            return
        }
        val layout = AsnObjectSupport.layoutOf(element)
        checkSeparators(element, layout, holder)
        checkEntries(layout, holder)
        checkValueTypes(layout, holder)
        checkStrays(layout, classAssignment, holder)
        checkSyntaxAvailable(element, layout, classAssignment, holder)
        checkMissing(element, layout, classAssignment, holder)
        checkUnique(element, layout, classAssignment, holder)
    }

    /**
     * Checks that no value assignment and no object written in front of [objectAssignment] has the same name: both
     * share the name space of the values of a module.
     */
    private fun checkNameDuplicate(objectAssignment: PsiElement, holder: AnnotationHolder) {
        val name = objectAssignment.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi ?: return
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(objectAssignment) ?: return
        val earlier = moduleBody.children.any {
            it.textOffset < objectAssignment.textOffset && when (it.node?.elementType) {
                AsnTypes.VALUE_ASSIGNMENT -> AsnDefinedValueSupport.nameOf(it) == name.text
                AsnTypes.OBJECT_ASSIGNMENT -> AsnObjectSupport.nameOf(it) == name.text
                else -> false
            }
        }
        if (!earlier) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.value-assignment.name.duplicate"))
            .range(name)
            .create()
    }

    /**
     * Colors a word of an object body as a keyword if it is a word of a builtin type (`ARGUMENT INTEGER`, `OCTET STRING`):
     * in the notation of `WITH SYNTAX` a type is written as plain words, so no type notation exists that would be colored.
     * A word that is a literal of the `WITH SYNTAX` list of the class (it resolves to a field) is no type and stays
     * uncolored. This holds for the body of an object and for an inline object in an object set alike.
     */
    private fun colorBuiltinWord(word: PsiElement, holder: AnnotationHolder) {
        val token = word.firstChild ?: return
        if (token.node?.elementType != AsnTypes.UPPER_REFERENCE || token.text !in BUILTIN_WORDS) return
        if (word.reference?.resolve() != null) return
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
            .range(token)
            .textAttributes(AsnSyntaxHighlighter.KEYWORD)
            .create()
    }

    /**
     * Reports an object that nothing refers to, with a quickfix that removes it. An object is used if its name is
     * written anywhere else in the module (as a value, or in the body of another object); the check is deliberately
     * generous, a name that merely looks like a use counts as one.
     */
    private fun checkUnused(objectAssignment: PsiElement, holder: AnnotationHolder) {
        val name = objectAssignment.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi ?: return
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(objectAssignment) ?: return
        val used = PsiTreeUtil.collectElements(moduleBody) {
            it != name && it.node?.elementType == AsnTypes.IDENTIFIER && it.text == name.text
        }.isNotEmpty()
        if (used) return
        holder.newAnnotation(HighlightSeverity.WEAK_WARNING, AsnBundle.message("annotator.object.unused", name.text))
            .range(name)
            .textAttributes(AsnSyntaxHighlighter.UNUSED_DECLARATION)
            .withFix(AsnRemoveUnusedDeclarationFix(objectAssignment))
            .create()
    }

    /**
     * Checks the commas of the raw notation: the settings are separated by one comma, and none stands first or last.
     * The notation of `WITH SYNTAX` has its commas written by the class, they are not checked.
     */
    private fun checkSeparators(objectAssignment: PsiElement, layout: AsnObjectSupport.Layout, holder: AnnotationHolder) {
        if (layout.mode != AsnObjectSupport.Mode.RAW) return
        val items = AsnObjectSupport.bodyOf(objectAssignment)?.children ?: return
        var previous: PsiElement? = null
        for (item in items) {
            if (isComma(item)) {
                if (previous == null || isComma(previous)) reportComma(item, holder)
            } else if (item.node?.elementType == AsnTypes.OBJECT_FIELD_SETTING && previous != null && !isComma(previous)) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.separator-missing"))
                    .range(item.firstChild ?: item)
                    .create()
            }
            previous = item
        }
        val last = items.lastOrNull()
        if (last != null && isComma(last) && items.size > 1 && !isComma(items[items.size - 2])) reportComma(last, holder)
    }

    private fun isComma(item: PsiElement): Boolean =
        item.node?.elementType == AsnTypes.OBJECT_WORD && item.firstChild?.node?.elementType == AsnTypes.COMMA

    private fun reportComma(comma: PsiElement, holder: AnnotationHolder) {
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.comma-unexpected"))
            .range(comma)
            .create()
    }

    /**
     * Checks every field written: it exists in the class, it is set only once, and it has what its kind requires.
     */
    private fun checkEntries(layout: AsnObjectSupport.Layout, holder: AnnotationHolder) {
        val seen = HashSet<PsiElement>()
        for (entry in layout.entries) {
            val name = entry.name
            if (name.node?.elementType == AsnTypes.OBJECT_FIELD_SETTING) {
                reportUnexpected(name, holder)
                continue
            }
            val field = entry.field
            if (field == null) {
                if (layout.mode == AsnObjectSupport.Mode.RAW) {
                    holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.field-unknown", name.text))
                        .range(name)
                        .textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
                        .create()
                }
                continue
            }
            val fieldName = AsnClassSupport.nameOf(field) ?: continue
            if (!seen.add(field)) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.field-duplicate", fieldName))
                    .range(name)
                    .create()
            }
            if (entry.values.isNotEmpty()) continue
            val key = if (AsnClassSupport.kindOf(field) == AsnClassSupport.FieldKind.TYPE) {
                "annotator.object.type-missing"
            } else {
                "annotator.object.value-missing"
            }
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message(key, fieldName))
                .range(name)
                .create()
        }
    }

    /**
     * Checks that the value of every value field has the form the type of the field requires (`&code INTEGER` takes a
     * number, not a string). Only a plain value is checked, and only against a type that is decidable; a nested body, a
     * reference or an unknown type is accepted as written.
     */
    private fun checkValueTypes(layout: AsnObjectSupport.Layout, holder: AnnotationHolder) {
        for (entry in layout.entries) {
            val field = entry.field ?: continue
            if (AsnClassSupport.kindOf(field) != AsnClassSupport.FieldKind.VALUE) continue
            val value = entry.values.firstOrNull()?.takeIf { it.node?.elementType == AsnTypes.VALUE_NOTATION } ?: continue
            val typeNotation = AsnClassSupport.typeNotationOf(field) ?: continue
            val type = AsnTypeResolver.builtinTypeOf(typeNotation) ?: continue
            if (!AsnValueTypeSupport.isMismatch(type, value)) continue
            val fieldName = AsnClassSupport.nameOf(field) ?: continue
            holder.newAnnotation(
                HighlightSeverity.ERROR,
                AsnBundle.message("annotator.object.value-type-mismatch", fieldName, typeNotation.text),
            ).range(value).create()
        }
    }

    /**
     * Reports every item that belongs to no field: a word the `WITH SYNTAX` list does not know, anything else as
     * unexpected.
     */
    private fun checkStrays(layout: AsnObjectSupport.Layout, classAssignment: PsiElement, holder: AnnotationHolder) {
        val hasSyntax = AsnClassSupport.syntaxListOf(classAssignment) != null
        // The notation of WITH SYNTAX for a class without such a list is reported as a whole (checkSyntaxAvailable).
        if (layout.mode == AsnObjectSupport.Mode.SYNTAX && !hasSyntax) return
        for (stray in layout.strays) {
            val isWord = stray.node?.elementType == AsnTypes.OBJECT_WORD
            if (isWord && layout.mode == AsnObjectSupport.Mode.SYNTAX && hasSyntax) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.word-unknown", stray.text))
                    .range(stray)
                    .create()
            } else if (!isComma(stray)) {
                reportUnexpected(stray, holder)
            }
        }
    }

    private fun reportUnexpected(item: PsiElement, holder: AnnotationHolder) {
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.item-unexpected"))
            .range(item)
            .create()
    }

    /**
     * Checks that an object written in the notation of `WITH SYNTAX` has such a list in its class.
     */
    private fun checkSyntaxAvailable(
        objectAssignment: PsiElement,
        layout: AsnObjectSupport.Layout,
        classAssignment: PsiElement,
        holder: AnnotationHolder,
    ) {
        if (layout.mode != AsnObjectSupport.Mode.SYNTAX || AsnClassSupport.syntaxListOf(classAssignment) != null) return
        val first = AsnObjectSupport.bodyOf(objectAssignment)?.children?.firstOrNull() ?: return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.syntax-missing"))
            .range(first)
            .create()
    }

    /**
     * Checks that every mandatory field of the class (neither `OPTIONAL` nor `DEFAULT`) is set; reported on the name of
     * the object, with a quickfix that writes the missing fields with a placeholder value.
     */
    private fun checkMissing(
        objectAssignment: PsiElement,
        layout: AsnObjectSupport.Layout,
        classAssignment: PsiElement,
        holder: AnnotationHolder,
    ) {
        val name = objectAssignment.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi ?: return
        val missing = AsnObjectSupport.missingFields(classAssignment, layout)
        for (field in missing) {
            val fieldName = AsnClassSupport.nameOf(field) ?: continue
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.field-missing", fieldName))
                .range(name)
                .withFix(AsnAddMissingObjectFieldsFix(objectAssignment, missing))
                .create()
        }
    }

    /**
     * Checks the `UNIQUE` fields: the value of such a field is reported if an object of the same class written in front
     * of this one sets the same value (compared as text, without white space).
     */
    private fun checkUnique(
        objectAssignment: PsiElement,
        layout: AsnObjectSupport.Layout,
        classAssignment: PsiElement,
        holder: AnnotationHolder,
    ) {
        val unique = layout.entries.filter { it.field != null && it.values.isNotEmpty() && AsnClassSupport.uniqueOf(it.field) != null }
        if (unique.isEmpty()) return
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(objectAssignment) ?: return
        val others = AsnObjectSupport.objectAssignmentsOf(moduleBody).filter {
            it != objectAssignment && it.textOffset < objectAssignment.textOffset && AsnObjectSupport.classOf(it) == classAssignment
        }.map { AsnObjectSupport.layoutOf(it) }
        for (entry in unique) {
            val value = entry.values.first()
            val text = normalized(value)
            val used = others.any { other ->
                other.entries.any { it.field == entry.field && it.values.firstOrNull()?.let(::normalized) == text }
            }
            if (!used) continue
            val fieldName = AsnClassSupport.nameOf(entry.field ?: continue) ?: continue
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object.unique-duplicate", fieldName))
                .range(value)
                .create()
        }
    }

    private companion object {
        /** Every single word of the phrase of a builtin type (`OCTET`, `STRING`, `INTEGER`, ...). */
        val BUILTIN_WORDS: Set<String> = AsnBuiltinType.entries.flatMap { it.phrase.split(' ') }.toSet()
    }

    private fun normalized(element: PsiElement): String = element.text.replace(Regex("\\s+"), "")
}
