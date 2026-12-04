# Builtin Types

This page lists the builtin types of ASN.1 (ITU-T X.680, clauses 17 to 36) that the plugin recognises in a value
assignment (`name type ::= value`), with the exact syntax of each as keyword highlighted by the editor and an
example value.

It documents the plugin's behaviour, not the ASN.1 standard itself: see
[ITU-T X.680](https://www.itu.int/rec/T-REC-X.680) for the precise semantics of every type. Of all these types,
only `OBJECT IDENTIFIER` has a real value notation today; the value of every other type is accepted as written,
without any check. A type that is not in this list (a user defined type or a class reference) is accepted the
same way syntactically, but is not highlighted as a keyword.

| Type                | Example                                                       |
|----------------------|----------------------------------------------------------------|
| `BOOLEAN`            | `flag BOOLEAN ::= TRUE`                                        |
| `INTEGER`            | `count INTEGER ::= 42`                                         |
| `ENUMERATED`         | `color ENUMERATED ::= red`                                     |
| `REAL`               | `pi REAL ::= 3.14`                                              |
| `BIT STRING`         | `flags BIT STRING ::= '1011'B`                                 |
| `OCTET STRING`       | `raw OCTET STRING ::= 'FF01'H`                                 |
| `NULL`               | `nothing NULL ::= NULL`                                         |
| `OBJECT IDENTIFIER`  | `myOid OBJECT IDENTIFIER ::= { iso(1) member-body(2) 276 }`    |
| `RELATIVE-OID`       | `relOid RELATIVE-OID ::= { 2 276 }`                             |
| `SEQUENCE`           | `person SEQUENCE ::= { name "Max", age 42 }`                    |
| `SEQUENCE OF`        | `numbers SEQUENCE OF ::= { 1, 2, 3 }`                           |
| `SET`                | `person SET ::= { name "Max", age 42 }`                         |
| `SET OF`             | `numbers SET OF ::= { 1, 2, 3 }`                                |
| `CHOICE`             | `option CHOICE ::= choiceName: 42`                              |
| `EXTERNAL`           | `ext EXTERNAL ::= { identification oid:{1 2 3}, data-value '00'H }` |
| `EMBEDDED PDV`       | `pdv EMBEDDED PDV ::= { identification fixed, data-value '00'H }`  |
| `CHARACTER STRING`   | `cs CHARACTER STRING ::= { identification fixed, string-value "abc" }` |
| `UTF8String`         | `text UTF8String ::= "Hello"`                                  |
| `NumericString`      | `digits NumericString ::= "12345"`                              |
| `PrintableString`    | `text PrintableString ::= "Hello World"`                        |
| `TeletexString`      | `text TeletexString ::= "Hello"`                                |
| `VideotexString`     | `text VideotexString ::= "Hello"`                               |
| `IA5String`          | `mail IA5String ::= "info@example.com"`                         |
| `GraphicString`      | `text GraphicString ::= "Hello"`                                |
| `VisibleString`      | `text VisibleString ::= "Hello"`                                |
| `GeneralString`      | `text GeneralString ::= "Hello"`                                |
| `UniversalString`    | `text UniversalString ::= "Hello"`                              |
| `BMPString`          | `text BMPString ::= "Hello"`                                    |
| `ObjectDescriptor`   | `descr ObjectDescriptor ::= "A description"`                    |
| `GeneralizedTime`    | `moment GeneralizedTime ::= "20261204120000Z"`                  |
| `UTCTime`            | `moment UTCTime ::= "261204120000Z"`                             |
| `DATE`               | `day DATE ::= "2026-12-04"`                                      |
| `TIME-OF-DAY`        | `time TIME-OF-DAY ::= "12:00:00"`                                |
| `DATE-TIME`          | `moment DATE-TIME ::= "2026-12-04T12:00:00"`                     |
| `DURATION`           | `span DURATION ::= "P1Y2M10D"`                                   |
| `OID-IRI`            | `iri OID-IRI ::= "/ISO/Member-Body/276"`                         |
| `RELATIVE-OID-IRI`   | `iri RELATIVE-OID-IRI ::= "/Member-Body/276"`                    |

Every type in this list is offered by completion directly behind the name of a value assignment, and while a
multi word type (e.g. `OBJECT IDENTIFIER`) is still being typed.
