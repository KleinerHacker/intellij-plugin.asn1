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

import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.Cell
import com.intellij.ui.dsl.builder.Panel
import com.intellij.ui.dsl.builder.RowLayout
import com.intellij.ui.dsl.builder.panel
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import javax.swing.JComponent

/**
 * The tab "Module" of the code style page: the layout of the module definition (the object identifier, `DEFINITIONS`
 * with the elements behind it, `::=` and `BEGIN`) and the blank lines behind `BEGIN` and in front of `END`, with the
 * switch that keeps further blank lines there. The space around `::=` is in the tab "Spacing", because it applies to
 * the whole text.
 *
 * All rows of both groups share one grid (labels in the first column, controls in the second), and every control fills
 * its column, so all controls have the same width and no gap is left between them.
 */
internal class AsnModuleCodeStylePanel(currentSettings: CodeStyleSettings, settings: CodeStyleSettings) :
    AsnCodeStyleTabPanel(currentSettings, settings) {
    /**
     * The controls: the layout of the module header, the blank lines and the switch for further blank lines.
     */
    override fun createControls(): JComponent {
        val oidPosition = choice(AsnOidPosition.entries, { AsnBundle.message(it.textKey) }, { it.oidPosition }, { s, v -> s.OID_POSITION = v.id })
        val oidWrap = choice(AsnOidWrap.entries, { AsnBundle.message(it.textKey) }, { it.oidWrap }, { s, v -> s.OID_WRAP = v.id })
        val definitionsPosition = choice(
            AsnDefinitionsPosition.entries, { AsnBundle.message(it.textKey) }, { it.definitionsPosition }, { s, v -> s.DEFINITIONS_POSITION = v.id },
        )
        val definitionsWrap = choice(
            AsnDefinitionsWrap.entries, { AsnBundle.message(it.textKey) }, { it.definitionsWrap }, { s, v -> s.DEFINITIONS_WRAP = v.id },
        )
        val assignPosition = choice(
            AsnAssignPosition.entries, { AsnBundle.message(it.textKey) }, { it.assignPosition }, { s, v -> s.ASSIGN_POSITION = v.id },
        )
        val beginWrap = choice(AsnBeginWrap.entries, { AsnBundle.message(it.textKey) }, { it.beginWrap }, { s, v -> s.BEGIN_WRAP = v.id })
        val afterBegin = number(0, AsnCodeStyleSettings.MAX_BLANK_LINES, { it.BLANK_LINES_AFTER_BEGIN }, { s, v -> s.BLANK_LINES_AFTER_BEGIN = v })
        val beforeEnd = number(0, AsnCodeStyleSettings.MAX_BLANK_LINES, { it.BLANK_LINES_BEFORE_END }, { s, v -> s.BLANK_LINES_BEFORE_END = v })
        val keepExtra = switch(
            AsnBundle.message("codestyle.option.keep-extra-blank-lines"), { it.KEEP_EXTRA_BLANK_LINES }, { s, v -> s.KEEP_EXTRA_BLANK_LINES = v },
        )
        return panel {
            groupRowsRange(AsnBundle.message("codestyle.group.module-header")) {
                labeled("codestyle.option.oid-position", oidPosition)
                labeled("codestyle.option.oid-wrap", oidWrap)
                labeled("codestyle.option.definitions-position", definitionsPosition)
                labeled("codestyle.option.definitions-wrap", definitionsWrap)
                labeled("codestyle.option.assign-position", assignPosition)
                labeled("codestyle.option.begin-wrap", beginWrap)
            }
            groupRowsRange(AsnBundle.message("codestyle.group.blank-lines")) {
                labeled("codestyle.option.blank-lines-after-begin", afterBegin)
                labeled("codestyle.option.blank-lines-before-end", beforeEnd)
                row { cell(keepExtra).align(AlignX.FILL) }
            }
        }
    }

    /**
     * A row with the text of [labelKey] and the [control] in the parent grid, which the control fills.
     */
    private fun <T : JComponent> Panel.labeled(labelKey: String, control: T): Cell<T> {
        lateinit var cell: Cell<T>
        row(AsnBundle.message(labelKey)) {
            cell = cell(control).align(AlignX.FILL)
        }.layout(RowLayout.PARENT_GRID)
        return cell
    }

    /**
     * The example of the preview: a module header with every element and a body with comments and value assignments.
     */
    override fun previewSample(): String = SAMPLE

    /**
     * The title of the tab: "Module".
     */
    override fun tabTitle(): String = AsnBundle.message("codestyle.tab.module")

    /**
     * The texts of the options of the tab, for the search of the settings.
     */
    override fun optionTitles(): Set<String> = setOf(
        AsnBundle.message("codestyle.tab.module"),
        AsnBundle.message("codestyle.group.module-header"),
        AsnBundle.message("codestyle.option.oid-position"),
        AsnBundle.message("codestyle.option.oid-wrap"),
        AsnBundle.message("codestyle.option.definitions-position"),
        AsnBundle.message("codestyle.option.definitions-wrap"),
        AsnBundle.message("codestyle.option.assign-position"),
        AsnBundle.message("codestyle.option.begin-wrap"),
        AsnBundle.message("codestyle.group.blank-lines"),
        AsnBundle.message("codestyle.option.blank-lines-after-begin"),
        AsnBundle.message("codestyle.option.blank-lines-before-end"),
        AsnBundle.message("codestyle.option.keep-extra-blank-lines"),
    )

    private companion object {
        /**
         * The example of the preview, written in a way that every option has something to do.
         */
        val SAMPLE: String = """
            Sample-Module { iso(1) identified-organization(3) dod 6 } DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN


            -- a value assignment
            answer INTEGER ::= 42
            other INTEGER ::= 7



            END
        """.trimIndent()
    }
}
