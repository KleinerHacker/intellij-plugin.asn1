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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

/**
 * What the user chose in the [AsnTagDefaultChangeDialog] when the tag default of a module is changed.
 */
enum class AsnTagDefaultChoice {
    /** Change the tag default and write the previous meaning into the affected tags and component lists. */
    KEEP_MEANING,

    /** Like [KEEP_MEANING], and remove the `IMPLICIT`/`EXPLICIT` that become redundant by the new tag default. */
    KEEP_MEANING_AND_REMOVE_REDUNDANT,

    /** Change only the tag default; the tags without `IMPLICIT`/`EXPLICIT` change their meaning. */
    DEFAULT_ONLY,

    /** Change nothing. */
    CANCEL,
}
