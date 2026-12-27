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
 * A documentation comment as Markdown, split into what it describes.
 *
 * @property brief the short description, written behind `@brief`
 * @property description the running text
 * @property details the long description, written behind `@details`
 * @property tags every other tag at the start of a line, in the order they are written
 */
data class AsnDocCommentContent(
    val brief: String,
    val description: String,
    val details: String,
    val tags: List<AsnDocTagText>,
)
