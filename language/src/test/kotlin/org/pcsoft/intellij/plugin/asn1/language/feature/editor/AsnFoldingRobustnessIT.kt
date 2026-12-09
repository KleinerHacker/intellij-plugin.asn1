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
import org.pcsoft.intellij.plugin.asn1.language.feature.structure.AsnFoldingBuilder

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
          o OBJECT IDENTIFIER ::= {
            iso(1)
            3
          }
          s BIT STRING { urgent(0), active(1) } ::= {
            urgent,
            active
          }
          b BIT STRING {
            urgent(0),
            active(1)
          } ::= { }
          e ENUMERATED {
            red,
            green(2)
          } ::= red
          n INTEGER (0..10 | 20..30) ::= 1
          p IA5String (SIZE (1..64) ^ FROM ("a".."z")) ::= "x"
          c OCTET STRING (CONTAINING SEQUENCE {
            x INTEGER
          }) ::= '00'H
        END
    """.trimIndent()

    /**
     * Use case: the example is typed character by character, each state is opened in the editor.
     * Expected: the folding never fails, and every region lies inside the text, is not empty and does not cross
     * the boundary of another region. The complete example has 15 regions: the module, ten structures and lists,
     * the three outermost constraints and the structure inside of one of them.
     */
    fun testEveryPrefixFolds() {
        for (length in 0..example.length) {
            val text = example.substring(0, length)
            myFixture.configureByText("test.asn", text)
            val descriptors = AsnFoldingBuilder().buildFoldRegions(myFixture.file, myFixture.editor.document, false)
            if (length == example.length) assertEquals("complete example", 15, descriptors.size)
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
     * Use case: the complete sample file of all supported syntax (`parsing/AsnCompleteSyntax.asn`), with its section
     * demonstrating the folding, is opened.
     * Expected: every region lies inside the text, the three modules and all multi-line structures of the section
     * have one, the lists with a short content show it in one line and are collapsed, and all constraints are
     * collapsed and shown as `...` between their parentheses.
     */
    fun testCompleteSampleFolds() {
        val sample = checkNotNull(javaClass.getResource("/parsing/AsnCompleteSyntax.asn")).readText().replace("\r\n", "\n")
        myFixture.configureByText("sample.asn", sample)
        val builder = AsnFoldingBuilder()
        val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)

        assertTrue(descriptors.all { it.range.startOffset < it.range.endOffset && it.range.endOffset <= sample.length })
        assertEquals(3, descriptors.count { sample.substring(it.range.startOffset).startsWith("BEGIN") })
        val placeholders = descriptors.map { builder.getPlaceholderText(it.element) }
        for (expected in listOf(
            " urgent(0), active(activeBit) ",
            " red, green(2), blue(blueValue) ",
            " iso(1) member-body(2) us(countryArc) 113549 ",
            " idle, busy(5) ",
            " read(0), write(1) ",
        )) {
            assertTrue("missing placeholder '$expected'", expected in placeholders)
        }
        val demo = descriptors.filter { sample.substring(it.range.startOffset).startsWith("\n        urgent(0)") }
        assertEquals(1, demo.size)
        assertTrue(builder.isCollapsedByDefault(demo[0].element))
        assertTrue(descriptors.count { builder.getPlaceholderText(it.element) == "..." } >= 10)

        val constraints = descriptors.filter { sample[it.range.startOffset - 1] == '(' && sample[it.range.endOffset] == ')' }
        assertTrue("too few constraints: ${constraints.size}", constraints.size >= 10)
        assertTrue(constraints.all { builder.getPlaceholderText(it.element) == "..." && builder.isCollapsedByDefault(it.element) })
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
