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

package org.pcsoft.intellij.plugin.asn1.structure

import org.pcsoft.intellij.plugin.asn1.AsnPluginIcons
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import javax.swing.Icon

/** The icon of a node of this kind, shared by the structure view and the breadcrumbs. */
val AsnStructureKind.icon: Icon
    get() = when (this) {
        AsnStructureKind.MODULE -> AsnPluginIcons.MODULE
        AsnStructureKind.VALUE -> AsnPluginIcons.VALUE
        AsnStructureKind.COMPONENT -> AsnPluginIcons.COMPONENT
        AsnStructureKind.SEQUENCE -> AsnPluginIcons.SEQUENCE
        AsnStructureKind.SET -> AsnPluginIcons.SET
        AsnStructureKind.CHOICE -> AsnPluginIcons.CHOICE
        AsnStructureKind.SEQUENCE_OF -> AsnPluginIcons.SEQUENCE_OF
        AsnStructureKind.SET_OF -> AsnPluginIcons.SET_OF
    }

/** The kind of a node of the type [builtinType], or [fallback] if the type has no kind of its own. */
fun structureKindOf(builtinType: AsnBuiltinType?, fallback: AsnStructureKind): AsnStructureKind = when (builtinType) {
    AsnBuiltinType.SEQUENCE -> AsnStructureKind.SEQUENCE
    AsnBuiltinType.SET -> AsnStructureKind.SET
    AsnBuiltinType.CHOICE -> AsnStructureKind.CHOICE
    AsnBuiltinType.SEQUENCE_OF -> AsnStructureKind.SEQUENCE_OF
    AsnBuiltinType.SET_OF -> AsnStructureKind.SET_OF
    else -> fallback
}
