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
 * What the user chose in the [AsnExtractTypeDialog] when a type is extracted and the module has more places that
 * write the same type.
 *
 * @property replaceIdentical Whether the places that write exactly the same type are replaced by the new type.
 * @property replaceComplete Whether the places that write the type with further tags or constraints are replaced by the
 * new type as well, the tags and constraints staying where they are (`INTEGER (1..9)` becomes `PersonType (1..9)`).
 */
data class AsnExtractTypeChoice(val replaceIdentical: Boolean, val replaceComplete: Boolean)
