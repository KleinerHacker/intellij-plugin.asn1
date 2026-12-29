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

package org.pcsoft.intellij.plugin.asn1.language.feature.reference

import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * Tests for [AsnFindUsagesProvider] and [AsnObjectWordReferencesSearcher]: *Find Usages* over the whole project.
 */
class AsnFindUsagesProviderTest : BasePlatformTestCase() {
    private fun declarations(body: String): Map<String, PsiNameIdentifierOwner> {
        val file = myFixture.configureByText(AsnFileType, "M DEFINITIONS ::= BEGIN\n$body\nEND\n")
        return SyntaxTraverser.psiTraverser(file).toList()
            .filterIsInstance<PsiNameIdentifierOwner>()
            .associateBy { it.name.orEmpty() }
    }

    /**
     * The usages of a type whose name contains a hyphen are found, although the word index splits such a name.
     */
    fun testUsagesOfAHyphenatedName() {
        val type = declarations("My-Type ::= INTEGER\nA ::= My-Type\nB ::= SEQUENCE OF My-Type")
            .getValue("My-Type")

        assertEquals(2, myFixture.findUsages(type).size)
    }

    /**
     * The usages of a class field include the words of the objects that set it through `WITH SYNTAX`.
     */
    fun testUsagesOfAClassFieldIncludeObjectWords() {
        val field = declarations(
            "OP ::= CLASS { &code INTEGER } WITH SYNTAX { CODE &code }\n" +
                "a OP ::= { CODE 1 }\nb OP ::= { CODE 2 }",
        ).getValue("code")

        assertEquals(3, myFixture.findUsages(field).size)
    }

    /**
     * Every kind of declaration is named in the result of the search.
     */
    fun testKindOfEveryDeclaration() {
        val provider = AsnFindUsagesProvider()
        val declarations = declarations(
            "T ::= SEQUENCE { c INTEGER }\nE ::= ENUMERATED { e }\nF ::= BIT STRING { n(0) }\nv INTEGER ::= 1\n" +
                "OP ::= CLASS { &f INTEGER }\no OP ::= { &f 1 }\nOps OP ::= { o }",
        )

        val kinds = listOf("T", "c", "e", "n", "v", "OP", "f", "o", "Ops")
            .associateWith { provider.getType(declarations.getValue(it)) }

        assertEquals(
            mapOf(
                "T" to "type",
                "c" to "component",
                "e" to "enumeration item",
                "n" to "named bit",
                "v" to "value",
                "OP" to "class",
                "f" to "field",
                "o" to "object",
                "Ops" to "object set",
            ),
            kinds,
        )
        assertTrue(declarations.values.all { provider.canFindUsagesFor(it) })
        assertEquals("T", provider.getNodeText(declarations.getValue("T"), true))
    }
}
