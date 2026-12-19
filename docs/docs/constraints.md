# Constraints

A type may be restricted by constraints (ITU-T X.680, clauses 49 to 53), written in parentheses behind it. Any number
of constraints may follow each other.

```asn1
digit INTEGER (0..9) ::= 5
code IA5String (SIZE (1..4) ^ FROM ("A".."Z")) ::= "AB"
pair SEQUENCE SIZE (2) OF INTEGER (0..9) ::= { 1, 2 }
```

The editor accepts every constraint behind every type and then checks it in three steps:

1. Does the constraint fit the type?
2. Are the values written in the constraint correct?
3. Do the values of the constrained type satisfy it?

## Kinds of Constraints

| Constraint | Example | Allowed on |
|------------|---------|------------|
| Single value | `(1 \| 2 \| 5)` | every type |
| Contained subtype | `(INCLUDES INTEGER (0..5))`, `(SmallNumber)` | every type except `EXTERNAL`, `EMBEDDED PDV`, `CHARACTER STRING` |
| Value range | `(0..9)`, `(MIN..<0)`, `(0<..MAX)` | `INTEGER`, `REAL`, time types; character strings only inside `FROM` |
| Size | `(SIZE (4))` | `BIT STRING`, `OCTET STRING`, character strings, `ObjectDescriptor`, `SEQUENCE OF`, `SET OF` |
| Permitted alphabet | `(FROM ("0".."9"))` | character strings, `ObjectDescriptor` |
| Pattern | `(PATTERN "\d#3-\d#4")` | character strings |
| Inner subtyping of the element | `SEQUENCE (WITH COMPONENT (0..9)) OF INTEGER` | `SEQUENCE OF`, `SET OF` |
| Inner subtyping of components | `(WITH COMPONENTS { ..., age (0..99), note ABSENT })` | `SEQUENCE`, `SET`, `CHOICE`, `REAL`, `EXTERNAL`, `EMBEDDED PDV`, `CHARACTER STRING`, `TIME`, `DURATION` |
| Time properties | `(SETTINGS "Basic=Date Date=YMD")` | `TIME`, `DATE`, `TIME-OF-DAY`, `DATE-TIME`, `DURATION` |
| Contents (X.682) | `(CONTAINING INTEGER)`, `(ENCODED BY { 2 1 1 })` | `BIT STRING`, `OCTET STRING` |
| User defined (X.682) | `(CONSTRAINED BY { -- text -- })` | every type |
| Table constraint (X.682), see [Information From Objects](information-from-objects.md) | `({Operations})`, `({Operations}{@opcode})` | an ObjectClassFieldType only |

Inside `FROM` only single values, contained subtypes, value ranges and `SIZE` are allowed.

## Combining Constraints

| Notation | Meaning |
|----------|---------|
| `A \| B`, `A UNION B` | union |
| `A ^ B`, `A INTERSECTION B` | intersection |
| `A EXCEPT B`, `ALL EXCEPT B` | exclusion |
| `(0..100) (10..20)` | serial application |
| `(1..4, ...)`, `(1..4, ..., 10..12)` | extensible constraint with additions |
| `(1..4, ... ! 5)` | exception identification |

`EXCEPT` binds stronger than the intersection, which binds stronger than the union.

## `SEQUENCE OF` and `SET OF`

A constraint behind the element type restricts every element. The constraint of the list itself stands in front of
`OF`:

```asn1
names  SEQUENCE OF VisibleString (SIZE (1..64)) ::= { "a" }        -- each name
pair   SEQUENCE SIZE (2) OF INTEGER ::= { 1, 2 }                   -- the list
others SET (SIZE (0..3)) OF INTEGER ::= { }                        -- the list
```

## Checks

* A constraint that does not fit its type is reported as an error.
* A value in a constraint has to match the type: `INTEGER ("a")` is an error. A value of an `INTEGER` must be a whole
  number.
* A range must not be empty, a size must not be negative, and the ends of a character range must be single characters.
* A value in a constraint must be part of the type as restricted by the constraints applied before it.
* A contained type must be derived from the same builtin type.
* `WITH COMPONENTS` may only name declared components, each once, for a `SEQUENCE` in their declared order. A presence
  constraint of a `SEQUENCE`/`SET` is only allowed on an `OPTIONAL` component; a `CHOICE` has at most one `PRESENT`.
* A `PATTERN` has to be a valid ASN.1 regular expression, `SETTINGS` have to name known time properties.
* A value of a constrained type, also a `DEFAULT`, a nested value, a list element or a referenced value, that violates
  the constraint is reported as an error. If the constraint is extensible (`...`), it is only a warning.

!!! note "Not checked against values"
    Time ranges and `SETTINGS`, `CONSTRAINED BY`, `CONTAINING` and `ENCODED BY`, references to class definitions, and
    `\N{...}` or `{reference}` inside a pattern are accepted without checking the values.

Table constraints restrict a field of an information object class used as a type, see
[Information From Objects](information-from-objects.md).

## Editing

* The keywords and operators of constraints are highlighted.
* Completion offers the constraints fitting the type, the set operators, `MAX`, `SIZE` behind `SEQUENCE`/`SET`, the
  component names and `PRESENT`/`ABSENT`/`OPTIONAL` inside `WITH COMPONENTS`, and values of the required type. A
  component name that is written already inside `WITH COMPONENTS` stays in the list, in red letters and behind the others.
* Names inside `WITH COMPONENTS` support navigation and rename.
* The quickfix for missing mandatory components chooses a value written in the constraint if its usual placeholder
  would violate it.
