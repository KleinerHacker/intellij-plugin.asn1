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

import com.intellij.application.options.CodeStyle
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.jdom.Element

/**
 * Tests for the five switches that align the elements of a wrapped list in columns: their defaults, their mapping to
 * the groups of lists and their storage in the settings file.
 */
class AsnAlignSettingsTest : BasePlatformTestCase() {
    /**
     * Use case: the code style settings of a project that has not been changed.
     * Expected: structures, classes and both notations of the objects are aligned, `WITH COMPONENTS` is not.
     */
    fun testDefaults() {
        val custom = CodeStyle.getSettings(project).getCustomSettings(AsnCodeStyleSettings::class.java)

        assertTrue(custom.ALIGN_STRUCTURES)
        assertTrue(custom.ALIGN_CLASSES)
        assertTrue(custom.ALIGN_OBJECT_RAW)
        assertTrue(custom.ALIGN_OBJECT_SYNTAX)
        assertFalse(custom.ALIGN_WITH_COMPONENTS)
    }

    /**
     * Use case: the formatter asks for the switch of every group of lists.
     * Expected: each switch answers for its own groups, the groups whose elements are single words are never aligned.
     */
    fun testSwitchesAnswerForTheirGroups() {
        val custom = AsnCodeStyleSettings(CodeStyle.createTestSettings(null))
        custom.ALIGN_STRUCTURES = false
        custom.ALIGN_CLASSES = true
        custom.ALIGN_OBJECT_RAW = false
        custom.ALIGN_OBJECT_SYNTAX = true
        custom.ALIGN_WITH_COMPONENTS = true

        assertFalse(custom.alignInColumns(AsnListGroup.OBJECT_RAW))
        assertTrue(custom.alignInColumns(AsnListGroup.OBJECT_SYNTAX))
        assertFalse(custom.alignInColumns(AsnListGroup.STRUCTURE_TYPE))
        assertFalse(custom.alignInColumns(AsnListGroup.STRUCTURE_VALUE))
        assertTrue(custom.alignInColumns(AsnListGroup.CLASS_TYPE))
        assertTrue(custom.alignInColumns(AsnListGroup.WITH_SYNTAX))
        assertTrue(custom.alignInColumns(AsnListGroup.WITH_COMPONENTS))
        for (group in listOf(AsnListGroup.ENUMERATED_TYPE, AsnListGroup.BIT_STRING_TYPE, AsnListGroup.BIT_STRING_VALUE, AsnListGroup.OID_VALUE)) {
            assertFalse(group.name, custom.alignInColumns(group))
        }

        custom.ALIGN_OBJECT_RAW = true
        custom.ALIGN_OBJECT_SYNTAX = false
        assertTrue(custom.alignInColumns(AsnListGroup.OBJECT_RAW))
        assertFalse(custom.alignInColumns(AsnListGroup.OBJECT_SYNTAX))
    }

    /**
     * Use case: changed switches are saved to the settings file and read again.
     * Expected: every switch has its changed value after reading, the two notations of the objects independently.
     */
    fun testSwitchesAreWrittenAndRead() {
        val container = CodeStyle.createTestSettings(null)
        val changed = AsnCodeStyleSettings(container)
        changed.ALIGN_STRUCTURES = false
        changed.ALIGN_CLASSES = false
        changed.ALIGN_OBJECT_RAW = false
        changed.ALIGN_OBJECT_SYNTAX = true
        changed.ALIGN_WITH_COMPONENTS = true
        val element = Element("code_scheme")

        changed.writeExternal(element, AsnCodeStyleSettings(container))
        val read = AsnCodeStyleSettings(container)
        read.readExternal(element)

        assertFalse(read.ALIGN_STRUCTURES)
        assertFalse(read.ALIGN_CLASSES)
        assertFalse(read.ALIGN_OBJECT_RAW)
        assertTrue(read.ALIGN_OBJECT_SYNTAX)
        assertTrue(read.ALIGN_WITH_COMPONENTS)
    }
}
