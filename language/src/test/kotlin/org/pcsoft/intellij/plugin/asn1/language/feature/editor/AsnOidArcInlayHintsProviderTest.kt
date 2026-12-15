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
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnOidArcInlayHintsProvider.Companion.PROVIDER_ID

/**
 * Tests for [AsnOidArcInlayHintsProvider]: a sample module with arcs in every written form, in the module header and in
 * values, arcs that get no hint, incomplete text, and the preview shown under Settings | Editor | Inlay Hints. Hints are
 * written as in the preview file, `/*<# text #>*/`. The collector is run against a recording sink, which checks that it
 * adds exactly the hints that are computed.
 */
class AsnOidArcInlayHintsProviderTest : BasePlatformTestCase() {
    private val marker = Regex("""/\*<# .*? #>\*/""")

    /**
     * The sample module with its hints: a module header and two values, with arcs written as name only, as number
     * only, as name with number, at the root and deeper in the tree.
     */
    private val sample: String = run {
        fun hint(text: String) = "/*<# $text #>*/"
        "M { iso${hint("(1)")} ${hint("identified-organization(")}3${hint(")")} dod(6) ${hint("internet(")}1${hint(")")} } " +
            "DEFINITIONS ::= BEGIN\n" +
            "    a OBJECT IDENTIFIER ::= { iso${hint("(1)")} identified-organization${hint("(3)")} " +
            "${hint("dod(")}6${hint(")")} internet${hint("(1)")} }\n" +
            "    b OBJECT IDENTIFIER ::= { ${hint("iso(")}1${hint(")")} ${hint("identified-organization(")}3${hint(")")} " +
            "dod(6) internet(1) mgmt${hint("(2)")} ${hint("mib-2(")}1${hint(")")} }\n" +
            "END\n"
    }

    /**
     * The hints of every element of [file], in the order the collector sees them.
     */
    private fun hintsOf(file: PsiFile): List<AsnOidArcHint> =
        SyntaxTraverser.psiTraverser(file).toList().flatMap { AsnOidArcInlayHintsProvider.hintsOf(it) }

    /**
     * [text] with [hints] written into it as `/*<# text #>*/`.
     */
    private fun render(text: String, hints: List<AsnOidArcHint>): String {
        val result = StringBuilder(text)
        for (hint in hints.sortedByDescending { it.offset }) {
            result.insert(hint.offset, "/*<# ${hint.text} #>*/")
        }
        return result.toString()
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
        assertEquals(hints.map { it.offset to it.tooltip }, collect(file).records)
    }

    private fun collect(file: PsiFile): RecordingSink {
        val collector = AsnOidArcInlayHintsProvider().createCollector(file, myFixture.editor) as? SharedBypassCollector
        assertNotNull(collector)
        val sink = RecordingSink()
        for (element in SyntaxTraverser.psiTraverser(file)) collector?.collectFromElement(element, sink)
        return sink
    }

    /** The hints of [text]. */
    private fun hintsOfText(text: String): List<AsnOidArcHint> = hintsOf(myFixture.configureByText(AsnFileType, text))

    private fun preview(name: String): String {
        val stream = javaClass.classLoader.getResourceAsStream("inlayProviders/$PROVIDER_ID/$name.asn")
        return checkNotNull(stream) { "Missing preview $name" }.use { it.readBytes().decodeToString() }
            .replace("\r\n", "\n")
    }

    /**
     * Use case: a module with arcs written as name, as number and as name with number in the module header and in two
     * values.
     * Expected: every arc with a name only shows its number behind it (`iso(1)`), every arc with a number only shows
     * its name in front of and `)` behind it (`iso(1)`); an arc with name and number gets nothing. Both kinds are shown
     * together; the collector adds exactly these hints.
     */
    fun testSampleModule() {
        check(sample)
    }

    /**
     * Use case: the module header of a module file, the place the new file dialog also writes the identifier to.
     * Expected: the arcs of the header get hints like those of a value, as name only and as number only.
     */
    fun testModuleHeader() {
        check("M { iso/*<# (1) #>*/ /*<# member-body( #>*/2/*<# ) #>*/ } DEFINITIONS ::= BEGIN END")
        check("M { /*<# iso( #>*/1/*<# ) #>*/ member-body/*<# (2) #>*/ } DEFINITIONS ::= BEGIN END")
    }

    /**
     * Use case: the hints relate to the text around them.
     * Expected: the number behind a name and the closing parenthesis belong to the text in front of them, the name in
     * front of a number to the number behind it; every hint has a tooltip naming the arc.
     */
    fun testHintPositions() {
        val hints = hintsOfText(sample.replace(marker, ""))
        assertTrue(hints.isNotEmpty())
        assertTrue(hints.filter { it.text.startsWith("(") || it.text == ")" }.all { it.relatedToPrevious })
        assertTrue(hints.filter { it.text.endsWith("(") && it.text != "(" }.none { it.relatedToPrevious })
        assertTrue(hints.all { it.tooltip.isNotBlank() })
    }

    /** The value assignment `o OBJECT IDENTIFIER ::= [oid]` of a module with its hints written in. */
    private fun renderedValue(oid: String): String {
        val text = "M DEFINITIONS ::= BEGIN o OBJECT IDENTIFIER ::= $oid END"
        return render(text, hintsOfText(text)).removePrefix("M DEFINITIONS ::= BEGIN ").removeSuffix(" END")
    }

    /**
     * Use case: arcs the registry does not know, at the root or deeper, and arcs behind such an arc.
     * Expected: no hint for an unknown name, an unknown number or any arc behind them, since their position in the
     * tree is not known; the known arcs in front of them keep their hints.
     */
    fun testUnknownArcs() {
        val prefix = "o OBJECT IDENTIFIER ::= "
        assertEquals(prefix + "{ foo }", renderedValue("{ foo }"))
        assertEquals(prefix + "{ 7 }", renderedValue("{ 7 }"))
        assertEquals(prefix + "{ foo 3 6 }", renderedValue("{ foo 3 6 }"))
        assertEquals(prefix + "{ iso/*<# (1) #>*/ foo 6 }", renderedValue("{ iso foo 6 }"))
        assertEquals(prefix + "{ /*<# iso( #>*/1/*<# ) #>*/ 99 6 }", renderedValue("{ 1 99 6 }"))
        assertEquals(
            prefix + "{ iso/*<# (1) #>*/ /*<# identified-organization( #>*/3/*<# ) #>*/ /*<# dod( #>*/6/*<# ) #>*/ 4711 }",
            renderedValue("{ iso 3 6 4711 }"),
        )
    }

    /**
     * Use case: object identifiers that are written in a different way than the plain form.
     * Expected: no hint for a `RELATIVE-OID`, for a value whose type is not an `OBJECT IDENTIFIER`, for an arc that
     * refers to a value assignment of the module (nor for the arcs behind it), for a name with a defined value in
     * parentheses and for an object identifier with a syntax error or without closing brace.
     */
    fun testNoHints() {
        val texts = listOf(
            "M DEFINITIONS ::= BEGIN r RELATIVE-OID ::= { 1 3 6 } END",
            "M DEFINITIONS ::= BEGIN n INTEGER ::= { iso 3 6 } END",
            "M DEFINITIONS ::= BEGIN x INTEGER ::= 6 o OBJECT IDENTIFIER ::= { iso(x) 3 6 } END",
            "M DEFINITIONS ::= BEGIN o OBJECT IDENTIFIER ::= { iso 3 6 \$ } END",
            "M DEFINITIONS ::= BEGIN o OBJECT IDENTIFIER ::= { iso 3 6 END",
            "M { iso 3 6 \$ } DEFINITIONS ::= BEGIN END",
            "M { iso 3 6 DEFINITIONS ::= BEGIN END",
        )
        for (text in texts) {
            assertEquals(text, text, render(text, hintsOfText(text)))
        }
        // The value assignment `iso` hides the root arc in the second value, the first one is not affected.
        val text = "M DEFINITIONS ::= BEGIN iso OBJECT IDENTIFIER ::= { 1 3 } o OBJECT IDENTIFIER ::= { iso 3 6 } END"
        assertEquals(
            "M DEFINITIONS ::= BEGIN iso OBJECT IDENTIFIER ::= { /*<# iso( #>*/1/*<# ) #>*/ /*<# identified-organization( #>*/3/*<# ) #>*/ } " +
                "o OBJECT IDENTIFIER ::= { iso 3 6 } END",
            render(text, hintsOfText(text)),
        )
    }

    /**
     * Use case: the user types the sample module character by character, and opens an empty file, one with only a
     * comment or one ending in an open object identifier.
     * Expected: no exception for any prefix, every hint lies inside the text.
     */
    fun testIncompleteText() {
        val plain = sample.replace(marker, "")
        val texts = (0..plain.length).map { plain.substring(0, it) } +
            listOf("", "-- comment only\n", "M { iso", "M DEFINITIONS ::= BEGIN o OBJECT IDENTIFIER ::= { iso 3 ", "M { 1 3 6 ")
        for (text in texts) {
            val file = myFixture.configureByText(AsnFileType, text)
            val sink = collect(file)
            assertTrue(text, sink.records.all { it.first in 0..text.length })
        }
    }

    /**
     * Use case: Settings | Editor | Inlay Hints shows the preview of the provider.
     * Expected: the hints written in the preview file are exactly the ones the provider shows for it.
     */
    fun testPreview() {
        check(preview("preview"))
    }

    /**
     * A sink recording the offset and tooltip of every hint added.
     */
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
