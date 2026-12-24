# Builtin Types

This page lists the builtin types of ASN.1 (ITU-T X.680, clauses 17 to 36) that the plugin recognises in a value
assignment (`name type ::= value`), with the exact syntax of each as keyword highlighted by the editor and an
example value.

It documents the plugin's behaviour, not the ASN.1 standard itself: see
[ITU-T X.680](https://www.itu.int/rec/T-REC-X.680) for the precise semantics of every type. `OBJECT IDENTIFIER`,
the number types (`INTEGER`, `REAL`), the character string types, `BOOLEAN`, `NULL`, `BIT STRING`/`OCTET STRING`,
either as the simple literal form (`'...'B`/`'...'H`) or, for `BIT STRING`, as the list of its set named bits
(`{ urgent, active }`, see below), `ENUMERATED`, as the name of one of its enumeration items (`no`, see below), and
`SEQUENCE`/`SET`/`CHOICE`, as a named value list resp. a chosen alternative, and `SEQUENCE OF`/`SET OF`, as a list
of element values (see below), have a real, checked value notation; a value that does not match is reported as an
error. The value of every other type (e.g. `EXTERNAL` or `DATE`) is accepted as written, without any check. A type that is not in this list (a user
defined type or a class reference) is accepted the same way syntactically, but is not highlighted as a keyword
and its value is never checked.

| Type                | Example                                                       | Value checked |
|----------------------|------------------------------------------------------------------|:---:|
| `BOOLEAN`            | `flag BOOLEAN ::= TRUE`                                        | Yes |
| `INTEGER`            | `count INTEGER ::= 42`                                         | Yes |
| `ENUMERATED`         | `color ENUMERATED { red, green, blue } ::= red`                | Yes |
| `REAL`               | `pi REAL ::= 3.14`                                              | Yes |
| `BIT STRING`         | `flags BIT STRING ::= '1011'B`                                 | Yes |
| `OCTET STRING`       | `raw OCTET STRING ::= 'FF01'H`                                 | Yes |
| `NULL`               | `nothing NULL ::= NULL`                                         | Yes |
| `OBJECT IDENTIFIER`  | `myOid OBJECT IDENTIFIER ::= { iso(1) member-body(2) 276 }`    | Yes |
| `RELATIVE-OID`       | `relOid RELATIVE-OID ::= { 2 276 }`                             | No  |
| `SEQUENCE`           | `person SEQUENCE ::= { name "Max", age 42 }`                    | Yes |
| `SEQUENCE OF`        | `numbers SEQUENCE OF INTEGER ::= { 1, 2, 3 }`                   | Yes |
| `SET`                | `person SET ::= { name "Max", age 42 }`                         | Yes |
| `SET OF`             | `names SET OF UTF8String ::= { "a", "b" }`                      | Yes |
| `CHOICE`             | `option CHOICE ::= choiceName: 42`                              | Yes |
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
| `TIME`               | `moment TIME ::= "2026-12-04T12:00:00"`                          | No  |
| `DATE`               | `day DATE ::= "2026-12-04"`                                      | No  |
| `TIME-OF-DAY`        | `time TIME-OF-DAY ::= "12:00:00"`                                | No  |
| `DATE-TIME`          | `moment DATE-TIME ::= "2026-12-04T12:00:00"`                     | No  |
| `DURATION`           | `span DURATION ::= "P1Y2M10D"`                                   | No  |
| `OID-IRI`            | `iri OID-IRI ::= "/ISO/Member-Body/276"`                         | No  |
| `RELATIVE-OID-IRI`   | `iri RELATIVE-OID-IRI ::= "/Member-Body/276"`                    | No  |

Every type in this list is offered by completion directly behind the name of a value assignment, and while a
multi word type (e.g. `OBJECT IDENTIFIER`) is still being typed. `TRUE`/`FALSE` are additionally offered behind
the `::=` of a `BOOLEAN` value assignment, and `NULL` behind the `::=` of a `NULL` value assignment.

## `BIT STRING` Named Bits

A `BIT STRING` type may declare a named bit list directly after the type (ITU-T X.680, clause 22.1):

```asn1
Flags ::= BIT STRING { urgent(0), active(1), locked(7) }
```

The bit position in the parentheses is either a literal number or a reference to an already defined value; it must not
be negative (clause 22.1 allows a plain number only, a minus sign is reported). Its
value may then be given as the list of its set named bits (clause 22.4), instead of the simple literal form:

```asn1
flags BIT STRING { urgent(0), active(1), locked(7) } ::= { urgent, active }
```

Each name in such a value list resolves to its declaration in the named bit list of the value's own type notation:

* **Navigate to declaration / find usages** work on the declared names.
* **Rename refactoring** on a declared name renames every usage along with it.
* **Completion** inside the braces offers exactly the names declared for that value's own type. A named bit that is
  written already stays in the list, in red letters and behind the others.
* A name that is not declared is shown in red letters, like an unresolved symbol.
* A named bit value list written on a type other than `BIT STRING` is reported as an error.
* A literal empty brace pair (`{ }`, clause 22.9's own empty form, meaning no named bit is set) is accepted too.
  It is syntactically identical to a `SEQUENCE`/`SET`'s empty named value list (see below); which of the two an
  empty `{ }` actually means is decided by the declared type it is checked against, not by the braces themselves.
* A missing `,` between two entries of the named bit list (the declaration) is reported as a single, local
  error instead of ending the list early. A superfluous `,`, whether between two entries or directly in front
  of the closing `}`, is reported the same way in both the named bit list and a named bit value list, and
  every one of several such commas in a row gets its own diagnostic. A *missing* `,` between two entries of a
  named bit value list is the one case this does not cover: unlike the declaration, its entries are bare names
  with no value of their own, indistinguishable by token shape alone from `OBJECT IDENTIFIER`'s own bare name
  form, so it stays ambiguous and is parsed as `OBJECT IDENTIFIER` instead.
* A named bit that no named bit value in the same value assignment's own value ever uses is reported too, with a
  quickfix that removes it, together with whichever neighboring comma separated it from the rest of the list.

## `ENUMERATED` Enumeration Items

An `ENUMERATED` type may declare its enumeration item list directly after the type (ITU-T X.680, clause 20),
written inline on a value assignment:

```asn1
flag ENUMERATED { yes, no } ::= no
```

Each item's value is optional and, if given, either a literal number or a reference to an already defined value. The
number is a signed number (clause 19.1), so it may be negative:

```asn1
flag ENUMERATED { yes(1), no(2) } ::= no
level ENUMERATED { low(-1), zero(0), high(1) } ::= low
```

Each name used as the value resolves to its declaration in the enumeration item list of the value's own type
notation:

* **Navigate to declaration / find usages** work on the declared names.
* **Rename refactoring** on a declared name renames every usage along with it.
* **Completion** directly behind `::=` offers exactly the names declared for that value's own type.
* A name that is not declared is shown in red letters, like an unresolved symbol.
* On a type other than `ENUMERATED`, a bare name is read as a [value reference](#value-references).
* A duplicate item name, or the same explicit value assigned twice, is reported as an error.
* Unlike `BIT STRING`'s named bit list, the enumeration item list is not optional: ITU-T X.680 clause 20.1
  requires `ENUMERATED` to always carry a braced `Enumerations` list with at least one item, so a plain
  `ENUMERATED` without one, and an empty `{ }`, are both reported as an error.
* A missing or superfluous `,` between two enumeration items, or a superfluous one directly in front of the
  closing `}`, is reported the same way as for the named bit list above, instead of ending the list early.
* An enumeration item that no enumerated value in the same value assignment's own value ever uses is reported
  too, with a quickfix that removes it, together with whichever neighboring comma separated it from the rest of
  the list.

## `SEQUENCE`, `SET` and `CHOICE` Components

`SEQUENCE`, `SET` and `CHOICE` may declare their component list directly after the type (ITU-T X.680, clauses
25, 26, 29), written inline on a value assignment:

```asn1
person SEQUENCE { name UTF8String, age INTEGER OPTIONAL, status UTF8String DEFAULT "active" } ::= { name "Max", age 42 }
option CHOICE { telephone NumericString, email IA5String } ::= telephone: "0123456789"
```

A component's own type is a full type notation of its own, so it may be any builtin type, including a nested
`SEQUENCE`, `SET` or `CHOICE`:

```asn1
contact CHOICE {
    telephone NumericString,
    address SEQUENCE { street UTF8String, zip NumericString }
} ::= address: { street "Main St", zip "12345" }
```

* A component may be marked `OPTIONAL` or given a `DEFAULT` value (clause 25.1); both are only valid for
  `SEQUENCE`/`SET` components, never for `CHOICE` (clause 29.1), reported as an error otherwise.
* A `DEFAULT` value is checked against its own component's declared type, the same check described below for
  `SEQUENCE`/`SET`/`CHOICE` values - e.g. `status UTF8String DEFAULT 42` is reported as an error.
* A duplicate component name is reported as an error.
* Unlike `SEQUENCE`/`SET`, whose component list may be absent or empty (`{ }`), `CHOICE` requires at least one
  component unconditionally (clause 29.1); a `CHOICE` without one, or with an empty `{ }`, is reported as an
  error.
* A missing or superfluous `,` between two components, or a superfluous one directly in front of the closing
  `}`, is reported the same way as for the other braced lists above, instead of ending the component list
  early and scattering everything behind it into unrelated errors.
* A component that no `namedValue`/`choiceValue` anywhere in the same value assignment ever uses - including
  inside a nested component's own `DEFAULT` value - is reported too, with a quickfix that removes it, together
  with whichever neighboring comma separated it from the rest of the list.
* A type can be named by a type assignment (`Name ::= Type`) and used wherever the type is written, see
  [Type Assignments](type-assignment.md).

### `SEQUENCE`/`SET`/`CHOICE` Values

The value of a `SEQUENCE`/`SET` is a named value list (clauses 25.8/26.6), one named value per present component;
the value of a `CHOICE` is its chosen alternative's name, a colon, and that alternative's own value (clause
29.6), as shown in the examples above. Each name resolves to its declaration in the component list of the
value's own type notation, the same reference pattern as a named bit or enumerated value:

* **Navigate to declaration / find usages** work on the declared names.
* **Rename refactoring** on a declared name renames every usage along with it.
* **Completion** inside the named value list's braces, resp. directly behind `::=` for a `CHOICE`, offers exactly
  the names declared for that value's own type. A component of a `SEQUENCE` or `SET` that is written already stays in
  the list, in red letters and behind the others. The elements of a `SEQUENCE OF` and a `SET OF` may repeat, so none is
  marked.
* A name that is not declared is shown in red letters, like an unresolved symbol; a named value list or a chosen
  alternative written on a type other than the one it requires is reported as an error.
* A resolved name's own value is in turn checked against that component's declared type, recursively - e.g.
  `{ age "not a number" }` is reported as an error if `age` is declared `INTEGER`.
* Since the value notation lists only the components actually present (clauses 25.8/26.6), a `SEQUENCE`/`SET`
  whose components are all `OPTIONAL`/`DEFAULT` and omitted - including one with no components at all - is a
  literal empty brace pair, `{ }`; this is accepted, not reported as a mismatch.
* A `SEQUENCE`/`SET` value missing a mandatory component (no value, and neither `OPTIONAL` nor `DEFAULT` declared
  for it) is reported by name on the `namedValueList`, with a quickfix that inserts a placeholder value for every
  missing component. A missing component that is itself a `SEQUENCE`/`SET`/`CHOICE` is filled in recursively -
  its own missing mandatory components get a placeholder too, in the same quickfix application. A component for
  which no valid placeholder can be formed (an `ENUMERATED` with no declared item) is skipped; it stays reported
  for a follow-up fix.
* A missing or superfluous `,` between two named values, or a superfluous one directly in front of the closing
  `}`, is reported the same way as for the component list above, instead of ending the named value list early.

Braces with a single entry whose value is a bare number or name (`{ age 42 }`, `{ state busy }`) look exactly like
an `OBJECT IDENTIFIER` value. The declared type decides: for a `SEQUENCE`/`SET` they are a named value list.

## `SEQUENCE OF` and `SET OF`

Both are followed by their element type (ITU-T X.680, clauses 25 and 27), which is any type notation: a simple type, a
type with its own list (`SEQUENCE`, `SET`, `CHOICE`, `ENUMERATED`, `BIT STRING`) or a further collection. The element
may have a name, which is then written in front of the element values:

```asn1
matrix SEQUENCE OF SEQUENCE OF INTEGER ::= { { 1, 2 }, { 3 }, { } }
people SET OF SEQUENCE { name UTF8String, age INTEGER OPTIONAL } ::= { { name "Max" }, { name "Eve", age 42 } }
ports SET OF port INTEGER ::= { port 80, port 443 }
```

* Every element is checked against the element type, with everything that applies to a value of that type: type
  mismatches, missing mandatory components, references, navigation, rename and completion.
* The declared type decides what the braces mean: for a collection of `INTEGER`, `{ low, high }` are two value
  references rather than named bits, and `{ 80 }` is a list with one element rather than an object identifier.
* A name in front of an element whose type has no name is reported as an error, a name other than the declared one is
  shown in red letters.
* A missing or superfluous `,` is reported as for the other lists.
* A referenced list has to have a compatible element type.
* The list and its elements can be restricted, e.g. `SEQUENCE SIZE (1..10) OF INTEGER (0..9)`, see
  [Constraints](constraints.md).

## Value References

Wherever a value is expected, including a `DEFAULT` and the entries of a nested value, the name of another value
assignment of the same module may be written instead:

```asn1
maxAge INTEGER ::= 99
person SEQUENCE { age INTEGER DEFAULT maxAge, limit INTEGER } ::= { age maxAge, limit 1 }
```

Completion offers the values of a fitting type, and likewise enumeration items, named bits, `CHOICE` alternatives
and `TRUE`/`FALSE`/`NULL` in `DEFAULT` and nested positions.

Enumeration items and named bits are resolved against the type of their own component. An enumeration item takes
precedence over a value of the same name. A name declared nowhere is shown in red, a referenced value of another
type is reported as an error, and navigation and rename work as for other names.

## Defined Value References

The bit position in a named bit's parentheses, and likewise an object identifier's arc number, may be given by
name instead of as a literal number (ITU-T X.680 clause 13.9, `DefinedValue`): a reference to an `INTEGER`
value assignment declared anywhere else in the same module.

```asn1
maxBit INTEGER ::= 3
flags BIT STRING { urgent(0), special(maxBit) } ::= '0'B

myOid OBJECT IDENTIFIER ::= { iso(1) arc(maxBit) }
```

* **Completion** directly behind the opening `(` offers the names of every `INTEGER` value assignment in the
  module.
* **Rename refactoring** on the value assignment's name (`maxBit`) renames every such reference along with it.
* A name that is not declared anywhere in the module is shown in red letters, like an unresolved symbol.
* A name that resolves to a value assignment of a type other than `INTEGER` (e.g. `REAL` or a string type) is
  reported as an error, per clauses 19.5/22.3/32.3. A reference that is merely unresolved never also gets this
  error's underline, even if the surrounding value as a whole does not match its declared type either.

The named bit list and the enumeration item list are resolved against the type notation of the value, also if it is
only the name of a `BIT STRING` or `ENUMERATED` type assignment (see [Type Assignments](type-assignment.md)).
