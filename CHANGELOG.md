<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# ASN.1 Changelog

## [Unreleased]

### Added

#### Highlighting

- **Documentation comments.** A block comment opened the JavaDoc way (`/** ... */`) is shown in the Javadoc color of the
  color scheme instead of the block comment color. It has its own entry *Comments → Documentation comment* in the color
  settings.
- **Documentation tags.** The tags of a documentation comment (`@field`, `@ref`, `@category`, `@note`, `@revision`,
  `@class`, `@param`, `@see`, `@brief`, `@details`) and the names behind `@ref`, `@field` and `@param` have colors of
  their own.
- **Markdown.** Bold, italic, struck through text, code and links of a documentation comment are highlighted, each with
  its own entry in the color settings.

#### Documentation comments

- **Comment layout.** *Reformat Code* puts the text of a documentation comment on top and its tags below it as a table
  whose texts start in the same column. *Format tags as a table below the text* in the code style turns it off.
- **Links of `@see`.** The name of a definition behind `@see` is a link in the quick documentation, and behaves in the
  editor like the one behind `@ref` (color, navigation, rename, completion). A web address behind `@see` is a link too.
- **Folding.** A documentation comment over several lines can be folded to `/**...*/`; it is expanded by default.
- **Quick documentation.** *Ctrl+Q* or hovering shows definitions, components, items, named bits, class fields and
  modules with their documentation comment, also where they are used. The comment is Markdown and is shown formatted;
  its tags get sections of their own, and names lead to their declaration.
- **Formatting toolbar.** As soon as the caret stands in a documentation comment, a toolbar above its line or above the
  selection writes bold, italic, code, strikethrough, bullet and numbered lists and links, and removes them again.

- **Completion of tags and names.** Behind `@` the tags, behind `@ref` the definitions of the module and behind `@field`
  or `@param` the components, items, named bits or class fields which are not described yet. For a `SEQUENCE OF` or
  `SET OF` these are the ones of the element type.
- **Checked names.** A name behind `@ref`, `@field` or `@param` which resolves to nothing is reported as error; the
  others lead to their declaration and follow its rename. A tag the plugin does not know is reported as weak warning.
- **Checked places.** A tag at a place where it is of no use is reported as warning, with a quick fix which removes it:
  `@field` and `@param` in front of something without members, `@class` anywhere but in front of a type or class
  definition, `@category` and `@revision` in front of a single member or of nothing. A tag in the middle of a text is
  reported as warning, too; only `@ref` is read there.

## [0.1.0]

### Added

#### ASN.1 notation

- **Module definition.** The module header (`Name { object identifier } DEFINITIONS ... ::= BEGIN ... END`, ITU-T X.680
  clause 13) with all forms of the object identifier and the encoding, tag and extension defaults. A wrong order, a
  repeated default and numbers with leading zeros are reported; a module name starting with a lower case letter is still
  parsed as a module and reported as error.
- **Value assignments.** `name type ::= value` for every builtin type (see the *Builtin Types* page), with checked
  values for `OBJECT IDENTIFIER`, numbers (also `PLUS-INFINITY`, `MINUS-INFINITY`, `NOT-A-NUMBER`), strings, `BOOLEAN`,
  `NULL` and bit/octet string literals. A value that does not match its type, a duplicate name and a stray token in the
  module body are reported. The builtin type `TIME` is recognised.
- **Structured types and their values.** `BIT STRING` named bit lists and values, `ENUMERATED` items and values,
  `SEQUENCE`/`SET`/`CHOICE` components (`OPTIONAL`, `DEFAULT`, nested to any depth) and their values (named value list,
  chosen alternative), `SEQUENCE OF`/`SET OF` with any, also named element type and value lists. Duplicate names, an empty
  `CHOICE`, a missing mandatory component (with a quickfix that inserts placeholders, recursing into nested structures),
  a `DEFAULT` of the wrong type and a missing or superfluous comma are reported, a mistake never breaks the rest of the
  file.
- **Value references.** A value may name another value (`DEFAULT maxAge`); a bit position or an object identifier arc
  may be given by name (`urgent(x)`, `arc(some-value)`), resolved to an `INTEGER` value assignment.
- **Type assignments** (X.680 clause 16.1). `Name ::= Type` with the whole type notation of a value assignment, usable
  wherever a type is written. A chain of type assignments is followed to any depth: values, `DEFAULT` values, constraints,
  tags and components are checked against the type at its end. A cyclic chain, a duplicate name and a name of a builtin
  type are errors.
- **Tagging** (X.680 clause 30). `[APPLICATION 5] IMPLICIT INTEGER` in front of every type, component and collection
  element, also several tags in a row; the number may name an `INTEGER` value. Errors for `IMPLICIT` in front of an
  untagged `CHOICE`, negative numbers and duplicate tags (respecting automatic tagging), a warning for the class
  `UNIVERSAL`, redundant modes and a redundant `EXPLICIT TAGS` greyed out, all with quickfixes.
- **Object identifier checks.** Errors right at the wrong arc (first arc, second arc above 39, unknown name without
  number, name contradicting the number), a weak warning for an arc the registry does not know at its position.
- **Constraints** (X.680 clauses 49 to 53, X.682): single values, ranges, `SIZE`, `FROM`, `PATTERN`,
  `WITH COMPONENT(S)`, `CONTAINING`, `ENCODED BY`, `CONSTRAINED BY`, `SETTINGS`, set arithmetic, extension marker and
  exception identification. A constraint that does not fit its type, a wrong value inside a constraint and a value that
  violates a constraint are reported; a repeated leading keyword (`SIZE SIZE`) is reported on the superfluous word.
- **Information object classes** (X.681 clauses 9 and 10): value fields (`&code`), type fields (`&Argument`), `UNIQUE`,
  `OPTIONAL`, `DEFAULT`, `WITH SYNTAX` with literal words, fields and nested `[ ]` groups; checks with quickfixes for a
  missing ampersand, a type on a type field and `UNIQUE` on a type field.
- **Information objects** (X.681 clause 11) in the raw notation (`{ &code 1 }`) and in the notation of `WITH SYNTAX`;
  checks for unknown, duplicate and missing fields, wrong words, commas and repeated `UNIQUE` values, a value checked
  against the type of its field, a quickfix for missing fields.
- **Information object sets** (X.681 clause 12): objects, other sets and inline objects as elements, the operators
  `|`/`UNION`, `^`/`INTERSECTION`, `EXCEPT` and `ALL EXCEPT`, extension marker and groups; checks for unknown elements,
  other classes, cycles and missing operands.
- **Information from objects** (X.681 clause 14, `OPERATION.&ArgumentType`) as a type wherever a type is written, and
  **table constraints** (X.682 clauses 10 to 12, `({Operations}{@opcode})`) with a relational reference to a sibling
  component.

#### Highlighting

- Keywords, numbers, strings (the doubled quote `""` separately, bit strings while typing), comments, operators, braces,
  commas, module names and object identifier arcs, with a color settings page in the groups *Literals*, *Comments*,
  *Operators and punctuation*, *Names* and *Errors and hints*; the minus sign of a number is an operator.
- Names like what they stand for: modules and types like Java classes, values like static fields, components like
  fields, enumeration items and named bits like constants, class value fields like fields, class type fields like generic
  types, classes like types, objects in italics, object sets in italics and bold.
- Unresolved references in red letters, unused declarations struck through.

#### References

- Navigation (Ctrl+click) and rename from both sides for types, values, named bits, enumeration items, components,
  `CHOICE` alternatives, class fields, classes, objects, object sets, table constraint sets and relational references.
- An unused value assignment, type assignment, object, object set, named bit, enumeration item or component is reported,
  with a quickfix that removes it. A name in the wrong case (`person ::= INTEGER`, `Limit INTEGER ::= 5`) is an error on
  the name only, with a quickfix.

#### Structure

- **Structure view** with the modules, value and type assignments, components, elements, classes with their fields (the
  `WITH SYNTAX` phrase in gray), objects and object sets, own icons for light and dark themes, alphabetical sorting,
  switchable attributes, constraints, values and compact nested lists, and marked errors and warnings.
- **Breadcrumbs** with the path to the caret, including enumeration items, named bits, parts of values and the field of
  a class the caret is in inside `WITH SYNTAX`.
- **Sticky lines** for the module, every class and every nested, named `SEQUENCE`, `SET` and `CHOICE`.
- **Code folding** of modules (`BEGIN` ... `END`), structures and their values, class field lists, `WITH SYNTAX` lists and
  groups, object and object set bodies (content in one line); object identifier values, named bit and enumeration lists
  keep their content in one line and are collapsed by default up to the right margin; constraints are always collapsed
  to `(...)`.

#### Formatting

- ***Reformat Code*** for the module header and body, with the page *Settings → Editor → Code Style → ASN.1* (tabs
  *Module*, *Structures*, *Spacing*): position and layout of the object identifier, `DEFINITIONS`, its elements, `::=`
  and `BEGIN`; spaces within and in front of braces, parentheses and brackets; blank lines behind `BEGIN`, in front of
  `END` and around structures; the layout of every list between braces (in one line, wrapped if it does not fit, above a
  number of elements, always wrapped); spaces around constraint operators, commas and colons; tags in one line.
- **Alignment in columns** of the parts of wrapped lists (components, class fields, `WITH SYNTAX` phrases, objects,
  `WITH COMPONENTS`), one switch each.
- **Objects and object sets** are laid out in phrases, with own settings for the raw notation and the notation of
  `WITH SYNTAX`.
- **Strings over several lines** are reported as warning (the line break is no part of the value), with a quickfix that
  writes them in one line.

#### Inlay hints

- **Tag modes:** the mode of a tag without `IMPLICIT`/`EXPLICIT`, the tags `AUTOMATIC TAGS` gives to untagged components
  and the tag default of a module header without one, each switchable; Ctrl+Click opens the matching intentions. Also in
  type assignments.
- **Object identifier arcs:** the number behind a name (`iso`‹`(1)`›) and the name around a number (‹`iso(`›`1`‹`)`›), for
  the arcs of the registry, in the module header and in `OBJECT IDENTIFIER` values.

#### General

- **File type** for `.asn` and `.asn1` with a dedicated icon and a new plugin logo; readable syntax errors (`OF expected`).
- **Editor:** brace matching for `{ }`, `( )` and `[ ]`, quote handling (auto-close, surround selection) and commenting
  (`--` for lines, `/* */` for a selection or a line that contains `--`).
- **Completion** of the tag default, the module keywords, builtin types, `TRUE`/`FALSE`/`NULL`, declared names (types,
  values, components, enumeration items, named bits, classes, fields, objects), tag classes and modes, the words of
  `WITH SYNTAX`, and the known object identifier arcs; the list pops up on typing `.`. Entries that are written already
  stay in the list, in red letters.
- **Quick documentation** of object identifier arcs (description, number, dotted notation).
- **Object identifier editor** behind a gutter icon in front of every error free object identifier.
- **New ASN.1 File dialog** (*New → ASN.1 File*) with module name, object identifier (composed in a dialog), encoding
  reference, tag default, `EXTENSIBILITY IMPLIED` and file name, all validated while typing.
- **Paste modules as files:** ASN.1 text pasted into a directory of the project view becomes one file per module.
- **Inspections** (Settings → Editor → Inspections → ASN.1): module name differs from the file name, more than one module
  in a file, redundant tag mode or tag default, each with quickfixes.
- **Intentions** for tags (mode, class, tag default, number or remove component tags) and **Extract the type into its own
  type definition**, with the in place rename and an optional replacement of the same type in the module; a structure
  written out in a value assignment is reported with the same action as quickfix.

### Changed

- Folding of an object in the raw notation shows its content like the notation of `WITH SYNTAX`, cut at the right margin.
- *Color settings* are listed in groups; the colors *Assignment operator* and *Constraint operator* are merged into
  *Operator* (a color chosen before has to be set again).

### Fixed

- A missing bracket or value, a missing or superfluous comma and an incomplete class declaration no longer produce
  errors in the assignments behind it.
- A number is parsed in every form wherever a number is allowed; what is not allowed there (negative tag numbers, bit
  numbers and arcs, real numbers) is reported. `-0` is a weak warning with a quickfix.
- An `OBJECT IDENTIFIER` value in front of a comma, a single named value of a `SEQUENCE`/`SET` and an empty `{ }` value
  are read by the declared type instead of being reported.
- A type field of an object may be given an `objectClassFieldType` in the notation of `WITH SYNTAX`; a value typed
  through a value field of a class is checked against the type of that field.
- Errors of the New ASN.1 File dialog and of the object identifier editor are shown at their box and checked while typing.
