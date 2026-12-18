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

package org.pcsoft.intellij.plugin.asn1.language.settings

import com.intellij.openapi.ui.ComboBox
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.ui.components.fields.IntegerField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.Panel
import com.intellij.ui.dsl.builder.RowLayout
import com.intellij.ui.dsl.builder.panel
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import javax.swing.JComponent

/**
 * The tab "Structures" of the code style page: how the lists between braces are laid out, in five sections (the lists
 * of the types, of the values, of the constraints, of the classes and the bodies of the information objects) with one
 * line per [AsnListGroup]. Every line has the choice of [AsnListWrap] and the number of elements above which a list is
 * wrapped, which can only be changed while that choice is [AsnListWrap.WRAP_ABOVE_COUNT]. The lines of the types also
 * have the number of blank lines before and behind a declaration with such a list.
 *
 * The section of the objects has the two notations of a body (raw notation and `WITH SYNTAX`) apart from each other: a
 * line for the layout of the body and a line for the layout of one phrase of it, each with the same choice and number.
 *
 * All lines of all sections share one grid (label, choice, "elements", number, "blank lines", number), and every
 * control fills its column, so the controls of one column have the same width and no gap is left between them, even
 * where a line has no blank lines.
 */
internal class AsnStructuresCodeStylePanel(currentSettings: CodeStyleSettings, settings: CodeStyleSettings) :
    AsnCodeStyleTabPanel(currentSettings, settings) {
    /**
     * The wrap choice and the number of elements of a group of lists, and the blank lines around the declarations of a
     * group of types (`null` for the other groups).
     */
    private class ListControls(val wrap: ComboBox<AsnListWrap>, val count: IntegerField, val blankLines: IntegerField?)

    /**
     * The wrap choice and the number of parts of one phrase of the body of an object.
     */
    private class PhraseControls(val wrap: ComboBox<AsnListWrap>, val count: IntegerField)

    private val listControls = LinkedHashMap<AsnListGroup, ListControls>()

    private val phraseControls = LinkedHashMap<AsnListGroup, PhraseControls>()

    /**
     * The controls: a section for every kind of list, a line for every group of lists in it.
     */
    override fun createControls(): JComponent {
        for (group in AsnListGroup.entries) {
            val wrap = choice(
                AsnListWrap.entries, { AsnBundle.message(it.textKey) }, { it.listWrap(group) }, { s, v -> s.setListWrap(group, v) },
            )
            val count = number(
                AsnCodeStyleSettings.MIN_LIST_WRAP_COUNT, AsnCodeStyleSettings.MAX_LIST_WRAP_COUNT,
                { it.listWrapCount(group) }, { s, v -> s.setListWrapCount(group, v) },
            )
            wrap.addActionListener { updateCountEnabled() }
            val blankLines = if (group.section == AsnListSection.TYPES) {
                number(
                    0, AsnCodeStyleSettings.MAX_BLANK_LINES,
                    { it.typeBlankLines(group) }, { s, v -> s.setTypeBlankLines(group, v) },
                )
            } else {
                null
            }
            listControls[group] = ListControls(wrap, count, blankLines)
        }
        // The body of an object set has no phrases, it has only the layout of the list itself.
        for (group in AsnListGroup.entries.filter { it.section == AsnListSection.OBJECTS && it != AsnListGroup.OBJECT_SET }) {
            val wrap = choice(
                AsnListWrap.entries, { AsnBundle.message(it.textKey) }, { it.objectPhraseWrap(group) }, { s, v -> s.setObjectPhraseWrap(group, v) },
            )
            val count = number(
                AsnCodeStyleSettings.MIN_LIST_WRAP_COUNT, AsnCodeStyleSettings.MAX_LIST_WRAP_COUNT,
                { it.objectPhraseWrapCount(group) }, { s, v -> s.setObjectPhraseWrapCount(group, v) },
            )
            wrap.addActionListener { updateCountEnabled() }
            phraseControls[group] = PhraseControls(wrap, count)
        }
        return panel {
            for (section in AsnListSection.entries) {
                groupRowsRange(AsnBundle.message(section.textKey)) {
                    for (kind in AsnListGroup.entries.filter { it.section == section }) {
                        listRow(kind)
                    }
                    if (section == AsnListSection.OBJECTS) {
                        for (kind in phraseControls.keys) {
                            phraseRow(kind)
                        }
                    }
                }
            }
        }
    }

    private fun Panel.listRow(group: AsnListGroup) {
        val controls = listControls.getValue(group)
        row(AsnBundle.message(group.textKey)) {
            cell(controls.wrap).align(AlignX.FILL)
            label(AsnBundle.message("codestyle.list.count"))
            cell(controls.count).align(AlignX.FILL)
            controls.blankLines?.let {
                label(AsnBundle.message("codestyle.list.blank-lines"))
                cell(it).align(AlignX.FILL)
            }
        }.layout(RowLayout.PARENT_GRID)
    }

    private fun Panel.phraseRow(group: AsnListGroup) {
        val controls = phraseControls.getValue(group)
        row(AsnBundle.message(phraseTextKey(group))) {
            cell(controls.wrap).align(AlignX.FILL)
            label(AsnBundle.message("codestyle.list.count"))
            cell(controls.count).align(AlignX.FILL)
        }.layout(RowLayout.PARENT_GRID)
    }

    /**
     * The key of the label of the line for the phrases of the object [group].
     */
    private fun phraseTextKey(group: AsnListGroup): String =
        if (group == AsnListGroup.OBJECT_RAW) "codestyle.object-phrase-raw" else "codestyle.object-phrase-syntax"

    /**
     * Enables the number of elements of every group exactly while its choice is "wrap above a number of elements".
     */
    private fun updateCountEnabled() {
        for (controls in listControls.values) {
            controls.count.isEnabled = controls.wrap.selectedItem == AsnListWrap.WRAP_ABOVE_COUNT
        }
        for (controls in phraseControls.values) {
            controls.count.isEnabled = controls.wrap.selectedItem == AsnListWrap.WRAP_ABOVE_COUNT
        }
    }

    /**
     * The numbers of elements are enabled according to the choices that are shown now.
     */
    override fun onReset() {
        updateCountEnabled()
    }

    /**
     * The example of the preview: every kind of list, as a type and as a value.
     */
    override fun previewSample(): String = SAMPLE

    /**
     * The title of the tab: "Structures".
     */
    override fun tabTitle(): String = AsnBundle.message("codestyle.tab.structures")

    /**
     * The texts of the options of the tab, for the search of the settings.
     */
    override fun optionTitles(): Set<String> =
        (
            listOf(AsnBundle.message("codestyle.tab.structures")) +
                AsnListSection.entries.map { AsnBundle.message(it.textKey) } +
                AsnBundle.message("codestyle.list.blank-lines") +
                AsnBundle.message("codestyle.object-phrase-raw") +
                AsnBundle.message("codestyle.object-phrase-syntax") +
                AsnListGroup.entries.map { AsnBundle.message(it.textKey) } +
                AsnListWrap.entries.map { AsnBundle.message(it.textKey) }
            ).toSet()

    private companion object {
        /**
         * The example of the preview, written in one line each, so every group of lists has something to wrap: a body of
         * an object in both notations.
         */
        val SAMPLE: String = """
            Sample-Module DEFINITIONS AUTOMATIC TAGS ::= BEGIN

                contact CHOICE { phone UTF8String, mail UTF8String } ::= phone: "0123"
                state ENUMERATED { idle, running, stopped, failed } ::= idle
                flags BIT STRING { urgent(0), active(1), done(2), failed(3) } ::= { urgent, active, done, failed }
                size SEQUENCE { width INTEGER, height INTEGER OPTIONAL, depth REAL DEFAULT 1 } ::= { width 4, height 2 }
                limited SEQUENCE { a INTEGER, b INTEGER } (WITH COMPONENTS { a PRESENT, b ABSENT }) ::= { a 1 }
                path OBJECT IDENTIFIER ::= { iso(1) member-body(2) us(840) 113549 }
                two SEQUENCE OF INTEGER ::= { 1, 2 }

                Operation ::= CLASS { &code INTEGER UNIQUE, &Argument OPTIONAL } WITH SYNTAX { CODE &code [ARGUMENT &Argument] }
                openDoor Operation ::= { CODE 1 ARGUMENT BOOLEAN }
                closeDoor Operation ::= { &code 2, &Argument BOOLEAN }
                Doors Operation ::= { openDoor | closeDoor ^ openDoor, ... }

            END
        """.trimIndent()
    }
}
