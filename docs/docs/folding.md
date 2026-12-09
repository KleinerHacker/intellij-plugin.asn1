# Code Folding

Parts of an ASN.1 file can be folded in the editor, with the fold marks in the gutter or the actions *Fold Code Block*
and *Expand Code Block*. A folded region is shown as `...`. All regions are expanded when a file is opened.

## Regions

| Element                              | Folded text                              | Shown as                |
|--------------------------------------|------------------------------------------|-------------------------|
| Module                               | From `BEGIN` to `END`, both included     | `...` instead of both   |
| `SEQUENCE`, `SET` and `CHOICE`       | Between `{` and `}`, spanning lines only | `{...}`, braces visible |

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
  } ::= {}
END
```

Folding the module shows `Test DEFINITIONS ::= ...`. Folding `p` shows `p SEQUENCE {...} ::= {}`. Every nested
structure can be folded on its own.

## Notes

* A structure written in a single line, e.g. `SEQUENCE { a INTEGER }`, cannot be folded.
* A module without `BEGIN` or `END` (while it is typed) has no region.
* Lists of values, enumerations, named bits and constraints are not folded.
