# Information Object Classes

An information object class assignment (ITU-T X.681, clauses 9 and 10) names a class: an interface of known fields, which
information objects fill with their own types and values. Only the class assignment itself is supported, with its fields
and its `WITH SYNTAX` list:

```asn1
OPERATION ::= CLASS {
    &code       INTEGER UNIQUE,
    &name       UTF8String OPTIONAL,
    &Argument,
    &Result     OPTIONAL
}
WITH SYNTAX {
    CODE &code
    [NAME &name]
    ARGUMENT &Argument
    [RESULT &Result]
}
```

`CLASS`, `UNIQUE` and `SYNTAX` (behind `WITH`) are keywords. The name of a class starts with an uppercase letter and shares
the namespace of the type assignments of the module.

## Fields

Every field starts with an ampersand, and the first letter of its name tells what it is:

| Field                | Kind        | Holds                 | Written as                              |
|----------------------|-------------|-----------------------|-----------------------------------------|
| `&code`              | value field | a value of a type     | `&code INTEGER`, with a type            |
| `&Argument`          | type field  | a type                | `&Argument`, without a type             |

Both kinds can be `OPTIONAL` or have a `DEFAULT`; only a value field can be `UNIQUE`.

### Checks

The parser accepts every field in any spelling, so a mistake never breaks the rest of the file; the editor reports it
where it is, with a quickfix where there is an obvious repair:

* A field name without ampersand (`code INTEGER`) is an error, quickfix *Write "&code"*. The same holds for a field
  written in `WITH SYNTAX` without ampersand.
* A value field without a type (`&code`) is an error.
* A type field with a type (`&Argument INTEGER`) is an error, quickfix *Remove the type of the type field*.
* `UNIQUE` behind a type field is an error, quickfix *Remove UNIQUE*.
* The `DEFAULT` of a value field has to be a value of its type, the one of a type field has to be a type.
* A keyword that is written twice (`UNIQUE UNIQUE`, `OPTIONAL OPTIONAL`, `OPTIONAL DEFAULT 3`, `DEFAULT 3 UNIQUE`) is
  an error on the superfluous part; `UNIQUE` is written once and in front of `OPTIONAL` or `DEFAULT`.
* Two fields with the same name, a `CLASS` without field list and `WITH SYNTAX` without its list are errors.
* A class name that starts with a lowercase letter is an error on the name only, with the quickfix that capitalizes it.

## WITH SYNTAX

The list defines the words with which an object is written. Words are literals in uppercase letters, a field is written
with its ampersand, and `[ ... ]` marks an optional group, which can be nested (`[RESULT &Result [CODE &code]]`).

* A field in the list resolves to the field of the same class: *Go to declaration* (Ctrl+click) jumps to it and *Rename*
  changes the field and every use of it in the list, keeping the ampersand. A field the class does not declare is shown in
  red letters and reported.
* Anything else in the list (a stray token) is reported, the rest of the list stays intact.

## Completion

* `CLASS` behind `::=` of a type assignment, `WITH SYNTAX` behind the field list and `SYNTAX` behind `WITH`.
* The builtin types and the type assignments only behind the name of a value field; a type field offers no type.
* Behind the type of a field only `UNIQUE` (value fields only), `OPTIONAL` and `DEFAULT`, no type again; a keyword that
  is written already is not offered a second time.
* Inside the `WITH SYNTAX` list the fields of the class, with the icon and the kind of the field. A field the list uses
  already stays in the list, in red letters and behind the others.
  A field is always inserted with its ampersand, also if the name is typed without one. They are offered from the first
  character on: right behind the `&`, without the `&` and while the rest of the word still stands behind the caret.

## Highlighting

A value field (`&code`, with its ampersand, and every use of it in `WITH SYNTAX`) is shown like a field of a Java class,
a type field (`&Argument`) like a generic type of Java (teal by default). The colors are set under Settings > Editor >
Color Scheme > ASN.1 > Names (*Component (field) name and reference* and *Class type field name and reference*).

The name of a class and every reference to it (also the one in front of an object) has its own color setting, *Information
object class name and reference*. A class is no type, so it is not set with *Type assignment name and reference*; both
start with the class color of Java.

## Editor Features

* **Structure view:** a class has its own icon and its fields as children, a type field has an icon of its own, a value
  field the one of a component. Behind every field the phrase of its `WITH SYNTAX` list is shown in gray
  (`&name UTF8String  [NAME &name]`); the list itself has no node. With the caret in the list the field it belongs to is
  selected.
* **Breadcrumbs:** the path leads from the module over the class to the field; inside the `WITH SYNTAX` list the field the
  caret is in belongs to is the last crumb.
* **Sticky lines:** a class is a sticky line, its fields and the `WITH SYNTAX` list are not.
* **Folding:** the field list, the `WITH SYNTAX` list and every `[ ... ]` group fold, expanded by default.
* **Formatting:** the fields are laid out like the components of a `SEQUENCE`, the `WITH SYNTAX` list in phrases (a phrase
  ends in a field or an optional group). The code style page has the groups *CLASS* (Types) and *WITH SYNTAX* (Classes) in
  the tab Structures, and the spaces within, in front of and within empty `[ ]` of a group in the tab Spacing.

## Not supported yet

* Parameterized classes, the field kinds of X.681 other than type and value fields

Information objects and information object sets are their own topic, see [Information Objects](object-assignment.md)
and [Information Object Sets](object-set-assignment.md). A field of a class may be used as a type outside of the
class, including table constraints, see [Information From Objects](information-from-objects.md).
