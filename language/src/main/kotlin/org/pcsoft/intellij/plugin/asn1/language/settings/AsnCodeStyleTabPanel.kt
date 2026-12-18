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

import com.intellij.application.options.CodeStyleAbstractPanel
import com.intellij.ide.highlighter.HighlighterFactory
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.CommandProcessor
import com.intellij.openapi.editor.colors.EditorColorsScheme
import com.intellij.openapi.editor.highlighter.EditorHighlighter
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.ui.CollectionComboBoxModel
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.fields.IntegerField
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import java.awt.Component
import javax.swing.DefaultListCellRenderer
import javax.swing.JComponent
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.event.DocumentEvent
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.parser.AsnSyntaxHighlighter

/**
 * The base of the tabs of the code style page that are made for ASN.1 itself ("Module" and "Structures"). The standard
 * tabs of the IDE can show a number or a choice only for standard options; these tabs are built from controls and read
 * and write the [AsnCodeStyleSettings] directly.
 *
 * A tab is a column of controls on the left and the preview on the right, which is formatted with the current settings
 * whenever a control changes. The subclass builds the controls with [choice], [number] and [switch], which register
 * themselves: they are reset, applied and checked for a change together. The column has a margin on every side, so the
 * controls neither stick to the edge of the tab nor lie below the scroll bar.
 */
internal abstract class AsnCodeStyleTabPanel(
    currentSettings: CodeStyleSettings,
    settings: CodeStyleSettings,
) : CodeStyleAbstractPanel(AsnLanguage, currentSettings, settings) {
    /**
     * A control together with the setting it shows.
     */
    private interface BoundControl {
        /**
         * Shows the setting of [settings].
         */
        fun reset(settings: AsnCodeStyleSettings)

        /**
         * Writes the value of the control into [settings].
         */
        fun apply(settings: AsnCodeStyleSettings)

        /**
         * Whether the control shows another value than [settings].
         */
        fun isModified(settings: AsnCodeStyleSettings): Boolean
    }

    private val controls = ArrayList<BoundControl>()

    private var resetting = false

    private val root: JPanel by lazy { buildRoot() }

    /**
     * Builds the controls of the tab with [choice], [number] and [switch]; called once, when the tab is shown first.
     */
    protected abstract fun createControls(): JComponent

    /**
     * The text of the preview, formatted with the current settings. It must not depend on the state of the object: it is
     * asked while the object is created.
     */
    protected abstract fun previewSample(): String

    /**
     * The title of the tab.
     */
    protected abstract fun tabTitle(): String

    /**
     * The texts of the options of the tab, found by the search of the settings.
     */
    protected abstract fun optionTitles(): Set<String>

    /**
     * Called when the controls show the settings again, e.g. to enable or disable a control that depends on another.
     */
    protected open fun onReset() {
    }

    /**
     * A choice between the [items], shown as a list; [read] and [write] access the setting, [text] is the label of an item.
     */
    protected fun <T : Any> choice(
        items: List<T>,
        text: (T) -> String,
        read: (AsnCodeStyleSettings) -> T,
        write: (AsnCodeStyleSettings, T) -> Unit,
    ): ComboBox<T> {
        val box = ComboBox(CollectionComboBoxModel(items))
        box.renderer = object : DefaultListCellRenderer() {
            override fun getListCellRendererComponent(
                list: JList<*>?,
                value: Any?,
                index: Int,
                isSelected: Boolean,
                cellHasFocus: Boolean,
            ): Component {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus)
                setText(items.firstOrNull { it == value }?.let(text) ?: "")
                return this
            }
        }
        box.addActionListener { changed() }
        controls += object : BoundControl {
            override fun reset(settings: AsnCodeStyleSettings) {
                box.selectedItem = read(settings)
            }

            @Suppress("UNCHECKED_CAST")
            override fun apply(settings: AsnCodeStyleSettings) {
                (box.selectedItem as? T)?.let { write(settings, it) }
            }

            override fun isModified(settings: AsnCodeStyleSettings): Boolean = box.selectedItem != read(settings)
        }
        return box
    }

    /**
     * A number between [min] and [max], shown as a text field; [read] and [write] access the setting.
     */
    protected fun number(
        min: Int,
        max: Int,
        read: (AsnCodeStyleSettings) -> Int,
        write: (AsnCodeStyleSettings, Int) -> Unit,
    ): IntegerField {
        val field = IntegerField(null, min, max)
        field.columns = NUMBER_COLUMNS
        field.setCanBeEmpty(false)
        field.document.addDocumentListener(object : DocumentAdapter() {
            override fun textChanged(e: DocumentEvent) {
                changed()
            }
        })
        controls += object : BoundControl {
            override fun reset(settings: AsnCodeStyleSettings) {
                field.value = read(settings).coerceIn(min, max)
            }

            override fun apply(settings: AsnCodeStyleSettings) {
                write(settings, field.value.coerceIn(min, max))
            }

            override fun isModified(settings: AsnCodeStyleSettings): Boolean = field.value.coerceIn(min, max) != read(settings).coerceIn(min, max)
        }
        return field
    }

    /**
     * A switch with the label [text]; [read] and [write] access the setting.
     */
    protected fun switch(
        text: String,
        read: (AsnCodeStyleSettings) -> Boolean,
        write: (AsnCodeStyleSettings, Boolean) -> Unit,
    ): JBCheckBox {
        val box = JBCheckBox(text)
        box.addActionListener { changed() }
        controls += object : BoundControl {
            override fun reset(settings: AsnCodeStyleSettings) {
                box.isSelected = read(settings)
            }

            override fun apply(settings: AsnCodeStyleSettings) {
                write(settings, box.isSelected)
            }

            override fun isModified(settings: AsnCodeStyleSettings): Boolean = box.isSelected != read(settings)
        }
        return box
    }

    private fun changed() {
        if (!resetting) {
            onSomethingChanged()
        }
    }

    private fun buildRoot(): JPanel {
        val panel = JPanel(BorderLayout())
        val preview = JPanel(BorderLayout())
        installPreviewPanel(preview)
        panel.add(ScrollPaneFactory.createScrollPane(withMargin(createControls()), true), BorderLayout.WEST)
        panel.add(preview, BorderLayout.CENTER)
        addPanelToWatch(panel)
        return panel
    }

    /**
     * The [content] with a margin on every side, so it does not stick to the edge of the tab and the scroll bar of the
     * scroll pane does not lie on top of it. The right side is wider by [MARGIN_SCROLL_BAR], the scroll bar covers the
     * view instead of making room for itself.
     */
    private fun withMargin(content: JComponent): JComponent {
        val wrapper = JPanel(BorderLayout())
        wrapper.border = JBUI.Borders.empty(MARGIN_VERTICAL, MARGIN_HORIZONTAL, MARGIN_VERTICAL, MARGIN_HORIZONTAL + MARGIN_SCROLL_BAR)
        wrapper.add(content, BorderLayout.NORTH)
        return wrapper
    }

    /**
     * The custom settings of [settings]; builds the controls first, so they are all registered.
     */
    private fun custom(settings: CodeStyleSettings): AsnCodeStyleSettings {
        getPanel()
        return settings.getCustomSettings(AsnCodeStyleSettings::class.java)
    }

    /**
     * The panel of the tab: the controls and the preview.
     */
    override fun getPanel(): JComponent = root

    /**
     * Writes the values of the controls into [settings].
     */
    override fun apply(settings: CodeStyleSettings) {
        val custom = custom(settings)
        controls.forEach { it.apply(custom) }
    }

    /**
     * Whether a control shows another value than [settings].
     */
    override fun isModified(settings: CodeStyleSettings): Boolean {
        val custom = custom(settings)
        return controls.any { it.isModified(custom) }
    }

    /**
     * Shows the values of [settings] in the controls.
     */
    override fun resetImpl(settings: CodeStyleSettings) {
        val custom = custom(settings)
        resetting = true
        try {
            controls.forEach { it.reset(custom) }
            onReset()
        } finally {
            resetting = false
        }
    }

    /**
     * The options of the tab for the search of the settings.
     */
    override fun processListOptions(): Set<String> = optionTitles()

    /**
     * The title of the tab.
     */
    override fun getTabTitle(): String = tabTitle()

    /**
     * The text of the preview.
     */
    override fun getPreviewText(): String = previewSample()

    /**
     * The right margin of the preview: the one of the code style, which the layout "wrap if it does not fit" depends on.
     */
    override fun getRightMargin(): Int = getSettings().getRightMargin(AsnLanguage)

    /**
     * The file type of the preview: ASN.1.
     */
    override fun getFileType(): FileType = AsnFileType

    /**
     * The highlighter of the preview: the one of ASN.1.
     */
    override fun createHighlighter(scheme: EditorColorsScheme): EditorHighlighter =
        HighlighterFactory.createHighlighter(AsnSyntaxHighlighter(), scheme)

    /**
     * Formats the text of the preview with the current settings, in the document of the file.
     */
    override fun doReformat(project: Project, psiFile: PsiFile): PsiFile {
        val text = psiFile.text
        val manager = PsiDocumentManager.getInstance(project)
        val document = manager.getDocument(psiFile)
        CommandProcessor.getInstance().executeCommand(project, {
            ApplicationManager.getApplication().runWriteAction {
                if (document != null) {
                    document.replaceString(0, document.textLength, text)
                    manager.commitDocument(document)
                }
                CodeStyleManager.getInstance(project).reformat(psiFile)
            }
        }, "", "")
        if (document != null) {
            manager.commitDocument(document)
        }
        return psiFile
    }

    internal companion object {
        /**
         * The width of the text field of a number, in characters.
         */
        const val NUMBER_COLUMNS = 4

        /**
         * The margin above and below the controls, in pixels (scaled by the IDE).
         */
        const val MARGIN_VERTICAL = 8

        /**
         * The margin left of the controls and, plus [MARGIN_SCROLL_BAR], right of them, in pixels (scaled by the IDE).
         */
        const val MARGIN_HORIZONTAL = 12

        /**
         * The width added to the right margin for the scroll bar, which lies on top of the controls, in pixels (scaled by
         * the IDE).
         */
        const val MARGIN_SCROLL_BAR = 12
    }
}
