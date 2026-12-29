# Documentation Comments

A block comment opened the JavaDoc way, with a second asterisk, is a documentation comment and gets the Javadoc color
of the color scheme. The empty comment `/**/` is none.

```asn1
/**
 * The speed of a vehicle, see @ref SpeedValue.
 *
 * @category: Kinematics
 * @field value: the measured speed
 * @field confidence: the confidence of the measurement
 */
Speed ::= SEQUENCE {
    value      SpeedValue,
    confidence INTEGER (1..127)
}

SpeedValue ::= INTEGER (0..16383)
```

This is a convention of the plugin: ITU-T X.680 knows only comments without any meaning (clause 12.6), so every other
tool reads such a comment as an ordinary block comment.

## Tags

A tag stands at the start of a line of the comment, behind the asterisk if there is one. Only `@ref` may also stand in
the middle of a text, also as `{@ref Name}`. Every other tag of this table which stands in a running text is not read
and reported as a warning. Nothing inside of code is a tag. The colon behind a tag or a name is optional.

| Tag         | Meaning                                           | Checked name |
|-------------|---------------------------------------------------|--------------|
| `@field`    | A component, enumeration item, named bit or class field of the documented definition | Yes |
| `@param`    | The same as `@field`                              | Yes          |
| `@ref`      | A type, value, class, object or object set of the same module | Yes |
| `@category` | The subject area                                  | No           |
| `@note`     | A remark                                          | No           |
| `@revision` | The history                                       | No           |
| `@class`    | The name of the described class of values         | No           |
| `@see`      | A related definition or document                  | No           |
| `@brief`    | The short description                             | No           |
| `@details`  | The long description                              | No           |

Every other tag, `@unit` for example, is reported as a weak warning: it can only be shown natively, without a specific
arrangement in the documentation.

```asn1
/**
 * @note the speed is rounded
 * Not read and warned as misplaced: the @note above, and {@see this}.
 * Read in a running text: {@ref SpeedValue}.
 * Code is no tag: `@note`.
 */
```

## Where the Tags Fit

| Tag                      | Of use in front of |
|--------------------------|--------------------|
| `@field`, `@param`       | an information object class or a type with components, enumeration items, named bits or named numbers, also through a chain of type references |
| `@class`                 | a type assignment or an information object class |
| `@category`, `@revision` | any definition or a module, not a single member |
| all other known tags     | everything |

At any other place a tag is reported as a warning, with a quick fix which removes it together with its name and
description. For a `SEQUENCE OF` or `SET OF` the type behind `OF` counts: `@field` describes the members of the element
type, over any number of levels.

## Checked Names

The documented definition is the one written directly behind the comment. A comment in front of a module documents the
module; `@ref` in it names the definitions of this module.

The first word behind `@see` is a name, too, if it is a definition of the module: `@see Level` behaves like a
reference. Anything else behind `@see`, `@see ITU-T X.680` for example, is free text and never reported.

The names behind `@ref`, `@field` and `@param`

* are reported as errors if nothing of that name exists,
* lead to the declaration (*Go to Declaration*),
* follow a rename of the declaration.

A name in a documentation comment is no use: a definition which is only named there is still reported as unused. A
`@field` follows the chain of type references, so it also finds the components of `A ::= B`.

## Formatting

The text of a documentation comment is Markdown. X.680 says nothing about it; the form follows the comments of published
modules. The editor highlights these formats and keeps their characters visible:

| Written            | Shown as      |
|--------------------|---------------|
| `**text**`         | bold          |
| `*text*`, `_text_` | italic        |
| `~~text~~`         | struck through |
| `` `text` ``       | code          |
| `[text](address)`  | a link        |

A format ends in the line it starts in, and nothing inside of code is formatted.

### Formatting Toolbar

As soon as the caret stands in a documentation comment, a toolbar appears above its line, above a selection if there
is one. It has buttons for bold, italic, code, strikethrough, bullet list, numbered list and link. The same can always be
typed by hand.

* With a selection the text is enclosed in the characters, line by line. The same button removes them again.
* Without a selection an empty pair is written with the caret in its middle; the button removes an empty pair, too.
* The list buttons change the selected lines or the line of the caret; a line with a tag stays as it is.
* A link turns the selection into `[selection](url)` with `url` selected; without a selection the caret stands in `[]`.

The leading asterisks, the tags and the ends of the comment are never changed. Each use is one step to undo. *Escape*
hides the toolbar until the caret leaves the comment.

## Reformat Code

*Code > Reformat Code* gives a documentation comment over several lines one layout: the text on top, then an empty line
and the tags as a table. Every text of the table starts in the same column, two blanks behind the longest tag with its
name. This

```asn1
/**
 * The speed of a vehicle.
 * @field value: the measured speed
 *
 * @field confidence how reliable it is,
 * in percent
 *   @note:   rounded
 */
```

becomes

```asn1
/**
 * The speed of a vehicle.
 *
 * @field value       the measured speed
 * @field confidence  how reliable it is,
 *                    in percent
 * @note              rounded
 */
```

* `@brief` and `@details` are running text and stand on top
* The other tags keep their order; colons and empty lines between them go away
* The following lines of a tag move into the column and keep their own indent, for example in a nested list
* Every line starts with ` * `, at the indent of the declaration
* The Markdown of the text stays as written, so does what the quick documentation shows
* A comment in one line, behind other text of its line or not closed stays as it is, and long lines are not wrapped

The layout works for a selection, too. It is turned off with *Format tags as a table below the text* under
*Settings > Editor > Code Style > ASN.1 > Wrapping and Braces*.

## Folding

A documentation comment over several lines folds as a whole and is then shown as `/**...*/`. It is expanded when a file
is opened.

## Quick Documentation

The *quick documentation* (hover or `Ctrl+Q`) of a definition, component, enumeration item, named bit, class field or
module name shows the declaration, its module and its documentation comment. It works at every place where the name is
used, too, also behind `@ref` and `@field`. The comment is shown formatted; all of Markdown is understood, also headings,
tables, quotes and code blocks.

```asn1
/**
 * @brief The speed of a vehicle.
 *
 * Measured at the **rear axle**, see {@ref SpeedValue}.
 *
 * | Value | Meaning    |
 * |-------|------------|
 * | 0     | standstill |
 *
 * @field value: the measured speed
 * @note rounded to full units
 * @see ITU-T X.680
 */
Speed ::= SEQUENCE {
    value      SpeedValue,
    /** Percentage, `100` is certain. */
    confidence INTEGER (1..100)
}

SpeedValue ::= INTEGER (0..16383)
```

`Ctrl+Q` on `Speed` shows the brief description, the text with its table and link, and the sections *Fields*, *Note* and
*See also*. On `value` it shows what `@field value` says, on `confidence` its own comment.

| Written                                    | Shown                                                |
|--------------------------------------------|------------------------------------------------------|
| `@brief`                                   | first; it ends at the first empty line               |
| text                                       | below                                                |
| `@details`                                 | below the text                                       |
| `@field`, `@param`                         | section *Fields*                                     |
| `@category`, `@class`, `@note`, `@revision` | sections *Category*, *Class*, *Note*, *Revision*    |
| `@see`, `@ref` at the start of a line      | section *See also*                                   |
| `@ref` in a running text                   | a link                                               |
| any other tag, `@unit` for example         | a section of its own with the tag as heading         |

The names of the fields, behind `@ref` and a definition behind `@see` are links to their declarations, a web address
behind `@see` is a link to its page. A component, item or named bit without a
comment of its own shows what `@field` of the enclosing definition says about it. A tag which is of no use in front of
the declaration is not shown; a tag in a running text stays there as text.

## Completion

Inside a documentation comment the completion list offers

* the tags behind `@`,
* the definitions of the module behind `@ref` and in the first word behind `@see`,
* the names which are not described yet behind `@field` and `@param`.

A tag is only offered where it fits. The list opens by itself behind `@` and behind the blank that
follows `@ref`, `@field` or `@param`.

## Colors

*Settings → Editor → Color Scheme → ASN.1 → Comments* has the entries *Documentation comment*, *Documentation tag*,
*Documentation tag value* and one for each format: bold text, italic text, struck through text, code and link.

## Not supported yet

* Documentation comments are not rendered in place of their text in the editor
* The editor does not highlight headings, tables, quotes and code blocks, and the toolbar does not write them
* Underlined text: Markdown has no way to write it
* Neither typing nor *Enter* lays out a comment or writes its asterisks, only *Reformat Code* does
* `@ref` to definitions of other modules or files
