# Structure

Four features show and handle the structure of an ASN.1 file: the **structure view**, the **breadcrumbs**, the
**sticky lines** and **code folding**. They all work on the same elements and use the same icons.

## Supported Notation

| Element                                              | Structure view | Breadcrumbs | Sticky lines | Folding              |
|------------------------------------------------------|:--------------:|:-----------:|:------------:|----------------------|
| Module (X.680 clause 13)                             | Yes            | Yes         | Yes          | `BEGIN` ... `END`    |
| Value assignment (clause 16)                         | Yes            | Yes         | Structures   | Value in braces      |
| Type assignment (clause 16.1), own icon              | Yes            | Yes         | Structures   | Structure in braces  |
| Components of `SEQUENCE`, `SET`, `CHOICE` (25, 27, 29) | Yes         | Yes         | Nested ones  | Between the braces   |
| `SEQUENCE OF`, `SET OF` (26, 28)                     | Element type   | Element name | No          | Value list           |
| Enumeration items, named bits (20, 22)               | Planned        | Yes         | No           | Between the braces   |
| Object identifier value (32)                         | No             | No          | No           | Between the braces   |
| Constraints (49 to 53)                               | Switchable     | No          | No           | Collapsed by default |
| Information object class, fields (X.681 clause 9)    | Yes            | Yes         | Yes          | Fields, `WITH SYNTAX` |
| Information object (X.681 clause 11)                 | `name : Class` | Yes         | No           | Body                 |
| Information object set (X.681 clause 12)             | `Name : Class` | Yes         | No           | Body                 |

## Structure View

The structure view (*View → Tool Windows → Structure*) gives an overview of an ASN.1 file. A click on a node jumps to
its place in the editor.

### Nodes

- The top level nodes are the **modules** of the file, below them their **value assignments** and **type assignments**
  in the order of the file. A type assignment always has its own icon, whatever type it assigns. The components of a
  structure are shown only where the structure is written out; below a node whose type merely names a type assignment
  (`Alias ::= Person`, `x Person ::= ...`, `a Person`) nothing is shown, the name of the type is its label.
- `SEQUENCE`, `SET` and `CHOICE` list all declared **components**, nested to any depth.
- An **information object class** has its own icon and lists its **fields**: a value field (`&code`) with the icon of a
  component, a type field (`&Argument`) with an icon of its own. Behind a field the phrase of the `WITH SYNTAX` list
  that belongs to it is shown in gray (`&name : UTF8String  [NAME &name]`); the `WITH SYNTAX` list itself has no node. With
  the caret inside of it, the field it belongs to is selected. See [Information Object Classes](class-assignment.md).
- An **information object** has its own icon and is shown as `name : Class`; its settings are not listed. See
  [Information Objects](object-assignment.md).
- An **information object set** has its own icon and is shown as `Name : Class`; its elements (objects and other sets) are its
  children. See [Information Object Sets](object-set-assignment.md).
- `SEQUENCE OF` and `SET OF` show their **element type** first. With *Show Values* switched on, one node per element
  follows.

```text
p : SEQUENCE
  name : UTF8String
  age : INTEGER  OPTIONAL
ports : SEQUENCE OF
  port : INTEGER
  [0] : INTEGER  = 80
  [1] : INTEGER  = 443
```

Every kind of node has its own icon. The nodes can be sorted alphabetically.

### View Options

Name and type are always shown. Everything else is switched in the *View Options* menu of the tool window:

| Option                               | Default | Effect                                                      |
|--------------------------------------|---------|-------------------------------------------------------------|
| Show Attributes (OPTIONAL / DEFAULT) | on      | `OPTIONAL` and `DEFAULT` values, in grey italics            |
| Show Constraints                     | off     | Constraints at the level they belong to, in violet          |
| Show Values                          | off     | Assigned values in grey, and the element nodes of lists     |
| Compact Nested Lists                 | off     | A chain of lists in one line instead of one node per level  |

With compact lists a nested list reads like its ASN.1 notation:

```text
matrix : SEQUENCE SIZE(1..3) OF row SET SIZE(1..5) OF INTEGER (0..9)  OPTIONAL
```

The *File Structure* popup (`Ctrl+F12`) follows the same options.

### Errors and Warnings

The name of a node with an error is underlined in red, with a warning in yellow. Parent nodes are marked as well, so
a problem is visible even if its node is collapsed or not shown. The marks appear as soon as the code analysis of the
editor has finished. Weak warnings, e.g. unused declarations, are not marked.

## Breadcrumbs

The breadcrumbs bar of the editor shows where the caret is inside an ASN.1 file. A click on a crumb jumps to its
element. The bar is shown by default; it is moved or switched off in *Settings → Editor → General → Breadcrumbs*.

| Element                                           | Crumb                 |
|---------------------------------------------------|-----------------------|
| Module                                            | Module name           |
| Value assignment, type assignment                 | Name                  |
| Information object class, object, object set     | Name                  |
| Field of a class                                  | `&` and the name      |
| Component of `SEQUENCE`, `SET`, `CHOICE`         | Component name        |
| Named element type of `SEQUENCE OF`, `SET OF`    | Element name          |
| Enumeration item, named bit                       | Name                  |
| Value of a component, chosen `CHOICE` alternative | Component name        |
| Element of a value list                           | Position, e.g. `[0]`  |

```text
Test DEFINITIONS ::= BEGIN
  p SEQUENCE { phone CHOICE { mobile UTF8String } } ::= { phone mobile: "123" }
END
```

With the caret inside `"123"` the bar reads *Test › p › phone › mobile*.

* The tooltip of a value assignment, type assignment, component or element type shows its declared type, e.g.
  `p : SEQUENCE`; for a type that names a type assignment this is its name.
* Inside the `WITH SYNTAX` list of a class the path leads to the field the caret belongs to (module, class, field);
  the list and its `[ ]` groups have no crumb of their own.
* The crumbs have the icons of the structure view. The crumb of a part of a value shows the icon of the type the value
  belongs to. Enumeration items and named bits have no icon.

## Sticky Lines

While scrolling, the editor keeps the first line of every block around the visible text at its top. A click on such a
line jumps to it.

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

* The fields of a class and its `WITH SYNTAX` list, objects and object sets are not pinned. Values without a name, i.e.
  a bare `{ ... }` such as the value behind `::=` or an element of a value list, are not pinned. Other declarations,
  e.g. of an `ENUMERATED` or `SEQUENCE OF INTEGER`, are not pinned either.
* The IDE pins a block only if it is at least five lines long, several blocks starting on the same line share one
  pinned line, and the number of pinned lines is limited. The limit and the feature itself can be changed in
  *Settings → Editor → General → Sticky Lines*; for deeply nested structures a higher limit may be needed.

## Code Folding

Parts of an ASN.1 file can be folded in the editor, with the fold marks in the gutter or the actions *Fold Code Block*
and *Expand Code Block*. A folded region is shown as `...`. Modules, structures and documentation comments are
expanded when a file is opened; lists with a short content and all constraints are collapsed.

| Element                              | Folded text                              | Shown as                |
|--------------------------------------|------------------------------------------|-------------------------|
| Module                               | From `BEGIN` to `END`, both included     | `...` instead of both   |
| Documentation comment                | The whole comment, spanning lines only   | `/**...*/`              |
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

### Lists with a short content

Object identifier values, named bit values, the named bit list of a `BIT STRING` and the enumeration list of an
`ENUMERATED` are short, so their content stays visible when they are folded, like a one-line method in Java. The
content is shown in one line, whitespace is reduced to a single blank and comments are left out.

```text
oid OBJECT IDENTIFIER ::= {
  iso(1)          -- root
  member-body(2)
  113549
}
```

Folded, this is shown as `oid OBJECT IDENTIFIER ::= { iso(1) member-body(2) 113549 }`. Such a list is **collapsed by
default**, unless the folded line would be longer than the right margin of the code style
(*Settings → Editor → Code Style → Hard wrap at*, default 120). Then it is expanded, as every other region is.

### Body of an information object

A folded body written in the raw notation (`{ &Argument BOOLEAN, &code 1 }`) is shown as if it was written in the
notation of `WITH SYNTAX` of its class, in the order of the list: `{ CODE 1 ARGUMENT BOOLEAN }`; it is cut at the right
margin like every body of an object. If the class has no `WITH SYNTAX` list, only `{...}` is shown. A body in the
notation of `WITH SYNTAX` is shown as it is written. The body of an object set is shown the same way
(`{ read | write }`).

### Constraints

Constraints can be very complex (`(INCLUDES INTEGER (0..5) | INTEGER (10..15))`, `((0..100) ^ (0..50) EXCEPT 7)`), so
they are hidden by default, to keep the declaration readable: every constraint is **always collapsed** when a file is
opened and shown as `(...)`, no matter if it stands in one line or spans several lines. Expand it with the fold mark
in the gutter or the action *Expand Code Block* to read it.

```text
code IA5String (SIZE (1..limit) ^ FROM ("A".."Z" | "-_")) ::= "AB-C"
```

is shown as `code IA5String (...) ::= "AB-C"`.

* Only the **outermost** constraint folds. The constraints inside of it belong to its region and are not folded on
  their own.
* Several constraints in a row (`INTEGER (0..100) (10..20)`) fold one by one, as do the constraint in front of `OF` and
  the one of the element type of a `SEQUENCE OF` (`SEQUENCE SIZE (2) OF INTEGER (0..9)`).
* A constraint which is not complete yet (closing parenthesis missing) or empty (`()`) has no region.

### Notes

* A structure or value written in a single line, e.g. `SEQUENCE { a INTEGER }` or `{ a 1 }`, cannot be folded.
* A module without `BEGIN` or `END` (while it is typed) has no region.
* A `CHOICE` value (`kind: value`) has no braces of its own; a braced value inside of it folds.
* The object identifier of the module header is not folded.
* Only [documentation comments](documentation-comments.md) fold, other comments do not.
* The regions of a class are expanded by default; nested `[ ]` groups fold on their own.

## Not supported yet

* Enumeration items and named bits as nodes of the structure view
