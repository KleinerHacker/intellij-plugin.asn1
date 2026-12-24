# Information Objects

An information object (ITU-T X.681, clause 11) is an instance of an [information object class](class-assignment.md): it
sets the fields the class declares. It is written like a value assignment, with the class as its type:

```asn1
OPERATION ::= CLASS {
    &code       INTEGER UNIQUE,
    &name       UTF8String OPTIONAL,
    &Argument
}
WITH SYNTAX {
    CODE &code
    [NAME &name]
    ARGUMENT &Argument
}

-- the notation of WITH SYNTAX
read OPERATION ::= {
    CODE 1
    NAME "read"
    ARGUMENT INTEGER
}

-- the raw notation
write OPERATION ::= {
    &code 2,
    &Argument OCTET STRING
}
```

The name of an object starts with a lowercase letter and shares the namespace of the value assignments. A name that starts
with an uppercase letter makes the assignment an [information object set](object-set-assignment.md). An assignment is
an object if the word behind its name is a class declared in the file and `{` follows the `::=`.

## Notations

* **Raw notation** - every field is introduced by its name with an ampersand (`&code 1`), the settings are separated by
  commas. A value field is followed by its value, a type field by its type.
* **WITH SYNTAX** - the words of the `WITH SYNTAX` list of the class introduce the fields; the settings of optional groups
  can be left out, the brackets are not written. A word that is no literal of the list is an error.

One object uses one of both notations.

## Checks

The parser accepts everything written in an object. The following mistakes are reported afterwards:

| Mistake                                              | Reported on          |
|------------------------------------------------------|----------------------|
| The class is not declared in the module               | The class            |
| The class has no such field                           | The field            |
| A field is set twice                                  | The second setting   |
| A mandatory field (no `OPTIONAL`, no `DEFAULT`) is missing | The object name |
| A value field without value, a type field without type | The field           |
| An item that belongs to no field                      | The item             |
| A word that the `WITH SYNTAX` list does not know       | The word             |
| The notation of `WITH SYNTAX` for a class without a list | The first item   |
| A missing or superfluous comma in the raw notation     | The setting or comma |
| The value of a `UNIQUE` field is used by an earlier object of the class | The value |
| The name is already used by a value assignment or object | The name           |
| The value of a value field has another form than the type of the field | The value |
| Nothing refers to the object (weak warning, greyed out)  | The name           |

## Quickfixes

* **Add missing fields with default values** (on a missing mandatory field): writes every missing field behind the last
  setting, in the notation the object already uses (`&code 0` in the raw notation, `CODE 0` in the notation of
  `WITH SYNTAX`). A value field gets the placeholder of its type, a type field `INTEGER`.
* **Remove unused declaration** (on an unused object): deletes the object.

## References and highlighting

The class, the field names of the raw notation and the words of `WITH SYNTAX` support navigation (Ctrl+click); the class and
the fields are renamed together with their uses. An object can be used by its name as a value, e.g. as the setting of a
field of another object, and is renamed together with its uses.

An object is shown in its own color, which starts like the name of a Java class, in italics. An object is no value but a
concrete form of its class: it is never encoded, it works on the level of types. The color is set under Settings >
Editor > Color Scheme > ASN.1 > Names (*Information object name and reference*; a set takes the color of an object, in bold). The fields of the raw notation take the
color of the field they set.

## Completion

* Behind the name of an object, the classes of the module are offered next to the types.
* In the body, behind `&` the fields of the class.
* Where a setting starts, the fields as `&name` and the words of the `WITH SYNTAX` list; while the body is empty both are
  offered, afterwards only the notation in use. Mandatory fields come first. A field typed without its ampersand is
  inserted with it.
* A field that is set already stays in the list, in red letters and behind the others, so everything that is available
  stays visible.
* Behind a field or a word, the types for a type field, `TRUE`, `FALSE`, `NULL` and enumeration items for a value field.

## Formatting

*Reformat Code* lays out the body of an object in phrases, like the `WITH SYNTAX` list of a class, with own settings for
the body and for the parts of one phrase, separately for the raw notation (always wrapped by default) and for the
notation of `WITH SYNTAX` (in one line if it fits, by default). See [Code Formatting](formatting.md#information-objects).

## Folding

The body of an object folds between its braces if it spans several lines. The folded body shows its content in one
line, as the formatter writes it if every phrase is forced into one line (`{ CODE 1 ARGUMENT BOOLEAN }`). If that line
does not fit before the right margin of the code style, the text is cut behind the last word that still fits and ends
with an ellipsis (`{ CODE 1 ARGUMENT...}`); if not even the first word fits, only the ellipsis is shown. The body is
expanded by default.
