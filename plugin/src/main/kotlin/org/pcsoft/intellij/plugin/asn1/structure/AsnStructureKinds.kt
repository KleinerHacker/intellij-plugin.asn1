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

import org.pcsoft.intellij.plugin.asn1.AsnIcons
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import javax.swing.Icon

/** The icon of a node of this kind, shared by the structure view and the breadcrumbs. */
val AsnStructureKind.icon: Icon
    get() = when (this) {
        AsnStructureKind.MODULE -> AsnIcons.MODULE
        AsnStructureKind.VALUE -> AsnIcons.VALUE
        AsnStructureKind.TYPE -> AsnIcons.TYPE
        AsnStructureKind.COMPONENT -> AsnIcons.COMPONENT
        AsnStructureKind.SEQUENCE -> AsnIcons.SEQUENCE
        AsnStructureKind.SET -> AsnIcons.SET
        AsnStructureKind.CHOICE -> AsnIcons.CHOICE
        AsnStructureKind.SEQUENCE_OF -> AsnIcons.SEQUENCE_OF
        AsnStructureKind.SET_OF -> AsnIcons.SET_OF
        AsnStructureKind.CLASS -> AsnIcons.CLASS
        AsnStructureKind.OBJECT -> AsnIcons.OBJECT
        AsnStructureKind.OBJECT_SET -> AsnIcons.OBJECT_SET
        AsnStructureKind.TYPE_FIELD -> AsnIcons.TYPE_FIELD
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
