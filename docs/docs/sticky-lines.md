# Sticky Lines

While scrolling, the editor keeps the first line of every block around the visible text at its top. A click on such a
line jumps to it.

## Pinned Lines

| Block                                             | Pinned line                    |
|---------------------------------------------------|--------------------------------|
| Module                                            | Line with the module name      |
| Declaration of a `SEQUENCE`, `SET` or `CHOICE`    | Line with the name             |
| Declaration of a list of such structures          | Line with the name             |
| Type assignment of such a structure or list       | Line with the name             |
| Information object class                          | Line with the name             |
| Named value of a `SEQUENCE`, `SET` or `CHOICE`    | Line with the name             |

Every level of nested structures gets its own line.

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

Scrolled to `work NULL`, the lines of `Test`, `p`, `address` and `kind` are pinned.

The fields of a class and its `WITH SYNTAX` list are not pinned.

Values without a name, i.e. a bare `{ ... }` such as the value behind `::=` or an element of a value list, are not
pinned. Other declarations, e.g. of an `ENUMERATED` or `SEQUENCE OF INTEGER`, are not pinned either.

## Limits of the IDE

* A block is only pinned if it is at least five lines long.
* Several blocks starting on the same line share one pinned line.
* The number of pinned lines is limited. The limit and the feature itself can be changed in
  *Settings → Editor → General → Sticky Lines*; for deeply nested structures a higher limit may be needed.
