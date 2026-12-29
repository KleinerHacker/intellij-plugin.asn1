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
 * One tag at the start of a line of a documentation comment with everything written behind it.
 *
 * @property tag the known tag, or `null` if the tag is unknown
 * @property word the tag as it is written, without "@"
 * @property name the name behind `@ref`, `@field` or `@param`, `null` for every other tag and if no name is written
 * @property text the description of the tag as Markdown
 */
data class AsnDocTagText(val tag: AsnDocTag?, val word: String, val name: String?, val text: String)
