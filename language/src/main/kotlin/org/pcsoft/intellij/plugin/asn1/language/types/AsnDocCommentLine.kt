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
 * A line of a documentation comment.
 *
 * @property lineStart where the line starts in the comment
 * @property content where its text stands: behind the leading asterisk and a tag with its name, in front of the end of
 * the comment
 * @property tagged whether a tag starts the line
 */
data class AsnDocCommentLine(val lineStart: Int, val content: TextRange, val tagged: Boolean)
