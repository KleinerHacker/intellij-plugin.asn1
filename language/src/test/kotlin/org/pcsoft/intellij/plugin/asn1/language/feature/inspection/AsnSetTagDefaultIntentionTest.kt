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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagDefaultChoice.CANCEL
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagDefaultChoice.DEFAULT_ONLY
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagDefaultChoice.KEEP_MEANING
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagDefaultChoice.KEEP_MEANING_AND_REMOVE_REDUNDANT

/**
 * Tests for [AsnSetTagDefaultIntention] together with the [AsnTagDefaultChangeDialog]: every change of the tag
 * default the four intentions offer (from no tag default, `EXPLICIT`, `IMPLICIT` and `AUTOMATIC TAGS` to each other
 * target) crossed with every answer of the dialog, on one sample module. The dialog is answered by the test hook
 * [AsnTagDefaultChangeDialog.answerInTests], which also records whether and with what it was asked.
 */
class AsnSetTagDefaultIntentionTest : BasePlatformTestCase() {
    private var answer: AsnTagDefaultChoice = CANCEL

    private var asked: AsnTagDefaultAnalysis? = null

    override fun setUp() {
        super.setUp()
        AsnTagDefaultChangeDialog.answerInTests(testRootDisposable) { analysis ->
            asked = analysis
            answer
        }
    }

    /**
     * The tags and modes of the sample module: a tag without mode, with `IMPLICIT`, with `EXPLICIT`, in front of an
     * untagged `CHOICE` (with a list of alternatives without tags), two tags in a row, a `SEQUENCE` without tags and
     * a `SEQUENCE` with a tagged component.
     */
    private val original = listOf(
        "a [0] INTEGER ::= 1",
        "b [1] IMPLICIT INTEGER ::= 2",
        "c [2] EXPLICIT INTEGER ::= 3",
        "d [3] CHOICE { x INTEGER } ::= x: 4",
        "e [4] [5] INTEGER ::= 5",
        "f SEQUENCE { g INTEGER, h BOOLEAN } ::= { g 6, h TRUE }",
        "i SEQUENCE { j [6] INTEGER, k BOOLEAN } ::= { j 7, k TRUE }",
    )

    /** Explicit tags kept on the way to `IMPLICIT`/`AUTOMATIC TAGS`. */
    private val toImplicitKept = listOf(
        "a [0] EXPLICIT INTEGER ::= 1",
        "b [1] IMPLICIT INTEGER ::= 2",
        "c [2] EXPLICIT INTEGER ::= 3",
        "d [3] CHOICE { x INTEGER } ::= x: 4",
        "e [4] EXPLICIT [5] EXPLICIT INTEGER ::= 5",
        "f SEQUENCE { g INTEGER, h BOOLEAN } ::= { g 6, h TRUE }",
        "i SEQUENCE { j [6] EXPLICIT INTEGER, k BOOLEAN } ::= { j 7, k TRUE }",
    )

    /** [toImplicitKept] without the `IMPLICIT` that became redundant. */
    private val toImplicitKeptClean = listOf(
        "a [0] EXPLICIT INTEGER ::= 1",
        "b [1] INTEGER ::= 2",
        "c [2] EXPLICIT INTEGER ::= 3",
        "d [3] CHOICE { x INTEGER } ::= x: 4",
        "e [4] EXPLICIT [5] EXPLICIT INTEGER ::= 5",
        "f SEQUENCE { g INTEGER, h BOOLEAN } ::= { g 6, h TRUE }",
        "i SEQUENCE { j [6] EXPLICIT INTEGER, k BOOLEAN } ::= { j 7, k TRUE }",
    )

    /** Implicit tags kept on the way from `IMPLICIT TAGS` to `EXPLICIT`/no tag default. */
    private val toExplicitKept = listOf(
        "a [0] IMPLICIT INTEGER ::= 1",
        "b [1] IMPLICIT INTEGER ::= 2",
        "c [2] EXPLICIT INTEGER ::= 3",
        "d [3] CHOICE { x INTEGER } ::= x: 4",
        "e [4] IMPLICIT [5] IMPLICIT INTEGER ::= 5",
        "f SEQUENCE { g INTEGER, h BOOLEAN } ::= { g 6, h TRUE }",
        "i SEQUENCE { j [6] IMPLICIT INTEGER, k BOOLEAN } ::= { j 7, k TRUE }",
    )

    /** [toExplicitKept] without the `EXPLICIT` that became redundant. */
    private val toExplicitKeptClean = listOf(
        "a [0] IMPLICIT INTEGER ::= 1",
        "b [1] IMPLICIT INTEGER ::= 2",
        "c [2] INTEGER ::= 3",
        "d [3] CHOICE { x INTEGER } ::= x: 4",
        "e [4] IMPLICIT [5] IMPLICIT INTEGER ::= 5",
        "f SEQUENCE { g INTEGER, h BOOLEAN } ::= { g 6, h TRUE }",
        "i SEQUENCE { j [6] IMPLICIT INTEGER, k BOOLEAN } ::= { j 7, k TRUE }",
    )

    /** Implicit tags and the automatic tags written out on the way from `AUTOMATIC TAGS` to `EXPLICIT`/none. */
    private val fromAutomaticToExplicitKept = listOf(
        "a [0] IMPLICIT INTEGER ::= 1",
        "b [1] IMPLICIT INTEGER ::= 2",
        "c [2] EXPLICIT INTEGER ::= 3",
        "d [3] CHOICE { x [0] IMPLICIT INTEGER } ::= x: 4",
        "e [4] IMPLICIT [5] IMPLICIT INTEGER ::= 5",
        "f SEQUENCE { g [0] IMPLICIT INTEGER, h [1] IMPLICIT BOOLEAN } ::= { g 6, h TRUE }",
        "i SEQUENCE { j [6] IMPLICIT INTEGER, k BOOLEAN } ::= { j 7, k TRUE }",
    )

    /** [fromAutomaticToExplicitKept] without the `EXPLICIT` that became redundant. */
    private val fromAutomaticToExplicitKeptClean = listOf(
        "a [0] IMPLICIT INTEGER ::= 1",
        "b [1] IMPLICIT INTEGER ::= 2",
        "c [2] INTEGER ::= 3",
        "d [3] CHOICE { x [0] IMPLICIT INTEGER } ::= x: 4",
        "e [4] IMPLICIT [5] IMPLICIT INTEGER ::= 5",
        "f SEQUENCE { g [0] IMPLICIT INTEGER, h [1] IMPLICIT BOOLEAN } ::= { g 6, h TRUE }",
        "i SEQUENCE { j [6] IMPLICIT INTEGER, k BOOLEAN } ::= { j 7, k TRUE }",
    )

    /** The automatic tags written out on the way from `AUTOMATIC` to `IMPLICIT TAGS`. */
    private val fromAutomaticToImplicitKept = listOf(
        "a [0] INTEGER ::= 1",
        "b [1] IMPLICIT INTEGER ::= 2",
        "c [2] EXPLICIT INTEGER ::= 3",
        "d [3] CHOICE { x [0] INTEGER } ::= x: 4",
        "e [4] [5] INTEGER ::= 5",
        "f SEQUENCE { g [0] INTEGER, h [1] BOOLEAN } ::= { g 6, h TRUE }",
        "i SEQUENCE { j [6] INTEGER, k BOOLEAN } ::= { j 7, k TRUE }",
    )

    private val none = ""
    private val explicit = "EXPLICIT TAGS "
    private val implicit = "IMPLICIT TAGS "
    private val automatic = "AUTOMATIC TAGS "

    private val toExplicit = AsnBundle.message("intention.tag-default.set", "EXPLICIT TAGS")
    private val toImplicit = AsnBundle.message("intention.tag-default.set", "IMPLICIT TAGS")
    private val toAutomatic = AsnBundle.message("intention.tag-default.set", "AUTOMATIC TAGS")
    private val toNone = AsnBundle.message("intention.tag-default.remove")

    private fun module(header: String, body: List<String>, caret: Boolean = false): String =
        "M " + (if (caret) "DEFINI<caret>TIONS" else "DEFINITIONS") + " $header::= BEGIN\n" +
            body.joinToString("") { "    $it\n" } + "END\n"

    /**
     * A change of the tag default: from the header [from] with the intention [intention]; [counts] are the numbers of
     * tags changing their mode, lists losing and gaining automatic tags and modes becoming redundant the dialog is
     * asked with, `null` if it must not be asked.
     */
    private data class Transition(val from: String, val intention: String, val counts: List<Int>?)

    /**
     * One combination: [transition] answered with [choice] gives the module with [header] and [body].
     */
    private data class Case(
        val transition: Transition,
        val choice: AsnTagDefaultChoice,
        val header: String,
        val body: List<String>,
    )

    private val noneToExplicit = Transition(none, toExplicit, null)
    private val noneToImplicit = Transition(none, toImplicit, listOf(4, 0, 0, 1))
    private val noneToAutomatic = Transition(none, toAutomatic, listOf(4, 0, 2, 1))
    private val explicitToImplicit = Transition(explicit, toImplicit, listOf(4, 0, 0, 1))
    private val explicitToAutomatic = Transition(explicit, toAutomatic, listOf(4, 0, 2, 1))
    private val explicitToNone = Transition(explicit, toNone, null)
    private val implicitToExplicit = Transition(implicit, toExplicit, listOf(4, 0, 0, 1))
    private val implicitToAutomatic = Transition(implicit, toAutomatic, listOf(0, 0, 2, 0))
    private val implicitToNone = Transition(implicit, toNone, listOf(4, 0, 0, 1))
    private val automaticToExplicit = Transition(automatic, toExplicit, listOf(4, 2, 0, 1))
    private val automaticToImplicit = Transition(automatic, toImplicit, listOf(0, 2, 0, 0))
    private val automaticToNone = Transition(automatic, toNone, listOf(4, 2, 0, 1))

    private val cases = listOf(
        // No tag default -> EXPLICIT TAGS: same meaning, no dialog, every answer unused.
        Case(noneToExplicit, KEEP_MEANING_AND_REMOVE_REDUNDANT, explicit, original),
        Case(noneToExplicit, KEEP_MEANING, explicit, original),
        Case(noneToExplicit, DEFAULT_ONLY, explicit, original),
        Case(noneToExplicit, CANCEL, explicit, original),
        // No tag default -> IMPLICIT TAGS
        Case(noneToImplicit, KEEP_MEANING_AND_REMOVE_REDUNDANT, implicit, toImplicitKeptClean),
        Case(noneToImplicit, KEEP_MEANING, implicit, toImplicitKept),
        Case(noneToImplicit, DEFAULT_ONLY, implicit, original),
        Case(noneToImplicit, CANCEL, none, original),
        // No tag default -> AUTOMATIC TAGS
        Case(noneToAutomatic, KEEP_MEANING_AND_REMOVE_REDUNDANT, automatic, toImplicitKeptClean),
        Case(noneToAutomatic, KEEP_MEANING, automatic, toImplicitKept),
        Case(noneToAutomatic, DEFAULT_ONLY, automatic, original),
        Case(noneToAutomatic, CANCEL, none, original),
        // EXPLICIT TAGS -> IMPLICIT TAGS
        Case(explicitToImplicit, KEEP_MEANING_AND_REMOVE_REDUNDANT, implicit, toImplicitKeptClean),
        Case(explicitToImplicit, KEEP_MEANING, implicit, toImplicitKept),
        Case(explicitToImplicit, DEFAULT_ONLY, implicit, original),
        Case(explicitToImplicit, CANCEL, explicit, original),
        // EXPLICIT TAGS -> AUTOMATIC TAGS
        Case(explicitToAutomatic, KEEP_MEANING_AND_REMOVE_REDUNDANT, automatic, toImplicitKeptClean),
        Case(explicitToAutomatic, KEEP_MEANING, automatic, toImplicitKept),
        Case(explicitToAutomatic, DEFAULT_ONLY, automatic, original),
        Case(explicitToAutomatic, CANCEL, explicit, original),
        // EXPLICIT TAGS -> no tag default: same meaning, no dialog, every answer unused.
        Case(explicitToNone, KEEP_MEANING_AND_REMOVE_REDUNDANT, none, original),
        Case(explicitToNone, KEEP_MEANING, none, original),
        Case(explicitToNone, DEFAULT_ONLY, none, original),
        Case(explicitToNone, CANCEL, none, original),
        // IMPLICIT TAGS -> EXPLICIT TAGS
        Case(implicitToExplicit, KEEP_MEANING_AND_REMOVE_REDUNDANT, explicit, toExplicitKeptClean),
        Case(implicitToExplicit, KEEP_MEANING, explicit, toExplicitKept),
        Case(implicitToExplicit, DEFAULT_ONLY, explicit, original),
        Case(implicitToExplicit, CANCEL, implicit, original),
        // IMPLICIT TAGS -> AUTOMATIC TAGS: the lists without tags cannot keep their meaning, nothing else changes.
        Case(implicitToAutomatic, KEEP_MEANING_AND_REMOVE_REDUNDANT, automatic, original),
        Case(implicitToAutomatic, KEEP_MEANING, automatic, original),
        Case(implicitToAutomatic, DEFAULT_ONLY, automatic, original),
        Case(implicitToAutomatic, CANCEL, implicit, original),
        // IMPLICIT TAGS -> no tag default
        Case(implicitToNone, KEEP_MEANING_AND_REMOVE_REDUNDANT, none, toExplicitKeptClean),
        Case(implicitToNone, KEEP_MEANING, none, toExplicitKept),
        Case(implicitToNone, DEFAULT_ONLY, none, original),
        Case(implicitToNone, CANCEL, implicit, original),
        // AUTOMATIC TAGS -> EXPLICIT TAGS
        Case(automaticToExplicit, KEEP_MEANING_AND_REMOVE_REDUNDANT, explicit, fromAutomaticToExplicitKeptClean),
        Case(automaticToExplicit, KEEP_MEANING, explicit, fromAutomaticToExplicitKept),
        Case(automaticToExplicit, DEFAULT_ONLY, explicit, original),
        Case(automaticToExplicit, CANCEL, automatic, original),
        // AUTOMATIC TAGS -> IMPLICIT TAGS: no mode becomes redundant, so both ways of keeping the meaning agree.
        Case(automaticToImplicit, KEEP_MEANING_AND_REMOVE_REDUNDANT, implicit, fromAutomaticToImplicitKept),
        Case(automaticToImplicit, KEEP_MEANING, implicit, fromAutomaticToImplicitKept),
        Case(automaticToImplicit, DEFAULT_ONLY, implicit, original),
        Case(automaticToImplicit, CANCEL, automatic, original),
        // AUTOMATIC TAGS -> no tag default
        Case(automaticToNone, KEEP_MEANING_AND_REMOVE_REDUNDANT, none, fromAutomaticToExplicitKeptClean),
        Case(automaticToNone, KEEP_MEANING, none, fromAutomaticToExplicitKept),
        Case(automaticToNone, DEFAULT_ONLY, none, original),
        Case(automaticToNone, CANCEL, automatic, original),
    )

    /**
     * Use case: the tag default of the sample module is changed in each of the 12 ways the intentions offer, and the
     * dialog is answered in each of its 4 ways (keep the meaning and remove redundant modes, keep the meaning, change
     * the default only, cancel) - all 48 combinations.
     * Expected: the module has exactly the expected text of the combination; the dialog is asked exactly when the
     * change touches the meaning of a tag or list or makes a mode redundant, with the expected numbers.
     */
    fun testEveryChangeCrossedWithEveryAnswer() {
        assertEquals(48, cases.size)
        assertEquals(12, cases.map { it.transition }.distinct().size)
        for (case in cases) {
            val label = "${case.transition.from.ifEmpty { "no default " }}-> ${case.transition.intention}, ${case.choice}"
            answer = case.choice
            asked = null
            myFixture.configureByText("test.asn", module(case.transition.from, original, caret = true))
            myFixture.launchAction(myFixture.findSingleIntention(case.transition.intention))
            assertEquals(label, module(case.header, case.body), myFixture.editor.document.text)
            val analysis = asked
            if (case.transition.counts == null) {
                assertNull("$label: the dialog must not be asked", analysis)
            } else {
                assertNotNull("$label: the dialog must be asked", analysis)
                val counts = listOf(
                    analysis!!.tagsChangingMode.size,
                    analysis.listsLosingAutomaticTags.size,
                    analysis.listsGainingAutomaticTags.size,
                    analysis.modesBecomingRedundant.size,
                )
                assertEquals(label, case.transition.counts, counts)
            }
        }
    }

    /**
     * Use case: every change of the tag default that may ask the dialog, in a module whose tags all keep their
     * meaning: written modes that stay necessary, tags in front of an untagged `CHOICE` and lists with tags only.
     * Expected: the dialog is never asked, only the tag default changes.
     */
    fun testNoDialogWithoutAffectedTags() {
        val explicitBody = listOf("a [0] EXPLICIT INTEGER ::= 1", "b [1] CHOICE { x [2] EXPLICIT INTEGER } ::= x: 2")
        val implicitBody = listOf("a [0] IMPLICIT INTEGER ::= 1", "b [1] CHOICE { x [2] IMPLICIT INTEGER } ::= x: 2")
        val changes = listOf(
            Case(noneToImplicit, CANCEL, implicit, explicitBody),
            Case(noneToAutomatic, CANCEL, automatic, explicitBody),
            Case(explicitToImplicit, CANCEL, implicit, explicitBody),
            Case(explicitToAutomatic, CANCEL, automatic, explicitBody),
            Case(implicitToExplicit, CANCEL, explicit, implicitBody),
            Case(implicitToAutomatic, CANCEL, automatic, implicitBody),
            Case(implicitToNone, CANCEL, none, implicitBody),
            Case(automaticToExplicit, CANCEL, explicit, implicitBody),
            Case(automaticToImplicit, CANCEL, implicit, implicitBody),
            Case(automaticToNone, CANCEL, none, implicitBody),
        )
        for (change in changes) {
            val label = "${change.transition.from.ifEmpty { "no default " }}-> ${change.transition.intention}"
            answer = change.choice
            asked = null
            myFixture.configureByText("test.asn", module(change.transition.from, change.body, caret = true))
            myFixture.launchAction(myFixture.findSingleIntention(change.transition.intention))
            assertEquals(label, module(change.header, change.body), myFixture.editor.document.text)
            assertNull(label, asked)
        }
    }

    /**
     * Use case: the preview of a change that would ask the dialog.
     * Expected: the preview shows the change of the module header alone, without asking.
     */
    fun testPreviewShowsHeaderOnly() {
        myFixture.configureByText("test.asn", module(none, original, caret = true))
        val preview = myFixture.getIntentionPreviewText(myFixture.findSingleIntention(toImplicit))
        assertEquals(module(implicit, original), preview)
        assertNull(asked)
    }
}
