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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import org.pcsoft.intellij.plugin.asn1.language.parser.AsnSyntaxHighlighter

/**
 * Tests for [AsnColorSettingsPage].
 */
class AsnColorSettingsPageTest : BasePlatformTestCase() {
    private val page = AsnColorSettingsPage()

    /**
     * Use case: the page is shown in the color settings dialog.
     * Expected: it has a name, the file icon and the ASN.1 highlighter.
     */
    fun testPageDescribesAsn1() {
        assertFalse(page.displayName.isBlank())
        assertSame(AsnIcons.FILE, page.icon)
        assertTrue(page.highlighter is AsnSyntaxHighlighter)
        assertEquals(0, page.colorDescriptors.size)
    }

    /**
     * Use case: the user wants to change a color of the ASN.1 language.
     * Expected: every highlighting key is listed once, in the order of its group, with a readable name; the
     * assignment operator has no key of its own any more.
     */
    fun testEveryKeyIsListed() {
        val keys = page.attributeDescriptors.map { it.key }
        assertEquals(
            listOf(
                AsnSyntaxHighlighter.KEYWORD,
                AsnSyntaxHighlighter.NUMBER, AsnSyntaxHighlighter.STRING, AsnSyntaxHighlighter.VALID_STRING_ESCAPE,
                AsnSyntaxHighlighter.LINE_COMMENT, AsnSyntaxHighlighter.BLOCK_COMMENT, AsnSyntaxHighlighter.DOC_COMMENT,
                AsnSyntaxHighlighter.DOC_COMMENT_TAG, AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE,
                AsnSyntaxHighlighter.DOC_COMMENT_BOLD, AsnSyntaxHighlighter.DOC_COMMENT_ITALIC,
                AsnSyntaxHighlighter.DOC_COMMENT_STRIKETHROUGH, AsnSyntaxHighlighter.DOC_COMMENT_CODE,
                AsnSyntaxHighlighter.DOC_COMMENT_LINK,
                AsnSyntaxHighlighter.OPERATOR, AsnSyntaxHighlighter.BRACES, AsnSyntaxHighlighter.COMMA,
                AsnSyntaxHighlighter.MODULE_NAME, AsnSyntaxHighlighter.OID_ARC_NAME, AsnSyntaxHighlighter.VALUE_NAME,
                AsnSyntaxHighlighter.TYPE_NAME, AsnSyntaxHighlighter.CLASS_NAME, AsnSyntaxHighlighter.FIELD_NAME,
                AsnSyntaxHighlighter.TYPE_FIELD_NAME, AsnSyntaxHighlighter.OBJECT_NAME, AsnSyntaxHighlighter.OBJECT_SET_NAME,
                AsnSyntaxHighlighter.CONSTANT_NAME,
                AsnSyntaxHighlighter.BAD_CHARACTER, AsnSyntaxHighlighter.UNRESOLVED_REFERENCE,
                AsnSyntaxHighlighter.UNUSED_DECLARATION,
            ),
            keys,
        )
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(page.attributeDescriptors.none { it.displayName.isBlank() })
    }

    /**
     * Use case: the user changes the color of an information object class.
     * Expected: the class has its own entry (not the one of the type assignments) with its own tag in the demo text,
     * and its own name in the group "Names".
     */
    fun testClassHasItsOwnEntryAndTag() {
        val tags = page.additionalHighlightingTagToDescriptorMap

        assertSame(AsnSyntaxHighlighter.CLASS_NAME, tags["class"])
        assertNotSame(AsnSyntaxHighlighter.TYPE_NAME, AsnSyntaxHighlighter.CLASS_NAME)
        assertEquals(
            "Names//Information object class name and reference",
            page.attributeDescriptors.first { it.key == AsnSyntaxHighlighter.CLASS_NAME }.displayName,
        )
    }

    /**
     * Use case: the color settings show the highlightings as a tree of groups, not as one long list.
     * Expected: only the keyword stands alone; every other entry is written as `Group//Name`, so the platform shows
     * it below its group; the groups are the five of the page.
     */
    fun testEntriesAreGrouped() {
        val names = page.attributeDescriptors.associate { it.key to it.displayName }

        assertFalse(names.getValue(AsnSyntaxHighlighter.KEYWORD).contains("//"))
        val grouped = names.filterKeys { it != AsnSyntaxHighlighter.KEYWORD }.values
        for (name in grouped) {
            val parts = name.split("//")
            assertEquals(name, 2, parts.size)
            assertTrue(name, parts.none { it.isBlank() })
        }
        assertEquals(
            setOf("Literals", "Comments", "Operators and punctuation", "Names", "Errors and hints"),
            grouped.map { it.substringBefore("//") }.toSet(),
        )
    }

    /**
     * Use case: the names of the entries are shown in a dialog, where an ampersand marks a mnemonic and is not drawn.
     * Expected: no name of the page contains an ampersand, so none is shown wrongly.
     */
    fun testNamesContainNoAmpersand() {
        assertTrue(page.attributeDescriptors.none { it.displayName.contains('&') })
        assertEquals("Names//Class type field name and reference", page.attributeDescriptors
            .first { it.key == AsnSyntaxHighlighter.TYPE_FIELD_NAME }.displayName)
    }

    /**
     * Use case: the preview of the color settings.
     * Expected: the demo text carries the tags for the colors set by the annotator and maps them to their keys.
     */
    fun testDemoTextAndTags() {
        val tags = page.additionalHighlightingTagToDescriptorMap
        assertSame(AsnSyntaxHighlighter.MODULE_NAME, tags["module"])
        assertSame(AsnSyntaxHighlighter.OID_ARC_NAME, tags["arc"])
        assertSame(AsnSyntaxHighlighter.VALUE_NAME, tags["value"])
        assertSame(AsnSyntaxHighlighter.TYPE_NAME, tags["type"])
        assertSame(AsnSyntaxHighlighter.FIELD_NAME, tags["field"])
        assertSame(AsnSyntaxHighlighter.CONSTANT_NAME, tags["constant"])
        assertSame(AsnSyntaxHighlighter.STRING, tags["string"])
        assertSame(AsnSyntaxHighlighter.VALID_STRING_ESCAPE, tags["escape"])
        tags.keys.forEach { assertTrue(page.demoText.contains("<$it>")) }
    }
}
