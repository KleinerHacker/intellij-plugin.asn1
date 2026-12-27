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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.lang.ASTFactory
import com.intellij.psi.impl.source.tree.LeafElement
import com.intellij.psi.tree.IElementType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Creates the leaf of a block comment as [AsnBlockComment], every other element is left to the platform.
 */
class AsnAstFactory : ASTFactory() {
    /** An [AsnBlockComment] for a block comment, `null` for every other token. */
    override fun createLeaf(type: IElementType, text: CharSequence): LeafElement? =
        if (type == AsnTypes.BLOCK_COMMENT) AsnBlockComment(type, text) else null
}
