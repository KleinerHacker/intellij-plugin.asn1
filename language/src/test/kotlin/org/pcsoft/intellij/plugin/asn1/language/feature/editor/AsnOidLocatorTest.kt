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

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnOidLocator]: an object identifier is only found if it can be read completely and without any error.
 */
class AsnOidLocatorTest : BasePlatformTestCase() {
    private fun braces(text: String): List<PsiElement> {
        val file = myFixture.configureByText("test.asn", text)
        return PsiTreeUtil.collectElements(file) { it.node?.elementType == AsnTypes.LBRACE }.toList()
    }

    private fun module(body: String) = "Mod { iso(1) identified-organization(3) 6 } DEFINITIONS ::= BEGIN\n$body\nEND\n"

    /**
     * Use case: the identifier of a module header is edited.
     * Expected: it is found with all its arcs.
     */
    fun testModuleHeaderIsFound() {
        val location = AsnOidLocator.locate(braces(module(""))[0])!!
        assertEquals(
            listOf(AsnOidArc("iso", "1"), AsnOidArc("identified-organization", "3"), AsnOidArc(number = "6")),
            location.arcs,
        )
    }

    /**
     * Use case: a value of type OBJECT IDENTIFIER is edited.
     * Expected: it is found with all its arcs.
     */
    fun testObjectIdentifierValueIsFound() {
        val location = AsnOidLocator.locate(braces(module("id OBJECT IDENTIFIER ::= { 1 3 6 1 }"))[1])!!
        assertEquals(listOf("1", "3", "6", "1"), location.arcs.map { it.text })
    }

    /**
     * Use case: braces of a value that is no object identifier.
     * Expected: nothing is found.
     */
    fun testOtherValueIsNotFound() {
        val found = braces(module("s SEQUENCE { a INTEGER } ::= { a 1 }")).drop(1).mapNotNull { AsnOidLocator.locate(it) }
        assertTrue(found.isEmpty())
    }

    /**
     * Use case: an object identifier with an error (missing parenthesis, unknown name without number, wrong first arc).
     * Expected: nothing is found, the editor is never offered for it.
     */
    fun testObjectIdentifierWithErrorIsNotFound() {
        for (value in listOf("{ iso(1 3 }", "{ iso(1) foo }", "{ 5 3 }", "{ iso (1) 3 }", "{ }", "{ 1 3")) {
            val found = braces(module("id OBJECT IDENTIFIER ::= $value")).drop(1).mapNotNull { AsnOidLocator.locate(it) }
            assertTrue("found for $value", found.isEmpty())
        }
    }

    /**
     * Use case: a comment between the arcs cannot be written back faithfully.
     * Expected: nothing is found.
     */
    fun testCommentInsideIsNotFound() {
        val found = braces(module("id OBJECT IDENTIFIER ::= { 1 -- x\n 3 }")).drop(1).mapNotNull { AsnOidLocator.locate(it) }
        assertTrue(found.isEmpty())
    }

    /**
     * Use case: the user is typing, so the text is incomplete at any position.
     * Expected: no exception for any prefix of a complete example.
     */
    fun testEveryPrefixIsHandled() {
        val text = module("id OBJECT IDENTIFIER ::= { iso(1) 3 6 1 }")
        for (end in 0..text.length) {
            braces(text.substring(0, end)).forEach { AsnOidLocator.locate(it) }
        }
    }

    /**
     * Use case: an empty file, a comment only and an opening brace only.
     * Expected: no exception and nothing found.
     */
    fun testDegenerateFiles() {
        for (text in listOf("", "-- comment", "{")) {
            assertTrue(braces(text).mapNotNull { AsnOidLocator.locate(it) }.isEmpty())
        }
    }
}
