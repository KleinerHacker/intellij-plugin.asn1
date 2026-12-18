# Code Folding

Parts of an ASN.1 file can be folded in the editor, with the fold marks in the gutter or the actions *Fold Code Block*
and *Expand Code Block*. A folded region is shown as `...`. Modules and structures are expanded when a file is
opened; lists with a short content and all constraints are collapsed.

## Regions

| Element                              | Folded text                              | Shown as                |
|--------------------------------------|------------------------------------------|-------------------------|
| Module                               | From `BEGIN` to `END`, both included     | `...` instead of both   |
| `SEQUENCE`, `SET` and `CHOICE`       | Between `{` and `}`, spanning lines only | `{...}`, braces visible |
| Value of `SEQUENCE`, `SET`           | Between `{` and `}`, spanning lines only | `{...}`, braces visible |
| Value of `SEQUENCE OF`, `SET OF`     | Between `{` and `}`, spanning lines only | `{...}`, braces visible |
| Object identifier value              | Between `{` and `}`, spanning lines only | `{ iso(1) 3 }`, content kept |
| Named bit value                      | Between `{` and `}`, spanning lines only | `{ urgent, active }`, content kept |
| Named bit list of `BIT STRING`       | Between `{` and `}`, spanning lines only | `{ urgent(0), active(1) }`, content kept |
| Enumeration list of `ENUMERATED`     | Between `{` and `}`, spanning lines only | `{ red, green(2) }`, content kept |
| Field list of a `CLASS`              | Between `{` and `}`, spanning lines only | `{...}`, braces visible |
| `WITH SYNTAX` list                   | Between `{` and `}`, spanning lines only | `{...}`, braces visible |
| Body of an information object        | Between `{` and `}`, spanning lines only | `{ CODE 1 ARGUMENT BOOLEAN }`, content in one line, expanded by default |
| Body of an information object set    | Between `{` and `}`, spanning lines only | `{ read \| write }`, content in one line, expanded by default |
| Optional group of `WITH SYNTAX`      | Between `[` and `]`, spanning lines only | `[...]`, brackets visible |
| Constraint                           | Between `(` and `)`, also in one line    | `(...)`, parentheses visible, collapsed |

```text
Test DEFINITIONS ::= BEGIN
  p SEQUENCE {
    name UTF8String,
    address SET {
      kind CHOICE {
        home NULL,
        work NULL
      }
    }
  } ::= {
    name "Max",
    address {
      kind work: NULL
    }
  }
END
```

Folding the module shows `Test DEFINITIONS ::= ...`. Folding the declaration of `p` shows `p SEQUENCE {...} ::= {`,
folding its value `p SEQUENCE { ... } ::= {...}`. Every nested structure, in the declaration as well as in the value,
can be folded on its own.

## Body of an information object in the raw notation

A folded body written in the raw notation (`{ &Argument BOOLEAN, &code 1 }`) is shown as if it was written in the notation
of `WITH SYNTAX` of its class, in the order of the list: `{ CODE 1 ARGUMENT BOOLEAN }`; it is cut at the right margin like
every body of an object. If the class has no `WITH SYNTAX` list, only `{...}` is shown. A body in the notation of
`WITH SYNTAX` is shown as it is written.

## Notes

* A structure or value written in a single line, e.g. `SEQUENCE { a INTEGER }` or `{ a 1 }`, cannot be folded.
* A module without `BEGIN` or `END` (while it is typed) has no region.
* A `CHOICE` value (`kind: value`) has no braces of its own; a braced value inside of it folds.
* The object identifier of the module header is not folded.
* The regions of a class are expanded by default; nested `[ ]` groups fold on their own.

## Object Identifier, Named Bit and Enumeration Lists

These lists (object identifier values, named bit values, the named bit list of a `BIT STRING` and the enumeration
list of an `ENUMERATED`) are short, so their content stays visible when they are folded, like a one-line method in Java. The
content is shown in one line, whitespace is reduced to a single blank and comments are left out.

```text
oid OBJECT IDENTIFIER ::= {
  iso(1)          -- root
  member-body(2)
  113549
}
```

Folded, this is shown as `oid OBJECT IDENTIFIER ::= { iso(1) member-body(2) 113549 }`. The same holds for

```text
colour ENUMERATED {
  red,
  green(2),
  blue(blueValue)
} ::= blue
```

which is shown as `colour ENUMERATED { red, green(2), blue(blueValue) } ::= blue`.

Such a list is **collapsed by default**, unless the folded line would be longer than the right margin of the code
style (*Settings → Editor → Code Style → Hard wrap at*, default 120). Then it is expanded, as every other region is.

## Constraints

Constraints can be very complex (`(INCLUDES INTEGER (0..5) | INTEGER (10..15))`, `((0..100) ^ (0..50) EXCEPT 7)`), so
they are hidden by default, to keep the declaration readable: every constraint is **always collapsed** when a file is
opened and shown as `(...)`, no matter if it stands in one line or spans several lines. Expand it with the fold mark
in the gutter or the action *Expand Code Block* to read it.

```text
code IA5String (SIZE (1..limit) ^ FROM ("A".."Z" | "-_")) ::= "AB-C"
```

is shown as `code IA5String (...) ::= "AB-C"`.

* Only the **outermost** constraint folds. The constraints inside of it (the `SIZE (1..limit)` and the `FROM (...)`
  above) belong to its region and are not folded on their own.
* Several constraints in a row (`INTEGER (0..100) (10..20)`) fold one by one, as do the constraint in front of `OF` and the
  one of the element type of a `SEQUENCE OF` (`SEQUENCE SIZE (2) OF INTEGER (0..9)`).
* A constraint which is not complete yet (closing parenthesis missing) or empty (`()`) has no region.
