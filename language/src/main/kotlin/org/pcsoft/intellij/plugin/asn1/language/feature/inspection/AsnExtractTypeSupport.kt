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

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.RangeMarker
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.SyntaxTraverser
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.refactoring.rename.inplace.MemberInplaceRenameHandler
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignmentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * The shared logic of the intention [AsnExtractTypeIntention] and the quickfix [AsnExtractTypeFix]: the type of an
 * assignment, a `valueAssignment` (`x SEQUENCE { ... } ::= { ... }`) or a `typeAssignment`
 * (`P ::= SEQUENCE { ... }`), is moved into a `typeAssignment` of its own (`X ::= SEQUENCE { ... }`, X.680
 * clause 16.1), the assignment then names that type (`x X ::= { ... }`, `P ::= PType`). A type assignment can be
 * extracted again and again, as every extracted type is a type assignment itself. The places of the module that write
 * the same type can be replaced by the new type as well ([AsnExtractTypeMatcher], [AsnExtractTypeDialog]). Works on
 * incomplete trees: a part that is missing yields `null` or `false`, so nothing is offered.
 */
internal object AsnExtractTypeSupport {
    /**
     * The builtin types that are structures written out in front of a value, the ones that should be defined as a type
     * of their own.
     */
    private val STRUCTURES = setOf(AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET, AsnBuiltinType.CHOICE)

    /**
     * Every single word a builtin type phrase consists of; such a word is never a free type name.
     */
    private val BUILTIN_WORDS: Set<String> by lazy {
        AsnBuiltinType.entries.flatMap { it.phrase.split(' ') }.toSet()
    }

    /**
     * The `valueAssignment` or `typeAssignment` whose own type [element] lies in (the type itself or anything nested
     * in it, e.g. the type of a component), `null` if [element] is anywhere else, e.g. in a value or in a name.
     */
    fun assignmentAt(element: PsiElement): PsiElement? {
        var current: PsiElement? = element
        while (current != null) {
            val parent = current.parent
            val parentType = parent?.node?.elementType
            if (parentType == AsnTypes.VALUE_ASSIGNMENT || parentType == AsnTypes.TYPE_ASSIGNMENT) {
                return if (current.node?.elementType == AsnTypes.TYPE_NOTATION) parent else null
            }
            current = parent
        }
        return null
    }

    /**
     * The declared name of [assignment], a value or a type assignment, `null` if it is missing (incomplete input).
     */
    fun nameOf(assignment: PsiElement): String? =
        if (assignment.node?.elementType == AsnTypes.TYPE_ASSIGNMENT) {
            AsnTypeAssignmentSupport.nameOf(assignment)
        } else {
            AsnDefinedValueSupport.nameOf(assignment)
        }

    /**
     * The `typeNotation` [assignment] is typed with or assigns, `null` if it is missing or empty (incomplete input).
     */
    fun typeNotationOf(assignment: PsiElement): PsiElement? =
        assignment.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi?.takeIf { it.textLength > 0 }

    /**
     * Whether the type of [assignment] is a structure written out in a value assignment: `SEQUENCE`, `SET` or `CHOICE`,
     * also with tags and constraints. A reference to a type assignment, `SEQUENCE OF` and `SET OF` are none, and
     * neither is the type of a type assignment: a structure is exactly what a type assignment is for.
     */
    fun isInlineStructure(assignment: PsiElement): Boolean {
        if (assignment.node?.elementType != AsnTypes.VALUE_ASSIGNMENT) return false
        val typeNotation = typeNotationOf(assignment) ?: return false
        return AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) in STRUCTURES
    }

    /**
     * The range of the words of the structure in front of the value, e.g. `SEQUENCE` of `x SEQUENCE { ... } ::= ...`;
     * `null` if the type is no structure written out in a value assignment ([isInlineStructure]).
     */
    fun structureRangeOf(assignment: PsiElement): TextRange? {
        if (!isInlineStructure(assignment)) return null
        val tokens = AsnBuiltinType.typeTokensOf(typeNotationOf(assignment) ?: return null)
        val first = tokens.firstOrNull() ?: return null
        val last = tokens.last()
        return TextRange(first.textRange.startOffset, last.textRange.endOffset)
    }

    /**
     * Whether the type of [assignment] can be extracted: it has a name, a type, and it sits in a module.
     */
    fun isExtractable(assignment: PsiElement): Boolean =
        assignment.isValid &&
                nameOf(assignment) != null &&
                typeNotationOf(assignment) != null &&
                AsnDefinedValueSupport.ownerModuleBody(assignment) != null

    /**
     * The name proposed for the new type: the name of [assignment] with an upper case first letter; if the module
     * already has a type of that name (or it is a word of a builtin type, or [assignment] is that very type), `Type` is
     * appended, then a number (`PersonType`, `PersonType2`, ...). `null` if [assignment] cannot be extracted
     * ([isExtractable]).
     */
    fun suggestName(assignment: PsiElement): String? {
        if (!isExtractable(assignment)) return null
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(assignment) ?: return null
        val taken = AsnTypeAssignmentSupport.typeAssignmentsOf(moduleBody)
            .mapNotNull(AsnTypeAssignmentSupport::nameOf)
            .toSet() + BUILTIN_WORDS
        val base = (nameOf(assignment) ?: return null).replaceFirstChar { it.uppercaseChar() }
        if (base !in taken) return base
        val typed = base + "Type"
        if (typed !in taken) return typed
        return generateSequence(2) { it + 1 }.map { typed + it }.first { it !in taken }
    }

    /**
     * Moves the type of [assignment] (with everything that belongs to it: tags, constraints, component lists) into a
     * new `typeAssignment` right in front of [assignment], which then names that type. If the module writes the same
     * type in further places, the user is asked whether they are replaced by the new type as well
     * ([AsnExtractTypeDialog]); cancelling the question cancels the extraction. The new assignment is formatted, the
     * caret is put onto its name and the in place rename is started there, so the user can type the final name right
     * away. Must be called without a write action; the text change is one command, so it is undone with one step.
     */
    fun extract(project: Project, editor: Editor, assignment: PsiElement) {
        if (!isExtractable(assignment)) return
        val file = assignment.containingFile ?: return
        val typeNotation = typeNotationOf(assignment) ?: return
        val name = suggestName(assignment) ?: return
        val matches = AsnExtractTypeMatcher.matchesOf(typeNotation)
        val choice = if (matches.isEmpty()) {
            AsnExtractTypeChoice(replaceIdentical = false, replaceComplete = false)
        } else {
            AsnExtractTypeDialog.ask(
                project,
                matches.count { it.kind == AsnExtractMatchKind.IDENTICAL },
                matches.count { it.kind == AsnExtractMatchKind.COMPLETE },
            ) ?: return
        }
        val replaced = matches
            .filter {
                if (it.kind == AsnExtractMatchKind.IDENTICAL) choice.replaceIdentical else choice.replaceComplete
            }
            .map { it.range }
        val document = editor.document
        val typeRange = typeNotation.textRange
        val typeText = document.getText(typeRange)
        val start = assignment.textRange.startOffset
        val lineStart = document.getLineStartOffset(document.getLineNumber(start))
        val beforeOnLine = document.getText(TextRange(lineStart, start))
        val indent = if (beforeOnLine.isBlank()) beforeOnLine else ""
        val inserted = "$name ::= $typeText\n\n$indent"
        // From the end of the text, so every offset still to come stays valid.
        val replacements = (replaced + typeRange).sortedByDescending { it.startOffset }
        val marker = WriteCommandAction.writeCommandAction(project, file)
            .withName(AsnBundle.message("intention.type.extract.command"))
            .compute<RangeMarker, RuntimeException> {
                for (range in replacements.filter { it.startOffset > start }) {
                    document.replaceString(range.startOffset, range.endOffset, name)
                }
                document.insertString(start, inserted)
                val insertion = document.createRangeMarker(start, start + inserted.length)
                for (range in replacements.filter { it.startOffset < start }) {
                    document.replaceString(range.startOffset, range.endOffset, name)
                }
                PsiDocumentManager.getInstance(project).commitDocument(document)
                CodeStyleManager.getInstance(project).reformatRange(file, insertion.startOffset, insertion.endOffset)
                insertion
            }
        val insertionStart = marker.startOffset
        marker.dispose()
        // The first one at or behind the insertion: other modules may have a type of that name, too.
        val created = SyntaxTraverser.psiTraverser(file)
            .filter {
                it.node?.elementType == AsnTypes.TYPE_ASSIGNMENT &&
                        AsnTypeAssignmentSupport.nameOf(it) == name &&
                        it.textRange.startOffset >= insertionStart
            }
            .first() as? PsiNameIdentifierOwner
        val nameElement = created?.nameIdentifier ?: return
        editor.caretModel.moveToOffset(nameElement.textRange.startOffset)
        MemberInplaceRenameHandler().doRename(created, editor, null)
    }
}
