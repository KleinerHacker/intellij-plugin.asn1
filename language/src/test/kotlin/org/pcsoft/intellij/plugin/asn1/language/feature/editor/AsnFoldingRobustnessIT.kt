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

/**
 * Integration tests running the folding over every intermediate state of a text typed character by character.
 */
class AsnFoldingRobustnessIT : BasePlatformTestCase() {
    private val example = """
        Test DEFINITIONS ::= BEGIN
          a SEQUENCE {
            name UTF8String,
            address SET {
              kind CHOICE {
                home NULL,
                work NULL
              }
            }
          } ::= { }
          l SEQUENCE OF SEQUENCE {
            x INTEGER
          } ::= {
            {
              x 1
            },
            { x 2 }
          }
        END
    """.trimIndent()

    /**
     * Use case: the example is typed character by character, each state is opened in the editor.
     * Expected: the folding never fails, and every region lies inside the text, is not empty and does not cross
     * the boundary of another region.
     */
    fun testEveryPrefixFolds() {
        for (length in 0..example.length) {
            val text = example.substring(0, length)
            myFixture.configureByText("test.asn", text)
            val descriptors = AsnFoldingBuilder().buildFoldRegions(myFixture.file, myFixture.editor.document, false)
            if (length == example.length) assertEquals("complete example", 7, descriptors.size)
            for (descriptor in descriptors) {
                val range = descriptor.range
                assertTrue("empty or outside at $length", range.startOffset < range.endOffset && range.endOffset <= text.length)
            }
            for (a in descriptors) for (b in descriptors) {
                val crossing = a.range.startOffset < b.range.startOffset && b.range.startOffset < a.range.endOffset &&
                    a.range.endOffset < b.range.endOffset
                assertFalse("crossing regions at $length", crossing)
            }
        }
    }

    /**
     * Use case: texts which are not a module at all, or broken in the middle of a comment.
     * Expected: the folding does not fail.
     */
    fun testBrokenTexts() {
        for (text in listOf("", "{", "}", "BEGIN", "END", "-- comment", "/* open", "M DEFINITIONS ::= BEGIN /* open", "{{{\n}}}")) {
            myFixture.configureByText("test.asn", text)
            AsnFoldingBuilder().buildFoldRegions(myFixture.file, myFixture.editor.document, false)
        }
    }
}
