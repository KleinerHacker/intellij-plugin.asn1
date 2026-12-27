# Information From Objects

A field of an [information object class](class-assignment.md) may be used as a type wherever a type is written (ITU-T
X.681, clause 14): `ClassName.&field`. A type field yields its type directly, a value or value-set field the type it
was declared with.

```asn1
OPERATION ::= CLASS {
    &code INTEGER UNIQUE,
    &Argument
}

ArgumentType ::= OPERATION.&Argument          -- a type field: Argument's own type

Invoke ::= SEQUENCE {
    opcode   OPERATION.&code,                 -- a value field: the type it was declared with, INTEGER
    argument OPERATION.&Argument
}
```

Such a type is accepted at every type position, including inline component types, the element type of
`SEQUENCE OF`/`SET OF` and a tagged type.

## Open Types

A type field (`OPERATION.&Argument`) stands for an *open type*: which type it is, is only said by each value. Such a
value names its type in front of it, separated by a colon (X.681 clause 14.6):

```asn1
number    ArgumentType ::= INTEGER : 5
numbers   ArgumentType ::= SEQUENCE OF INTEGER : { 1, 2 }
```

The value is checked against the type written in front of it. A type written in front of the value of a type that is no
open type is reported as a mismatch.

An open type has no tag of its own, so a tag in front of it is always explicit, whatever the tag default says;
`IMPLICIT` there is an error (see [Tagging](tagging.md)).

## Table Constraints

A field used this way may carry a table constraint (ITU-T X.682, clauses 10 to 12): a parenthesized reference to an
[information object set](object-set-assignment.md) of the same class, restricting the field to the values it takes in
that set, optionally followed by a relational ("at") reference to a sibling component:

```asn1
read  OPERATION ::= { CODE 1 }
write OPERATION ::= { CODE 2 }
Operations OPERATION ::= { read | write }

Invoke ::= SEQUENCE {
    opcode   OPERATION.&code ({Operations}),
    argument OPERATION.&Argument ({Operations}{@opcode})
}
```

The relational reference names a component declared next to the constrained one, in the same `SEQUENCE`, `SET` or
`CHOICE`; it has no meaning outside of one.

## Checks

The parser accepts every class and field name and every table constraint written behind a type. The following
mistakes are reported afterwards:

| Mistake                                                              | Reported on      |
|------------------------------------------------------------------------|-------------------|
| The class is not declared in the module                                | The class         |
| The field name is written without an ampersand                        | The field name    |
| The class has no field of that name                                    | The field name    |
| A table constraint stands behind a type that is not `Class.&field`     | The constraint    |
| The object set is no object and no object set of the module            | The object set    |
| The object set belongs to another class than the constrained field     | The object set    |
| A relational reference names no component of the surrounding structure | The reference     |
| A relational reference is written outside of a `SEQUENCE`, `SET` or `CHOICE` component | The reference |

## References and highlighting

The class, the field, the object set and the relational reference all support navigation (Ctrl+click) and rename. The
class is shown in the color of a class, the field like the field it resolves to (a value field like a Java field, a
type field like a Java generic type) - the same colors as their definitions. The object set is shown like an object
or object set definition, the relational reference like a component.

## Completion

A declared class is offered at every type position; behind its `.` the fields of that class, inserted with their
ampersand. The completion list pops up automatically behind `.`, as far as the IDE's global autopopup setting allows
it. Inside the first `{ }` of a table constraint the objects and sets of the field's class are offered; behind `@`
the components of the surrounding structure.

## Formatting

The space around the `.` is an own option (code style tab *Spacing*, group *Information from objects*), off by
default (`OPERATION.&ArgumentType`). See [Code Formatting](formatting.md). The braces of a table constraint are laid
out like every other pair of braces.
