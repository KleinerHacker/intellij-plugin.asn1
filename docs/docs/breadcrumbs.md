# Breadcrumbs

The breadcrumbs bar of the editor shows where the caret is inside an ASN.1 file. A click on a crumb jumps to its
element.

## Crumbs

| Element                                          | Crumb                 |
|--------------------------------------------------|-----------------------|
| Module                                           | Module name           |
| Value assignment                                 | Name                  |
| Type assignment                                  | Name                  |
| Information object class                         | Name                  |
| Information object                               | Name                  |
| Information object set                           | Name                  |
| Field of a class                                 | `&` and the name      |
| Component of `SEQUENCE`, `SET`, `CHOICE`         | Component name        |
| Named element type of `SEQUENCE OF`, `SET OF`    | Element name          |
| Enumeration item, named bit                      | Name                  |
| Value of a component, chosen `CHOICE` alternative | Component name       |
| Element of a value list                          | Position, e.g. `[0]`  |

```text
Test DEFINITIONS ::= BEGIN
  p SEQUENCE { phone CHOICE { mobile UTF8String } } ::= { phone mobile: "123" }
END
```

With the caret inside `"123"` the bar reads *Test › p › phone › mobile*.

The tooltip of a value assignment, type assignment, component or element type shows its declared type, e.g.
`p : SEQUENCE`; for a type that names a type assignment this is its name. A type assignment always has its own icon.

Inside the `WITH SYNTAX` list of a class the path leads to the field the caret is in belongs to (module, class, field);
the list and its `[ ]` groups have no crumb of their own.

The crumbs have the same icons as the nodes of the [Structure View](structure-view.md). The crumb of a part of a value
shows the icon of the type the value belongs to. Enumeration items and named bits have no icon.

## Settings

The bar is shown by default. It can be moved or switched off in *Settings → Editor → General → Breadcrumbs*.
