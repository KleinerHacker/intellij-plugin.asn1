# Code Formatting

*Code > Reformat Code* formats an ASN.1 file. The formatter changes whitespace only: it never changes a token or a
string, and of the comments only the layout of the [documentation comments](documentation-comments.md#reformat-code).
ITU-T X.680 does not prescribe any layout (clause 5.6 and 11.1: layout is not significant), so
the layout described here is the one of this plugin. It is set under *Settings > Editor > Code Style > ASN.1*, with
a preview in every tab.

## Supported Notation

| ASN.1 element                                                      | Spec                    | Status      |
|--------------------------------------------------------------------|-------------------------|-------------|
| Module header: object identifier, encoding reference, tag default, extension default, `::= BEGIN` | X.680 clause 13 | Implemented |
| Module body: indent per value and type assignment, `END`, blank lines | X.680 clause 16      | Implemented |
| Lists between braces of `SEQUENCE`, `SET`, `CHOICE`, `ENUMERATED`, `BIT STRING` and their values | X.680 clauses 20 to 29 | Implemented |
| Object identifier values                                           | X.680 clause 32         | Implemented |
| Tags in one line                                                   | X.680 clause 30         | Implemented |
| Constraints, their operators and `WITH COMPONENTS`                 | X.680 clauses 49 to 53  | Implemented |
| Information object classes, `WITH SYNTAX` lists and groups         | X.681 clause 9          | Implemented |
| Information objects (raw and `WITH SYNTAX` notation) and object sets | X.681 clauses 11, 12  | Implemented |
| `Class.&field` and table constraints                               | X.681 clause 14, X.682  | Implemented |
| Alignment of wrapped lists in columns                              | -                       | Implemented |
| Character strings over several lines (warning and quickfix)        | X.680 clause 12         | Implemented |
| Layout of documentation comments, tags as a table                  | -                       | Implemented |
| Alignment of comments, blank lines between value assignments       | -                       | Planned     |

## Module Header

With the default settings a header with several elements behind `DEFINITIONS` is wrapped like this:

```asn1
Complete-Module { iso(1) identified-organization(3) dod 6 }
DEFINITIONS
    XER INSTRUCTIONS
    AUTOMATIC TAGS
    EXTENSIBILITY IMPLIED
::= BEGIN
```

With `DEFINITIONS` in the line of the module definition (the option *DEFINITIONS*) it is laid out like this:

```asn1
Complete-Module { iso(1) identified-organization(3) dod 6 } DEFINITIONS
    XER INSTRUCTIONS
    AUTOMATIC TAGS
    EXTENSIBILITY IMPLIED
::= BEGIN
```

The options are in the tab *Module* of the code style page, except the space around `::=`, which is in the tab
*Spacing* because it applies to the whole text:

| Option                         | Choices                                                      | Default                         |
|--------------------------------|--------------------------------------------------------------|---------------------------------|
| Object identifier position     | In the line of the module name; in a new line                | In the line of the module name  |
| Object identifier              | In one line; one component per line                          | In one line                     |
| `DEFINITIONS`                  | In the line of the module definition; in a new line          | In a new line                   |
| Elements behind `DEFINITIONS`, up to `::=` | Always in one line; in one line if only one element is set; always wrapped | In one line if only one element |
| `::=`                          | In a new line; behind the preceding element                  | In a new line                   |
| `BEGIN`                        | In the line of `::=`; in a new line after `::=`              | In the line of `::=`            |
| Blank lines behind `BEGIN`     | A number from 0 to 10                                        | 1                               |
| Blank lines in front of `END`  | A number from 0 to 10                                        | 1                               |
| Keep further blank lines       | On: more blank lines behind `BEGIN`, in front of `END` and around structures are kept; off: exactly the set number | On          |

The other options of the page:

| Option                         | Tab                  | Choices                                                      | Default                         |
|--------------------------------|----------------------|--------------------------------------------------------------|---------------------------------|
| Lists between braces           | Structures           | see *Lists between braces* below                             | see below                       |
| Hard wrap at                   | Wrapping and Braces  | Columns of the right margin (also the visual guide); the layout "wrap all if it does not fit" of a list uses it | The global setting |
| Around `::=`                   | Spacing              | A space before and behind `::=`, or none                     | A space                         |
| Indent, continuation, tabs     | Tabs and Indents     | The standard indent options of the IDE                       | 4, 8, spaces (like Java)        |
| Within braces `{ }`            | Spacing              | A space behind `{` and in front of `}`, or none              | A space                         |
| Within parentheses `( )`       | Spacing              | A space behind `(` and in front of `)`, or none              | No space                        |
| Before `{`                     | Spacing              | `SEQUENCE {` or `SEQUENCE{`, the same for every brace        | A space                         |
| Before `(` of a constraint     | Spacing              | `INTEGER (1..10)` or `INTEGER(1..10)`                        | A space                         |
| Before `(` of a named number   | Spacing              | `iso (1)` or `iso(1)`                                        | No space                        |
| Within empty braces            | Spacing              | `{ }` or `{}`                                                | `{ }`                           |
| Within empty parentheses       | Spacing              | `( )` or `()`                                                | `()`                            |
| Around `..`                    | Spacing              | `1..10` or `1 .. 10`                                         | No space                        |
| Around `\|` and `^`            | Spacing              | `1 \| 2` or `1\|2`                                           | A space                         |
| Around `!`                     | Spacing              | `(1..4 ! 5)` or `(1..4!5)`                                   | A space                         |
| Before and behind a comma      | Spacing              | The standard options of the IDE                              | No space before, a space behind |
| Before and behind a colon      | Spacing              | The standard options of the IDE                              | No space before, a space behind |
| Around the `.` of `Class.&field` | Spacing            | `OPERATION.&ArgumentType` or `OPERATION . &ArgumentType`, see [Information From Objects](information-from-objects.md) | No space |

### Object identifier position

In the line of the module name (default): `Module { iso(1) 3 }`. In a new line: the object identifier starts the line
below the module name, without indent, and `DEFINITIONS` follows the closing brace (or starts a line of its own, see
below):

```asn1
Module
{ iso(1) identified-organization(3) dod 6 } DEFINITIONS
```

### Object identifier

In one line: `Module { iso(1) identified-organization(3) dod 6 }`. A name and its number are always written together
(`iso(1)`).

One component per line:

```asn1
Module {
    iso(1)
    identified-organization(3)
    dod
    6
} DEFINITIONS ::= BEGIN
```

### `DEFINITIONS`

In a new line (default): the module name (with its object identifier) stands in a line of its own, `DEFINITIONS` starts
the next line, without indent. In the line of the module definition: `M DEFINITIONS` or `M { iso(1) 3 } DEFINITIONS`.

### Elements behind `DEFINITIONS`

The elements are the encoding reference (`XER INSTRUCTIONS`), the tag default (`AUTOMATIC TAGS`) and the extension
default (`EXTENSIBILITY IMPLIED`).

| Choice                                  | Result                                                                     |
|-----------------------------------------|----------------------------------------------------------------------------|
| Always in one line                      | the elements stand in the line of `DEFINITIONS`: `DEFINITIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED` |
| In one line if only one element is set  | `DEFINITIONS AUTOMATIC TAGS`; two or more elements are wrapped |
| Always wrapped                          | every element in a line of its own (indented), as above    |

This option only decides how the elements behind `DEFINITIONS` are laid out; where `DEFINITIONS` itself stands is
decided by the option *DEFINITIONS*, where `::=` stands by the option *`::=`*. A header without any element is never
wrapped. A wrapped element is indented by one indent, `DEFINITIONS` and `::=` are not.

### `::=`

In a new line (default): `::=` starts a line, without indent, `BEGIN` follows in the same line (see below). Behind the
preceding element: `::=` stands behind the last element, or behind `DEFINITIONS` if there is no element, e.g.
`DEFINITIONS AUTOMATIC TAGS ::= BEGIN`. This does not depend on the option for the elements.

### `BEGIN`

In the line of `::=` it is `::= BEGIN`; in a new line after `::=` the keyword `BEGIN` stands in a line of its own.

### Blank lines behind `BEGIN` and in front of `END`

The module body is set off from `BEGIN` and `END` by a number of blank lines, one by default, in the tab *Module*
(the group *Blank lines*). The smallest number is 0, the greatest 10. The tab *Blank Lines* of the IDE has no option of
ASN.1 and is not shown.

* With the switch *Keep further blank lines* on (default) the number is the minimum: more blank lines that are written
  stay. With the switch off there are exactly as many blank lines as set, more of them are removed. The switch also
  applies to the blank lines around structures (see below).
* A comment in the line of `BEGIN` (`::= BEGIN -- note`) stays there, the blank lines stand behind it. A comment in
  a line of its own counts as the start of the module body.
* A module without any value assignment has no blank line: `BEGIN` and `END` stand in lines of their own.

## Braces and Parentheses

The space next to a brace or a parenthesis is set per kind, everywhere in the file (module header, structures, values,
constraints, the name and number form `iso(1)`):

| Case                              | Space (default)                  | No space   |
|-----------------------------------|----------------------------------|------------|
| Within braces                     | `{ a 1 }` (default)              | `{a 1}`    |
| Within parentheses                | `( 1..10 )`                      | `(1..10)` (default) |
| Within empty braces               | `{ }` (default)                  | `{}`       |
| Within empty parentheses          | `( )`                            | `()` (default) |
| Within the brackets of a `WITH SYNTAX` group | `[ NAME &name ]`       | `[NAME &name]` (default) |
| Within empty brackets             | `[ ]`                            | `[]` (default) |
| In front of a `WITH SYNTAX` group | `&code [NAME &name]` (default)   | `&code[NAME &name]` |

* An empty pair is decided by its own option, before the space within the pair: with the space within braces on and
  the space within empty braces off an empty pair is `{}`, a pair with content is `{ a }`.
* Two braces or two parentheses in a row follow the space within the pair: `{ { a 1 }, { a 2 } }`, or `{{a 1}, {a 2}}`
  if the space within braces is off. A mixed pair (`{(`, `)}`) follows the outer brace or parenthesis.
* A line break behind `{` or in front of `}` stays, no space is added at the end of a line. A wrapped object
  identifier keeps `{` at the end of its line.
* The space in front of an opening brace is one setting for every brace (`SEQUENCE {`, `ids { 1 2 }`, `M { ... }`;
  behind `::=` the space around `::=` decides). For parentheses it is set per kind: the parentheses of a constraint
  (`INTEGER (1..10)`, `SIZE (1..4)`) and the parentheses of a named number (`iso(1)`, `red(0)`). Behind an opening
  brace or parenthesis (`{ {`), behind a comma and behind `::=` it is not set again, so there are never two spaces. A
  brace or parenthesis that starts a line gets no space in front of it, the line break stays.
* With the space within parentheses on, `iso(1)` of an object identifier is written `iso( 1 )`.
* The brackets follow the rule of the parentheses, but only the brackets of an optional group of a `WITH SYNTAX` list
  (see [Information Object Classes](class-assignment.md)); the brackets of a tag are laid out as described under *Tags*.
  The groups keep their line breaks, nested groups are laid out the same way.
* No space stands behind the ampersand of a field (`&code`).

## Module Body

* Every value assignment and every type assignment stands in a line of its own, indented by one indent. This is not
  configurable, the size of the indent is the indent option of the IDE. The type of a type assignment is laid out like
  the type of a value assignment, including the blank lines around a structure.
* `END` stands in a line of its own, without indent.
* The blank lines behind `BEGIN` and in front of `END` are set (see above).
* Between the braces of a structure or a value the lines are indented by one more indent, the closing brace is not.
  Whether a list stands in one line or is wrapped is set in the tab *Structures* (see below).
* Between two tokens of a line stands exactly one space, there is no option for it. Line breaks that are not decided
  by a list stay. The text of strings, binary values and comments, and text with a syntax error, is not touched.
* Up to two blank lines between two lines are kept.
* Every module starts in a line of its own.

```asn1
Test DEFINITIONS ::= BEGIN

    p SEQUENCE {
        name UTF8String,
        age INTEGER
    } ::= { name "Max", age 42 }

END
```

## Lists between braces

The tab *Structures* sets, for every kind of list between braces, how it is laid out. A list that is wrapped has `{` at
the end of its line (the line of the type, or of `::=`), every element in a line of its own, indented by one indent,
and `}` in a line of its own; the comma stays at its element. An empty list (`{ }`) is never wrapped. A line comment
inside a list always keeps its line break, so the text behind it does not become part of the comment.

There are four layouts, which every group chooses from:

| Layout                              | Result                                                                          |
|-------------------------------------|---------------------------------------------------------------------------------|
| Always in one line                  | `{ a INTEGER, b INTEGER }`                                                      |
| Wrap all if it does not fit         | wrapped if the list does not fit before the right margin, otherwise in one line |
| Wrap all if more than x elements    | wrapped if the list has more than x elements (1 to 99, 3 by default)            |
| Always wrap                         | every element in a line of its own                                              |

The layouts "if it does not fit" and "if more than x" always wrap the whole list, never a single element. Only the
elements of the list itself are counted, nested lists decide for themselves.

The groups, in four sections:

| Section     | Group                                          | Default                       |
|-------------|------------------------------------------------|-------------------------------|
| Types       | `SEQUENCE`, `SET`, `CHOICE`                    | Always wrap                   |
| Types       | `ENUMERATED`                                   | Wrap if more than 3 elements  |
| Types       | `BIT STRING` (named bits)                      | Wrap if more than 3 elements  |
| Values      | `SEQUENCE`, `SET` (also `SEQUENCE OF`, `SET OF`) | Always wrap                 |
| Values      | `BIT STRING`                                   | Wrap if more than 3 elements  |
| Values      | `OBJECT IDENTIFIER`                            | Always in one line            |
| Types       | `CLASS` (fields of an information object class) | Always wrap                  |
| Constraints | `WITH COMPONENTS`                              | Always in one line            |
| Classes     | `WITH SYNTAX`                                  | Always wrap                   |
| Objects     | Body of an information object, raw notation    | Always wrap                   |
| Objects     | Body of an information object, `WITH SYNTAX` notation | Wrap if it does not fit |
| Objects     | Body of an information object set              | Wrap if it does not fit       |

* The value of a type follows the group of the value, wherever it stands: behind `::=` and behind `DEFAULT`.
* The object identifier of a value is set independently of the object identifier of the module header (tab *Module*).
  Its elements are the arcs, there is no comma between them.
* `ENUMERATED` and `CHOICE` values (`idle`, `phone: "0"`) have no braces, so there is no option for them.
* The `...,` of `WITH COMPONENTS { ..., a PRESENT }` counts as an element and stands in a line of its own when wrapped.
* The fields of a `CLASS` are laid out like the components of a `SEQUENCE`. The `WITH SYNTAX` list is laid out in
  phrases: a phrase ends in a field (`CODE &code`), in an optional group (`[NAME &name]`) or in a comma, and a wrapped
  list has every phrase in a line of its own; the number of elements of "wrap above" is the number of phrases.

### Information object sets

The body of an information object set (`Doors Operation ::= { openDoor | closeDoor, ... }`) has its own option in the tab
*Structures*, section *Information objects*, with the same choices as every list (always in one line, wrap if it does not
fit, wrap if more than x elements, always wrap). The default is *wrap if it does not fit*: the set stays in one line as long
as it fits before the right margin.

* The elements counted for "wrap above" are the objects, sets and inline objects; operators and `...` do not count.
* A wrapped set has every element in a line of its own; an operator stays at the end of the line of its left operand, the
  extension marker follows its comma.
* A group in parentheses is laid out in the line of its parent, with one blank around the operators.

### Information objects

The body of an information object (`openDoor Operation ::= { ... }`) is laid out in phrases, like the `WITH SYNTAX` list
of a class, with its own settings in the tab *Structures*, section *Information objects*. The two notations of an object have the
same options, each with its own values, so they can be set apart from each other. The notation a body is written in
decides which of them is used: a body with a setting like `&code 1` is in the **raw notation**, every other body is in
the notation of **`WITH SYNTAX`** (also an empty body and a body of an object without a class).

| Notation      | Example                           | Default of the body       | Default of a phrase         |
|---------------|-----------------------------------|---------------------------|-----------------------------|
| Raw           | `{ &code 1, &Arg BOOLEAN }`       | Always wrap               | Wrap if it does not fit     |
| `WITH SYNTAX` | `{ CODE 1 ARGUMENT BOOLEAN }`     | Wrap if it does not fit   | Wrap if it does not fit     |

So by default an object of the `WITH SYNTAX` notation stays in one line as long as it fits before the right margin,
while an object of the raw notation always has one setting per line.

* A phrase is one setting of the raw notation (`&code 1`), or, in the notation of `WITH SYNTAX`, the words and values
  from a word of the syntax of the class up to the next one (`ARGUMENT BOOLEAN`). A comma stays at the end of its phrase.
  An object without a class, a nested body and text that is not complete have no phrases to split: they are not wrapped
  inside.
* **Body**: the layout of the body is chosen like that of every list (always in one line, wrap if it does not fit, wrap if
  more than x phrases, always wrap), once for each notation. A wrapped body has every phrase in a line of its own.
* **Parts of one phrase**: a second choice, again once for each notation, sets how the parts of one phrase (the name and
  the value of a setting, or every word and value of a syntax phrase) are laid out. A phrase of one part is never wrapped.

| Layout of a phrase                | Result                                                                                   |
|-----------------------------------|------------------------------------------------------------------------------------------|
| Always in one line                | all parts in one line, a line break in the text is removed, even if the line gets long  |
| Wrap all if it does not fit       | in one line if it fits before the right margin, otherwise every part behind the first in a line of its own (default) |
| Wrap all if more than x elements  | every part behind the first in a line of its own if the phrase has more than x parts    |
| Always wrap                       | every part behind the first in a line of its own                                        |

* A part that is wrapped is indented one step deeper than the start of its phrase.
* The columns of the switches *Settings of information objects* and *Phrases of information objects* (see below) are not
  used for a phrase that is wrapped for sure.

```asn1
openDoor Operation ::= {
    CODE     1
    ARGUMENT BOOLEAN
}
```

### Align in columns

The tab *Wrapping and Braces* has five switches in the group *Align in columns*. While a list is wrapped, the parts of
its elements (name, type or value or constraint, modifiers such as `OPTIONAL`, `DEFAULT`, `UNIQUE`, `PRESENT`) start in
the same column in every line. The names start the line and are not moved. A list in one line is never aligned.

| Switch                                             | Groups                                    | Default |
|----------------------------------------------------|-------------------------------------------|---------|
| Components and values of `SEQUENCE`, `SET`, `CHOICE` | Types and values of the structures        | On      |
| Fields of `CLASS` and phrases of `WITH SYNTAX`     | `CLASS`, `WITH SYNTAX`                    | On      |
| Settings of information objects (raw notation)     | Body of an object, raw notation           | On      |
| Phrases of information objects (`WITH SYNTAX` notation) | Body of an object, `WITH SYNTAX` notation | On |
| Elements of `WITH COMPONENTS`                      | `WITH COMPONENTS`                         | Off     |

```asn1
Person ::= SEQUENCE {
    name UTF8String,
    age  INTEGER OPTIONAL,
    x    REAL    DEFAULT 1
}
```

* The rest of a row is not aligned behind a part that is wrapped over several lines itself, or behind a comment.
* `ENUMERATED`, `BIT STRING` and object identifier lists have one word per element and are never aligned.

### Blank lines around structures

For the groups of the types (`SEQUENCE`/`SET`/`CHOICE`, `ENUMERATED`, `BIT STRING`, `CLASS`) the tab *Structures* also sets
the number of blank lines before and behind an assignment whose type has such a list (1 by default, 0 to 10). The
number is set per group, so a `SEQUENCE` can be set off more than an `ENUMERATED`.

* Only a type with a list counts: `b BIT STRING ::= '0'B` or `SEQUENCE OF INTEGER` are no structures, an empty
  `SEQUENCE { }` is.
* Between two structures stands the set number once, not the sum of "behind the first" and "before the second". If the
  two groups have different numbers, the greater one is used; the same applies between a structure and another
  assignment.
* A comment in a line of its own in front of a structure belongs to it: the blank lines stand in front of the comment.
  A comment behind the assignment in its line stays there, the blank lines stand behind it.
* Behind `BEGIN` and in front of `END` the numbers of the tab *Module* decide.
* With the switch *Keep further blank lines* on (default) blank lines that are written in addition stay, otherwise
  exactly the set number is left.

With the defaults:

```asn1
Test DEFINITIONS ::= BEGIN

    size SEQUENCE {
        width INTEGER,
        height INTEGER
    } ::= {
        width 4,
        height 2
    }
    state ENUMERATED { idle, running, stopped } ::= idle
    path OBJECT IDENTIFIER ::= { iso(1) member-body(2) 840 }

END
```

## Tags

A tag always stands in one line, together with its mode: a line break inside it is removed. There is no space inside
its brackets and one space between its class and its number, in front of its mode and in front of the type behind it:

```asn1
id [APPLICATION 10] IMPLICIT INTEGER ::= 1
```

A block comment inside a tag is joined into its line with one space around it. Only a line comment ends the line,
since nothing can follow it in the same line.

## Spaces between tokens

Between two tokens of a line stands exactly one space; this has no option. The exceptions are the options above and
below (braces, parentheses, comma, colon, operators, `::=`), a minus sign in front of a number (`-5`), and the text of
strings, binary values and comments.

## Constraint operators

The operators of a constraint have their own spaces in the tab *Spacing* (group *Constraint operators*):

| Operator      | Default    | Example                |
|---------------|------------|------------------------|
| `..`          | No space   | `(0..10)`              |
| `\|` and `^`  | A space    | `(1..10 \| 20..30)`    |
| `!`           | A space    | `(1..4 ! 5)`           |

The words `UNION`, `INTERSECTION` and `EXCEPT` always have a space around them. The space before and behind a comma
(`, ...`, list elements) and a colon (`phone: "0"`) are the standard options of the IDE in the same tab.

## Comments

A comment stays where it is. A line comment is always followed by a line break, so nothing is joined to it; inside
the module body a comment is indented like the value assignments.

A documentation comment (`/** ... */`) over several lines is laid out: the text on top, the tags below it as a table.
See [Documentation Comments](documentation-comments.md#reformat-code).

## Strings

A string is never changed by the formatter. A character string may span several lines, but the line break and the
spaces directly next to it are not part of its value (ITU-T X.680, clause 11.14.1):

```asn1
text UTF8String ::= "first line
    second line"
```

is the string `first linesecond line`. This is hardly ever what is meant, so such a string is reported with a warning
and a quickfix *Write the string in one line*, which removes the line break and the spaces around it and keeps the
value exactly the same. Bit strings and octet strings are not reported, whitespace has no meaning in them.
