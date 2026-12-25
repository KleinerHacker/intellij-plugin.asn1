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

## Editor Features

| Page                                | What it covers                                                                     |
|-------------------------------------|------------------------------------------------------------------------------------|
| [Highlighting](highlighting.md)     | Colors of keywords, literals, comments and of every kind of name                   |
| [References](references.md)         | Navigation, rename and unresolved or unused names                                  |
| [Structure](structure.md)           | Structure view, breadcrumbs, sticky lines and code folding                         |
| [Code Formatting](formatting.md)    | *Reformat Code* and the code style of ASN.1                                        |
| [Inlay Hints](inlay-hints.md)       | Tag modes, automatic tags and object identifier arcs                               |
| [General](general.md)               | File type, project view, completion, inspections, intentions                       |

## Supported ASN.1 Notation

Every page lists what it supports, per element of the notation. The notation itself is documented per construct:

| Notation                                                         | Spec                      | Status      |
|------------------------------------------------------------------|---------------------------|-------------|
| [Module header](module-definition.md): name, object identifier, encoding reference, tag and extension default | X.680 clause 13 | Implemented |
| Exports and imports, IRI value behind the object identifier      | X.680 clause 13           | Planned     |
| [Value assignments](builtin-types.md) of all builtin types (values of the common types are checked) | X.680 clause 16 | Implemented |
| [Type assignments](type-assignment.md), also through any number of levels | X.680 clause 16.1 | Implemented |
| Parameterized assignments                                        | X.683                     | Planned     |
| `BIT STRING`, `ENUMERATED`, `SEQUENCE`, `SET`, `CHOICE`, `SEQUENCE OF`, `SET OF` with their values | X.680 clauses 20 to 29 | Implemented |
| [Tagging](tagging.md)                                            | X.680 clause 30           | Implemented |
| Object identifier values                                         | X.680 clause 32           | Implemented |
| [Constraints](constraints.md)                                    | X.680 clauses 49 to 53, X.682 | Implemented; `CONTAINING`, `ENCODED BY`, `CONSTRAINED BY`, `SETTINGS` are not checked against values (Partial) |
| [Information object classes](class-assignment.md)                | X.681 clauses 9, 10       | Implemented (value and type fields; other field kinds Planned) |
| [Information objects](object-assignment.md)                      | X.681 clause 11           | Implemented |
| [Information object sets](object-set-assignment.md)              | X.681 clause 12           | Implemented |
| [Information from objects](information-from-objects.md), table constraints | X.681 clause 14, X.682 | Implemented |

The same status is kept in the
[README](https://github.com/KleinerHacker/intellij-plugin.asn1#implementation-status).
