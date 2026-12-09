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

package org.pcsoft.intellij.plugin.asn1.structure

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the sticky lines of [AsnBreadcrumbsProvider]: which lines of a file are candidates to stay at the top of
 * the editor. The platform itself decides when such a line is shown, depending on the size of the block and the
 * scroll position.
 */
class AsnStickyLinesTest : BasePlatformTestCase() {
    /**
     * Use case: structures of all three kinds are nested into each other.
     * Expected: the module and every structure level have their own sticky line, simple components have none.
     */
    fun testNestedStructures() {
        assertStickyLines(
            """
            Test DEFINITIONS ::= BEGIN
              p SEQUENCE {
                name UTF8String,
                address SET {
                  kind CHOICE {
                    home NULL
                  }
                }
              } ::= {}
            END
            """,
            "Test DEFINITIONS ::= BEGIN", "p SEQUENCE {", "address SET {", "kind CHOICE {",
        )
    }

    /**
     * Use case: a file holds several modules.
     * Expected: every module has its own sticky line.
     */
    fun testSeveralModules() {
        assertStickyLines(
            """
            First DEFINITIONS ::= BEGIN
            END
            Second DEFINITIONS ::= BEGIN
            END
            """,
            "First DEFINITIONS ::= BEGIN", "Second DEFINITIONS ::= BEGIN",
        )
    }

    /**
     * Use case: structures are the element types of lists, unnamed, named and nested.
     * Expected: the line which opens the structure is sticky.
     */
    fun testListsOfStructures() {
        assertStickyLines(
            """
            Test DEFINITIONS ::= BEGIN
              l SEQUENCE OF SEQUENCE {
                m SET OF SET OF n CHOICE {
                  a NULL
                }
              } ::= {}
              o SET OF
                item SET {
                  b NULL
                } ::= {}
            END
            """,
            "Test DEFINITIONS ::= BEGIN", "l SEQUENCE OF SEQUENCE {", "m SET OF SET OF n CHOICE {",
            "o SET OF", "item SET {",
        )
    }

    /**
     * Use case: declarations of types which are no structure, including lists of simple types.
     * Expected: only the module is sticky.
     */
    fun testNoStructures() {
        assertStickyLines(
            """
            Test DEFINITIONS ::= BEGIN
              e ENUMERATED {
                yes
              } ::= yes
              b BIT STRING {
                urgent(0)
              } ::= {
                urgent
              }
              l SEQUENCE OF INTEGER ::= {
                1
              }
            END
            """,
            "Test DEFINITIONS ::= BEGIN",
        )
    }

    /**
     * Use case: the value of a nested structure, with a chosen alternative and a list of structures.
     * Expected: every named part of the value which is a structure is sticky, the list itself and its unnamed
     * element are not.
     */
    fun testStructureValues() {
        assertStickyLines(
            """
            Test DEFINITIONS ::= BEGIN
              p SEQUENCE {
                address SET { zip INTEGER },
                phone CHOICE { mobile SEQUENCE { number INTEGER } },
                list SEQUENCE OF SET { a INTEGER }
              } ::= {
                address {
                  zip 1
                },
                phone mobile: {
                  number 2
                },
                list {
                  {
                    a 3
                  }
                }
              }
            END
            """,
            "Test DEFINITIONS ::= BEGIN", "p SEQUENCE {", "address SET { zip INTEGER },",
            "phone CHOICE { mobile SEQUENCE { number INTEGER } },", "list SEQUENCE OF SET { a INTEGER }",
            "address {", "phone mobile: {",
        )
    }

    /**
     * Use case: values without a name, as the value behind `::=` and as element of a value list, next to a list
     * element which names the element type.
     * Expected: no bare `{` is sticky; the named values inside them and the named list element are.
     */
    fun testUnnamedValues() {
        assertStickyLines(
            """
            Test DEFINITIONS ::= BEGIN
              p SEQUENCE { name UTF8String, age INTEGER }
              ::=
              {
                name "abc",
                age 123
              }
              l SEQUENCE OF item SET { a SET { b NULL } } ::= {
                {
                  a {
                    b NULL
                  }
                },
                item {
                  a {
                    b NULL
                  }
                }
              }
            END
            """,
            "Test DEFINITIONS ::= BEGIN", "p SEQUENCE { name UTF8String, age INTEGER }",
            "l SEQUENCE OF item SET { a SET { b NULL } } ::= {", "a {", "item {", "a {",
        )
    }

    /**
     * Use case: the file is empty, only holds a comment or an opening brace, or ends inside a comment.
     * Expected: there are no sticky lines.
     */
    fun testNoStickyLinesWithoutElements() {
        assertStickyLines("")
        assertStickyLines("-- comment")
        assertStickyLines("{")
        assertStickyLines("/* open")
    }

    /**
     * Use case: the user is typing, so the text is any prefix of a complete module.
     * Expected: no exception, and every sticky element is a crumb as well.
     */
    fun testEveryPrefix() {
        val text = "Test DEFINITIONS ::= BEGIN\n" +
                "p SEQUENCE { s SET OF n SEQUENCE { a INTEGER }, ch CHOICE { x SET { y NULL } } } " +
                "::= { s { n { a 1 }, { a 2 } }, ch x: { y NULL } }\nEND"
        val provider = AsnBreadcrumbsProvider()
        for (length in 0..text.length) {
            val file = myFixture.configureByText("test.asn", text.substring(0, length))
            PsiTreeUtil.collectElements(file) { true }.forEach { element ->
                if (provider.acceptStickyElement(element)) assertTrue(provider.acceptElement(element))
            }
        }
    }

    /** The platform shows one sticky line per document line, so several elements of a line count once. */
    private fun assertStickyLines(text: String, vararg expected: String) {
        val file = myFixture.configureByText("test.asn", text.trimIndent())
        val document = myFixture.editor.document
        val provider = AsnBreadcrumbsProvider()
        val actual = PsiTreeUtil.collectElements(file) { provider.acceptStickyElement(it) }
            .map { document.getLineNumber(it.textOffset) }
            .distinct()
            .map { document.text.lines()[it].trim() }
        assertEquals(expected.toList(), actual)
    }
}
