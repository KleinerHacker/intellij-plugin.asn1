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
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.components.service
import com.intellij.patterns.PlatformPatterns
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.ProcessingContext
import org.pcsoft.intellij.plugin.asn1.PluginBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnChoiceValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedValueReference
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnEnumerationSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedBitSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjIdSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.services.AsnOidRegistryService
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Completion of the ASN.1 language. Offers the tag default of a module header
 * (`EXPLICIT TAGS`, `IMPLICIT TAGS`, `AUTOMATIC TAGS`), the structural keywords of a module definition
 * (`DEFINITIONS`, `BEGIN`, `END`) as long as the module does not contain them yet, the known arcs inside an
 * object identifier, the builtin types of a value assignment's type notation, the literal value of a
 * `BOOLEAN` or `NULL` value assignment, `OPTIONAL`/`DEFAULT` behind a `SEQUENCE`/`SET` component's type, and the
 * declared component/alternative names of a `SEQUENCE`/`SET`/`CHOICE` value.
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
            LiteralValueProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            NamedBitValueRefProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            DefinedValueProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            EnumeratedValueProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ComponentOptionalityProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            NamedValueRefProvider,
        )
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement().withLanguage(AsnLanguage),
            ChoiceValueRefProvider,
        )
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
                        .withTypeText(PluginBundle.message(messageKey), true),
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
                        .withTypeText(PluginBundle.message(messageKey), true),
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
     * Offers every builtin type ([AsnBuiltinType]) at the position where the type notation of a value assignment
     * starts or continues: directly behind the name (`myOid <caret>`) or while a multi-word type is still being
     * typed (`myOid OBJECT <caret>`).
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
                        .withTypeText(PluginBundle.message("completion.type.builtin"), true),
                )
            }
        }

        /**
         * Whether [position] lies at the start or in the middle of a type notation: the previous significant leaf
         * is the name of a value assignment, or an already typed word of its type notation. `::=` is not typed
         * yet while this is checked, so `valueAssignment` has not matched and its pinned error has not committed:
         * the name and the type words parsed so far are still loose tokens directly under the module body (or,
         * once `::=` exists, properly wrapped in `VALUE_ASSIGNMENT`/`TYPE_NOTATION`), so both shapes are accepted.
         */
        fun isTypePosition(position: PsiElement): Boolean {
            val previous = previousSignificantLeaf(position) ?: return false
            val type = previous.node?.elementType
            val parentType = previous.parent?.node?.elementType
            if (parentType != AsnTypes.VALUE_ASSIGNMENT && parentType != AsnTypes.TYPE_NOTATION &&
                parentType != AsnTypes.MODULE_BODY
            ) {
                return false
            }
            return when (type) {
                AsnTypes.IDENTIFIER -> true
                AsnTypes.UPPER_REFERENCE -> {
                    // A loose UPPER_REFERENCE only continues a type if it directly follows the value's name or
                    // another word of the type, not if it is unrelated junk (e.g. a not yet supported type
                    // assignment `Name ::= ...`).
                    val beforeType = previousSignificantLeaf(previous)?.node?.elementType
                    beforeType == AsnTypes.IDENTIFIER || beforeType == AsnTypes.UPPER_REFERENCE
                }

                else -> false
            }
        }
    }

    /**
     * Offers the literal value of a `BOOLEAN` (`TRUE`, `FALSE`) or `NULL` (`NULL`) value assignment directly
     * behind its `::=`.
     */
    object LiteralValueProvider : CompletionProvider<CompletionParameters>() {
        private val BOOLEAN_LITERALS = listOf("TRUE", "FALSE")
        private val NULL_LITERALS = listOf("NULL")

        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            for (literal in literalsAt(position)) {
                result.addElement(
                    LookupElementBuilder.create(literal)
                        .bold()
                        .withTypeText(PluginBundle.message("completion.value.literal"), true),
                )
            }
        }

        /**
         * The literal values offered at [position]: `TRUE`/`FALSE` behind the `::=` of a `BOOLEAN` value
         * assignment, `NULL` behind the `::=` of a `NULL` value assignment, nothing at any other position.
         */
        fun literalsAt(position: PsiElement): List<String> {
            val previous = previousSignificantLeaf(position) ?: return emptyList()
            if (previous.node?.elementType != AsnTypes.ASSIGN) return emptyList()
            val valueAssignment = previous.parent ?: return emptyList()
            if (valueAssignment.node?.elementType != AsnTypes.VALUE_ASSIGNMENT) return emptyList()
            val typeNotation = valueAssignment.node.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return emptyList()
            return when (AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation))) {
                AsnBuiltinType.BOOLEAN -> BOOLEAN_LITERALS
                AsnBuiltinType.NULL -> NULL_LITERALS
                else -> emptyList()
            }
        }
    }

    /**
     * Offers the names declared in the named bit list of the value's own type notation inside the braces of that
     * value (`{ urgent, <caret> }`). Uses [AsnNamedBitSupport.namedBitListForValuePosition], a leaf level backward
     * scan, instead of the PSI structure of the braces themselves: the completion system's dummy identifier may
     * lex differently than real input (e.g. as `UPPER_REFERENCE` instead of `IDENTIFIER`), which can make the real
     * parser choose a different, tolerant alternative for the enclosing braces.
     *
     * Calls [CompletionResultSet.stopHere] once a match is found. `namedBitValueRef`'s own `getVariants()`
     * (contributed via [org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnReferenceContributor]) is
     * picked up by the platform's own default reference completion whenever the caret sits far enough inside an
     * already typed name that the real parser merges the dummy identifier into a well formed `namedBitValueRef`
     * instead of discarding it during error recovery - offering the very same names a second time. `stopHere()`
     * suppresses that otherwise duplicate contribution without affecting the broken-tree case, where no such
     * reference exists yet and this provider is the only source of the names.
     */
    object NamedBitValueRefProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val namedBitList = AsnNamedBitSupport.namedBitListForValuePosition(position) ?: return
            for (name in AsnNamedBitSupport.namedBitsOf(namedBitList).mapNotNull { AsnNamedBitSupport.nameOf(it) }) {
                result.addElement(LookupElementBuilder.create(name))
            }
            result.stopHere()
        }
    }

    /**
     * Offers the names of every `INTEGER` value assignment declared in the module at a `definedValue` position
     * (X.680 clause 13.9, e.g. the "x" in `urgent(<caret>)` or `arc(<caret>)`): directly behind the opening `(`
     * of a named bit's bit position or an object identifier's name-and-number form.
     *
     * Calls [CompletionResultSet.stopHere] once a match is found, for the same reason as
     * [NamedBitValueRefProvider]: `definedValue`'s own `getVariants()` would otherwise offer the same names a
     * second time once the caret sits far enough inside an already typed name for the real parser to build a
     * well formed `definedValue` around it.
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
     * Offers the names declared in the enumeration item list of the value's own type notation directly behind the
     * `::=` of an `ENUMERATED` value assignment (`x ENUMERATED { yes, no } ::= <caret>`). Unlike
     * [NamedBitValueRefProvider] the value is not wrapped in braces, so the position is found the same way as
     * [LiteralValueProvider.literalsAt] instead of a brace level backward scan.
     *
     * Calls [CompletionResultSet.stopHere] once a match is found, for the same reason as
     * [NamedBitValueRefProvider]: `enumeratedValueRef`'s own `getVariants()` would otherwise offer the same names
     * a second time once the caret sits far enough inside an already typed name for the real parser to build a
     * well formed `enumeratedValueRef` around it.
     */
    object EnumeratedValueProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val previous = previousSignificantLeaf(position) ?: return
            if (previous.node?.elementType != AsnTypes.ASSIGN) return
            val valueAssignment = previous.parent ?: return
            if (valueAssignment.node?.elementType != AsnTypes.VALUE_ASSIGNMENT) return
            val typeNotation = valueAssignment.node.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return
            if (AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) != AsnBuiltinType.ENUMERATED) return
            val enumerationItemList = typeNotation.node?.findChildByType(AsnTypes.ENUMERATION_ITEM_LIST)?.psi ?: return
            for (name in AsnEnumerationSupport.enumerationItemsOf(enumerationItemList).mapNotNull { AsnEnumerationSupport.nameOf(it) }) {
                result.addElement(LookupElementBuilder.create(name))
            }
            result.stopHere()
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
                        .withTypeText(PluginBundle.message(messageKey), true),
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
            val previous = previousSignificantLeaf(position) ?: return false
            val typeNotation = when (previous.node?.elementType) {
                AsnTypes.UPPER_REFERENCE, AsnTypes.NULL_KEYWORD -> previous.parent
                AsnTypes.RBRACE -> previous.parent?.parent
                else -> null
            } ?: return false
            if (typeNotation.node?.elementType != AsnTypes.TYPE_NOTATION) return false
            val componentType = typeNotation.parent ?: return false
            if (componentType.node?.elementType != AsnTypes.COMPONENT_TYPE) return false
            val componentTypeList = componentType.parent ?: return false
            return !AsnComponentTypeSupport.isOwnerChoice(componentTypeList)
        }
    }

    /**
     * Offers the names declared in the componentTypeList of the value's own (`SEQUENCE`/`SET`) type notation
     * inside the braces of that value (`{ name "Max", <caret> }`, X.680 clauses 25.8/26.6). Uses
     * [namedValueListForValuePosition], a leaf level backward scan, instead of the PSI structure of the braces
     * themselves, the same reasoning as [NamedBitValueRefProvider]: the completion system's dummy identifier
     * lexes as `UPPER_REFERENCE`, which `namedValueRef` (a plain `IDENTIFIER`) never matches, so the real
     * parser's recovery places it, and the `namedValueList` it would otherwise close, differently than the PSI
     * structure around the caret suggests.
     *
     * Calls [CompletionResultSet.stopHere] once a match is found, for the same reason as
     * [NamedBitValueRefProvider]: `namedValueRef`'s own `getVariants()` would otherwise offer the same names a
     * second time once the caret sits far enough inside an already typed name for the real parser to build a
     * well formed `namedValueRef` around it (the dummy identifier merging with the already typed prefix into a
     * single, valid `IDENTIFIER` token instead of lexing as the always distinct `UPPER_REFERENCE`).
     */
    object NamedValueRefProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val names = namedValueListForValuePosition(position) ?: return
            for (name in names) {
                result.addElement(LookupElementBuilder.create(name))
            }
            result.stopHere()
        }
    }

    /**
     * Offers the names declared in the componentTypeList of the value's own (`CHOICE`) type notation directly
     * behind the `::=` of a `CHOICE` value assignment (`option CHOICE { telephone ..., email ... } ::= <caret>`,
     * X.680 clause 29.6). Unlike [NamedValueRefProvider] the value is not wrapped in braces, so the position is
     * found the same way as [EnumeratedValueProvider] instead of a brace level backward scan.
     *
     * Calls [CompletionResultSet.stopHere] once a match is found, for the same reason as [NamedValueRefProvider]:
     * `choiceValueRef`'s own `getVariants()` would otherwise offer the same names a second time once the caret
     * sits far enough inside an already typed name for the real parser to build a well formed `choiceValueRef`
     * around it.
     */
    object ChoiceValueRefProvider : CompletionProvider<CompletionParameters>() {
        override fun addCompletions(
            parameters: CompletionParameters,
            context: ProcessingContext,
            result: CompletionResultSet,
        ) {
            val position = parameters.position
            if (position is PsiComment) return
            val previous = previousSignificantLeaf(position) ?: return
            if (previous.node?.elementType != AsnTypes.ASSIGN) return
            val valueAssignment = previous.parent ?: return
            if (valueAssignment.node?.elementType != AsnTypes.VALUE_ASSIGNMENT) return
            val typeNotation = valueAssignment.node.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return
            if (AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) != AsnBuiltinType.CHOICE) return
            val componentTypeList = typeNotation.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return
            for (name in AsnComponentTypeSupport.componentTypesOf(componentTypeList).mapNotNull { AsnComponentTypeSupport.nameOf(it) }) {
                result.addElement(LookupElementBuilder.create(name))
            }
            result.stopHere()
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

/**
 * The declared component names that a `namedValueRef` typed at [position] (inside the open braces of a
 * SEQUENCE/SET value) would resolve its name against, found by a leaf level backward scan (see
 * [AsnCompletionContributor.NamedValueRefProvider]). Tracks brace depth while scanning backward so a nested
 * value's own closing brace does not stop the search at the wrong level. The open brace's own preceding
 * significant token decides how its governing type is found: `::=` means it is a value assignment's own top
 * level value, `DEFAULT` means it is a component's own default value, `:` means it is a chosen CHOICE
 * alternative's own value (resolved via its `choiceValueRef`), and any other identifier is assumed to be the
 * name of an enclosing `namedValue` this one nests inside of (resolved via its `namedValueRef`) - the normal PSI
 * way in both reference cases, reliable here: that name/colon sits before the broken region around the caret.
 * Returns `null` if [position] is not directly inside an open pair of braces, or that pair's governing type is
 * not `SEQUENCE`/`SET`.
 */
private fun namedValueListForValuePosition(position: PsiElement): List<String>? {
    var leaf: PsiElement? = PsiTreeUtil.prevLeaf(position, true)
    var depth = 0
    while (leaf != null) {
        when (leaf.node?.elementType) {
            AsnTypes.RBRACE -> depth++
            AsnTypes.LBRACE -> {
                if (depth == 0) break
                depth--
            }
        }
        leaf = PsiTreeUtil.prevLeaf(leaf, true)
    }
    val openBrace = leaf ?: return null

    var before: PsiElement? = PsiTreeUtil.prevLeaf(openBrace, true)
    while (before != null && (before is PsiWhiteSpace || before is PsiComment)) {
        before = PsiTreeUtil.prevLeaf(before, true)
    }

    val typeNotation = when (before?.node?.elementType) {
        AsnTypes.ASSIGN -> {
            var valueAssignment: PsiElement? = before
            while (valueAssignment != null && valueAssignment.node?.elementType != AsnTypes.VALUE_ASSIGNMENT) {
                valueAssignment = valueAssignment.parent
            }
            valueAssignment?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
        }

        AsnTypes.DEFAULT_KEYWORD -> {
            val componentType = before.parent?.parent
            componentType?.takeIf { it.node?.elementType == AsnTypes.COMPONENT_TYPE }
                ?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
                // The dummy identifier inside this very DEFAULT value's own braces can confuse its value notation's
                // recovery badly enough that the governing valueAssignment's own pin (on its "::=", only reached
                // behind this whole type, X.680 clause 16.2) never secures either - by design (moduleBody's
                // assignment: a value assignment whose "::=" cannot be reached backtracks whole as unparsed junk,
                // so every PSI node built underneath it, not just the broken part, disappears with it, leaving
                // COMPONENT_TYPE/COMPONENT_OPTIONALITY around the DEFAULT keyword nowhere to be found). Falls back
                // to a second leaf level scan in that case instead.
                ?: return namedValueListForBrokenDefaultValue(before)
        }

        AsnTypes.IDENTIFIER -> {
            val namedValueRef = before.parent?.takeIf { it.node?.elementType == AsnTypes.NAMED_VALUE_REF }
            namedValueRef?.let { AsnNamedValueReference(it).resolve() }
                ?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
        }

        // The brace sits right behind a chosen CHOICE alternative (`address: { ... }`): resolve the
        // choiceValueRef in front of the colon, the same way the IDENTIFIER branch above resolves an
        // enclosing namedValueRef.
        AsnTypes.COLON -> {
            val choiceValueRef = before.parent?.takeIf { it.node?.elementType == AsnTypes.CHOICE_VALUE }
                ?.node?.findChildByType(AsnTypes.CHOICE_VALUE_REF)?.psi
            choiceValueRef?.let { AsnChoiceValueReference(it).resolve() }
                ?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
        }

        else -> null
    } ?: return null

    if (AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)).let { it != AsnBuiltinType.SEQUENCE && it != AsnBuiltinType.SET }) {
        return null
    }
    val componentTypeList = typeNotation.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return null
    return AsnComponentTypeSupport.componentTypesOf(componentTypeList).mapNotNull { AsnComponentTypeSupport.nameOf(it) }
}

/**
 * Fallback for [namedValueListForValuePosition]'s `DEFAULT` branch for when the component's own
 * `COMPONENT_TYPE`/`COMPONENT_OPTIONALITY` PSI structure around [defaultKeyword] (the `DEFAULT` keyword itself)
 * was discarded along with the rest of its enclosing value assignment (see the caller's comment on why that
 * happens). The component's own (SEQUENCE/SET) type notation, if any, still sits as a flat run of leaves
 * directly in front of [defaultKeyword] - its own closing `}` right there (X.680 clause 25/26) - so its declared
 * names are read the same leaf level way the caller finds [defaultKeyword] itself: a backward brace depth scan
 * to the type's own opening `{`, then a single forward scan collecting every `IDENTIFIER` that starts a new
 * component (right behind that opening `{` or a top level `,`), the same shape `componentTypeList` itself is
 * written in. Returns `null` if no braced type sits there at all, or its own leading keyword is not
 * `SEQUENCE`/`SET`.
 */
private fun namedValueListForBrokenDefaultValue(defaultKeyword: PsiElement): List<String>? {
    val typeEnd = previousSignificantLeaf(defaultKeyword)
    if (typeEnd?.node?.elementType != AsnTypes.RBRACE) return null

    var leaf: PsiElement? = PsiTreeUtil.prevLeaf(typeEnd, true)
    var depth = 0
    while (leaf != null) {
        when (leaf.node?.elementType) {
            AsnTypes.RBRACE -> depth++
            AsnTypes.LBRACE -> {
                if (depth == 0) break
                depth--
            }
        }
        leaf = PsiTreeUtil.prevLeaf(leaf, true)
    }
    val typeOpenBrace = leaf ?: return null

    val keyword = previousSignificantLeaf(typeOpenBrace) ?: return null
    if (AsnBuiltinType.ofPhrase(keyword.text).let { it != AsnBuiltinType.SEQUENCE && it != AsnBuiltinType.SET }) {
        return null
    }

    val names = mutableListOf<String>()
    var cursor: PsiElement? = nextSignificantLeaf(typeOpenBrace)
    var cursorDepth = 0
    var expectingName = true
    while (cursor != null && cursor != typeEnd) {
        when (cursor.node?.elementType) {
            AsnTypes.LBRACE -> cursorDepth++
            AsnTypes.RBRACE -> cursorDepth--
            AsnTypes.COMMA -> if (cursorDepth == 0) expectingName = true
            AsnTypes.IDENTIFIER -> if (cursorDepth == 0 && expectingName) {
                names.add(cursor.text)
                expectingName = false
            }

            else -> Unit
        }
        cursor = nextSignificantLeaf(cursor)
    }
    return names
}
