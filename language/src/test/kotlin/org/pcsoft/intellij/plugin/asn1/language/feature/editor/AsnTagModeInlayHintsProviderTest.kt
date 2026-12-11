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
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnTagModeInlayHintsProvider.Companion.OPTION_AUTOMATIC
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnTagModeInlayHintsProvider.Companion.OPTION_MODULE
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnTagModeInlayHintsProvider.Companion.OPTION_WRITTEN
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnTagModeInlayHintsProvider.Companion.PROVIDER_ID

/**
 * Tests for [AsnTagModeInlayHintsProvider]: every tag default (none, `EXPLICIT`, `IMPLICIT`, `AUTOMATIC TAGS`) crossed
 * with every combination of its three options on one sample module, incomplete text, and the previews shown under
 * Settings | Editor | Inlay Hints. Hints are written as in the preview files, `/*<# text #>*/`; in the sample a
 * clickable hint is additionally marked `click:`. The collector is run against a recording sink, which checks that it
 * adds exactly the hints of the enabled options.
 */
class AsnTagModeInlayHintsProviderTest : BasePlatformTestCase() {
    /**
     * A tag default of the sample module: the text in its header, the mode a tag without one has in front of a type
     * other than an untagged `CHOICE`, whether lists are tagged automatically and whether the module hint shows.
     */
    private enum class Default(val header: String, val implied: String, val automatic: Boolean, val module: Boolean) {
        NONE("", "EXPLICIT", false, true),
        EXPLICIT("EXPLICIT TAGS ", "EXPLICIT", false, false),
        IMPLICIT("IMPLICIT TAGS ", "IMPLICIT", false, false),
        AUTOMATIC("AUTOMATIC TAGS ", "IMPLICIT", true, false),
    }

    private val allOptions = listOf(OPTION_WRITTEN, OPTION_AUTOMATIC, OPTION_MODULE)

    private val marker = Regex("""/\*<# .*? #>\*/""")

    /**
     * The sample module under [default] with the hints [options] show: tags without mode, with `IMPLICIT` and
     * `EXPLICIT`, in front of an untagged `CHOICE`, two tags in a row, lists without tags (one nested in another) and
     * a list with a tagged component.
     */
    private fun sample(default: Default, options: Set<String>): String {
        fun hint(text: String, clickable: Boolean) = "/*<# " + (if (clickable) "click:" else "") + text + " #>*/"
        fun written(mode: String, clickable: Boolean = true) = if (OPTION_WRITTEN in options) hint(mode, clickable) else ""
        fun automatic(tag: String) = if (OPTION_AUTOMATIC in options && default.automatic) hint(tag, false) else ""
        val module = if (OPTION_MODULE in options && default.module) hint("EXPLICIT TAGS", true) else ""
        val implied = default.implied
        return "M DEFINITIONS$module ${default.header}::= BEGIN\n" +
            "    a [0]${written(implied)} INTEGER ::= 1\n" +
            "    b [1] IMPLICIT INTEGER ::= 2\n" +
            "    c [2] EXPLICIT INTEGER ::= 3\n" +
            "    d [3]${written("EXPLICIT", false)} CHOICE { x ${automatic("[0] IMPLICIT")}INTEGER } ::= x: 4\n" +
            "    e [4]${written(implied)} [5]${written(implied)} INTEGER ::= 5\n" +
            "    f SEQUENCE { g ${automatic("[0] IMPLICIT")}INTEGER, h ${automatic("[1] IMPLICIT")}BOOLEAN } " +
            "::= { g 6, h TRUE }\n" +
            "    i SEQUENCE { j [6]${written(implied)} INTEGER, k BOOLEAN } ::= { j 7, k TRUE }\n" +
            "    l SEQUENCE { m ${automatic("[0] EXPLICIT")}CHOICE { n ${automatic("[0] IMPLICIT")}INTEGER, " +
            "o ${automatic("[1] IMPLICIT")}BOOLEAN }, p ${automatic("[1] IMPLICIT")}INTEGER } ::= { m n: 8, p 9 }\n" +
            "END\n"
    }

    /**
     * The hints of every element of [file] whose option is in [options], in the order the collector sees them.
     */
    private fun hintsOf(file: PsiFile, options: Set<String>): List<AsnTagModeHint> =
        SyntaxTraverser.psiTraverser(file).toList()
            .flatMap { AsnTagModeInlayHintsProvider.hintsOf(it, myFixture.editor) }
            .filter { it.option in options }

    /**
     * [text] with [hints] written into it as `/*<# text #>*/`, clickable ones marked `click:` if [markClickable].
     */
    private fun render(text: String, hints: List<AsnTagModeHint>, markClickable: Boolean): String {
        val result = StringBuilder(text)
        for (hint in hints.sortedByDescending { it.offset }) {
            val click = if (markClickable && hint.clickTarget != null) "click:" else ""
            result.insert(hint.offset, "/*<# $click${hint.text} #>*/")
        }
        return result.toString()
    }

    /**
     * Shows [expected] without hints in the editor and checks the hints of [options], both as computed and as added
     * by the collector.
     */
    private fun check(expected: String, options: Set<String>, markClickable: Boolean) {
        val source = expected.replace(marker, "")
        val file = myFixture.configureByText(AsnFileType, source)
        val hints = hintsOf(file, options)
        assertEquals(expected, render(source, hints, markClickable))
        val sink = collect(file, options)
        assertEquals(hints.map { Triple(it.option, it.offset, it.tooltip) }, sink.records)
    }

    private fun collect(file: PsiFile, options: Set<String>): RecordingSink {
        val collector = AsnTagModeInlayHintsProvider().createCollector(file, myFixture.editor) as? SharedBypassCollector
        assertNotNull(collector)
        val sink = RecordingSink(options)
        for (element in SyntaxTraverser.psiTraverser(file)) collector?.collectFromElement(element, sink)
        return sink
    }

    private fun preview(name: String): String {
        val stream = javaClass.classLoader.getResourceAsStream("inlayProviders/$PROVIDER_ID/$name.asn")
        return checkNotNull(stream) { "Missing preview $name" }.use { it.readBytes().decodeToString() }
            .replace("\r\n", "\n")
    }

    /**
     * Use case: the user switches the three options of the provider in every combination, in modules with every tag
     * default.
     * Expected: each option shows exactly its hints: the implied mode behind tags without `IMPLICIT`/`EXPLICIT`
     * (`EXPLICIT` in front of an untagged `CHOICE`), the automatic tags of the lists without tags only under
     * `AUTOMATIC TAGS`, and `EXPLICIT TAGS` only in a header without tag default. The hints of tags and of the header
     * are clickable, except where no intention is available (no `IMPLICIT` in front of an untagged `CHOICE`). The
     * collector adds exactly these hints.
     */
    fun testEveryTagDefaultCrossedWithEveryOptionCombination() {
        val combinations = (0 until 8).map { bits ->
            allOptions.filterIndexed { index, _ -> bits and (1 shl index) != 0 }.toSet()
        }
        for (default in Default.entries) {
            for (options in combinations) {
                check(sample(default, options), options, markClickable = true)
            }
        }
    }

    /**
     * Use case: the hints relate to the text around them.
     * Expected: the hints of tags and of the module header belong to the text in front of them (`]`, `DEFINITIONS`),
     * the automatic tags to the type behind them; every hint has a tooltip.
     */
    fun testHintPositions() {
        val file = myFixture.configureByText(AsnFileType, sample(Default.AUTOMATIC, emptySet()))
        val automatic = hintsOf(file, allOptions.toSet())
        assertTrue(automatic.filter { it.option == OPTION_WRITTEN }.all { it.relatedToPrevious })
        assertTrue(automatic.filter { it.option == OPTION_AUTOMATIC }.none { it.relatedToPrevious })
        val none = hintsOf(myFixture.configureByText(AsnFileType, sample(Default.NONE, emptySet())), setOf(OPTION_MODULE))
        assertEquals(1, none.size)
        assertTrue(none.single().relatedToPrevious)
        assertTrue((automatic + none).all { it.tooltip.isNotBlank() })
    }

    /**
     * Use case: the user types the sample module character by character, with and without tag default, and opens
     * an empty file, one with only a comment or one ending in an open tag.
     * Expected: no exception for any prefix, every hint lies inside the text.
     */
    fun testIncompleteText() {
        val texts = listOf(sample(Default.NONE, emptySet()), sample(Default.AUTOMATIC, emptySet()))
            .flatMap { text -> (0..text.length).map { text.substring(0, it) } } +
            listOf("", "-- comment only\n", "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN x SEQUENCE { a [")
        for (text in texts) {
            val file = myFixture.configureByText(AsnFileType, text)
            val sink = collect(file, allOptions.toSet())
            assertTrue(text, sink.records.all { it.second in 0..text.length })
        }
    }

    /**
     * Use case: Settings | Editor | Inlay Hints shows the preview of the provider and of each option.
     * Expected: the hints written in the preview files are exactly the ones the provider shows for them, the main
     * preview with every option, each option preview with only its option.
     */
    fun testPreviews() {
        check(preview("preview"), allOptions.toSet(), markClickable = false)
        for (option in allOptions) check(preview(option), setOf(option), markClickable = false)
    }

    /**
     * A sink recording the option, offset and tooltip of every hint added, running only the parts of the options in
     * [enabled].
     */
    private class RecordingSink(private val enabled: Set<String>) : InlayTreeSink {
        val records = mutableListOf<Triple<String, Int, String?>>()

        private var option = ""

        override fun addPresentation(
            position: InlayPosition,
            payloads: List<InlayPayload>?,
            tooltip: String?,
            hintFormat: HintFormat,
            builder: PresentationTreeBuilder.() -> Unit,
        ) {
            records += Triple(option, (position as? InlineInlayPosition)?.offset ?: -1, tooltip)
        }

        override fun whenOptionEnabled(optionId: String, block: () -> Unit) {
            if (optionId !in enabled) return
            option = optionId
            block()
        }
    }
}
