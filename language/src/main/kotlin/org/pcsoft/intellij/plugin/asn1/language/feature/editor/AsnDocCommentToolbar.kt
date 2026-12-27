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

import com.intellij.codeInsight.lookup.LookupManager
import com.intellij.codeInsight.lookup.LookupManagerListener
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionGroup
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.RangeMarker
import com.intellij.openapi.editor.event.CaretEvent
import com.intellij.openapi.editor.event.CaretListener
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.editor.event.SelectionEvent
import com.intellij.openapi.editor.event.SelectionListener
import com.intellij.openapi.editor.event.VisibleAreaListener
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.editor.ex.util.EditorUtil
import com.intellij.openapi.util.Condition
import com.intellij.openapi.util.Key
import com.intellij.ui.HintHint
import com.intellij.ui.JBColor
import com.intellij.ui.LightweightHint
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import java.awt.event.ContainerAdapter
import java.awt.event.ContainerEvent
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.SwingUtilities

/** The id of the group of the formatting actions, see the descriptor. */
private const val FORMATTING_GROUP = "ASN1.DocComment.Formatting"

private const val TOOLBAR_PLACE = "ASN1DocComment"

/**
 * The formatting toolbar of one editor. It stands above the line of the caret, or of the start of the selection, as long
 * as that is inside a documentation comment, and never takes the focus. Escape hides it until the caret leaves the
 * comment.
 */
class AsnDocCommentToolbar private constructor(private val editor: EditorEx) : Disposable {
    private var hint: LightweightHint? = null
    private var component: JComponent? = null
    private var dismissed: RangeMarker? = null
    private var pending = false
    private val showingListener = HierarchyListener { event ->
        if (event.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L) schedule()
    }

    /**
     * The offset at whose line the toolbar is to stand, `null` if it is not to be shown: outside of a documentation
     * comment, in a read only editor or after Escape.
     */
    fun targetOffset(): Int? {
        if (editor.isViewer || !editor.document.isWritable) return null
        val comment = AsnDocCommentLocator.commentAt(editor)
        if (comment == null) {
            forgetDismissal()
            return null
        }
        dismissed?.let { marker ->
            if (marker.isValid && marker.startOffset == comment.startOffset) return null
            forgetDismissal()
        }
        val selection = editor.selectionModel
        return if (selection.hasSelection()) selection.selectionStart else editor.caretModel.offset
    }

    /** Hides the toolbar until the caret leaves the comment it stands in. */
    fun dismiss() {
        val comment = AsnDocCommentLocator.commentAt(editor) ?: return
        forgetDismissal()
        dismissed = editor.document.createRangeMarker(comment)
        hide()
    }

    /** Removes the toolbar together with its editor. */
    override fun dispose() {
        editor.contentComponent.removeHierarchyListener(showingListener)
        forgetDismissal()
        hide()
        editor.putUserData(KEY, null)
    }

    private fun forgetDismissal() {
        dismissed?.dispose()
        dismissed = null
    }

    private fun listen() {
        editor.caretModel.addCaretListener(object : CaretListener {
            override fun caretPositionChanged(event: CaretEvent) = schedule()
        }, this)
        editor.selectionModel.addSelectionListener(object : SelectionListener {
            override fun selectionChanged(e: SelectionEvent) = schedule()
        }, this)
        editor.document.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) = schedule()
        }, this)
        editor.scrollingModel.addVisibleAreaListener(VisibleAreaListener { schedule() }, this)
        editor.contentComponent.addHierarchyListener(showingListener)
        editor.project?.messageBus?.connect(this)
            ?.subscribe(LookupManagerListener.TOPIC, LookupManagerListener { _, _ -> schedule() })
    }

    /** Updates the toolbar once the current change of the editor is through. */
    private fun schedule() {
        if (pending) return
        pending = true
        ApplicationManager.getApplication().invokeLater(
            {
                pending = false
                refresh()
            },
            ModalityState.stateForComponent(editor.component),
            Condition<Any?> { editor.isDisposed },
        )
    }

    private fun refresh() {
        val content = editor.contentComponent
        val layeredPane = content.rootPane?.layeredPane
        if (layeredPane == null || !content.isShowing) return hide()
        val offset = targetOffset() ?: return hide()
        if (LookupManager.getActiveLookup(editor) != null) return hide()
        val toolbar = component ?: createComponent()?.also { component = it } ?: return
        val anchor = editor.offsetToXY(offset)
        val point = place(anchor, editor.lineHeight, toolbar.preferredSize, editor.scrollingModel.visibleArea)
            ?: return hide()
        val target = SwingUtilities.convertPoint(content, point, layeredPane)

        val current = hint
        if (current != null && current.isVisible) {
            current.pack()
            current.updateLocation(target.x, target.y)
        } else {
            val shown = LightweightHint(toolbar)
            hint = shown
            shown.show(layeredPane, target.x, target.y, content, HintHint(content, point))
        }
    }

    private fun hide() {
        hint?.hide()
        hint = null
    }

    private fun createComponent(): JComponent? {
        val actions = ActionManager.getInstance()
        val group = actions.getAction(FORMATTING_GROUP) as? ActionGroup ?: return null
        val toolbar = actions.createActionToolbar(TOOLBAR_PLACE, group, true)
        toolbar.targetComponent = editor.contentComponent
        // The buttons are added after their first update; only then the size is known.
        toolbar.component.addContainerListener(object : ContainerAdapter() {
            override fun componentAdded(e: ContainerEvent) = schedule()
        })
        return JPanel(BorderLayout()).apply {
            border = JBUI.Borders.customLine(JBColor.border(), 1)
            add(toolbar.component, BorderLayout.CENTER)
        }
    }

    /** The toolbars of the editors. */
    companion object {
        private val KEY = Key.create<AsnDocCommentToolbar>("asn1.doc.comment.toolbar")

        /** Gives [editor] its toolbar, which lives as long as the editor. */
        fun install(editor: EditorEx) {
            val toolbar = AsnDocCommentToolbar(editor)
            editor.putUserData(KEY, toolbar)
            EditorUtil.disposeWithEditor(editor, toolbar)
            toolbar.listen()
        }

        /** The toolbar of [editor], `null` if it has none. */
        fun of(editor: Editor): AsnDocCommentToolbar? = editor.getUserData(KEY)

        /**
         * Where a toolbar of [size] belongs for the line starting at [anchor]: above the line, below it if there is no
         * room above, inside of the [visible] area. `null` if the line is scrolled out of it.
         */
        fun place(anchor: Point, lineHeight: Int, size: Dimension, visible: Rectangle): Point? {
            if (anchor.y + lineHeight <= visible.y || anchor.y >= visible.y + visible.height) return null
            val above = anchor.y - size.height
            val y = if (above >= visible.y) above else anchor.y + lineHeight
            val x = anchor.x.coerceIn(visible.x, maxOf(visible.x, visible.x + visible.width - size.width))
            return Point(x, y)
        }
    }
}
