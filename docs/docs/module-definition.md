# Module Definition

The first part of every ASN.1 module (ITU-T X.680, clause 13) is the module header:

```asn1
MyModule { iso(1) identified-organization(3) dod(6) internet(1) private(4) 1 }
DEFINITIONS XER INSTRUCTIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN
    -- module body
END
```

## Syntax

| Part                | Variants                                                                       |
|---------------------|--------------------------------------------------------------------------------|
| Module name         | Starts with an upper case letter; single hyphens allowed, none at the end      |
| Module name (wrong case) | A name starting with a lower case letter is still parsed as the module name, but reported as an error |
| Object identifier   | Optional, in braces; at least one component                                    |
| Encoding reference  | Optional, e.g. `XER INSTRUCTIONS`                                              |
| Tag default         | Optional: `EXPLICIT TAGS`, `IMPLICIT TAGS` or `AUTOMATIC TAGS`, see [Tagging](tagging.md) |
| Extension default   | Optional: `EXTENSIBILITY IMPLIED`                                              |

The order of the defaults is: encoding reference, tag default, extension default. A wrong order or a repeated
default is reported as error. Comments (`-- ...` and nested `/* ... */`) and line breaks are allowed between all
parts. How the header is laid out by the code formatter is described in [Code Formatting](formatting.md). A new
module with such a header is created by the dialog described in [File Types](file-types.md#new-asn1-file).

## Module Body

The module body (ITU-T X.680, clause 16) is a sequence of value assignments and type assignments:

```asn1
name  type  ::=  value
Name  ::=  type
```

`type` is a generic type reference, not a fixed set of keywords: a builtin type (see
[Builtin Types](builtin-types.md)) and the name of a type assignment (see [Type Assignments](type-assignment.md))
use the same syntax. The value of
`OBJECT IDENTIFIER`, the number and string types, `BOOLEAN`, `NULL` and the simple literal form of `BIT STRING`/
`OCTET STRING` is checked and structured by the parser; a value that does not match the declared type is
reported as an error. The value of every other type is accepted without checks, see
[Builtin Types](builtin-types.md) for the current state. Two value assignments with the same name in one module
are reported as an error, on every declaration after the first one. A value assignment that no reference in the
module ever uses (see [Builtin Types](builtin-types.md) for the equivalent check on a named bit, enumeration item
or `SEQUENCE`/`SET`/`CHOICE` component) is reported too, with a quickfix that removes it. Type assignments
(`Name ::= Type`) are described in [Type Assignments](type-assignment.md). Exports and imports are not parsed yet;
unrelated text in the body is accepted without an error.

## Object Identifier Checks

The object identifier of the module header and the value of an `OBJECT IDENTIFIER` are checked against the rules of
ITU-T X.660 and X.680 clause 32. An error is marked right at the name or the number that is wrong:

| Error                                                              | Marked            | Example          |
|--------------------------------------------------------------------|-------------------|------------------|
| The first arc is not `itu-t(0)`, `iso(1)` or `joint-iso-itu-t(2)`  | Name or number    | `{ itu(0) 5 }`   |
| The second arc below `itu-t(0)` and `iso(1)` is above 39           | Number            | `{ iso(1) 40 }`  |
| A name without number that is not known at this position           | Name              | `{ iso foo }`    |
| A name and a number that contradict the known arcs                 | Number            | `{ iso(2) }`     |

An arc that follows these rules but that the object identifier registry does not know at its position, although it
knows other arcs there (e.g. `{ 1 30 }`), is marked as weak warning, because it may be a mistake or an arc the
registry does not list yet.

The same rules apply in the object identifier editor. Not checked are `RELATIVE-OID` values, an object identifier
that is still incomplete, and an arc that refers to a value assignment of the module (`{ base 5 }`) together with
every arc behind it.

## Modules and Files

ITU-T X.680 knows no files: a file may hold any number of modules, and the name of a file has no meaning for the
modules in it. Common tools and module collections follow the convention of one module per file, named like the
module. Two inspections (*Settings → Editor → Inspections → ASN.1*, weak warning by default) point to a deviation:

| Inspection                                | Marked                                    | Quickfixes                                                                 |
|-------------------------------------------|-------------------------------------------|----------------------------------------------------------------------------|
| Module name differs from the file name    | Name of the first module of the file only | Rename the module to the file name; rename the file to the module name     |
| More than one module in a file            | Name of every module behind the first one | Move the module into a file of its own, named like the module              |

The comparison of module and file name is case sensitive and ignores the extension. Renaming the file keeps its
extension (`.asn` or `.asn1`), a moved module gets the extension of the file it comes from. A quickfix is only
offered if it can succeed: a file name that is no valid module name is adapted for the module (the first letter
becomes upper case, every run of other characters than letters and digits becomes one hyphen, so `my_module.asn`
offers `My-module`; nothing is offered for a file name starting with a digit). In that case the file is renamed to
the adapted name as well, so `test.asn` becomes `Test.asn` together with its module `Test`. No file is renamed or
created if a file of that name already exists in the same directory.

## Object Identifier

The object identifier of a module is a path in the worldwide tree of identifiers. Every component is one of:

| Form            | Example                  | Meaning                                                           |
|-----------------|--------------------------|-------------------------------------------------------------------|
| Number form     | `1`                      | The number of the arc. Only the number identifies the arc         |
| Name and number | `iso(1)`                 | Number with a readable name; the name is a label for humans       |
| Name form       | `iso`                    | Name only; allowed for arcs whose number is fixed by ITU-T X.660  |

The three root arcs are `itu-t(0)`, `iso(1)` and `joint-iso-itu-t(2)`. Below them the names are assigned by the
owner of the respective arc, for example `identified-organization(3)`, `dod(6)` and `internet(1)`.

The object identifier value is described as a separate rule, so it can be reused wherever an object identifier
value is needed.

## Highlighting

The colors are taken from the standard color scheme (the Java / Kotlin look) and can be changed in
*Settings → Editor → Color Scheme → ASN.1*.

| Element                                  | Color of                   |
|------------------------------------------|----------------------------|
| Keywords (`DEFINITIONS`, `BEGIN`, ...), tag classes (`APPLICATION`, ...) | Keyword    |
| `::=`                                    | Operator                   |
| Numbers                                  | Number                     |
| Strings, bit strings and octet strings   | String                     |
| Escaped quote (`""`) inside a string     | Valid string escape        |
| Module name                              | Class name                 |
| Arc names of an object identifier        | Instance field             |
| Name of a value assignment, references   | Static field               |
| Component names (`SEQUENCE`, `SET`, `CHOICE`, element of `SEQUENCE OF` / `SET OF`), references | Instance field |
| Enumeration items, named bits, references | Constant                  |
| Builtin type of a value assignment       | Keyword                    |
| Comments                                 | Line / block comment       |
| `{` `}`, `(` `)` and `[` `]`             | Braces                     |

Curly braces, parentheses and the square brackets of a tag are treated alike: they share one color and the matching
partner is highlighted.

## Completion

Behind `DEFINITIONS` (and behind `INSTRUCTIONS`) the three tag defaults `EXPLICIT TAGS`, `IMPLICIT TAGS` and
`AUTOMATIC TAGS` are offered. Typing the start of one of them completes the whole phrase. Nothing is offered if the
module header already has a tag default.

The structural keywords are offered where they are missing: `DEFINITIONS` behind the module name or its object
identifier, `BEGIN` behind `::=` and `END` behind `BEGIN` or inside the module body. A keyword that the module
contains already is not offered again, and nothing is offered inside comments.

Behind the name of a value assignment, and while a multi word type is still being typed, every builtin type (see
[Builtin Types](builtin-types.md)) is offered. Behind the `::=` of a `BOOLEAN` value assignment `TRUE` and
`FALSE` are offered, behind the `::=` of a `NULL` value assignment `NULL` is offered.

### Object Identifier Arcs

Inside the braces of the module's object identifier the known arcs are offered, for example `iso(1)` at the start
and `member-body(2)` or `identified-organization(3)` behind `iso`. The arcs already written select the position in
the tree, no matter whether they are written as name (`iso`), as number (`1`) or as name with number (`iso(1)`).
Each entry shows the name, the number and a short description. Typing a part of the name or the number narrows the
list. If the caret stands in front of an existing `(`, only the name is inserted.

The quick documentation (hover or `Ctrl+Q`) of an arc shows its description, name, number and the dotted notation
of its path, e.g. `1.3.6` for `dod`. It works on the name and on the number of an arc. Arcs that are not in the
registry have no documentation.

### Object Identifier Editor

A gutter icon appears in front of every object identifier, in the module header and in the value of an
`OBJECT IDENTIFIER` value assignment, including such values nested in a structured value. It appears only if the
object identifier can be read completely and without any error: no syntax error, no comment between the arcs, no
reference to another value, and arcs that satisfy the rules of ITU-T X.660 (see below). A click opens the object
identifier editor, filled with the arcs of the code. It is the same editor as the one of the *New ASN.1 File* dialog:
every row is one arc, the known arcs of the registry are suggested and unknown arcs stay open. With *OK* the text
between the braces is replaced by the result; this is one step that *Undo* reverts. *Cancel* changes nothing, and so
does a result without any arc.

The arcs come from the registry file `oid/oid-registry.yaml` inside the plugin (described by the JSON Schema
`oid-registry.schema.json`). It lists the three root arcs and the arcs below them that are fixed by a standard; it
is NOT complete, since most arcs are assigned by their owners. Nothing is offered below an arc that the registry does
not know.
### Object Identifier Inlay Hints

Inlay hints complete the arcs of an object identifier that are written in short form, in the module header and in
every `OBJECT IDENTIFIER` value. Both kinds are switched on and off together with one option under
*Settings | Editor | Inlay Hints | Other | ASN.1 | Object identifier arcs*; it is on by default.

| Arc written as | Hint                                          |
|----------------|-----------------------------------------------|
| Name only      | Behind the name, its number: `iso`‹`(1)`›     |
| Number only    | Around the number, its name: ‹`iso(`›`1`‹`)`› |

```asn1
Example { iso‹(1)› ‹identified-organization(›3‹)› dod(6) } DEFINITIONS ::= BEGIN
    id OBJECT IDENTIFIER ::= { ‹iso(›1‹)› ‹identified-organization(›3‹)› dod‹(6)› internet‹(1)› }
END
```

- Only arcs the registry knows at their position get a hint; an unknown name, an unknown number and every arc behind
  them stay without one. An arc written as `name(number)` needs none.
- No hints for `RELATIVE-OID` values, values of an unknown type, arcs that refer to a value assignment of the module
  (and the arcs behind them) and object identifiers that are incomplete or contain a syntax error.
- The hints are no text of the file: they are not copied.

## Commenting

| Action                                     | Result                                          |
|--------------------------------------------|-------------------------------------------------|
| *Comment with Line Comment* (`Ctrl+/`)     | Comments or uncomments the marked lines         |
| *Comment with Block Comment* (`Ctrl+Shift+/`) | Wraps the selection in `/* */` or unwraps it |

A line gets the prefix `--`. An ASN.1 line comment ends at the next `--` (ITU-T X.680, clause 12.6), so a line which
contains `--` already, for example a trailing comment, is wrapped in `/* */` instead. Uncommenting removes either
form, including the closing marker of a `-- text --` comment.

## Incomplete Text

The editor copes with incomplete text at any time while typing: what is missing is reported as error, the rest of
the file keeps its highlighting and structure.
