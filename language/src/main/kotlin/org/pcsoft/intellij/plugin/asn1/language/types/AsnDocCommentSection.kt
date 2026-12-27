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

import com.intellij.openapi.util.TextRange

/**
 * The text in front of the first tag of a documentation comment, or one tag with its text.
 *
 * @property tag the tag, `null` for the text in front of the first one
 * @property lines the text of every line as offsets into the comment, without its opening, asterisks and end; the first
 * line of a tag starts behind the tag and the name it describes
 * @property indent the number of blanks of the following lines which only serve the layout and are no part of the text
 */
data class AsnDocCommentSection(val tag: AsnDocCommentTag?, val lines: List<TextRange>, val indent: Int)
