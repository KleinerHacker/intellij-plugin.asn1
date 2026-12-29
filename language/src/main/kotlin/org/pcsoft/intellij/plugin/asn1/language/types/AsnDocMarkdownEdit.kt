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

package org.pcsoft.intellij.plugin.asn1.language.types

/**
 * The result of formatting a documentation comment.
 *
 * @property text the new text of the comment
 * @property selectionStart where the selection starts in it
 * @property selectionEnd where the selection ends in it, which is where the caret stands; equal to [selectionStart]
 * without a selection
 */
data class AsnDocMarkdownEdit(val text: String, val selectionStart: Int, val selectionEnd: Int)
