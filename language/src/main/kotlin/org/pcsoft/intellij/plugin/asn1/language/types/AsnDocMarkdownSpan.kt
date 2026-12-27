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
 * A formatted part of a documentation comment.
 *
 * @property style how it is formatted
 * @property range where it stands in the comment, the Markdown characters included
 */
data class AsnDocMarkdownSpan(val style: AsnDocMarkdownStyle, val range: TextRange)
