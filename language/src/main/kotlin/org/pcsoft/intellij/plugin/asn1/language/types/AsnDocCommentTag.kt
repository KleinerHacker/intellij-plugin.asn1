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
 * One tag written in a documentation comment. All ranges are relative to the start of the comment.
 *
 * @property tag the known tag, or `null` if the tag is unknown
 * @property word the tag as it is written, without "@"
 * @property tagRange the range of the tag, "@" included
 * @property inline whether the tag stands in the middle of a text instead of at the start of a line
 * @property value the name behind `@ref`, `@field` or `@param`, `null` for every other tag and if no name is written;
 * the name behind `@see` is only set by `AsnDocCommentSupport.seeNamesOf`
 * @property valueRange the range of [value]
 */
data class AsnDocCommentTag(
    val tag: AsnDocTag?,
    val word: String,
    val tagRange: TextRange,
    val inline: Boolean,
    val value: String?,
    val valueRange: TextRange?,
)
