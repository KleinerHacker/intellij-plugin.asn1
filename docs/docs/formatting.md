# Code Formatting

*Code > Reformat Code* formats an ASN.1 file. The formatter changes whitespace only: it never changes a token, a
comment or a string. ITU-T X.680 does not prescribe any layout (clause 5.6 and 11.1: layout is not significant), so
the layout described here is the one of this plugin. It is set under *Settings > Editor > Code Style > ASN.1*, with
a preview in every tab.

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

The options are:

| Option                         | Tab                  | Choices                                                      | Default                         |
|--------------------------------|----------------------|--------------------------------------------------------------|---------------------------------|
| Object identifier position     | Wrapping and Braces  | In the line of the module name; in a new line                | In the line of the module name  |
| Object identifier              | Wrapping and Braces  | In one line; one component per line                          | In one line                     |
| `DEFINITIONS`                  | Wrapping and Braces  | In the line of the module definition; in a new line          | In a new line                   |
| Elements behind `DEFINITIONS`, up to `::=` | Wrapping and Braces | Always in one line; in one line if only one element is set; always wrapped | In one line if only one element |
| `::=`                          | Wrapping and Braces  | In a new line; behind the preceding element                  | In a new line                   |
| `BEGIN`                        | Wrapping and Braces  | In the line of `::=`; in a new line after `::=`              | In the line of `::=`            |
| Blank lines behind `BEGIN`     | Blank Lines          | A number from 0 to 10                                        | 1                               |
| Blank lines in front of `END`  | Blank Lines          | A number from 0 to 10                                        | 1                               |
| Keep further blank lines       | Wrapping and Braces  | On: more blank lines behind `BEGIN` and in front of `END` are kept; off: exactly the set number | Off         |
| Hard wrap at                   | Wrapping and Braces  | Columns of the right margin (also the visual guide); the formatter does not wrap at it yet | The global setting |
| Around `::=`                   | Spacing              | A space before and behind `::=`, or none                     | A space                         |
| Indent, continuation, tabs     | Tabs and Indents     | The standard indent options of the IDE                       | 4, 8, spaces (like Java)        |
| Within braces `{ }`            | Spacing              | A space behind `{` and in front of `}`, or none              | A space                         |
| Within parentheses `( )`       | Spacing              | A space behind `(` and in front of `)`, or none              | No space                        |
| Before `{`                     | Spacing              | `SEQUENCE {` or `SEQUENCE{`, the same for every brace        | A space                         |
| Before `(` of a constraint     | Spacing              | `INTEGER (1..10)` or `INTEGER(1..10)`                        | A space                         |
| Before `(` of a named number   | Spacing              | `iso (1)` or `iso(1)`                                        | No space                        |
| Within empty braces            | Spacing              | `{ }` or `{}`                                                | `{ }`                           |
| Within empty parentheses       | Spacing              | `( )` or `()`                                                | `()`                            |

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

The module body is set off from `BEGIN` and `END` by a number of blank lines, one by default, in the tab *Blank Lines*
(the group *Minimum Blank Lines*). The smallest number is 0, the greatest 10.

* With the switch *Keep further blank lines* off (default) there are exactly as many blank lines as set, more of
  them are removed. With the switch on, the number is the minimum: more blank lines that are written stay.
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

## Module Body

* Every value assignment stands in a line of its own, indented by one indent. This is not configurable, the size of
  the indent is the indent option of the IDE.
* `END` stands in a line of its own, without indent.
* The blank lines behind `BEGIN` and in front of `END` are set (see above).
* Between the braces of a structure or a value the lines are indented by one more indent, the closing brace is not.
  Apart from that, the line breaks and the spaces inside a value assignment are kept.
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

## Comments

A comment stays where it is. A line comment is always followed by a line break, so nothing is joined to it; inside
the module body a comment is indented like the value assignments.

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
