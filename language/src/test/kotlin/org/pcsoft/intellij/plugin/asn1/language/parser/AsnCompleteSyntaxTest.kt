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

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnChoiceValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnEnumeratedValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedBitValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedValueReference
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Integration test over one valid ASN.1 file (`parsing/AsnCompleteSyntax.asn`) that contains every supported
 * construct. The sample must be extended with every newly supported syntax; the coverage tests below fail as soon
 * as the grammar or the list of builtin types gains an entry the sample does not use.
 */
class AsnCompleteSyntaxTest : BasePlatformTestCase() {
    private val sample: String by lazy {
        val resource = checkNotNull(javaClass.getResource(SAMPLE_PATH)) { "Missing test resource $SAMPLE_PATH" }
        resource.readText().replace("\r\n", "\n")
    }

    private fun configureSample() = myFixture.configureByText(AsnFileType, sample)

    private fun elements(root: PsiElement): List<PsiElement> = PsiTreeUtil.collectElements(root) { true }.toList()

    private fun elementsOfType(root: PsiElement, type: IElementType): List<PsiElement> =
        elements(root).filter { it.node?.elementType == type }

    /**
     * Use case: a valid file using every supported construct is parsed.
     * Expected: no parser error at all, the tree covers the whole text and all modules are found.
     */
    fun testCompleteFileParsesWithoutError() {
        val file = configureSample()

        assertEquals(sample, file.text)
        val errors = PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java)
            .map { "${it.errorDescription} at '${sample.substring(it.textOffset).take(40)}'" }
        assertEquals(emptyList<String>(), errors)
        assertEquals(3, elementsOfType(file, AsnTypes.MODULE_DEFINITION).size)
    }

    /**
     * Use case: the same file is checked by the annotator as in the editor.
     * Expected: no error is reported (unused declaration hints are allowed).
     */
    fun testCompleteFileHasNoErrorHighlighting() {
        configureSample()

        val errors = myFixture.doHighlighting()
            .filter { it.severity >= HighlightSeverity.ERROR }
            .map { "${it.description}: '${it.text}'" }
        assertEquals(emptyList<String>(), errors)
    }

    /**
     * Use case: every value of the sample is a real, supported value notation.
     * Expected: no value falls back to the tolerant one token placeholder of the grammar.
     */
    fun testCompleteFileContainsNoPlaceholderValue() {
        val file = configureSample()

        val placeholders = elementsOfType(file, AsnTypes.VALUE_NOTATION)
            .filter { it.firstChild?.firstChild == null }
            .map { it.text }
        assertEquals(emptyList<String>(), placeholders)
    }

    /**
     * Use case: all references of the sample (defined values, named bits, enumeration items, named values and
     * choice alternatives) point to a declaration within the file.
     * Expected: every reference resolves.
     */
    fun testCompleteFileResolvesAllReferences() {
        val file = configureSample()

        val unresolved = elements(file).filter { element ->
            val reference = when (element.node?.elementType) {
                AsnTypes.DEFINED_VALUE -> AsnDefinedValueReference(element)
                AsnTypes.NAMED_BIT_VALUE_REF -> AsnNamedBitValueReference(element)
                AsnTypes.ENUMERATED_VALUE_REF -> AsnEnumeratedValueReference(element)
                AsnTypes.NAMED_VALUE_REF -> AsnNamedValueReference(element)
                AsnTypes.CHOICE_VALUE_REF -> AsnChoiceValueReference(element)
                else -> null
            }
            reference != null && reference.resolve() == null
        }.map { it.text }
        assertEquals(emptyList<String>(), unresolved)
    }

    /**
     * Use case: the grammar was extended with a new rule or token.
     * Expected: every element and token type of the grammar occurs in the sample, so this test fails until the new
     * syntax has been added there. Only the two token types that never occur in valid text are excluded.
     */
    fun testCompleteFileUsesEveryElementType() {
        val file = configureSample()

        val used = elements(file).mapNotNull { it.node?.elementType }.toSet()
        val missing = AsnTypes::class.java.fields
            .mapNotNull { it.get(null) as? IElementType }
            .filter { it !in used && it != AsnTypes.OTHER_SYMBOL && it != AsnTypes.BAD_CHARACTER }
            .map { it.toString() }
        assertEquals(emptyList<String>(), missing)
    }

    /**
     * Use case: a new builtin type was added.
     * Expected: every builtin type is used as a type in the sample. `SEQUENCE OF` and `SET OF` are followed by
     * their element type, therefore only the start of the type phrase is compared for them.
     */
    fun testCompleteFileUsesEveryBuiltinType() {
        val file = configureSample()

        val phrases = elementsOfType(file, AsnTypes.TYPE_NOTATION).map { AsnBuiltinType.phraseOf(it) }.toSet()
        val missing = AsnBuiltinType.entries.filter { type ->
            if (type == AsnBuiltinType.SEQUENCE_OF || type == AsnBuiltinType.SET_OF) {
                phrases.none { it.startsWith("${type.phrase} ") }
            } else {
                type.phrase !in phrases
            }
        }
        assertEquals(emptyList<AsnBuiltinType>(), missing)
    }

    private companion object {
        const val SAMPLE_PATH = "/parsing/AsnCompleteSyntax.asn"
    }
}
