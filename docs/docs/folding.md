# Code Folding

Parts of an ASN.1 file can be folded in the editor, with the fold marks in the gutter or the actions *Fold Code Block*
and *Expand Code Block*. A folded region is shown as `...`. All regions are expanded when a file is opened.

## Regions

| Element                              | Folded text                              | Shown as                |
|--------------------------------------|------------------------------------------|-------------------------|
| Module                               | From `BEGIN` to `END`, both included     | `...` instead of both   |
| `SEQUENCE`, `SET` and `CHOICE`       | Between `{` and `}`, spanning lines only | `{...}`, braces visible |
| Value of `SEQUENCE`, `SET`           | Between `{` and `}`, spanning lines only | `{...}`, braces visible |
| Value of `SEQUENCE OF`, `SET OF`     | Between `{` and `}`, spanning lines only | `{...}`, braces visible |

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

## Notes

* A structure or value written in a single line, e.g. `SEQUENCE { a INTEGER }` or `{ a 1 }`, cannot be folded.
* A module without `BEGIN` or `END` (while it is typed) has no region.
* A `CHOICE` value (`kind: value`) has no braces of its own; a braced value inside of it folds.
* Object identifier values, named bit values, enumerations, named bits and constraints are not folded.
