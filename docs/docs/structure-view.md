# Structure View

The structure view (*View → Tool Windows → Structure*) gives an overview of an ASN.1 file. A click on a node jumps to
its place in the editor.

## Nodes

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
  [Information Object Assignment](object-assignment.md).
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

## View Options

Name and type are always shown. Everything else is switched in the *View Options* menu of the tool window:

| Option                             | Default | Effect                                                      |
|------------------------------------|---------|-------------------------------------------------------------|
| Show Attributes (OPTIONAL / DEFAULT) | on    | `OPTIONAL` and `DEFAULT` values, in grey italics            |
| Show Constraints                   | off     | Constraints at the level they belong to, in violet          |
| Show Values                        | off     | Assigned values in grey, and the element nodes of lists     |
| Compact Nested Lists               | off     | A chain of lists in one line instead of one node per level  |

With compact lists a nested list reads like its ASN.1 notation:

```text
matrix : SEQUENCE SIZE(1..3) OF row SET SIZE(1..5) OF INTEGER (0..9)  OPTIONAL
```

The *File Structure* popup (`Ctrl+F12`) follows the same options.

## Errors and Warnings

The name of a node with an error is underlined in red, with a warning in yellow. Parent nodes are marked as well, so
a problem is visible even if its node is collapsed or not shown. The marks appear as soon as the code analysis of the
editor has finished. Weak warnings, e.g. unused declarations, are not marked.
