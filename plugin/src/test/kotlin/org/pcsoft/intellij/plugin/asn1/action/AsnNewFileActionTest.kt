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

package org.pcsoft.intellij.plugin.asn1.action

import com.intellij.ide.IdeView
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.LangDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiDirectory
import com.intellij.testFramework.TestActionEvent
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * Tests for [AsnNewFileAction] and [AsnNewFileDialog]: the entry is only offered for a directory, the file is
 * created from the dialog input, and the dialog couples the file name to the module name and
 * rejects invalid input.
 */
class AsnNewFileActionTest : BasePlatformTestCase() {
    private val action = AsnNewFileAction()

    private fun directory(): PsiDirectory = requireNotNull(myFixture.addFileToProject("newfile/marker.txt", "").containingDirectory)

    private fun view(directory: PsiDirectory): IdeView = object : IdeView {
        override fun getDirectories(): Array<PsiDirectory> = arrayOf(directory)
        override fun getOrChooseDirectory(): PsiDirectory = directory
    }

    private fun withDialog(directory: PsiDirectory?, body: (AsnNewFileDialog) -> Unit) {
        val dialog = AsnNewFileDialog(project, directory?.virtualFile)
        try {
            body(dialog)
        } finally {
            Disposer.dispose(dialog.disposable)
        }
    }

    /**
     * Use case: the New menu is opened on a directory, and elsewhere (no directory, no project).
     * Expected: the entry is visible with a directory and a project only.
     */
    fun testVisibleOnlyForDirectory() {
        val directory = directory()
        val withDirectory = SimpleDataContext.builder().add(CommonDataKeys.PROJECT, project).add(LangDataKeys.IDE_VIEW, view(directory)).build()
        val event = TestActionEvent.createTestEvent(action, withDirectory)
        action.update(event)
        assertTrue(event.presentation.isEnabledAndVisible)

        val withoutDirectory = SimpleDataContext.builder().add(CommonDataKeys.PROJECT, project).build()
        val other = TestActionEvent.createTestEvent(action, withoutDirectory)
        action.update(other)
        assertFalse(other.presentation.isEnabledAndVisible)
    }

    /**
     * Use case: the file is created from the input of the dialog.
     * Expected: the file exists in the directory with the generated module text.
     */
    fun testCreateFile() {
        val directory = directory()
        val text = AsnModuleTemplate.render(AsnModuleSettings("Created", tagDefault = AsnTagDefault.AUTOMATIC))
        val file = action.createFile(project, directory, "Created.asn", text)
        assertNotNull(file)
        assertEquals(text, directory.findFile("Created.asn")?.text)
    }

    /**
     * Use case: a file of the chosen name exists already.
     * Expected: nothing is created and the existing file keeps its content.
     */
    fun testExistingFileIsNotOverwritten() {
        val directory = directory()
        myFixture.addFileToProject("newfile/Existing.asn", "original")
        assertNull(action.createFile(project, directory, "Existing.asn", "new"))
        assertEquals("original", directory.findFile("Existing.asn")?.text)
    }

    /**
     * Use case: the user types a module name; the file name is derived from it, then changed by hand, then the
     * module name changes again.
     * Expected: the file name follows first and stays afterwards.
     */
    fun testFileNameFollowsModuleNameInDialog() = withDialog(directory()) { dialog ->
        dialog.moduleNameField.text = "First"
        assertEquals("First", dialog.fileNameField.value)
        dialog.fileNameField.text = "custom"
        dialog.moduleNameField.text = "Second"
        assertEquals("custom", dialog.fileNameField.value)
    }

    /**
     * Use case: the dialog is validated with invalid and valid module names and an existing target file.
     * Expected: an invalid module name and an existing file are reported, a valid input is not.
     */
    fun testDialogValidation() {
        val directory = directory()
        myFixture.addFileToProject("newfile/Taken.asn", "")
        withDialog(directory) { dialog ->
            assertNotNull(dialog.moduleNameField.validateValue())
            dialog.moduleNameField.text = "lower"
            assertNotNull(dialog.moduleNameField.validateValue())
            dialog.moduleNameField.text = "Taken"
            assertNull(dialog.moduleNameField.validateValue())
            assertNotNull(dialog.fileNameField.validateValue(dialog.extensionBox.value, directory.virtualFile))
            dialog.moduleNameField.text = "Free"
            assertNull(dialog.fileNameField.validateValue(dialog.extensionBox.value, directory.virtualFile))
            assertEquals("Free.${dialog.extensionBox.value}", dialog.fileName)
        }
    }

    /**
     * Use case: the tag default is chosen and extensibility switched on.
     * Expected: the text of the file contains both, the tag default is a single choice.
     */
    fun testDialogTextHasProperties() = withDialog(directory()) { dialog ->
        dialog.moduleNameField.text = "Props"
        dialog.tagDefaultBox.value = AsnTagDefault.IMPLICIT
        dialog.extensibilityBox.value = true
        assertTrue(dialog.text.contains("DEFINITIONS IMPLICIT TAGS EXTENSIBILITY IMPLIED ::= BEGIN"))
        dialog.tagDefaultBox.value = AsnTagDefault.EXPLICIT
        assertTrue(dialog.text.contains("EXPLICIT TAGS"))
        assertFalse(dialog.text.contains("IMPLICIT TAGS"))
    }

    private fun components(dialog: AsnNewFileDialog) = dialog.validationInfos().map { it.component }

    /**
     * Use case: the dialog is opened (module and file name are empty), then an invalid object identifier and an
     * invalid encoding reference are entered.
     * Expected: every error is attached to the box it belongs to, all at once: the module name and the file name
     * at their fields, the object identifier inside its field, the encoding reference at its field.
     */
    fun testErrorsAreShownAtTheirBoxes() = withDialog(directory()) { dialog ->
        assertEquals(listOf<Any?>(dialog.moduleNameField, dialog.fileNameField), components(dialog))

        dialog.moduleNameField.text = "Valid"
        assertTrue(dialog.validationInfos().isEmpty())

        dialog.objectIdentifierField.value = "iso("
        dialog.encodingReferenceField.text = "xer"
        val infos = dialog.validationInfos()
        assertEquals(2, infos.size)
        assertTrue(javax.swing.SwingUtilities.isDescendingFrom(infos[0].component, dialog.objectIdentifierField))
        assertSame(dialog.encodingReferenceField, infos[1].component)
        assertTrue(infos.all { it.message.isNotEmpty() })
    }

    /**
     * Use case: the user types a wrong module name, a wrong file name and a name of an existing file, and corrects
     * each by typing; the existing file is then avoided by the other extension (the choice of the extension is
     * crossed with the existing files of both extensions).
     * Expected: after every correction the error of that box is gone; an existing file is only an error for the
     * extension it exists with.
     */
    fun testTypingCorrectsErrors() {
        val directory = directory()
        myFixture.addFileToProject("newfile/Taken.asn", "")
        withDialog(directory) { dialog ->
            dialog.moduleNameField.text = "lower"
            assertEquals(listOf<Any?>(dialog.moduleNameField), components(dialog))
            dialog.moduleNameField.text = "Lower"
            assertTrue(dialog.validationInfos().isEmpty())

            dialog.fileNameField.text = "bad/name"
            assertEquals(listOf<Any?>(dialog.fileNameField), components(dialog))
            dialog.fileNameField.text = "Fine"
            assertTrue(dialog.validationInfos().isEmpty())

            dialog.extensionBox.value = "asn"
            dialog.fileNameField.text = "Taken"
            assertEquals(listOf<Any?>(dialog.fileNameField), components(dialog))
            dialog.extensionBox.value = "asn1"
            assertTrue(dialog.validationInfos().isEmpty())
            dialog.extensionBox.value = "asn"
            assertEquals(listOf<Any?>(dialog.fileNameField), components(dialog))
            dialog.fileNameField.text = "Free"
            assertTrue(dialog.validationInfos().isEmpty())

            dialog.encodingReferenceField.text = "X"
            assertTrue(dialog.validationInfos().isEmpty())
            dialog.encodingReferenceField.text = "xer"
            assertEquals(listOf<Any?>(dialog.encodingReferenceField), components(dialog))
            dialog.encodingReferenceField.text = "XER"
            assertTrue(dialog.validationInfos().isEmpty())
        }
    }

    /**
     * Use case: the preview of the dialog follows the input; it is highlighted with the highlighter of the ASN.1
     * file type, like a file in the editor.
     * Expected: the preview shows the text of the new file; the highlighter of the ASN.1 file type splits that text
     * into several kinds of tokens (keywords, names, punctuation) instead of one plain text token.
     */
    fun testPreviewIsHighlighted() = withDialog(directory()) { dialog ->
        dialog.tagDefaultBox.value = AsnTagDefault.AUTOMATIC
        dialog.moduleNameField.text = "Shown"
        val preview = dialog.previewField
        assertEquals(dialog.text, preview.text)

        val highlighter = com.intellij.openapi.editor.highlighter.EditorHighlighterFactory.getInstance()
            .createEditorHighlighter(project, org.pcsoft.intellij.plugin.asn1.language.AsnFileType)
        highlighter.setText(preview.document.immutableCharSequence)
        val iterator = highlighter.createIterator(0)
        val tokens = HashSet<Any>()
        while (!iterator.atEnd()) {
            tokens.add(iterator.tokenType)
            iterator.advance()
        }
        assertTrue("tokens: $tokens", tokens.size > 2)
    }
}
