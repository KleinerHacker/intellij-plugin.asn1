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
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Tests for [AsnIcons].
 */
class AsnIconsTest : BasePlatformTestCase() {
    private val names =
        listOf(
            "module", "value", "type", "component", "sequence", "set", "choice", "sequence-of", "set-of",
            "class", "object", "object-set", "type-field",
        )

    /**
     * Use case: the file icon is requested by the platform for every ASN.1 file.
     * Expected: the icon is loaded from the resources and has a positive size.
     */
    fun testFileIconIsLoaded() {
        assertTrue(AsnIcons.FILE.iconWidth > 0)
        assertTrue(AsnIcons.FILE.iconHeight > 0)
    }

    /**
     * Use case: the structure view requests an icon for every kind of node.
     * Expected: all icons are loaded and have a positive size.
     */
    fun testIconsAreLoaded() {
        with(AsnIcons) {
            listOf(
                MODULE, VALUE, TYPE, COMPONENT, SEQUENCE, SET, CHOICE, SEQUENCE_OF, SET_OF, CLASS, OBJECT, OBJECT_SET, TYPE_FIELD,
            ).forEach {
                assertTrue(it.iconWidth > 0)
                assertTrue(it.iconHeight > 0)
            }
        }
    }

    /**
     * Use case: the IDE runs with a light or a dark theme.
     * Expected: every icon exists in both variants as a well-formed SVG of 16 pixels.
     */
    fun testLightAndDarkVariants() {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        names.flatMap { listOf("/icons/asn1-$it.svg", "/icons/asn1-${it}_dark.svg") }.forEach { path ->
            val stream = AsnIconsTest::class.java.getResourceAsStream(path)
            assertNotNull("missing $path", stream)
            val root = stream!!.use { factory.newDocumentBuilder().parse(it).documentElement }
            assertEquals("svg", root.localName)
            assertEquals("16", root.getAttribute("width"))
            assertEquals("16", root.getAttribute("height"))
        }
    }
}
