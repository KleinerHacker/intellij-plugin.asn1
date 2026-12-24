# ASN.1 – JetBrains Plugin

**Language support for ASN.1 module definition files (`.asn`, `.asn1`) in all JetBrains IDEs.**

!!! note "AI transparency notice"

    The code and documentation of this project were largely created with AI assistance
    (transparency notice pursuant to the EU AI Act). The object identifier registry used for completion
    (`oid-registry.yaml`) was compiled with AI assistance and checked against public OID repositories; it is
    incomplete, so verify an arc against the official registry before relying on it.

---

## What is ASN.1?

[ASN.1](https://www.itu.int/rec/T-REC-X.680) (Abstract Syntax Notation One) is a standardised notation by the ITU-T
(X.680) to describe data structures independent of their encoding. It is widely used in telecommunication,
cryptography (e.g. X.509 certificates) and network protocols (e.g. SNMP, LDAP).

---

## What this Plugin does

The plugin brings language support for ASN.1 to any JetBrains IDE. The current state is the basic structure and the
module header:

- **File types** — `.asn` and `.asn1` files are recognised and shown with a dedicated icon
- **Module definition** — parsing of the module header including the object identifier, syntax highlighting,
  brace matching, quote handling (auto-close and surround selection for `"`/`'`) and completion of the tag default
  (`EXPLICIT TAGS`, `IMPLICIT TAGS`, `AUTOMATIC TAGS`), of the module keywords `DEFINITIONS`, `BEGIN` and `END` and
  of the known object identifier arcs
- **Type assignments** — `Name ::= Type` with references, highlighting like a Java class, checks through any number of
  levels and completion, see [Type Assignments](type-assignment.md)
- **Information object classes** — `Name ::= CLASS { &field Type }` with `WITH SYNTAX`, field references, checks,
  quickfixes and completion, see [Information Object Classes](class-assignment.md)
- **Information objects** — `name CLASS ::= { ... }` in the raw notation and in the notation of `WITH SYNTAX`, with
  references, an own color, checks and completion, see [Information Objects](object-assignment.md)
- **Information object sets** — `Name CLASS ::= { read | write ^ Other, ... }` with the operators `|`, `^`, `EXCEPT` and
  `ALL EXCEPT`, the extension marker, references, an own color (bold), checks, completion, folding and an own formatter
  option, see [Information Object Sets](object-set-assignment.md)
- **Information from objects** — `Class.&field` as a type, including table constraints (`Class.&field ({Set}{@sibling})`),
  with references, the same highlighting as their definitions, checks and completion, see
  [Information From Objects](information-from-objects.md)
- **Tagging** — tagged types (`[APPLICATION 5] IMPLICIT INTEGER`) with checks, greyed out redundant modes, intentions
  and completion, see [Tagging](tagging.md)
- **Structure view** — modules, value and type assignments and the components and elements of structured types, with
  switchable details and marked errors, see [Structure View](structure-view.md)
- **Sticky lines** — modules and nested, named `SEQUENCE`, `SET` and `CHOICE` blocks stay visible at the top of the
  editor, see [Sticky Lines](sticky-lines.md)
- **Code folding** — modules (`BEGIN` ... `END`), multi-line `SEQUENCE`, `SET` and `CHOICE` structures and their values
  can be folded; constraints are collapsed to `(...)` by default, see [Code Folding](folding.md)
- **Code formatting** — the module header and the module body are laid out by *Reformat Code*, the layout is set in
  the code style of ASN.1; a string over several lines is reported with a quickfix, see
  [Code Formatting](formatting.md)

See [File Types](file-types.md) and [Module Definition](module-definition.md) for details. The full list of supported features is kept in the
[README](https://github.com/KleinerHacker/intellij-plugin.asn1#implementation-status).
