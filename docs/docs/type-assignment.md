# Type Assignments

A type assignment (ITU-T X.680, clause 16.1) gives a type a name, which can be used wherever a type is written:

```asn1
Level   ::= INTEGER (0..9)
Grade   ::= Level
Person  ::= SEQUENCE { name UTF8String, level Grade OPTIONAL }

best    Grade  ::= 7
max     Person ::= { name "Max", level 3 }
```

The type behind `::=` is the very same type notation a value assignment is typed with, so everything that can be
written there (see [Builtin Types](builtin-types.md), [Constraints](constraints.md) and [Tagging](tagging.md)) can be
assigned: a builtin type, tags, constraints, `SEQUENCE`, `SET`, `CHOICE`, `ENUMERATED`, `BIT STRING`,
`SEQUENCE OF`/`SET OF` and the name of another type assignment. Type assignments need no separator; the next
assignment starts at the next `Name ::=`.

## References

* A type name resolves to the type assignment of the same module, wherever in the module it is declared, also behind
  the place where it is used. *Rename* on the declaration changes every reference and the other way round.
* A name without a type assignment is shown in red letters, like an unresolved symbol.
* The chain of references is followed to any depth, the type at its end decides. `Grade ::= Level`,
  `Level ::= INTEGER (0..9)` make `best Grade ::= 10` an error, because all constraints of the chain have to hold.
* A chain that leads back to itself (`A ::= B`, `B ::= A`) is marked as error at every reference of it. A
  `SEQUENCE OF` that contains its own type (`Tree ::= SEQUENCE OF Tree`) is allowed.
* A type that has no finite value is marked with a warning on its name (X.680 clause 3.6.55): its recursion has no way
  out, e.g. `Loop ::= SEQUENCE { next Loop }` or `Loop ::= CHOICE { again Loop }`. An `OPTIONAL` or `DEFAULT`
  component, a list that may be empty and a `CHOICE` alternative without recursion are ways out. A warning only, since
  the specification leaves this to the author of the module.
* A type assignment named like a word of a builtin type (`INTEGER ::= BOOLEAN`) and two type assignments with
  the same name in one module are marked as error.
* A type name must start with an uppercase letter (X.680 clause 12.2). A name that starts with a lowercase letter
  (`person ::= INTEGER`) is marked as error on the name only; the declaration, its type and everything behind it are
  still understood, so rename and the checks of the following assignments keep working. The quickfix *Rename to "Person"*
  makes the first letter an uppercase one and renames the references with it.
* The spelling of every name is only checked, never required to parse: a value name, component name, enumeration item or
  named bit that starts with an uppercase letter (`Limit INTEGER ::= 5`) is marked as error on the name with the quickfix
  *Rename to "limit"*, and a type assignment with a lowercase name can still be referenced.

## What follows the Chain

The values of a type that names a type assignment behave exactly as if the type at the end of the chain was written
in place:

* the check of the value against the type, including the constraints of every type of the chain,
* the names of `SEQUENCE`/`SET` components, `CHOICE` alternatives, enumeration items and named bits, with references,
  rename, completion and the check of missing mandatory components (with its quickfix),
* `DEFAULT` and `OPTIONAL` of components, and the elements of `SEQUENCE OF`/`SET OF`,
* the tags: a reference takes the tags of the type behind it for the check of duplicate tags and a `CHOICE` behind a
  reference is still an untagged `CHOICE`.

## Highlighting

The name of a type assignment and every resolved reference are shown like the name of a Java class. The color is set
under Settings > Editor > Color Scheme > ASN.1 (*Type assignment name and reference*).

## Completion

The names of the type assignments of the module are offered in every place where the builtin types are offered:
behind the name of a value assignment, behind `::=` of a type assignment, behind `OF` and behind a tag, and behind
`INCLUDES` and `CONTAINING` in a constraint. The type assignment that is just written is not offered.

## Unused Type Assignments

A module has no exports yet, so a type assignment that no type reference of the module uses is reported as unused,
with a quickfix that removes it.

## Extract a Type

The intention *Extract the type into its own type definition* (Alt+Enter) is offered at the type of a value assignment
or of a type assignment, also inside of it, and moves the whole type with its tags, constraints and component lists
into a type assignment in front of the assignment:

```asn1
limit INTEGER (1..9) ::= 5
```

becomes

```asn1
Limit ::= INTEGER (1..9)

limit Limit ::= 5
```

Afterwards the caret stands in the name of the new type with the in place rename started, so the name can be typed
right away. The proposed name is the name of the value assignment with an upper case first letter; if the module has a
type of that name, `Type` and then a number are appended (`LimitType`, `LimitType2`).

The same works for a type assignment, whose own name is taken, so `Type` is appended to it:

```asn1
Person ::= SEQUENCE { name UTF8String, age INTEGER }
```

becomes

```asn1
PersonType ::= SEQUENCE { name UTF8String, age INTEGER }

Person ::= PersonType
```

The new type is a type assignment itself, so it can be extracted again and again (`PersonTypeType`, ...). No warning
is reported for a structure in a type assignment, a structure is what a type assignment is for.

If the module writes the same type in further places, a dialog asks whether they are replaced by the new type as well:

* *Replace identical types* replaces every place that writes exactly the same type. A type is compared with its tags,
  its words, its lists and its constraints, token by token; whitespace and comments do not matter, a different component
  name does. As a tag or a constraint makes another type, `INTEGER` does not match `INTEGER (1..9)`.
* *Replace complete types* also replaces the type inside of places that write it with further tags in front or further
  constraints behind it (X.680 allows both behind a type reference). Only the same part is replaced, the tags and
  constraints stay: `INTEGER (1..9)` becomes `PersonType (1..9)` and `[0] INTEGER` becomes `[0] PersonType`.

The dialog is shown only if there is such a place, the state of its checkboxes is remembered, and cancelling it cancels
the extraction. Only the module of the extracted type is searched.

A `SEQUENCE`, `SET` or `CHOICE` written out as the type of a value assignment is reported as weak warning, as
structures should be defined as their own types. The quickfix of the warning does the same as the intention, which is
not offered there.

## Editor Features

Reformat Code, code folding, the tag inlay hints and intentions, the change of the tag default and the checks of
constraints work for a type assignment exactly like for the type of a value assignment. The structure view, the
breadcrumbs and the sticky lines show a type assignment with its own icon, whatever type it assigns.

## Not supported yet

* Exports and imports, `Module.Type` references
* Parameterized type assignments
