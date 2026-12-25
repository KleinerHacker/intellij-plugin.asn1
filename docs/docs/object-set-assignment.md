# Information Object Sets

An information object set (ITU-T X.681, clause 12) is a set of [information objects](object-assignment.md) of one
[class](class-assignment.md). It is written like an object, but its name starts with an uppercase letter and its body
lists the elements of the set:

```asn1
OPERATION ::= CLASS {
    &code INTEGER UNIQUE
}
WITH SYNTAX { CODE &code }

read  OPERATION ::= { CODE 1 }
write OPERATION ::= { CODE 2 }
reset OPERATION ::= { CODE 3 }

ReadWrite   OPERATION ::= { read | write }
NotReset    OPERATION ::= { ReadWrite ^ ReadWrite }
Everything  OPERATION ::= { ALL EXCEPT reset }
Extensible  OPERATION ::= { read, ..., write }
```

An assignment is an object set if its name starts with an uppercase letter, the word behind it is a class declared in
the file and `{` follows the `::=`. With a lowercase name it is an [information object](object-assignment.md).

## Elements and operators

* **Elements** are the names of objects, the names of other object sets and inline object definitions (`{ CODE 9 }`).
  Every element must belong to the class of the set.
* **Union**: `|` or `UNION`. **Intersection**: `^` or `INTERSECTION`. **Difference**: `EXCEPT`. **Everything but**:
  `ALL EXCEPT`.
* **Parentheses** group a part of the set: `{ (read | write) ^ ReadWrite }`.
* **Extension marker**: `...` makes the set extensible; it stands between commas, once, on the top level
  (`{ read, ..., write }`); `{ ... }` alone is allowed.

## Checks

The parser accepts everything written in a set. The following mistakes are reported afterwards:

| Mistake                                                     | Reported on     |
|-------------------------------------------------------------|-----------------|
| The class is not declared in the module                      | The class       |
| The set has no element                                       | The body        |
| An element is no object and no set of the module             | The element     |
| An element belongs to another class                          | The element     |
| A set contains itself, directly or through other sets        | The element     |
| An operator without a left or right operand                  | The operator    |
| Two elements without an operator                             | The element     |
| `ALL` without `EXCEPT`                                       | `ALL`           |
| A comma between two elements without the extension marker    | The comma       |
| The extension marker twice, in a group, or without commas    | The marker      |
| An item that belongs to no part of the notation              | The item        |
| A group in parentheses that is not closed                    | The parenthesis |
| The name is already used by a type, class or set             | The name        |
| Nothing refers to the set (weak warning, greyed out)         | The name        |

## Quickfixes

* **Remove unused declaration** (on an unused set): deletes the set.

## References and highlighting

The class and the elements support navigation (Ctrl+click); the class, the objects and the sets are renamed together with
their uses in a set. A set can be used by its name as an element of another set.

A set is shown like an object (same color, italic), additionally in bold. The color is set under Settings > Editor >
Color Scheme > ASN.1 > Names (*Information object set name and reference*).

## Completion

Behind the name of an assignment the classes of the module are offered. In the body of a set the objects and sets of the
class of the set are offered at the start and behind an operator, together with `ALL EXCEPT` and `...` at the start;
behind an element the operators and `, ...`.

## Structure, folding and formatting

* The structure view and the breadcrumbs show a set with its own icon as `Name : Class`; the elements are its children.
  A set is no sticky line.
* The body of a set that spans several lines is folded like the body of an object in the notation of `WITH SYNTAX`: its
  content is shown in one line (`{ read | write }`), cut with an ellipsis behind the last word that fits before the right
  margin, expanded by default. See [Structure](structure.md#code-folding).
* The formatter has an own option for the body of a set, see [Code Formatting](formatting.md). By default a set stays in
  one line as long as it fits before the right margin.
