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
 * A format which encloses a text in Markdown characters.
 *
 * @property marker what is written in front of the text and behind it
 */
enum class AsnDocMarkdownFormat(val marker: String) {
    /** Bold text. */
    BOLD("**"),

    /** Italic text. */
    ITALIC("*"),

    /** Code. */
    CODE("`"),

    /** Struck through text. */
    STRIKETHROUGH("~~"),
}
