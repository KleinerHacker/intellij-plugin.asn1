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

import com.intellij.ide.util.PropertiesComponent
import com.intellij.openapi.Disposable
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.util.Disposer
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.panel
import org.jetbrains.annotations.TestOnly
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import java.awt.event.ActionEvent
import javax.swing.Action
import javax.swing.JComponent

/**
 * Asks how the tag default of a module is changed when the change touches the meaning of its tags: keep their
 * meaning ([AsnTagDefaultChoice.KEEP_MEANING], optionally removing modes that become redundant), change only the tag
 * default ([AsnTagDefaultChoice.DEFAULT_ONLY]) or cancel. The text names what changes ([messageLinesOf]), with the
 * numbers in bold; the checkbox to remove redundant modes is shown only if there are some, its state is remembered.
 *
 * @param project The project the dialog belongs to.
 * @property analysis The change the dialog asks about.
 */
class AsnTagDefaultChangeDialog(project: Project, private val analysis: AsnTagDefaultAnalysis) : DialogWrapper(project) {
    /**
     * The checkbox to remove the modes that become redundant, initially in its remembered state.
     */
    val removeRedundantCheckBox = JBCheckBox(
        AsnBundle.message("dialog.tag-default.remove-redundant", analysis.modesBecomingRedundant.size),
        rememberedRemoveRedundant,
    )

    /**
     * What the user chose; [AsnTagDefaultChoice.CANCEL] until a button is pressed.
     */
    var choice: AsnTagDefaultChoice = AsnTagDefaultChoice.CANCEL
        private set

    private val defaultOnlyAction = object : DialogWrapperAction(AsnBundle.message("dialog.tag-default.default-only")) {
        override fun doAction(e: ActionEvent?) = chooseDefaultOnly()
    }

    init {
        title = AsnBundle.message("dialog.tag-default.title")
        setOKButtonText(AsnBundle.message("dialog.tag-default.keep-meaning"))
        init()
    }

    /**
     * One line per text of [messageLinesOf], the checkbox below them if a mode becomes redundant.
     */
    override fun createCenterPanel(): JComponent = panel {
        for (line in messageLinesOf(analysis)) row { text(line) }
        if (analysis.modesBecomingRedundant.isNotEmpty()) row { cell(removeRedundantCheckBox) }
    }

    /**
     * Keep meaning (the OK action), change default only, cancel.
     */
    override fun createActions(): Array<Action> = arrayOf(okAction, defaultOnlyAction, cancelAction)

    /**
     * The OK button keeps the meaning of the tags ([chooseKeepMeaning]).
     */
    override fun doOKAction() = chooseKeepMeaning()

    /**
     * Chooses to keep the meaning, removing the redundant modes if the checkbox is shown and selected; remembers the
     * state of a shown checkbox and closes the dialog.
     */
    fun chooseKeepMeaning() {
        val offered = analysis.modesBecomingRedundant.isNotEmpty()
        if (offered) rememberedRemoveRedundant = removeRedundantCheckBox.isSelected
        choice = if (offered && removeRedundantCheckBox.isSelected) {
            AsnTagDefaultChoice.KEEP_MEANING_AND_REMOVE_REDUNDANT
        } else {
            AsnTagDefaultChoice.KEEP_MEANING
        }
        close(OK_EXIT_CODE)
    }

    /**
     * Chooses to change only the tag default and closes the dialog.
     */
    fun chooseDefaultOnly() {
        choice = AsnTagDefaultChoice.DEFAULT_ONLY
        close(NEXT_USER_EXIT_CODE)
    }

    /**
     * Shows the dialog and the answer to it, together with the hook that answers in tests.
     */
    companion object {
        private const val REMOVE_REDUNDANT_KEY = "org.pcsoft.intellij.plugin.asn1.tagDefault.removeRedundantModes"

        private var testAnswer: ((AsnTagDefaultAnalysis) -> AsnTagDefaultChoice)? = null

        /**
         * Whether the checkbox to remove redundant modes was selected the last time it was shown; `false` at first.
         */
        var rememberedRemoveRedundant: Boolean
            get() = PropertiesComponent.getInstance().getBoolean(REMOVE_REDUNDANT_KEY, false)
            set(value) = PropertiesComponent.getInstance().setValue(REMOVE_REDUNDANT_KEY, value, false)

        /**
         * Asks the user how the change [analysis] describes is applied; the answer of the hook set by [answerInTests]
         * if there is one.
         */
        fun ask(project: Project, analysis: AsnTagDefaultAnalysis): AsnTagDefaultChoice {
            testAnswer?.let { return it(analysis) }
            val dialog = AsnTagDefaultChangeDialog(project, analysis)
            dialog.show()
            return dialog.choice
        }

        /**
         * Lets [answer] answer [ask] instead of the dialog until [disposable] is disposed.
         */
        @TestOnly
        fun answerInTests(disposable: Disposable, answer: (AsnTagDefaultAnalysis) -> AsnTagDefaultChoice) {
            testAnswer = answer
            Disposer.register(disposable) { testAnswer = null }
        }

        /**
         * The lines of the dialog text (HTML, the numbers in bold): the new tag default together with the first
         * change in one line, then one line for each further kind of change - the tags and component lists whose
         * meaning changes.
         */
        fun messageLinesOf(analysis: AsnTagDefaultAnalysis): List<String> {
            val target = analysis.target?.let { AsnBundle.message("dialog.tag-default.target", it.phrase) }
                ?: AsnBundle.message("dialog.tag-default.target.none")
            val changes = buildList {
                analysis.tagsChangingMode.size.takeIf { it > 0 }
                    ?.let { add(AsnBundle.message("dialog.tag-default.tags", it)) }
                analysis.listsLosingAutomaticTags.size.takeIf { it > 0 }
                    ?.let { add(AsnBundle.message("dialog.tag-default.lists.lose", it)) }
                analysis.listsGainingAutomaticTags.size.takeIf { it > 0 }
                    ?.let { add(AsnBundle.message("dialog.tag-default.lists.gain", it)) }
            }
            if (changes.isEmpty()) return listOf(target)
            return listOf("$target ${changes.first()}") + changes.drop(1)
        }
    }
}
