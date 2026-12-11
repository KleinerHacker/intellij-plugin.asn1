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
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.LangDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.TestDialog
import com.intellij.openapi.ui.TestDialogManager
import com.intellij.psi.PsiDirectory
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import java.awt.datatransfer.StringSelection

/**
 * Tests for [AsnFilePasteProvider]: ASN.1 text pasted into a directory of the project view becomes one file per
 * module definition, named like the module; conflicts are reported as error and create nothing.
 */
class AsnFilePasteProviderTest : BasePlatformTestCase() {
    private val provider = AsnFilePasteProvider()
    private var errorMessage: String? = null

    override fun setUp() {
        super.setUp()
        TestDialogManager.setTestDialog { message ->
            errorMessage = message
            Messages.OK
        }
    }

    override fun tearDown() {
        try {
            TestDialogManager.setTestDialog(TestDialog.DEFAULT)
        } finally {
            super.tearDown()
        }
    }

    private fun directory(): PsiDirectory {
        val marker = myFixture.addFileToProject("paste/marker.txt", "")
        return requireNotNull(marker.containingDirectory)
    }

    private fun view(directory: PsiDirectory): IdeView = object : IdeView {
        override fun getDirectories(): Array<PsiDirectory> = arrayOf(directory)
        override fun getOrChooseDirectory(): PsiDirectory = directory
    }

    private fun context(directory: PsiDirectory?, withProject: Boolean = true): DataContext {
        val builder = SimpleDataContext.builder()
        if (withProject) builder.add(CommonDataKeys.PROJECT, project)
        if (directory != null) builder.add(LangDataKeys.IDE_VIEW, view(directory))
        return builder.build()
    }

    private fun copy(text: String) {
        CopyPasteManager.getInstance().setContents(StringSelection(text))
    }

    private fun textOf(directory: PsiDirectory, fileName: String): String? = directory.findFile(fileName)?.text

    /**
     * Use case: a single module with a leading comment is pasted into a directory.
     * Expected: paste is enabled; one file named like the module holds the whole text, the file is opened.
     */
    fun testSingleModuleBecomesOneFile() {
        val directory = directory()
        copy("-- header\nMyModule DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\nEND\n\n")
        val context = context(directory)

        assertTrue(provider.isPasteEnabled(context))
        assertTrue(provider.isPastePossible(context))
        provider.performPaste(context)

        assertEquals("-- header\nMyModule DEFINITIONS ::= BEGIN\n    a INTEGER ::= 1\nEND\n", textOf(directory, "MyModule.asn"))
        assertTrue(FileEditorManager.getInstance(project).openFiles.any { it.name == "MyModule.asn" })
        assertNull(errorMessage)
    }

    /**
     * Use case: a module with a definitive identifier in number form and a tag default, spread over several lines
     * (as reported from the IDE).
     * Expected: paste is enabled and one file named like the module holds the whole text.
     */
    fun testModuleWithHeaderDefaultsBecomesOneFile() {
        val directory = directory()
        val text = "Implicit-Module { 1 3 6 }\nDEFINITIONS IMPLICIT TAGS\n::= BEGIN\nEND"
        copy(text)
        val context = context(directory)

        assertTrue(provider.isPasteEnabled(context))
        provider.performPaste(context)

        assertEquals("$text\n", textOf(directory, "Implicit-Module.asn"))
    }

    /**
     * Use case: Java or Kotlin source code is in the clipboard; its first word parses as a (lower case) module name.
     * Expected: paste is not enabled, the text has no `DEFINITIONS` keyword; the Java and Kotlin providers handle it.
     */
    fun testJavaAndKotlinCodeIsNotPasted() {
        val directory = directory()
        for (text in listOf("public class Foo {\n}\n", "package a\n\nfun main() {\n}\n", "Foo { 1 }")) {
            copy(text)
            assertFalse("Enabled for: $text", provider.isPasteEnabled(context(directory)))
        }
    }

    /**
     * Use case: three modules with comments between them and a comment behind the last one.
     * Expected: three files; a comment in front of a module goes with that module, the trailing one with the last.
     */
    fun testSeveralModulesBecomeOneFileEach() {
        val directory = directory()
        copy("A DEFINITIONS ::= BEGIN END\n-- about B\nB DEFINITIONS ::= BEGIN END\n\nC DEFINITIONS ::= BEGIN END\n-- end\n")
        provider.performPaste(context(directory))

        assertEquals("A DEFINITIONS ::= BEGIN END\n", textOf(directory, "A.asn"))
        assertEquals("-- about B\nB DEFINITIONS ::= BEGIN END\n", textOf(directory, "B.asn"))
        assertEquals("C DEFINITIONS ::= BEGIN END\n-- end\n", textOf(directory, "C.asn"))
    }

    /**
     * Use case: Windows line endings in the clipboard text.
     * Expected: the created file uses plain line feeds.
     */
    fun testLineSeparatorsAreConverted() {
        val directory = directory()
        copy("A DEFINITIONS ::= BEGIN\r\nEND\r\n")
        provider.performPaste(context(directory))

        assertEquals("A DEFINITIONS ::= BEGIN\nEND\n", textOf(directory, "A.asn"))
    }

    /**
     * Use case: a file named like one of the pasted modules already exists in the directory.
     * Expected: an error naming the file is shown and no file at all is created, not even for the other modules.
     */
    fun testExistingFileCancelsThePaste() {
        val directory = directory()
        myFixture.addFileToProject("paste/B.asn", "B DEFINITIONS ::= BEGIN END")
        copy("A DEFINITIONS ::= BEGIN END\nB DEFINITIONS ::= BEGIN END")
        provider.performPaste(context(directory))

        assertEquals(AsnBundle.message("paste.error.file-exists", "B.asn"), errorMessage)
        assertNull(directory.findFile("A.asn"))
        assertEquals("B DEFINITIONS ::= BEGIN END", textOf(directory, "B.asn"))
    }

    /**
     * Use case: the pasted text holds two modules with the same name.
     * Expected: an error naming the module is shown and no file is created.
     */
    fun testDuplicateModuleNameCancelsThePaste() {
        val directory = directory()
        copy("A DEFINITIONS ::= BEGIN END\nA DEFINITIONS ::= BEGIN END")
        provider.performPaste(context(directory))

        assertEquals(AsnBundle.message("paste.error.duplicate-module", "A"), errorMessage)
        assertNull(directory.findFile("A.asn"))
    }

    /**
     * Use case: clipboard text without a module definition - empty, plain prose, a comment only, an opening brace,
     * text ending inside a comment.
     * Expected: paste is not enabled, so the IDE's own paste handling applies.
     */
    fun testTextWithoutModuleIsNotPasted() {
        val directory = directory()
        for (text in listOf("", "-- comment only", "{", "/* open comment", "DEFINITIONS ::= BEGIN END")) {
            copy(text)
            assertFalse("Enabled for: $text", provider.isPasteEnabled(context(directory)))
        }
    }

    /**
     * Use case: every prefix of a module definition is in the clipboard.
     * Expected: no exception; once the `DEFINITIONS` keyword is typed, the text counts as one module of that name,
     * before that as no module.
     */
    fun testIncompleteTextDoesNotFail() {
        val complete = "Abc DEFINITIONS ::= BEGIN a INTEGER ::= 1 END"
        val withKeyword = "Abc DEFINITIONS".length
        for (length in 0..complete.length) {
            val modules = provider.split(project, complete.substring(0, length)).map { it.name }
            assertEquals(complete.substring(0, length), if (length >= withKeyword) listOf("Abc") else emptyList(), modules)
        }
    }

    /**
     * Use case: module text in the clipboard, but no target directory or no project in the context.
     * Expected: paste is not enabled.
     */
    fun testMissingViewOrProjectDisablesPaste() {
        val directory = directory()
        copy("A DEFINITIONS ::= BEGIN END")

        assertFalse(provider.isPasteEnabled(context(null)))
        assertFalse(provider.isPasteEnabled(context(directory, withProject = false)))
    }
}
