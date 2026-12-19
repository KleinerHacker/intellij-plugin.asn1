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

package org.pcsoft.intellij.plugin.asn1

import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for [AsnBundle].
 */
class AsnBundleTest : BasePlatformTestCase() {
    /**
     * Use case: the language shows a text, e.g. an entry of the color settings page.
     * Expected: the text is read from the shared bundle.
     */
    fun testLanguageText() {
        assertEquals("Errors and hints//Unused declaration", AsnBundle.message("color-settings.unused-declaration"))
    }

    /**
     * Use case: the structure view shows the label of one of its switches.
     * Expected: the text is read from the same shared bundle.
     */
    fun testStructureViewText() {
        assertEquals("Show Values", AsnBundle.message("structure.option.values"))
    }

    /**
     * Use case: a message names the element it is about.
     * Expected: the parameter is inserted into the text.
     */
    fun testParameter() {
        assertTrue(AsnBundle.message("annotator.value-assignment.unused", "age").contains("age"))
    }
}
