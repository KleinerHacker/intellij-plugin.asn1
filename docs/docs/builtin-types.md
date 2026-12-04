# Builtin Types

This page lists the builtin types of ASN.1 (ITU-T X.680, clauses 17 to 36) that the plugin recognises in a value
assignment (`name type ::= value`), with the exact syntax of each as keyword highlighted by the editor and an
example value.

It documents the plugin's behaviour, not the ASN.1 standard itself: see
[ITU-T X.680](https://www.itu.int/rec/T-REC-X.680) for the precise semantics of every type. `OBJECT IDENTIFIER`,
the number types (`INTEGER`, `REAL`), the character string types, `BOOLEAN`, `NULL`, and the simple literal form
of `BIT STRING`/`OCTET STRING` (`'...'B`/`'...'H`) have a real, checked value notation; a value that does not
match is reported as an error. The value of every other type (e.g. `ENUMERATED`, `CHOICE`, `SET`/`SEQUENCE`(`OF`))
is accepted as written, without any check. A type that is not in this list (a user defined type or a class
reference) is accepted the same way syntactically, but is not highlighted as a keyword and its value is never
checked.

| Type                | Example                                                       | Value checked |
|----------------------|------------------------------------------------------------------|:---:|
| `BOOLEAN`            | `flag BOOLEAN ::= TRUE`                                        | Yes |
| `INTEGER`            | `count INTEGER ::= 42`                                         | Yes |
| `ENUMERATED`         | `color ENUMERATED ::= red`                                     | No  |
| `REAL`               | `pi REAL ::= 3.14`                                              | Yes |
| `BIT STRING`         | `flags BIT STRING ::= '1011'B`                                 | Yes |
| `OCTET STRING`       | `raw OCTET STRING ::= 'FF01'H`                                 | Yes |
| `NULL`               | `nothing NULL ::= NULL`                                         | Yes |
| `OBJECT IDENTIFIER`  | `myOid OBJECT IDENTIFIER ::= { iso(1) member-body(2) 276 }`    | Yes |
| `RELATIVE-OID`       | `relOid RELATIVE-OID ::= { 2 276 }`                             | No  |
| `SEQUENCE`           | `person SEQUENCE ::= { name "Max", age 42 }`                    | No  |
| `SEQUENCE OF`        | `numbers SEQUENCE OF ::= { 1, 2, 3 }`                           | No  |
| `SET`                | `person SET ::= { name "Max", age 42 }`                         | No  |
| `SET OF`             | `numbers SET OF ::= { 1, 2, 3 }`                                | No  |
| `CHOICE`             | `option CHOICE ::= choiceName: 42`                              | No  |
| `EXTERNAL`           | `ext EXTERNAL ::= { identification oid:{1 2 3}, data-value '00'H }` | No  |
| `EMBEDDED PDV`       | `pdv EMBEDDED PDV ::= { identification fixed, data-value '00'H }`  | No  |
| `CHARACTER STRING`   | `cs CHARACTER STRING ::= { identification fixed, string-value "abc" }` | No  |
| `UTF8String`         | `text UTF8String ::= "Hello"`                                  | Yes |
| `NumericString`      | `digits NumericString ::= "12345"`                              | Yes |
| `PrintableString`    | `text PrintableString ::= "Hello World"`                        | Yes |
| `TeletexString`      | `text TeletexString ::= "Hello"`                                | Yes |
| `VideotexString`     | `text VideotexString ::= "Hello"`                               | Yes |
| `IA5String`          | `mail IA5String ::= "info@example.com"`                         | Yes |
| `GraphicString`      | `text GraphicString ::= "Hello"`                                | Yes |
| `VisibleString`      | `text VisibleString ::= "Hello"`                                | Yes |
| `GeneralString`      | `text GeneralString ::= "Hello"`                                | Yes |
| `UniversalString`    | `text UniversalString ::= "Hello"`                              | Yes |
| `BMPString`          | `text BMPString ::= "Hello"`                                    | Yes |
| `ObjectDescriptor`   | `descr ObjectDescriptor ::= "A description"`                    | Yes |
| `GeneralizedTime`    | `moment GeneralizedTime ::= "20261204120000Z"`                  | No  |
| `UTCTime`            | `moment UTCTime ::= "261204120000Z"`                             | No  |
| `DATE`               | `day DATE ::= "2026-12-04"`                                      | No  |
| `TIME-OF-DAY`        | `time TIME-OF-DAY ::= "12:00:00"`                                | No  |
| `DATE-TIME`          | `moment DATE-TIME ::= "2026-12-04T12:00:00"`                     | No  |
| `DURATION`           | `span DURATION ::= "P1Y2M10D"`                                   | No  |
| `OID-IRI`            | `iri OID-IRI ::= "/ISO/Member-Body/276"`                         | No  |
| `RELATIVE-OID-IRI`   | `iri RELATIVE-OID-IRI ::= "/Member-Body/276"`                    | No  |

Every type in this list is offered by completion directly behind the name of a value assignment, and while a
multi word type (e.g. `OBJECT IDENTIFIER`) is still being typed. `TRUE`/`FALSE` are additionally offered behind
the `::=` of a `BOOLEAN` value assignment, and `NULL` behind the `::=` of a `NULL` value assignment.
