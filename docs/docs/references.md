# References

A name that stands for a declaration resolves to it: *Ctrl+Click* jumps to the declaration, *Shift+F6* renames the
declaration and every reference to it, from both sides. A reference that resolves to nothing is shown in red letters,
see [Highlighting](highlighting.md). References are resolved inside their own module; a name may be used in front of
its declaration.

## Supported Notation

| Reference                                                           | Resolves to                                      | Spec                | Status      |
|---------------------------------------------------------------------|--------------------------------------------------|---------------------|-------------|
| Type name wherever a type is written (`x Person`, `SEQUENCE OF Person`, `INCLUDES Person`, `CONTAINING Person`) | Type assignment, followed through any number of further type assignments | X.680 clause 16.1 | Implemented |
| Value name as a value (`DEFAULT maxAge`)                            | Value assignment, with a check of its type       | X.680 clause 16     | Implemented |
| Value name as a tag number                                          | `INTEGER` value assignment                       | X.680 clause 30     | Implemented |
| Value name as a bit position or an arc (`urgent(x)`, `arc(some-value)`) | `INTEGER` value assignment                    | X.680 clauses 22, 32 | Implemented |
| Named bit in a `BIT STRING` value (`{ urgent, active }`)             | Named bit of the declared type                   | X.680 clause 22     | Implemented |
| Enumerated value (`no`)                                              | Enumeration item of the declared type            | X.680 clause 20     | Implemented |
| Name in a `SEQUENCE`/`SET` value (`{ name "Max" }`)                  | Component of the declared type                   | X.680 clauses 25, 27 | Implemented |
| Alternative in a `CHOICE` value (`phone: "0"`)                       | Alternative of the declared type                 | X.680 clause 29     | Implemented |
| Component in `WITH COMPONENTS { age (0..9) }`                        | Component of the constrained type                | X.680 clauses 49 to 53 | Implemented |
| Class name behind an object or object set name, in `Class.&field`    | Class assignment                                 | X.681 clause 9      | Implemented |
| Field in `WITH SYNTAX`, in `Class.&field`, in the raw notation of an object (`&code 1`) | Field of the class           | X.681 clauses 9, 11, 14 | Implemented |
| Word of the `WITH SYNTAX` notation of an object (`CODE 1`)           | Word of the `WITH SYNTAX` list of the class      | X.681 clause 11     | Implemented |
| Object used as a value, element of an object set                     | Object or object set                             | X.681 clauses 11, 12 | Implemented |
| Object set in a table constraint (`({Operations})`)                  | Object set of the class of the field             | X.682 clauses 10 to 12 | Implemented |
| Relational reference `{@opcode}`                                     | Sibling component of the enclosing structure     | X.682 clauses 10 to 12 | Implemented |
| Name behind `IMPORTS`, `Module.Type` references                      | Declaration in another module                    | X.680 clause 13     | Planned     |

## Checks that belong to a reference

* A reference that cannot be resolved is shown in red letters.
* A reference to a declaration of the wrong kind is an error (e.g. a named bit value on a type that is not a
  `BIT STRING`, or a value of another type than the one required).
* A chain of type references that leads back to itself is an error, as are a duplicate type assignment name and a type
  assignment named like a builtin type.
* The value of a type that names a type assignment is checked against the type at the end of the chain, with all its
  constraints; the names, completion and tags of that type apply as well.
* The case of a name is part of the language: a type or module name has to start with an upper case letter, a value,
  component, enumeration item or named bit with a lower case one. A wrong case is an error on the name only, with a
  quickfix that changes the first letter (references included); the declaration still resolves.

## Usages

Above every declaration that is used, the editor shows the number of its usages, as known from Java: above types,
values, classes, objects, object sets, class fields, components, enumeration items and named bits. A click lists the
usages, as does *Alt+F7* (*Find Usages*) on the name. The words of the `WITH SYNTAX` notation of an object count as
usages of the field they set. A declaration without a usage has no such line; neither has one that does not start its
line. The line is switched under *Settings | Editor | Inlay Hints | Code vision | Usages*.

## Unused declarations

A value assignment, type assignment, information object, information object set, named bit, enumeration item or
component that nothing refers to is reported as unused, with a quickfix that removes it together with the comma next to
it. Exports are not supported yet, so a declaration counts as used only inside its module.

## Not supported yet

* `IMPORTS` and `EXPORTS`, references into other modules
