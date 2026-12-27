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

import com.intellij.openapi.util.TextRange
import com.intellij.psi.AbstractElementManipulator
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment

/**
 * Changes the text of a block comment, used to rename the names of its documentation tags.
 */
class AsnBlockCommentManipulator : AbstractElementManipulator<AsnBlockComment>() {
    /** Replaces [range] of the comment [element] with [newContent] and returns the new comment. */
    override fun handleContentChange(element: AsnBlockComment, range: TextRange, newContent: String): AsnBlockComment =
        element.replaceWithText(range.replace(element.text, newContent)).psi as AsnBlockComment
}
