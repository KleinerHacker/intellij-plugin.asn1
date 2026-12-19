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

package org.pcsoft.intellij.plugin.asn1.language.feature.completion

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.completion.InsertHandler
import com.intellij.codeInsight.completion.InsertionContext
import com.intellij.codeInsight.completion.PrioritizedLookupElement
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.components.service
import com.intellij.patterns.PlatformPatterns
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.ui.JBColor
import com.intellij.util.ProcessingContext
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.parser.AsnExpectedType
import org.pcsoft.intellij.plugin.asn1.language.parser.AsnExpectedTypeScanner
import org.pcsoft.intellij.plugin.asn1.language.parser.AsnPrecedingTokens
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnCollectionTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjIdSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectBody
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectClassFieldSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetBody
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetGroup
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnSyntaxFieldRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnSyntaxWord
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignmentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeResolver
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.services.AsnOidRegistryService
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind

/**
 * Completion of the ASN.1 language. Offers the tag default of a module header
 * (`EXPLICIT TAGS`, `IMPLICIT TAGS`, `AUTOMATIC TAGS`), the structural keywords of a module definition
 * (`DEFINITIONS`, `BEGIN`, `END`) as long as the module does not contain them yet, the known arcs inside an
 * object identifier, the builtin types and the type assignments of the module wherever a type is written (the type
 * notation of a value assignment, of a type assignment and of a component),
 * `OPTIONAL`/`DEFAULT` behind a `SEQUENCE`/`SET` component's type, the keywords of constraints ([ConstraintProvider]),
 * the classes and modes of a tag ([TagProvider]) and everything that may be written at a value position
 * ([ValueProvider]) and the parts of an information object class assignment ([ClassProvider]): `CLASS`, the types
 * and keywords of its fields, `WITH SYNTAX` and the fields inside its `WITH SYNTAX` list, and of an information
 * object assignment ([ObjectProvider]): its class and the fields and words of its body, in the raw notation as well as
 * in the notation of `WITH SYNTAX`, and of an information object set assignment ([ObjectSetProvider]): its class and the
 * objects, sets and operators of its body.
 *
 * Where a name may be written only once in a list (the fields of an object and of a `WITH SYNTAX` list, the components
 * of a `SEQUENCE`/`SET` value and of `WITH COMPONENTS`, the named bits of a `BIT STRING` value) the names that are
 * written already stay in the list, shown in red letters and behind the others ([UsedItems]).
 */
class AsnCompletionContributor : CompletionContributor() {
    init {
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            TagDefaultProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ModuleKeywordProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ObjIdArcProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            BuiltinTypeProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            TagProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ClassProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ObjectProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ObjectSetProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ObjectClassFieldProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            TableConstraintProvider,
        )
        // In front of the providers that stop the completion once they offered something.
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ConstraintProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            DefinedValueProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ComponentOptionalityProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ValueProvider,
        )
    }

    /**
     * Marks the entries of a completion list whose name is written already, in a place where a name may be written only
     * once: they stay in the list (everything that is available is offered), in red letters and behind the free ones.
     * A name counts as written wherever it stands in the list, in front of the caret, behind it, at the caret (a name that
     * starts at the caret) and in the caret (the word the caret stands in or touches), in every place alike.
     */
    object UsedItems {
        private const val PRIORITY = -10.0

        /**
         * [element] as an entry that is used already: red letters and a priority below the free entries.
         */
        fun mark(element: LookupElementBuilder): LookupElement =
            PrioritizedLookupElement.withPriority(element.withItemTextForeground(JBColor.RED), PRIORITY)

        /**
         * [element], marked as used if [used] is set.
         */
        fun of(element: LookupElementBuilder, used: Boolean): LookupElement = if (used) mark(element) else element

        /**
         * The names that start an entry of the list opened at distance [opener] in front of [position] and of the rest of
         * that list behind it ([namesIn] and [namesAfter]).
         */
        fun namesAround(tokens: AsnPrecedingTokens, opener: Int, parameters: CompletionParameters): Set<String> =
            namesIn(tokens, opener) + namesAfter(parameters.position) + listOfNotNull(wordAt(parameters))

        /**
         * The word of the file the caret stands in or touches (letters, digits, `-` and `_`, as far as it reaches in both
         * directions), `null` if there is none. It is read from the original file, the copy of the completion has the
         * dummy identifier in it. A name that is written there counts as used: the entry the caret is in is marked like
         * every other.
         */
        fun wordAt(parameters: CompletionParameters): String? {
            val text = parameters.originalFile.text
            val offset = parameters.offset.coerceIn(0, text.length)
            fun inWord(c: Char) = c.isLetterOrDigit() || c == '-' || c == '_'
            var start = offset
            while (start > 0 && inWord(text[start - 1])) start--
            var end = offset
            while (end < text.length && inWord(text[end])) end++
            return text.substring(start, end).ifEmpty { null }
        }

        /**
         * The names that start an entry of the list opened at distance [opener] in front of the caret (a name directly
         * behind the opening brace or behind a comma): the components of a value or of `WITH COMPONENTS`, the named
         * bits. What stands inside a nested pair of braces, parentheses or brackets is not looked at.
         */
        fun namesIn(tokens: AsnPrecedingTokens, opener: Int): Set<String> {
            val names = HashSet<String>()
            var depth = 0
            for (distance in opener - 1 downTo 1) {
                val token = tokens[distance] ?: continue
                when (token.type) {
                    AsnTypes.LBRACE, AsnTypes.LPAREN, AsnTypes.LBRACKET -> depth++
                    AsnTypes.RBRACE, AsnTypes.RPAREN, AsnTypes.RBRACKET -> depth--
                    AsnTypes.IDENTIFIER -> if (depth == 0 && (distance + 1 == opener || tokens.typeAt(distance + 1) == AsnTypes.COMMA)) {
                        names += token.text
                    }
                }
            }
            return names
        }

        /**
         * The names that start an entry (a name behind a comma, or directly behind [position] when the caret stands in
         * front of an entry) of the list [position] stands in, behind [position], up to the closing brace of the list. What stands inside a nested pair of braces, parentheses or brackets is not looked
         * at. Stops at the end of the assignment, so a broken list does not read the text of the next one.
         */
        fun namesAfter(position: PsiElement): Set<String> {
            val names = HashSet<String>()
            var depth = 0
            var behindComma = true
            var leaf = PsiTreeUtil.nextLeaf(position, true)
            while (leaf != null) {
                if (leaf !is PsiWhiteSpace && leaf !is PsiComment && leaf.textLength > 0) {
                    val type = leaf.node?.elementType
                    when (type) {
                        AsnTypes.LBRACE, AsnTypes.LPAREN, AsnTypes.LBRACKET -> depth++
                        AsnTypes.RBRACE, AsnTypes.RPAREN, AsnTypes.RBRACKET -> {
                            if (depth == 0) return names
                            depth--
                        }

                        AsnTypes.ASSIGN, AsnTypes.BEGIN, AsnTypes.END -> return names
                        AsnTypes.IDENTIFIER -> if (depth == 0 && behindComma) names += leaf.text
                    }
                    behindComma = depth == 0 && type == AsnTypes.COMMA
                }
                leaf = PsiTreeUtil.nextLeaf(leaf, true)
            }
            return names
        }
    }

    /**
     * Offers the three tag defaults directly behind `DEFINITIONS` or `INSTRUCTIONS` of a module header.
     */
    object TagDefaultProvider : CompletionProvider<CompletionParameters>() {
        private val TAG_DEFAULTS: List<Pair<String, String>> = listOf(
            "EXPLICIT TAGS" to "completion.tag-default.explicit",
            "IMPLICIT TAGS" to "completion.tag-default.implicit",
            "AUTOMATIC TAGS" to "completion.tag-default.automatic",
        )

        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            if (!isTagDefaultPosition(parameters.position)) return
            for ((phrase, messageKey) in TAG_DEFAULTS) {
                result.addElement(
                    LookupElementBuilder.create(phrase)
                        .bold()
                        .withTypeText(AsnBundle.message(messageKey), true),
                )
            }
        }

        /**
         * Whether a tag default may be written at [position]: the previous significant token is `DEFINITIONS`
         * or `INSTRUCTIONS`, and the module header does not contain a tag default already. Works on incomplete
         * trees (the position holds the dummy identifier of the completion system).
         */
        fun isTagDefaultPosition(position: PsiElement): Boolean {
            val previousType = previousSignificantLeaf(position)?.node?.elementType
            if (previousType != AsnTypes.DEFINITIONS && previousType != AsnTypes.INSTRUCTIONS) return false

            val module = generateSequence(position.parent) { it.parent }
                .firstOrNull { it.node?.elementType == AsnTypes.MODULE_DEFINITION }
                ?: return true

            var child = module.firstChild
            while (child != null) {
                if (child.node?.elementType == AsnTypes.TAG_DEFAULT && !PsiTreeUtil.isAncestor(child, position, false)) {
                    return false
                }
                child = child.nextSibling
            }
            return true
        }
    }

    /**
     * Offers the structural keywords `DEFINITIONS`, `BEGIN` and `END` of a module definition at the position where
     * the keyword is missing: `DEFINITIONS` behind the module name or its object identifier, `BEGIN` behind `::=`
     * and `END` behind `BEGIN` or inside the module body. A keyword the module contains already is not offered again.
     */
    object ModuleKeywordProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            // The keyword that already follows the position (e.g. `::= <caret> BEGIN`) is not offered a second time,
            // even if error recovery of the dummy-identifier tree moved it out of the module.
            val nextType = nextSignificantLeaf(position)?.node?.elementType
            val keywords = listOf(
                Triple(
                    "DEFINITIONS", "completion.keyword.definitions",
                    isDefinitionsPosition(position) && nextType != AsnTypes.DEFINITIONS,
                ),
                Triple("BEGIN", "completion.keyword.begin", isBeginPosition(position) && nextType != AsnTypes.BEGIN),
                Triple("END", "completion.keyword.end", isEndPosition(position) && nextType != AsnTypes.END),
            )
            for ((keyword, messageKey, offered) in keywords) {
                if (!offered) continue
                result.addElement(
                    LookupElementBuilder.create(keyword)
                        .bold()
                        .withTypeText(AsnBundle.message(messageKey), true),
                )
            }
        }

        /**
         * Whether `DEFINITIONS` may be written at [position]: the previous significant token is the module name or
         * the closing brace of the module's object identifier, and the module has no `DEFINITIONS` yet.
         */
        fun isDefinitionsPosition(position: PsiElement): Boolean {
            val previous = previousSignificantLeaf(position) ?: return false
            val parentType = previous.parent?.node?.elementType
            val endsModuleIdentifier = ((previous.node?.elementType == AsnTypes.UPPER_REFERENCE ||
                    previous.node?.elementType == AsnTypes.IDENTIFIER) && parentType == AsnTypes.MODULE_IDENTIFIER) ||
                    (previous.node?.elementType == AsnTypes.RBRACE && parentType == AsnTypes.DEFINITIVE_IDENTIFIER)
            return endsModuleIdentifier && !moduleHas(previous, AsnTypes.DEFINITIONS)
        }

        /**
         * Whether `BEGIN` may be written at [position]: the previous significant token is `::=` of a module and the
         * module has no `BEGIN` yet.
         */
        fun isBeginPosition(position: PsiElement): Boolean {
            val previous = previousSignificantLeaf(position) ?: return false
            return previous.node?.elementType == AsnTypes.ASSIGN && !moduleHas(previous, AsnTypes.BEGIN)
        }

        /**
         * Whether `END` may be written at [position]: the previous significant token is `BEGIN` or lies inside the
         * module body, and the module has no `END` yet.
         */
        fun isEndPosition(position: PsiElement): Boolean {
            val previous = previousSignificantLeaf(position) ?: return false
            val behindBegin = previous.node?.elementType == AsnTypes.BEGIN
            val insideBody = PsiTreeUtil.findFirstParent(previous, false) {
                it.node?.elementType == AsnTypes.MODULE_BODY
            } != null
            return (behindBegin || insideBody) && !moduleHas(previous, AsnTypes.END)
        }

        /**
         * Whether the module definition around [element] directly contains a token of [type]. `false` outside of a
         * module definition, so nothing is offered there.
         */
        private fun moduleHas(element: PsiElement, type: IElementType): Boolean {
            val module = PsiTreeUtil.findFirstParent(element, false) {
                it.node?.elementType == AsnTypes.MODULE_DEFINITION
            } ?: return true
            var child = module.firstChild
            while (child != null) {
                if (child.node?.elementType == type) return true
                child = child.nextSibling
            }
            return false
        }
    }

    /**
     * Offers the known arcs (name form with number form, e.g. `internet(1)`) inside the braces of a definitive
     * identifier or an object identifier value. The arcs already written in front of the caret select the node of
     * the registry whose children are offered; at the start of the braces the root arcs are offered. Nothing is
     * offered for an unknown path.
     */
    object ObjIdArcProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val arcContext = AsnObjIdSupport.arcContextBefore(position) ?: return
            val children = service<AsnOidRegistryService>().registry.childrenOf(arcContext.path)
            if (children.isEmpty()) return

            // The number form is already in the text when the name is followed by `(`: insert only the name.
            val nameOnly = nextSignificantLeaf(position)?.node?.elementType == AsnTypes.LPAREN
            val target = if (arcContext.numberPrefix.isEmpty()) result else result.withPrefixMatcher(arcContext.numberPrefix)
            for (node in children) {
                val text = if (nameOnly) node.name else "${node.name}(${node.number})"
                target.addElement(
                    LookupElementBuilder.create(text)
                        .withLookupString(node.name)
                        .withLookupString(node.number.toString())
                        .withTypeText(node.description, true),
                )
            }
        }
    }

    /**
     * Offers the parts of a tag (X.680 (07/2002) clause 30.1): the classes `APPLICATION`, `PRIVATE` and `UNIVERSAL`
     * directly behind its `[`, the modes `IMPLICIT` and `EXPLICIT` directly behind its `]`. Works on tokens, so it also
     * serves a tag that is not finished yet.
     */
    object TagProvider : CompletionProvider<CompletionParameters>() {
        private val CLASSES: List<Pair<String, String>> = listOf(
            "APPLICATION" to "completion.tag-class.application",
            "PRIVATE" to "completion.tag-class.private",
            "UNIVERSAL" to "completion.tag-class.universal",
        )

        private val MODES: List<Pair<String, String>> = listOf(
            "IMPLICIT" to "completion.tag-default.implicit",
            "EXPLICIT" to "completion.tag-default.explicit",
        )

        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val keywords = when (AsnPrecedingTokens.of(position).typeAt(1)) {
                AsnTypes.LBRACKET -> CLASSES
                AsnTypes.RBRACKET -> MODES
                else -> return
            }
            for ((keyword, messageKey) in keywords) {
                result.addElement(
                    LookupElementBuilder.create(keyword)
                        .bold()
                        .withTypeText(AsnBundle.message(messageKey), true),
                )
            }
        }
    }

    /**
     * Offers every builtin type ([AsnBuiltinType]) and the name of every type assignment of the module at the position
     * where a type notation starts or continues: directly behind the name of a value assignment (`myOid <caret>`) or
     * behind `::=` of a type assignment (`Name ::= <caret>`), while a multi-word type is still being typed
     * (`myOid OBJECT <caret>`), where the element type of a collection is due (`SEQUENCE OF <caret>`) or behind a tag
     * (`myId [0] IMPLICIT <caret>`).
     */
    object BuiltinTypeProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            if (!isTypePosition(position)) return
            for (type in AsnBuiltinType.entries) {
                result.addElement(
                    LookupElementBuilder.create(type.phrase)
                        .bold()
                        .withTypeText(AsnBundle.message("completion.type.builtin"), true),
                )
            }
            addTypeAssignments(position, result)
            addClassAssignments(position, result)
        }

        /**
         * Offers the name of every type assignment of the module [position] is in, except the one that is written at
         * [position] itself: it would be its own type.
         */
        fun addTypeAssignments(position: PsiElement, result: CompletionResultSet) {
            val moduleBody = AsnDefinedValueSupport.ownerModuleBody(position) ?: return
            for (typeAssignment in AsnTypeAssignmentSupport.typeAssignmentsOf(moduleBody)) {
                if (PsiTreeUtil.isAncestor(typeAssignment, position, false)) continue
                val name = AsnTypeAssignmentSupport.nameOf(typeAssignment) ?: continue
                result.addElement(
                    LookupElementBuilder.create(name)
                        .withIcon(AsnIcons.TYPE)
                        .withTypeText(AsnBundle.message("completion.type.assignment"), true),
                )
            }
        }

        /**
         * Offers the name of every class assignment of the module [position] is in: written behind it with a "."
         * and one of its fields, the class forms an ObjectClassFieldType (X.681 clause 14).
         */
        fun addClassAssignments(position: PsiElement, result: CompletionResultSet) {
            val moduleBody = AsnDefinedValueSupport.ownerModuleBody(position) ?: return
            for (classAssignment in moduleBody.children.filter { it.node?.elementType == AsnTypes.CLASS_ASSIGNMENT }) {
                val name = AsnTypeAssignmentSupport.nameOf(classAssignment) ?: continue
                result.addElement(
                    LookupElementBuilder.create(name)
                        .withIcon(AsnIcons.CLASS)
                        .withTypeText(AsnBundle.message("completion.keyword.class"), true),
                )
            }
        }

        /**
         * Whether [position] lies at the start or in the middle of a type notation: the previous significant leaf
         * is the name of a value assignment or of a component, `::=` of a type assignment, or an already typed word of its type notation.
         * As long as no type has been typed, the name is still a loose token directly under the module body, otherwise
         * name and type are wrapped in `VALUE_ASSIGNMENT`/`TYPE_ASSIGNMENT`/`TYPE_NOTATION`, so both shapes are
         * accepted. A word that names a type assignment is a `DEFINED_TYPE` of its own.
         */
        fun isTypePosition(position: PsiElement): Boolean {
            if (AsnExpectedTypeScanner.typeOfValueAt(AsnPrecedingTokens.of(position)) != null) return false
            val previous = previousSignificantLeaf(position) ?: return false
            val type = previous.node?.elementType
            val parentType = previous.parent?.node?.elementType
            // Behind a complete tag, with or without its mode, the tagged type is due.
            if (parentType == AsnTypes.TAG) return type in TAG_ENDS
            if (parentType != AsnTypes.VALUE_ASSIGNMENT && parentType != AsnTypes.TYPE_ASSIGNMENT &&
                parentType != AsnTypes.TYPE_NOTATION && parentType != AsnTypes.NAMED_TYPE &&
                parentType != AsnTypes.MODULE_BODY && parentType != AsnTypes.DEFINED_TYPE &&
                parentType != AsnTypes.COMPONENT_TYPE && parentType != AsnTypes.CLASS_FIELD
            ) {
                return false
            }
            return when (type) {
                AsnTypes.IDENTIFIER, AsnTypes.OF_KEYWORD -> true
                // Behind the `::=` of a type assignment its type is due, behind the one of a value assignment its value.
                AsnTypes.ASSIGN -> parentType == AsnTypes.TYPE_ASSIGNMENT
                AsnTypes.UPPER_REFERENCE -> {
                    // Inside a class field only the unfinished word of a multi word type (`OCTET <caret>`) continues it.
                    if (generateSequence(previous) { it.parent }.any { it.node?.elementType == AsnTypes.CLASS_FIELD }) {
                        return continuesMultiWordType(previous)
                    }
                    // A loose UPPER_REFERENCE only continues a type if it directly follows the value's name, the `::=`
                    // of a type assignment or another word of the type, not if it is unrelated junk.
                    val beforeType = previousSignificantLeaf(previous)?.node?.elementType
                    beforeType == AsnTypes.IDENTIFIER || beforeType == AsnTypes.UPPER_REFERENCE ||
                            beforeType == AsnTypes.OF_KEYWORD || beforeType == AsnTypes.ASSIGN
                }

                else -> false
            }
        }

        /**
         * Whether the words of a type that end at [last] are the beginning of a builtin type of several words
         * (`OCTET`, `BIT`, `OBJECT`, ...): a type that is complete (`INTEGER`) is followed by `UNIQUE`, `OPTIONAL` or
         * `DEFAULT`, not by another type.
         */
        private fun continuesMultiWordType(last: PsiElement): Boolean {
            val words = ArrayDeque<String>()
            var leaf: PsiElement? = last
            while (leaf != null && leaf.node?.elementType == AsnTypes.UPPER_REFERENCE) {
                words.addFirst(leaf.text)
                leaf = previousSignificantLeaf(leaf)
            }
            if (leaf?.node?.elementType != AsnTypes.IDENTIFIER) return false
            val written = words.joinToString(" ") + " "
            return AsnBuiltinType.entries.any { it.phrase.startsWith(written) }
        }

        private val TAG_ENDS = setOf(AsnTypes.RBRACKET, AsnTypes.IMPLICIT, AsnTypes.EXPLICIT)
    }

    /**
     * Offers the fields of a class behind the "." of an ObjectClassFieldType (X.681 clause 14, e.g.
     * `OPERATION.<caret>`): every field as `&name`/`&Name`, inserting the ampersand if it is typed without one.
     * Calls [CompletionResultSet.stopHere], so no other provider adds names that do not fit there.
     */
    object ObjectClassFieldProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val fieldType = fieldTypeAround(position) ?: return
            val classAssignment = AsnObjectClassFieldSupport.classOf(fieldType) ?: return
            for (field in AsnClassSupport.fieldsOf(classAssignment)) {
                val name = AsnClassSupport.nameOf(field) ?: continue
                val isType = AsnClassSupport.kindOf(field) == AsnClassSupport.FieldKind.TYPE
                result.addElement(
                    LookupElementBuilder.create(name)
                        .withPresentableText("&" + name)
                        .withIcon(if (isType) AsnIcons.TYPE_FIELD else AsnIcons.COMPONENT)
                        .withTypeText(
                            AsnBundle.message(if (isType) "completion.class-field.type" else "completion.class-field.value"),
                            true,
                        )
                        .withInsertHandler(ClassProvider.AmpersandInsertHandler),
                )
            }
            result.stopHere()
        }

        /**
         * The `objectClassFieldType` [position] is written inside the `objectClassFieldRef` of, or `null` if it is
         * not written there, with or without the field already typed.
         */
        private fun fieldTypeAround(position: PsiElement): PsiElement? {
            val ref = position.parent?.takeIf { it.node?.elementType == AsnTypes.OBJECT_CLASS_FIELD_REF }
                ?: previousSignificantLeaf(position)?.parent
                    ?.takeIf { it.node?.elementType == AsnTypes.OBJECT_CLASS_FIELD_REF }
                ?: return null
            return ref.parent?.takeIf { it.node?.elementType == AsnTypes.OBJECT_CLASS_FIELD_TYPE }
        }
    }

    /**
     * Offers the parts of a table constraint (X.682 clauses 10 to 12, e.g. `({Operations}{@operationCode})`): the
     * objects and sets of the module that belong to the class of the constrained field inside its first `{ }`, and
     * the sibling components of the surrounding structure behind `@`. Calls [CompletionResultSet.stopHere] in both
     * places, so no other provider adds names that do not fit there.
     */
    object TableConstraintProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val atRef = position.parent?.takeIf { it.node?.elementType == AsnTypes.AT_COMPONENT_REF }
            if (atRef != null) {
                addComponents(atRef, result)
                result.stopHere()
                return
            }
            val elementRef = position.parent?.takeIf {
                it.node?.elementType == AsnTypes.OBJECT_SET_ELEMENT_REF &&
                    it.parent?.node?.elementType == AsnTypes.TABLE_CONSTRAINT
            } ?: return
            addElements(elementRef, position, result)
            result.stopHere()
        }

        /**
         * Offers the sibling components of the structured type the table constraint behind [atRef] restricts.
         */
        private fun addComponents(atRef: PsiElement, result: CompletionResultSet) {
            val list = AsnObjectClassFieldSupport.siblingListOf(atRef) ?: return
            for (component in AsnComponentTypeSupport.componentTypesOf(list)) {
                val name = AsnComponentTypeSupport.nameOf(component) ?: continue
                result.addElement(LookupElementBuilder.create(name).withIcon(AsnIcons.COMPONENT))
            }
        }

        /**
         * Offers the objects and the sets of the module that belong to the class of the field [elementRef]'s table
         * constraint restricts (all of them if that class is unknown).
         */
        private fun addElements(elementRef: PsiElement, position: PsiElement, result: CompletionResultSet) {
            val tableConstraint = elementRef.parent ?: return
            val typeNotation = tableConstraint.parent?.parent
                ?.takeIf { it.node?.elementType == AsnTypes.TYPE_NOTATION } ?: return
            val fieldType = typeNotation.node?.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_TYPE)?.psi ?: return
            val classAssignment = AsnObjectClassFieldSupport.classOf(fieldType)
            val moduleBody = AsnDefinedValueSupport.ownerModuleBody(position) ?: return
            for (target in AsnObjectSupport.objectAssignmentsOf(moduleBody) + AsnObjectSetSupport.objectSetAssignmentsOf(moduleBody)) {
                if (classAssignment != null && AsnObjectSetSupport.classOfTarget(target) != classAssignment) continue
                val isSet = target.node?.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT
                val name = (if (isSet) AsnObjectSetSupport.nameOf(target) else AsnObjectSupport.nameOf(target)) ?: continue
                result.addElement(
                    LookupElementBuilder.create(name).withIcon(if (isSet) AsnIcons.OBJECT_SET else AsnIcons.OBJECT),
                )
            }
        }
    }

    /**
     * Offers the names of every `INTEGER` value assignment declared in the module at a `definedValue` position
     * (X.680 clause 13.9, e.g. the "x" in `urgent(<caret>)` or `arc(<caret>)`): directly behind the opening `(`
     * of a named bit's bit position or an object identifier's name-and-number form.
     *
     * Calls [CompletionResultSet.stopHere] once a match is found: `definedValue`'s own `getVariants()` would
     * otherwise offer the same names a second time once the caret sits far enough inside an already typed name
     * for the real parser to build a well formed `definedValue` around it.
     */
    object DefinedValueProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            if (previousSignificantLeaf(position)?.node?.elementType != AsnTypes.LPAREN) return
            // The "(" of a constraint is served by ValueProvider, whose values need not be integers.
            if (AsnExpectedTypeScanner.constraintContextAt(AsnPrecedingTokens.of(position)) != null) return
            val moduleBody = AsnDefinedValueSupport.ownerModuleBody(position) ?: return
            for (valueAssignment in AsnDefinedValueSupport.valueAssignmentsOf(moduleBody)) {
                if (!AsnDefinedValueSupport.isInteger(valueAssignment)) continue
                val name = AsnDefinedValueSupport.nameOf(valueAssignment) ?: continue
                result.addElement(LookupElementBuilder.create(name))
            }
            result.stopHere()
        }
    }

    /**
     * Offers the keywords of constraints (X.680 clauses 49 to 51, X.682): at the start of a constraint element those
     * that fit the constrained type, behind an element the set operators, behind `..` the open end `MAX`, behind
     * `SEQUENCE`/`SET` the `SIZE` of the collection and inside `WITH COMPONENTS` the component names and presence
     * constraints. Works on tokens, so it also serves an unfinished constraint.
     */
    object ConstraintProvider : CompletionProvider<CompletionParameters>() {
        private val ELEMENT_KEYWORDS: List<Pair<String, AsnConstraintKind>> = listOf(
            "SIZE" to AsnConstraintKind.SIZE,
            "FROM" to AsnConstraintKind.PERMITTED_ALPHABET,
            "PATTERN" to AsnConstraintKind.PATTERN,
            "WITH COMPONENT" to AsnConstraintKind.SINGLE_INNER,
            "WITH COMPONENTS" to AsnConstraintKind.MULTIPLE_INNER,
            "SETTINGS" to AsnConstraintKind.SETTINGS,
            "INCLUDES" to AsnConstraintKind.CONTAINED_SUBTYPE,
            "MIN" to AsnConstraintKind.VALUE_RANGE,
        )

        // These may only be the whole constraint, not one element of a set.
        private val WHOLE_CONSTRAINT_KEYWORDS: List<Pair<String, AsnConstraintKind>> = listOf(
            "CONTAINING" to AsnConstraintKind.CONTENTS,
            "ENCODED BY" to AsnConstraintKind.CONTENTS,
            "CONSTRAINED BY" to AsnConstraintKind.USER_DEFINED,
        )

        private val SET_OPERATORS = listOf("UNION", "INTERSECTION", "EXCEPT")

        private val ELEMENT_STARTS = setOf(
            AsnTypes.LPAREN, AsnTypes.PIPE, AsnTypes.CARET, AsnTypes.UNION_KEYWORD, AsnTypes.INTERSECTION_KEYWORD,
            AsnTypes.EXCEPT_KEYWORD, AsnTypes.COMMA,
        )

        private val ELEMENT_ENDS = setOf(
            AsnTypes.NUMBER, AsnTypes.REAL_NUMBER, AsnTypes.STRING_END, AsnTypes.BINARY_END, AsnTypes.TRUE,
            AsnTypes.FALSE, AsnTypes.NULL_KEYWORD, AsnTypes.MAX_KEYWORD, AsnTypes.RPAREN, AsnTypes.RBRACE,
            AsnTypes.IDENTIFIER, AsnTypes.UPPER_REFERENCE, AsnTypes.PLUS_INFINITY, AsnTypes.MINUS_INFINITY,
        )

        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val type = position.node?.elementType
            if (type == AsnTypes.STRING_TEXT || type == AsnTypes.BINARY_TEXT) return
            val tokens = AsnPrecedingTokens.of(position)
            val used = usedComponents(tokens, parameters)
            for (keyword in keywordsAt(tokens)) {
                result.addElement(
                    UsedItems.of(
                        LookupElementBuilder.create(keyword)
                            .bold()
                            .withTypeText(AsnBundle.message("completion.keyword.constraint"), true),
                        keyword in used,
                    ),
                )
            }
            // The type of a contained subtype or of the contents may be a type assignment as well.
            if (tokens.typeAt(1) == AsnTypes.INCLUDES_KEYWORD || tokens.typeAt(1) == AsnTypes.CONTAINING_KEYWORD) {
                BuiltinTypeProvider.addTypeAssignments(position, result)
            }
        }

        /**
         * The component names that are written in the `WITH COMPONENTS { ... }` around the position already, in front of
         * it and behind it, empty anywhere else.
         */
        private fun usedComponents(tokens: AsnPrecedingTokens, parameters: CompletionParameters): Set<String> {
            if (tokens.typeAt(1) != AsnTypes.LBRACE && tokens.typeAt(1) != AsnTypes.COMMA) return emptySet()
            val opener = AsnExpectedTypeScanner.enclosingOpener(tokens, 0) ?: return emptySet()
            if (tokens.typeAt(opener) != AsnTypes.LBRACE || tokens.typeAt(opener + 1) != AsnTypes.COMPONENTS_KEYWORD) {
                return emptySet()
            }
            return UsedItems.namesAround(tokens, opener, parameters)
        }

        private fun keywordsAt(tokens: AsnPrecedingTokens): List<String> {
            val previous = tokens.typeAt(1) ?: return emptyList()
            when (previous) {
                AsnTypes.WITH_KEYWORD -> return listOf("COMPONENT", "COMPONENTS")
                AsnTypes.ENCODED_KEYWORD, AsnTypes.CONSTRAINED_KEYWORD -> return listOf("BY")
                AsnTypes.ALL_KEYWORD -> return listOf("EXCEPT")
                AsnTypes.INCLUDES_KEYWORD, AsnTypes.CONTAINING_KEYWORD -> return AsnBuiltinType.entries.map { it.phrase }
                AsnTypes.UPPER_REFERENCE -> if (tokens[1]?.text == "SEQUENCE" || tokens[1]?.text == "SET") {
                    return listOf("SIZE")
                }
            }
            val constraint = AsnExpectedTypeScanner.constraintContextAt(tokens) ?: return emptyList()
            val opener = AsnExpectedTypeScanner.enclosingOpener(tokens, 0) ?: return emptyList()
            if (tokens.typeAt(opener) == AsnTypes.LBRACE) {
                if (tokens.typeAt(opener + 1) != AsnTypes.COMPONENTS_KEYWORD) return emptyList()
                return when (previous) {
                    AsnTypes.LBRACE, AsnTypes.COMMA -> constraint.type?.declaredNames.orEmpty()
                    AsnTypes.IDENTIFIER, AsnTypes.RPAREN -> listOf("PRESENT", "ABSENT", "OPTIONAL")
                    else -> emptyList()
                }
            }
            if (previous == AsnTypes.RANGE || previous == AsnTypes.LESS && tokens.typeAt(2) == AsnTypes.RANGE) {
                return listOf("MAX")
            }
            if (previous in ELEMENT_STARTS) {
                val type = constraint.type?.builtinType
                val candidates = ELEMENT_KEYWORDS +
                        if (previous == AsnTypes.LPAREN) WHOLE_CONSTRAINT_KEYWORDS else emptyList()
                val fitting = candidates
                    .filter { (_, kind) -> type == null || kind.appliesTo(type, constraint.alphabet) }
                    .map { it.first }
                return if (previous == AsnTypes.LPAREN) fitting + "ALL EXCEPT" else fitting
            }
            return if (previous in ELEMENT_ENDS) SET_OPERATORS else emptyList()
        }
    }

    /**
     * Offers `OPTIONAL` and `DEFAULT` directly behind the complete type notation of a `SEQUENCE`/`SET` component
     * (`age INTEGER <caret>`, ITU-T X.680 clause 25.1). Not offered for a `CHOICE` component, which clause 29.1
     * forbids entirely (reported as an error by the annotator if written anyway).
     */
    object ComponentOptionalityProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            if (!isComponentOptionalityPosition(position)) return
            for ((keyword, messageKey) in listOf(
                "OPTIONAL" to "completion.keyword.optional",
                "DEFAULT" to "completion.keyword.default",
            )) {
                result.addElement(
                    LookupElementBuilder.create(keyword)
                        .bold()
                        .withTypeText(AsnBundle.message(messageKey), true),
                )
            }
        }

        /**
         * Whether [position] directly follows the complete type notation of a component: the previous significant
         * leaf ends a type notation - either the last word of its `typeNotationPhrase`, or the closing brace of its
         * named bit list / enumeration item list / component type list - whose parent is a `componentType` whose
         * owning component list does not belong to a `CHOICE`.
         */
        fun isComponentOptionalityPosition(position: PsiElement): Boolean {
            // Behind a constraint the tree around the caret is broken, the tokens still tell.
            if (AsnExpectedTypeScanner.isBehindConstrainedComponent(AsnPrecedingTokens.of(position))) return true
            val previous = previousSignificantLeaf(position) ?: return false
            var typeNotation = when (previous.node?.elementType) {
                // The name of a type assignment is a `definedType` inside of the type notation.
                AsnTypes.UPPER_REFERENCE, AsnTypes.NULL_KEYWORD ->
                    previous.parent?.let { if (it.node?.elementType == AsnTypes.DEFINED_TYPE) it.parent else it }

                AsnTypes.RBRACE -> previous.parent?.parent
                else -> null
            } ?: return false
            if (typeNotation.node?.elementType != AsnTypes.TYPE_NOTATION) return false
            // The element type of a SEQUENCE OF/SET OF ends the component's type just as well.
            while (true) {
                val outer = typeNotation.parent ?: return false
                val outerType = outer.node?.elementType
                if (outerType != AsnTypes.TYPE_NOTATION && outerType != AsnTypes.NAMED_TYPE) break
                typeNotation = outer
            }
            val componentType = typeNotation.parent ?: return false
            if (componentType.node?.elementType != AsnTypes.COMPONENT_TYPE) return false
            val componentTypeList = componentType.parent ?: return false
            return !AsnComponentTypeSupport.isOwnerChoice(componentTypeList)
        }
    }

    /**
     * Offers what may be written at a value position, wherever it is: behind `::=` and `DEFAULT`, behind a component
     * name or `alternative:` inside another value, and for a new entry inside braces, including the elements of a
     * `SEQUENCE OF`/`SET OF`. The expected type comes from
     * [AsnExpectedTypeScanner], which works on tokens and therefore also on the broken tree around the caret.
     *
     * * New entry in braces: the component names of a `SEQUENCE`/`SET`, the named bits of a `BIT STRING`, the element
     *   name of a `SEQUENCE OF`/`SET OF` with a named element, otherwise the values of its element type.
     * * Value: enumeration items, `CHOICE` alternatives, `TRUE`/`FALSE`/`NULL` and the names of the value
     *   assignments of the module whose type fits. A type that is the name of a type assignment counts as the type
     *   at the end of its chain of type assignments.
     *
     * Calls [CompletionResultSet.stopHere] once something is offered, so the `getVariants()` of a reference built
     * around an already typed prefix does not offer the same names a second time.
     */
    object ValueProvider : CompletionProvider<CompletionParameters>() {
        private val COMPARED_BY_NAMES = setOf(
            AsnBuiltinType.ENUMERATED, AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET, AsnBuiltinType.CHOICE,
        )

        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val tokens = AsnPrecedingTokens.of(position)
            val elements = when (tokens.typeAt(1)) {
                AsnTypes.LBRACE -> entriesOf(AsnExpectedTypeScanner.typeOfValueAt(tokens, 1), position, UsedItems.namesAround(tokens, 1, parameters))
                AsnTypes.COMMA -> {
                    val opener = AsnExpectedTypeScanner.enclosingOpener(tokens, 1)
                    if (opener != null && tokens.typeAt(opener) == AsnTypes.LBRACE) {
                        entriesOf(AsnExpectedTypeScanner.typeOfValueAt(tokens, opener), position, UsedItems.namesAround(tokens, opener, parameters))
                    } else {
                        AsnExpectedTypeScanner.typeOfValueAt(tokens)?.let { valuesOf(it, position) }.orEmpty()
                    }
                }

                else -> AsnExpectedTypeScanner.typeOfValueAt(tokens)?.let { valuesOf(it, position) }.orEmpty()
            }
            if (elements.isEmpty()) return
            result.addAllElements(elements)
            result.stopHere()
        }

        /**
         * The entries of a new element in braces. The components of a `SEQUENCE`/`SET` and the named bits of a
         * `BIT STRING` that are in [used] stay in the list, marked ([UsedItems]); the elements of a `SEQUENCE OF`/`SET OF`
         * may repeat, so none of them is marked.
         */
        private fun entriesOf(type: AsnExpectedType?, position: PsiElement, used: Set<String>): List<LookupElement> {
            if (type?.builtinType?.isCollection == true) {
                type.elementName?.let { return listOf(LookupElementBuilder.create(it)) }
                return type.elementType?.let { valuesOf(it, position) }.orEmpty()
            }
            return when (type?.builtinType) {
                AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET, AsnBuiltinType.BIT_STRING ->
                    type.declaredNames.distinct().map { UsedItems.of(LookupElementBuilder.create(it), it in used) }

                else -> emptyList()
            }
        }

        private fun valuesOf(type: AsnExpectedType, position: PsiElement): List<LookupElementBuilder> {
            val literals = when (type.builtinType) {
                AsnBuiltinType.BOOLEAN -> listOf("TRUE", "FALSE")
                AsnBuiltinType.NULL -> listOf("NULL")
                AsnBuiltinType.REAL -> listOf("PLUS-INFINITY", "MINUS-INFINITY", "NOT-A-NUMBER")
                else -> emptyList()
            }.map {
                LookupElementBuilder.create(it)
                    .bold()
                    .withTypeText(AsnBundle.message("completion.value.literal"), true)
            }
            val declared = when (type.builtinType) {
                AsnBuiltinType.ENUMERATED, AsnBuiltinType.CHOICE -> type.declaredNames
                else -> emptyList()
            }
            val names = (declared + valueReferences(type, position)).distinct()
            return literals + names.map { LookupElementBuilder.create(it) }
        }

        /**
         * The names of the value assignments of the module that may be used where [type] is expected ([fits]). The
         * assignment being written at [position] is not offered.
         */
        private fun valueReferences(type: AsnExpectedType, position: PsiElement): List<String> {
            if (type.builtinType == null) return emptyList()
            val moduleBody = AsnDefinedValueSupport.ownerModuleBody(position) ?: return emptyList()
            return AsnDefinedValueSupport.valueAssignmentsOf(moduleBody)
                .filterNot { PsiTreeUtil.isAncestor(it, position, false) }
                .filter { valueAssignment ->
                    val typeNotation = valueAssignment.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
                    typeNotation != null && fits(type, typeNotation)
                }
                .mapNotNull { AsnDefinedValueSupport.nameOf(it) }
        }

        /**
         * Whether a value declared as [typeNotation] may be used where [expected] is required. For enumerations and
         * structured types the declared names have to be the same as well, for collections the element types fit.
         */
        private fun fits(expected: AsnExpectedType, typeNotation: PsiElement): Boolean {
            val builtinType = expected.builtinType ?: return false
            val actual = AsnTypeResolver.builtinTypeOf(typeNotation) ?: return false
            if (!builtinType.isAssignableFrom(actual)) return false
            if (builtinType.isCollection) {
                val expectedElement = expected.elementType ?: return false
                val actualElement = AsnCollectionTypeSupport.elementTypeNotationOf(typeNotation) ?: return false
                return fits(expectedElement, actualElement)
            }
            return builtinType !in COMPARED_BY_NAMES || declaredNamesOf(typeNotation) == expected.declaredNames
        }

        private fun declaredNamesOf(typeNotation: PsiElement): List<String> =
            AsnTypeResolver.effective(typeNotation).children
                .firstOrNull { it.node?.elementType != AsnTypes.CONSTRAINT && it.node?.elementType != AsnTypes.TAG }
                ?.children
                ?.mapNotNull { it.node?.findChildByType(AsnTypes.IDENTIFIER)?.text }
                .orEmpty()
    }

    /**
     * Offers the parts of an information object class assignment (X.681 clauses 9 and 10, e.g.
     * `OPERATION ::= CLASS { &code INTEGER UNIQUE, &Argument OPTIONAL } WITH SYNTAX { CODE &code }`): `CLASS` behind the
     * `::=` of a type assignment, `UNIQUE`, `OPTIONAL` and `DEFAULT` behind the type of a value field (behind a type
     * field only `OPTIONAL` and `DEFAULT`, it has no type), `WITH SYNTAX` behind the field list, and inside the `WITH
     * SYNTAX` list the fields of the class, those the list uses already in red letters behind the others ([UsedItems]).
     * The types of a value field are offered by the [BuiltinTypeProvider]. A field is always inserted with its
     * ampersand, also if it is typed without one.
     *
     * Calls [CompletionResultSet.stopHere] inside the `WITH SYNTAX` list, so the fields are not offered a second time.
     */
    object ClassProvider : CompletionProvider<CompletionParameters>() {
        private val TYPE_ENDS = setOf(AsnTypes.UPPER_REFERENCE, AsnTypes.NULL_KEYWORD, AsnTypes.RPAREN, AsnTypes.RBRACE)

        private val OPTIONALITY = listOf(
            "OPTIONAL" to "completion.keyword.optional",
            "DEFAULT" to "completion.keyword.default",
        )

        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            if (addSyntaxFields(parameters, position, result)) {
                result.stopHere()
                return
            }
            for ((keyword, messageKey) in keywordsAt(position)) {
                result.addElement(
                    LookupElementBuilder.create(keyword)
                        .bold()
                        .withTypeText(AsnBundle.message(messageKey), true),
                )
            }
        }

        /**
         * The keywords that may be written at [position]: `CLASS`, `WITH SYNTAX` and `SYNTAX` or the keywords behind
         * the type of a field.
         */
        fun keywordsAt(position: PsiElement): List<Pair<String, String>> {
            val previous = previousSignificantLeaf(position) ?: return emptyList()
            val previousType = previous.node?.elementType
            val parentType = previous.parent?.node?.elementType
            return when {
                previousType == AsnTypes.ASSIGN && parentType == AsnTypes.TYPE_ASSIGNMENT ->
                    listOf("CLASS" to "completion.keyword.class")

                previousType == AsnTypes.RBRACE && parentType == AsnTypes.CLASS_FIELD_LIST -> {
                    val classAssignment = previous.parent?.parent
                    val written = classAssignment?.node?.findChildByType(AsnTypes.WITH_SYNTAX_CLAUSE) != null ||
                            nextSignificantLeaf(position)?.node?.elementType == AsnTypes.WITH_KEYWORD
                    if (classAssignment == null || written) emptyList() else listOf("WITH SYNTAX" to "completion.keyword.with-syntax")
                }

                previousType == AsnTypes.WITH_KEYWORD && parentType == AsnTypes.WITH_SYNTAX_CLAUSE ->
                    listOf("SYNTAX" to "completion.keyword.syntax")

                else -> fieldKeywordsAt(previous, position)
            }
        }

        /**
         * The keywords that may follow [previous], the last token in front of the position, inside a field: `UNIQUE`,
         * `OPTIONAL` and `DEFAULT` behind the type of a value field, `OPTIONAL` and `DEFAULT` behind a type field and
         * behind `UNIQUE`. Nothing is offered where the field has them already.
         */
        private fun fieldKeywordsAt(previous: PsiElement, position: PsiElement): List<Pair<String, String>> {
            val field = generateSequence(previous) { it.parent }
                .firstOrNull { it.node?.elementType == AsnTypes.CLASS_FIELD } ?: return emptyList()
            // Only what stands in front of the position counts: a keyword behind it (the caret is put in front of an
            // existing `OPTIONAL`) does not hinder the keywords that may be written here.
            val optionality = AsnClassSupport.optionalityOf(field)
            if (optionality != null && endsBefore(optionality, position)) return emptyList()
            val previousType = previous.node?.elementType
            if (previousType == AsnTypes.UNIQUE_KEYWORD) return OPTIONALITY
            val kind = AsnClassSupport.kindOf(field)
            if (kind == AsnClassSupport.FieldKind.TYPE) {
                return if (previous.parent == field && previousType == AsnTypes.UPPER_REFERENCE) OPTIONALITY else emptyList()
            }
            if (kind != AsnClassSupport.FieldKind.VALUE || previousType !in TYPE_ENDS) return emptyList()
            val typeNotation = AsnClassSupport.typeNotationOf(field) ?: return emptyList()
            if (!PsiTreeUtil.isAncestor(typeNotation, previous, false)) return emptyList()
            val written = AsnClassSupport.uniqueOf(field)
            val unique = if (written == null || !endsBefore(written, position)) listOf("UNIQUE" to "completion.keyword.unique") else emptyList()
            return unique + OPTIONALITY
        }

        private fun endsBefore(element: PsiElement, position: PsiElement): Boolean =
            element.textRange.endOffset <= position.textRange.startOffset

        /**
         * Offers the fields of the class, those the `WITH SYNTAX` list references already marked as used, if [position]
         * is written inside it. Returns whether it is.
         *
         * The fields that are used are read from the original file, not from the copy of the completion: its dummy
         * identifier ends with a blank, so a word that stands behind the caret (`&<caret>code`) would become a reference of
         * its own and hide the very field that is completed. A reference that touches the caret never counts as used.
         */
        private fun addSyntaxFields(parameters: CompletionParameters, position: PsiElement, result: CompletionResultSet): Boolean {
            val copyList = syntaxListAround(position) ?: return false
            val offset = parameters.offset
            val original = parameters.originalFile
            val originalList = listOf(offset - 1, offset).filter { it >= 0 }
                .firstNotNullOfOrNull { original.findElementAt(it)?.let(::syntaxListAround) }
            val list = originalList ?: copyList
            val classAssignment = AsnClassSupport.ownerClassOf(list) ?: AsnClassSupport.ownerClassOf(copyList) ?: return true
            val caretWord = UsedItems.wordAt(parameters)
            val used = PsiTreeUtil.findChildrenOfType(list, AsnSyntaxFieldRef::class.java)
                .filterNot {
                    if (originalList != null) it.textRange.startOffset <= offset && offset <= it.textRange.endOffset
                    else PsiTreeUtil.isAncestor(it, position, false)
                }
                .mapNotNull { AsnClassSupport.nameOfRef(it) }
                .toSet()
            for (field in AsnClassSupport.fieldsOf(classAssignment)) {
                val name = AsnClassSupport.nameOf(field) ?: continue
                val isType = AsnClassSupport.kindOf(field) == AsnClassSupport.FieldKind.TYPE
                result.addElement(
                    UsedItems.of(
                        LookupElementBuilder.create(name)
                            .withPresentableText("&" + name)
                            .withIcon(if (isType) AsnIcons.TYPE_FIELD else AsnIcons.COMPONENT)
                            .withTypeText(
                                AsnBundle.message(if (isType) "completion.class-field.type" else "completion.class-field.value"),
                                true,
                            )
                            .withInsertHandler(AmpersandInsertHandler),
                        name in used || name == caretWord,
                    ),
                )
            }
            return true
        }

        private fun syntaxListAround(element: PsiElement): PsiElement? =
            generateSequence(element) { it.parent }.firstOrNull { it.node?.elementType == AsnTypes.SYNTAX_LIST }

        /**
         * Writes the ampersand in front of an inserted field name that is written without one. Also used by
         * [ObjectClassFieldProvider] for the field of an ObjectClassFieldType.
         */
        object AmpersandInsertHandler : InsertHandler<LookupElement> {
            override fun handleInsert(context: InsertionContext, item: LookupElement) {
                val start = context.startOffset
                if (start > 0 && context.document.charsSequence[start - 1] == '&') return
                context.document.insertString(start, "&")
            }
        }
    }

    /**
     * Offers the parts of an information object set assignment (X.681 clause 12, e.g.
     * `Doors OPERATION ::= { openDoor | closeDoor, ... }`) inside its body, behind the name and the class the classes of
     * the module are offered by the [ObjectProvider]:
     *
     * * where an element starts (behind `{`, `(`, an operator or a comma) the objects and the sets of the module that
     *   belong to the class of the set, the set itself excluded, and `ALL EXCEPT` where an element set starts;
     * * behind an element the operators `|`, `UNION`, `^`, `INTERSECTION` and `EXCEPT` and, as long as the body has none
     *   yet, `, ...`; at the start of the body and behind a comma the extension marker `...`.
     *
     * An element that is written already stays in the list: it may be repeated in another union. Calls
     * [CompletionResultSet.stopHere] inside the body, so no other provider adds names that do not fit there.
     */
    object ObjectSetProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val body = PsiTreeUtil.getParentOfType(position, AsnObjectSetBody::class.java) ?: return
            if (PsiTreeUtil.getParentOfType(position, AsnObjectBody::class.java, true, AsnObjectSetBody::class.java) != null) return
            val set = body.parent?.takeIf { it.node?.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT } ?: return
            val previous = previousSignificantLeaf(position)
            val previousType = previous?.node?.elementType
            val owner = previous?.parent?.node?.elementType
            val afterOperand = owner == AsnTypes.OBJECT_SET_ELEMENT_REF ||
                (previousType == AsnTypes.RPAREN && owner == AsnTypes.OBJECT_SET_GROUP) ||
                (previousType == AsnTypes.RBRACE && owner == AsnTypes.OBJECT_BODY)
            val top = PsiTreeUtil.getParentOfType(position, AsnObjectSetGroup::class.java, true, AsnObjectSetBody::class.java) == null
            val hasExtension = AsnObjectSetSupport.itemsOf(body).any { it.node?.elementType == AsnTypes.OBJECT_SET_EXTENSION }
            if (afterOperand) {
                for (operator in OPERATORS) result.addElement(keyword(operator))
                if (top && !hasExtension) result.addElement(keyword(", ..."))
            } else {
                addElements(set, position, result)
                val startsSection = previous == null || previousType == AsnTypes.LBRACE ||
                    previousType == AsnTypes.LPAREN || previousType == AsnTypes.COMMA
                if (startsSection) result.addElement(keyword("ALL EXCEPT"))
                if (startsSection && top && !hasExtension) result.addElement(keyword("..."))
            }
            result.stopHere()
        }

        /**
         * Offers the objects and the sets of the module that belong to the class of [set] (all of them if its class is
         * unknown), the set itself excluded.
         */
        private fun addElements(set: PsiElement, position: PsiElement, result: CompletionResultSet) {
            val moduleBody = AsnDefinedValueSupport.ownerModuleBody(position) ?: return
            val classAssignment = AsnObjectSetSupport.classOf(set)
            val className = classAssignment?.let { AsnTypeAssignmentSupport.nameOf(it) }.orEmpty()
            for (target in AsnObjectSupport.objectAssignmentsOf(moduleBody) + AsnObjectSetSupport.objectSetAssignmentsOf(moduleBody)) {
                if (target == set || (classAssignment != null && AsnObjectSetSupport.classOfTarget(target) != classAssignment)) continue
                val isSet = target.node?.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT
                val name = (if (isSet) AsnObjectSetSupport.nameOf(target) else AsnObjectSupport.nameOf(target)) ?: continue
                result.addElement(
                    LookupElementBuilder.create(name)
                        .withIcon(if (isSet) AsnIcons.OBJECT_SET else AsnIcons.OBJECT)
                        .withTypeText(className, true),
                )
            }
        }

        private fun keyword(text: String): LookupElement = LookupElementBuilder.create(text).bold()

        private val OPERATORS = listOf("|", "UNION", "^", "INTERSECTION", "EXCEPT")
    }

    /**
     * Offers the parts of an information object assignment (X.681 clause 11, e.g.
     * `read OPERATION ::= { CODE 1 ARGUMENT INTEGER }` or `read OPERATION ::= { &code 1, &Argument INTEGER }`): the
     * classes of the module behind the name of an object, and inside its body
     *
     * * behind `&` the fields of the class;
     * * where a new setting starts the fields as `&name` (raw notation) and the words of the `WITH SYNTAX` list that
     *   introduce a field. As long as the body is empty both are offered, after the first setting only the notation that
     *   is used; the mandatory fields come first, the fields that are set already stay in the list, in red letters
     *   behind the others ([UsedItems]);
     * * behind a field or a word the value of a value field (`TRUE`/`FALSE`, `NULL`, the items of an enumeration) or
     *   the types for a type field.
     *
     * A field typed without its ampersand is inserted with it. Calls [CompletionResultSet.stopHere] inside the body,
     * so no other provider adds names that do not fit there.
     */
    object ObjectProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            addClasses(position, result)
            if (addBodyItems(position, UsedItems.wordAt(parameters), result)) result.stopHere()
        }

        /**
         * Offers the classes of the module where a type may stand directly behind the name of an assignment: the
         * assignment is an object then (lowercase name) or an object set (uppercase name, which stands loose in the
         * module body as long as the class is missing).
         */
        private fun addClasses(position: PsiElement, result: CompletionResultSet) {
            if (!BuiltinTypeProvider.isTypePosition(position)) return
            val previous = previousSignificantLeaf(position) ?: return
            val parentType = previous.parent?.node?.elementType
            val previousType = previous.node?.elementType
            val isName = previousType == AsnTypes.IDENTIFIER || (previousType == AsnTypes.UPPER_REFERENCE && parentType == AsnTypes.MODULE_BODY)
            if (!isName || (parentType != AsnTypes.MODULE_BODY && parentType != AsnTypes.VALUE_ASSIGNMENT)) {
                return
            }
            val moduleBody = AsnDefinedValueSupport.ownerModuleBody(position) ?: return
            for (classAssignment in moduleBody.children.filter { it.node?.elementType == AsnTypes.CLASS_ASSIGNMENT }) {
                val name = AsnTypeAssignmentSupport.nameOf(classAssignment) ?: continue
                result.addElement(
                    LookupElementBuilder.create(name)
                        .withIcon(AsnIcons.CLASS)
                        .withTypeText(AsnBundle.message("completion.keyword.class"), true),
                )
            }
        }

        /**
         * Offers what fits at [position] if it is written in the body of an object; returns whether it is.
         */
        private fun addBodyItems(position: PsiElement, caretWord: String?, result: CompletionResultSet): Boolean {
            val body = PsiTreeUtil.getParentOfType(position, AsnObjectBody::class.java) ?: return false
            val objectAssignment = body.parent?.takeIf { it.node?.elementType == AsnTypes.OBJECT_ASSIGNMENT } ?: return false
            val classAssignment = AsnObjectSupport.classOf(objectAssignment) ?: return true
            val layout = AsnObjectSupport.layoutOf(objectAssignment)
            val used = layout.entries.mapNotNull { it.field }.toSet()
            val previous = previousSignificantLeaf(position)
            if (position.parent?.node?.elementType == AsnTypes.OBJECT_FIELD_REF ||
                previous?.node?.elementType == AsnTypes.AMPERSAND
            ) {
                addRawFields(classAssignment, used, caretWord, result)
                return true
            }
            val open = layout.entries.lastOrNull { it.name.textRange.endOffset <= position.textRange.startOffset }
                ?.takeIf { entry ->
                    entry.field != null && previous != null && previous.textRange.endOffset == entry.name.textRange.endOffset &&
                        entry.values.all { PsiTreeUtil.isAncestor(it, position, false) }
                }
            val openField = open?.field
            if (openField != null) {
                if (AsnClassSupport.kindOf(openField) == AsnClassSupport.FieldKind.TYPE) {
                    addTypes(position, result)
                } else {
                    addValues(openField, result)
                }
                return true
            }
            val written = body.children.filter {
                !PsiTreeUtil.isAncestor(it, position, false) && !isComma(it)
            }
            val raw = written.any { it.node?.elementType == AsnTypes.OBJECT_FIELD_SETTING }
            val syntax = written.isNotEmpty() && !raw
            if (!syntax) addRawFields(classAssignment, used, caretWord, result)
            if (!raw) addSyntaxWords(classAssignment, used, caretWord, result)
            return true
        }

        private fun isComma(item: PsiElement): Boolean =
            item.node?.elementType == AsnTypes.OBJECT_WORD && item.firstChild?.node?.elementType == AsnTypes.COMMA

        /**
         * Offers the fields of [classAssignment] as `&name`, the mandatory ones first; those in [used] and the one named
         * [caretWord] are marked as used.
         */
        private fun addRawFields(classAssignment: PsiElement, used: Set<PsiElement>, caretWord: String?, result: CompletionResultSet) {
            for (field in AsnClassSupport.fieldsOf(classAssignment)) {
                val name = AsnClassSupport.nameOf(field) ?: continue
                val isType = AsnClassSupport.kindOf(field) == AsnClassSupport.FieldKind.TYPE
                val element = LookupElementBuilder.create(name)
                    .withPresentableText("&" + name)
                    .withIcon(if (isType) AsnIcons.TYPE_FIELD else AsnIcons.COMPONENT)
                    .withTypeText(
                        AsnBundle.message(if (isType) "completion.class-field.type" else "completion.class-field.value"),
                        true,
                    )
                    .withInsertHandler(SettingInsertHandler(true))
                result.addElement(
                    if (field in used || name == caretWord) UsedItems.mark(element) else PrioritizedLookupElement.withPriority(element, priorityOf(field)),
                )
            }
        }

        /**
         * Offers the words of the `WITH SYNTAX` list of [classAssignment] that introduce a field; those of a field in
         * [used] and the word [caretWord] are marked as used.
         */
        private fun addSyntaxWords(classAssignment: PsiElement, used: Set<PsiElement>, caretWord: String?, result: CompletionResultSet) {
            val syntaxList = AsnClassSupport.syntaxListOf(classAssignment) ?: return
            val offered = HashSet<String>()
            for (word in PsiTreeUtil.findChildrenOfType(syntaxList, AsnSyntaxWord::class.java)) {
                if (word.firstChild?.node?.elementType != AsnTypes.UPPER_REFERENCE) continue
                val field = AsnClassSupport.fieldOf(word) ?: continue
                if (!offered.add(word.text)) continue
                val element = LookupElementBuilder.create(word.text)
                    .bold()
                    .withTypeText(AsnBundle.message("completion.keyword.syntax"), true)
                    .withInsertHandler(SettingInsertHandler(false))
                result.addElement(
                    if (field in used || word.text == caretWord) UsedItems.mark(element) else PrioritizedLookupElement.withPriority(element, priorityOf(field)),
                )
            }
        }

        private fun priorityOf(field: PsiElement): Double = if (AsnClassSupport.optionalityOf(field) == null) 10.0 else 0.0

        /**
         * Offers every builtin type, the type assignments and the classes of the module, where the type of a type
         * field is due: the classes so a value of a value field, or a type field itself, can be started as an
         * `objectClassFieldType` (X.681 clause 14, e.g. `Operation.&Argument`) the same way as anywhere else.
         */
        private fun addTypes(position: PsiElement, result: CompletionResultSet) {
            for (type in AsnBuiltinType.entries) {
                result.addElement(
                    LookupElementBuilder.create(type.phrase)
                        .bold()
                        .withTypeText(AsnBundle.message("completion.type.builtin"), true),
                )
            }
            BuiltinTypeProvider.addTypeAssignments(position, result)
            BuiltinTypeProvider.addClassAssignments(position, result)
        }

        /**
         * Offers the values that fit the type of the value field [field]: `TRUE`/`FALSE`, `NULL` and the items of an
         * enumeration.
         */
        private fun addValues(field: PsiElement, result: CompletionResultSet) {
            val typeNotation = AsnClassSupport.typeNotationOf(field) ?: return
            val literals = when (AsnTypeResolver.builtinTypeOf(typeNotation)) {
                AsnBuiltinType.BOOLEAN -> listOf("TRUE", "FALSE")
                AsnBuiltinType.NULL -> listOf("NULL")
                else -> emptyList()
            }
            for (literal in literals) {
                result.addElement(
                    LookupElementBuilder.create(literal)
                        .bold()
                        .withTypeText(AsnBundle.message("completion.value.literal"), true),
                )
            }
            if (AsnTypeResolver.builtinTypeOf(typeNotation) != AsnBuiltinType.ENUMERATED) return
            val names = AsnTypeResolver.effective(typeNotation).children
                .firstOrNull { it.node?.elementType != AsnTypes.CONSTRAINT && it.node?.elementType != AsnTypes.TAG }
                ?.children
                ?.mapNotNull { it.node?.findChildByType(AsnTypes.IDENTIFIER)?.text }
                .orEmpty()
            for (name in names.distinct()) result.addElement(LookupElementBuilder.create(name))
        }

        /**
         * Writes the ampersand in front of an inserted field name that is written without one ([ampersand]) and a blank
         * behind it, where the value of the setting is typed next.
         */
        private class SettingInsertHandler(private val ampersand: Boolean) : InsertHandler<LookupElement> {
            override fun handleInsert(context: InsertionContext, item: LookupElement) {
                val document = context.document
                val start = context.startOffset
                if (ampersand && (start == 0 || document.charsSequence[start - 1] != '&')) document.insertString(start, "&")
                val caret = context.editor.caretModel.offset
                val next = document.charsSequence.getOrNull(caret)
                if (next == null || !next.isWhitespace()) document.insertString(caret, " ")
                context.editor.caretModel.moveToOffset(caret + 1)
            }
        }
    }
}

/**
 * The closest leaf in front of [element] that is neither whitespace nor a comment, or `null` at the start of the file.
 */
private fun previousSignificantLeaf(element: PsiElement): PsiElement? {
    var leaf = PsiTreeUtil.prevLeaf(element, true)
    while (leaf != null && (leaf is PsiWhiteSpace || leaf is PsiComment)) {
        leaf = PsiTreeUtil.prevLeaf(leaf, true)
    }
    return leaf
}

/**
 * The closest leaf behind [element] that is neither whitespace nor a comment, or `null` at the end of the file.
 */
private fun nextSignificantLeaf(element: PsiElement): PsiElement? {
    var leaf = PsiTreeUtil.nextLeaf(element, true)
    while (leaf != null && (leaf is PsiWhiteSpace || leaf is PsiComment)) {
        leaf = PsiTreeUtil.nextLeaf(leaf, true)
    }
    return leaf
}
