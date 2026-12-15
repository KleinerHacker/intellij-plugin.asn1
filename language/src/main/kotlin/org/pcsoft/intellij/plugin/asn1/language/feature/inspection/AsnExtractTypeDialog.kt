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
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.util.Disposer
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.panel
import org.jetbrains.annotations.TestOnly
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import javax.swing.JComponent

/**
 * Asks, when a type is extracted ([AsnExtractTypeSupport]) and the module writes the same type in more places, whether
 * these places are replaced by the new type as well: the places that write exactly the same type
 * ([identicalCheckBox]) and the places that write the type with further tags or constraints ([completeCheckBox],
 * whose tooltip explains the difference). A checkbox is shown only if there are places of its kind; the state of a
 * shown checkbox is remembered.
 *
 * @param project The project the dialog belongs to.
 * @property identicalCount The number of places that write exactly the same type.
 * @property completeCount The number of places that write the type with further tags or constraints.
 */
class AsnExtractTypeDialog(
    project: Project,
    val identicalCount: Int,
    val completeCount: Int,
) : DialogWrapper(project) {
    /**
     * The checkbox to replace the places that write exactly the same type, initially in its remembered state.
     */
    val identicalCheckBox = JBCheckBox(
        AsnBundle.message("dialog.extract-type.identical", identicalCount),
        rememberedReplaceIdentical,
    )

    /**
     * The checkbox to replace the places that write the type with further tags or constraints, initially in its
     * remembered state; its tooltip explains what is replaced and what stays.
     */
    val completeCheckBox = JBCheckBox(
        AsnBundle.message("dialog.extract-type.complete", completeCount),
        rememberedReplaceComplete,
    ).apply { toolTipText = AsnBundle.message("dialog.extract-type.complete.tooltip") }

    /**
     * What the user chose; `null` until OK is pressed, and after cancel.
     */
    var choice: AsnExtractTypeChoice? = null
        private set

    init {
        title = AsnBundle.message("dialog.extract-type.title")
        init()
    }

    /**
     * The checkbox of each kind of place that exists.
     */
    override fun createCenterPanel(): JComponent = panel {
        if (identicalCount > 0) row { cell(identicalCheckBox) }
        if (completeCount > 0) row { cell(completeCheckBox) }
    }

    /**
     * The OK button chooses what the checkboxes show ([choose]).
     */
    override fun doOKAction() = choose()

    /**
     * Chooses what the shown checkboxes say (a checkbox that is not shown never replaces), remembers the state of the
     * shown ones and closes the dialog.
     */
    fun choose() {
        if (identicalCount > 0) rememberedReplaceIdentical = identicalCheckBox.isSelected
        if (completeCount > 0) rememberedReplaceComplete = completeCheckBox.isSelected
        choice = AsnExtractTypeChoice(
            replaceIdentical = identicalCount > 0 && identicalCheckBox.isSelected,
            replaceComplete = completeCount > 0 && completeCheckBox.isSelected,
        )
        close(OK_EXIT_CODE)
    }

    /**
     * Shows the dialog and the answer to it, together with the hook that answers in tests.
     */
    companion object {
        private const val IDENTICAL_KEY = "org.pcsoft.intellij.plugin.asn1.extractType.replaceIdentical"
        private const val COMPLETE_KEY = "org.pcsoft.intellij.plugin.asn1.extractType.replaceComplete"

        private var testAnswer: ((Int, Int) -> AsnExtractTypeChoice?)? = null

        /**
         * Whether the checkbox for identical places was selected the last time it was shown; `true` at first.
         */
        var rememberedReplaceIdentical: Boolean
            get() = PropertiesComponent.getInstance().getBoolean(IDENTICAL_KEY, true)
            set(value) = PropertiesComponent.getInstance().setValue(IDENTICAL_KEY, value, true)

        /**
         * Whether the checkbox for complete types was selected the last time it was shown; `false` at first.
         */
        var rememberedReplaceComplete: Boolean
            get() = PropertiesComponent.getInstance().getBoolean(COMPLETE_KEY, false)
            set(value) = PropertiesComponent.getInstance().setValue(COMPLETE_KEY, value, false)

        /**
         * Asks the user which of the places are replaced, [identicalCount] places that write exactly the same type and
         * [completeCount] that write it with further tags or constraints; `null` if the user cancels, which cancels the
         * extraction. The answer of the hook set by [answerInTests] if there is one; in the unit test mode without a
         * hook the remembered states, so no dialog blocks a test.
         */
        fun ask(project: Project, identicalCount: Int, completeCount: Int): AsnExtractTypeChoice? {
            testAnswer?.let { return it(identicalCount, completeCount) }
            if (ApplicationManager.getApplication().isUnitTestMode) {
                return AsnExtractTypeChoice(
                    replaceIdentical = identicalCount > 0 && rememberedReplaceIdentical,
                    replaceComplete = completeCount > 0 && rememberedReplaceComplete,
                )
            }
            val dialog = AsnExtractTypeDialog(project, identicalCount, completeCount)
            dialog.show()
            return dialog.choice
        }

        /**
         * Lets [answer] answer [ask] (with the numbers of places of both kinds) instead of the dialog until
         * [disposable] is disposed.
         */
        @TestOnly
        fun answerInTests(disposable: Disposable, answer: (Int, Int) -> AsnExtractTypeChoice?) {
            testAnswer = answer
            Disposer.register(disposable) { testAnswer = null }
        }
    }
}
