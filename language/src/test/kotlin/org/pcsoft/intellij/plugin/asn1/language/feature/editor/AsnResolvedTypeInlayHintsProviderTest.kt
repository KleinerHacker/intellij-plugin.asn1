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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.codeInsight.hints.declarative.HintFormat
import com.intellij.codeInsight.hints.declarative.InlayPayload
import com.intellij.codeInsight.hints.declarative.InlayPosition
import com.intellij.codeInsight.hints.declarative.InlayTreeSink
import com.intellij.codeInsight.hints.declarative.InlineInlayPosition
import com.intellij.codeInsight.hints.declarative.PresentationTreeBuilder
import com.intellij.codeInsight.hints.declarative.SharedBypassCollector
import com.intellij.psi.PsiFile
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnResolvedTypeInlayHintsProvider.Companion.PROVIDER_ID

/**
 * Tests for [AsnResolvedTypeInlayHintsProvider]: references of type assignments to builtin types, structures and open
 * types, places without hint, incomplete text and the preview shown under Settings | Editor | Inlay Hints. Hints are
 * written as in the preview file, `/*<# text #>*/`. The collector is run against a recording sink, which checks that it
 * adds exactly the hints that are computed.
 */
class AsnResolvedTypeInlayHintsProviderTest : BasePlatformTestCase() {
    private val marker = Regex("""/\*<# .*? #>\*/""")

    private val declarations = "OP ::= CLASS { &Arg, &code INTEGER } "

    private fun hintsOf(file: PsiFile): List<AsnResolvedTypeHint> =
        SyntaxTraverser.psiTraverser(file).toList().flatMap { AsnResolvedTypeInlayHintsProvider.hintsOf(it) }

    private fun render(text: String, hints: List<AsnResolvedTypeHint>): String {
        val result = StringBuilder(text)
        for (hint in hints.sortedByDescending { it.offset }) {
            result.insert(hint.offset, "/*<# ${hint.text} #>*/")
        }
        return result.toString()
    }

    private fun collect(file: PsiFile): RecordingSink {
        val collector =
            AsnResolvedTypeInlayHintsProvider().createCollector(file, myFixture.editor) as? SharedBypassCollector
        assertNotNull(collector)
        val sink = RecordingSink()
        for (element in SyntaxTraverser.psiTraverser(file)) collector?.collectFromElement(element, sink)
        return sink
    }

    /**
     * Shows [expected] without hints in the editor and checks its hints, both as computed and as added by the
     * collector.
     */
    private fun check(expected: String) {
        val source = expected.replace(marker, "")
        val file = myFixture.configureByText(AsnFileType, source)
        val hints = hintsOf(file)
        assertEquals(expected, render(source, hints))
        assertEquals(hints.map { it.offset to it.tooltip }.toSet(), collect(file).records.toSet())
    }

    private fun checkBody(body: String) = check("M DEFINITIONS ::= BEGIN $declarations$body END")

    private fun hint(type: String) = "/*<# ($type) #>*/"

    /**
     * Use case: a chain of references to a builtin type, with a constraint, and references to a structure and to a
     * collection.
     * Expected: every reference shows the type at the end of its chain, a builtin type written out shows nothing.
     */
    fun testReferences() {
        checkBody("A ::= INTEGER B ::= A${hint("INTEGER")} C ::= B${hint("INTEGER")} (0..5)")
        checkBody("S ::= SEQUENCE { a INTEGER } T ::= S${hint("SEQUENCE")} L ::= SET OF S${hint("SEQUENCE")}")
        checkBody("L ::= SEQUENCE OF OCTET STRING M ::= L${hint("SEQUENCE OF")}")
        checkBody("A ::= BOOLEAN C ::= CHOICE { x [0] A${hint("BOOLEAN")}, y SEQUENCE OF item A${hint("BOOLEAN")} }")
    }

    /**
     * Use case: references that end in an open type and class fields with a type of their own.
     * Expected: an open type is named by its class field, a value field shows its declared type; an open type written
     * as class field shows nothing.
     */
    fun testClassFields() {
        checkBody("A ::= OP.&Arg B ::= A${hint("OP.&Arg")} C ::= B${hint("OP.&Arg")}")
        checkBody("A ::= OP.&code${hint("INTEGER")} B ::= A${hint("INTEGER")}")
        checkBody("S ::= SEQUENCE { a OP.&Arg, b OP . &code${hint("INTEGER")} }")
    }

    /**
     * Use case: references outside of type assignments, and chains that cannot be followed.
     * Expected: no hint in value assignments and class definitions, none for an unresolved name, a cycle or an unknown
     * class or field.
     */
    fun testNoHints() {
        checkBody("A ::= INTEGER x A ::= 1")
        checkBody("A ::= INTEGER OTHER ::= CLASS { &id A }")
        checkBody("B ::= Missing C ::= D D ::= C E ::= OP.&Missing F ::= Unknown.&id")
    }

    /**
     * Use case: the user types a module character by character.
     * Expected: no exception for any prefix, every hint lies inside the text.
     */
    fun testIncompleteText() {
        val plain = "M DEFINITIONS ::= BEGIN ${declarations}A ::= OP.&code B ::= SEQUENCE { a A } END"
        for (length in 0..plain.length) {
            val text = plain.take(length)
            val sink = collect(myFixture.configureByText(AsnFileType, text))
            assertTrue(text, sink.records.all { it.first in 0..text.length })
        }
    }

    /**
     * Use case: Settings | Editor | Inlay Hints shows the preview of the provider.
     * Expected: the hints written in the preview file are exactly the ones the provider shows for it.
     */
    fun testPreview() {
        val stream = javaClass.classLoader.getResourceAsStream("inlayProviders/$PROVIDER_ID/preview.asn")
        val preview = checkNotNull(stream) { "Missing preview" }.use { it.readBytes().decodeToString() }
        check(preview.replace("\r\n", "\n"))
    }

    private class RecordingSink : InlayTreeSink {
        val records = mutableListOf<Pair<Int, String?>>()

        override fun addPresentation(
            position: InlayPosition,
            payloads: List<InlayPayload>?,
            tooltip: String?,
            hintFormat: HintFormat,
            builder: PresentationTreeBuilder.() -> Unit,
        ) {
            records += ((position as? InlineInlayPosition)?.offset ?: -1) to tooltip
        }

        override fun whenOptionEnabled(optionId: String, block: () -> Unit) {
            block()
        }
    }
}
