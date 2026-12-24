<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# ASN.1 Changelog

## [Unreleased]

### Added

- **Information from objects.** A field of an information object class (ITU-T X.681 clause 14,
  `OPERATION.&ArgumentType`) is accepted as a type wherever a type is written, including inline component types, the
  element type of `SEQUENCE OF`/`SET OF` and tagged types. A type field yields its type directly, a value or
  value-set field the type it was declared with. An unknown class or field and a missing ampersand are reported. The
  class and the field resolve (Ctrl+click, rename) with the same highlighting as the class and field definitions.
  Completion offers the declared classes at every type position and, behind `.`, the fields of that class (inserted
  with their ampersand); the completion list pops up automatically behind `.`.
- **Table constraints.** A field of an information object class used as a type (ITU-T X.682 clauses 10 to 12,
  `OPERATION.&ArgumentType ({Operations})`) may carry a table constraint: a parenthesized reference to an information
  object set of the same class, optionally followed by a relational ("at") reference to a sibling component
  (`{@operationCode}`). An unknown or wrong-class object set, an unresolved relational reference and a relational
  reference outside of a structured type are reported. The object set and the sibling component resolve (Ctrl+click,
  rename). Completion offers the objects and sets of the right class inside the first `{ }` and the sibling
  components behind `@`.
- **Information object sets.** The module body parses object set assignments (ITU-T X.681 clause 12,
  `Operations OPERATION ::= { read | write ^ Other, ... }`): the elements (objects, other sets, inline objects), the
  operators `|`/`UNION`, `^`/`INTERSECTION`, `EXCEPT` and `ALL EXCEPT`, the extension marker and groups in parentheses.
  A name starting with an uppercase letter makes the assignment a set, a lowercase name an object. The body is accepted in
  any form, a mistake never breaks the rest of the file.
- **Checks of object sets.** An unknown class, an empty set, an unknown element or one of another class, a set that
  contains itself, an operator without operand, two elements without operator, `ALL` without `EXCEPT`, a misplaced
  comma or extension marker, a group that is not closed and a duplicate name are reported. A set that nothing refers to is
  shown as unused, with a quickfix that removes it.
- **References, highlighting, completion and layout of object sets.** The class and the elements resolve (Ctrl+click,
  rename). A set is shown in the color of an object, additionally in bold (new color setting *Information object set name
  and reference*). Completion offers the classes, the objects and sets of the class, the operators and the extension
  marker. The body of a set folds like the body of an object in the notation of `WITH SYNTAX`. The formatter has an own
  option for the body of a set (code style tab *Structures*); by default a set stays in one line as long as it fits.
  The structure view and the breadcrumbs show a set with its own icon.
- **Information objects.** The module body parses object assignments (ITU-T X.681 clause 11,
  `read OPERATION ::= { CODE 1 ARGUMENT INTEGER }`) in the raw notation (`{ &code 1, &Argument INTEGER }`) and in the
  notation of the `WITH SYNTAX` list of the class. The body is accepted in any form, a mistake never breaks the rest of
  the file.
- **Checks of objects.** An unknown class or field, a field that is set twice or not at all (mandatory fields only), a
  value field without value, a type field without type, a word the `WITH SYNTAX` list does not know, the notation of
  `WITH SYNTAX` for a class without such a list, a missing or superfluous comma in the raw notation, a repeated value of
  a `UNIQUE` field and a duplicate object name are reported.
- **References, highlighting and completion of objects.** The class, the fields of the raw notation and the words of the
  `WITH SYNTAX` notation resolve (Ctrl+click, rename), an object can be used by name as a value. An object is shown in
  its own color, which starts like the name of a Java class, in italics (new color setting *Information object name and
  reference*).
  Completion offers the classes behind the name of an object and in its body the fields (inserted with their ampersand),
  the words of `WITH SYNTAX`, the types of a type field and the values of a value field. The body of an object folds and shows its content in one line, cut with an ellipsis behind the last word that fits before the right margin. The structure view and the breadcrumbs show an object with its own icon. The formatter lays out the body of an object in
  phrases like the `WITH SYNTAX` list of a class, with own code style settings. The raw notation (`{ &code 1, ... }`) and
  the notation of `WITH SYNTAX` (`{ CODE 1 ... }`) have the same options, set apart from each other: the layout of the
  body, the layout of the parts of one phrase (always in one line, wrapped if it does not fit, always wrapped or wrapped
  above a number of parts) and a switch for the alignment in columns. By default an object of the `WITH SYNTAX`
  notation stays in one line as long as it fits, an object of the raw notation is always wrapped.
- **Quickfix, unused warning and type check of objects.** A missing mandatory field of an object is written by a
  quickfix with the placeholder of its type, in the notation the object already uses. An object that nothing refers to
  is shown as unused, with a quickfix that removes it. The value of a value field is checked against the type of the
  field (a string for an `INTEGER` field is reported).
- **Alignment in columns.** The formatter aligns the parts of the elements of a wrapped list in columns (name, type or
  value, `OPTIONAL`/`DEFAULT`/`UNIQUE`): components and values of `SEQUENCE`, `SET` and `CHOICE`, fields of a `CLASS` and
  the phrases of `WITH SYNTAX` (both on by default) and `WITH COMPONENTS` (off by default). Four new switches in the
  group *Align in columns* of the tab *Wrapping and Braces*.
- **Repeated keywords.** A leading keyword of a constraint that is written twice (`SIZE SIZE (1)`, `FROM FROM`,
  `WITH COMPONENTS WITH COMPONENTS`, `CONTAINING CONTAINING`, `INCLUDES INCLUDES`, `EXCEPT EXCEPT`, `MIN MIN`,
  `PRESENT PRESENT`), a second `OPTIONAL` or `DEFAULT` of a component and a `UNIQUE`, `OPTIONAL` or `DEFAULT` of a
  class field that is superfluous are reported on the superfluous keyword, the rest of the file stays intact.
- **Information object classes.** The module body parses class assignments (ITU-T X.681 clauses 9 and 10,
  `OPERATION ::= CLASS { &code INTEGER UNIQUE, &Argument OPTIONAL } WITH SYNTAX { CODE &code [ARGUMENT &Argument] }`).
  `CLASS`, `UNIQUE` and `SYNTAX` are keywords. A field starting with a lowercase letter is a value field with a type, a
  field starting with an uppercase letter is a type field without one; both can be `OPTIONAL` or have a `DEFAULT`,
  value fields can be `UNIQUE`. The `WITH SYNTAX` list has literal words, fields and optional `[ ]` groups, which can be
  nested. Incomplete text never breaks the rest of the file.
- **Checks of classes.** A field written without its ampersand (in the field list and in `WITH SYNTAX`), a type on a type
  field and `UNIQUE` on a type field are errors with quickfixes (*Write "&code"*, *Remove the type of the type field*,
  *Remove UNIQUE*); a value field without a type, a duplicate field name, a `CLASS` or `WITH SYNTAX` without its list and
  a stray token in the `WITH SYNTAX` list are errors, too. A class name shares the namespace of the type assignments and
  has to start with an uppercase letter.
- **References and highlighting of class fields.** A field in `WITH SYNTAX` resolves to the field of the class (Ctrl+click,
  rename from both sides, unknown ones in red letters). A value field (`&code`) is shown like a field of a Java class, a
  type field (`&Argument`) like a Java generic type (new color setting *Class type field name and reference*). The
  name of a class and its references have an own color setting (*Information object class name and reference*), which
  starts like the one of types.
- **Completion for classes.** `CLASS` behind `::=`, the builtin types and type assignments for value fields only,
  `UNIQUE`, `OPTIONAL` and `DEFAULT` behind a field, `WITH SYNTAX` behind the field list and the fields of the class
  inside `WITH SYNTAX`, which are inserted with their ampersand even if typed without it.
- **Editor features for classes.** The structure view shows a class with its fields (new icons for the class and the type
  field) and the phrase of the `WITH SYNTAX` list in gray behind every field; with the caret inside `WITH SYNTAX` the
  structure view and the breadcrumbs show the field it belongs to. A class is a sticky line. The field list, the
  `WITH SYNTAX` list and every `[ ]` group fold. The formatter lays out the fields like a `SEQUENCE` and the
  `WITH SYNTAX` list in phrases, with new code style groups *CLASS* and *WITH SYNTAX* and new spacing options for the
  brackets of a group (within, within empty brackets, in front of).
- **Type assignments.** The module body parses type assignments (`Name ::= Type`, ITU-T X.680 clause 16.1). The type is
  the very same type notation a value assignment is typed with, so tags, constraints, `SEQUENCE`, `SET`, `CHOICE`,
  `ENUMERATED`, `BIT STRING`, `SEQUENCE OF`/`SET OF` and a reference to another type assignment can be assigned, in any
  order and without a separator (`A ::= INTEGER B ::= A`). A type can be used by name wherever a type is written: as
  the type of a value assignment, of a component, of a list element, behind `INCLUDES` and `CONTAINING`.
- **References to types.** The name of a type assignment and every reference to it are highlighted like the name of a
  Java class (new color setting *Type assignment name and reference*). A reference resolves to its type assignment in
  the same module, wherever in the module it stands, and can be renamed from both sides. A reference without a type
  assignment is shown in red letters, a chain of references that leads back to itself, a type assignment named like a
  word of a builtin type (`INTEGER ::= BOOLEAN`) and a duplicate type assignment name are marked as error. A type name
  that starts with a lowercase letter (`person ::= INTEGER`) is marked as error on the name only, with a quickfix that
  capitalizes it (references included); the declaration still parses completely and a reference to it still resolves.
  The same holds the other way round: a value name, component name, enumeration item or named bit that starts with an
  uppercase letter (`Limit INTEGER ::= 5`) is marked as error on the name only, with a quickfix that makes the first
  letter lowercase, and the declarations around it are not affected.
- **Values checked through type references.** A chain of type assignments is followed to any depth (`TypeA ::= INTEGER`,
  `TypeB ::= TypeA`, ...). A value of a type that names a type assignment is checked against the type at the end of
  the chain, including all constraints of the chain, and gets the names, completion, references and tags of that type:
  `x TypeE ::= 99` is reported if one of the types in between is `INTEGER (0..9)`, `p Person ::= { name "Max" }`
  resolves `name` in the `SEQUENCE` of `Person`, `DEFAULT` values, mandatory components and the tags of the duplicate
  check follow the references as well.
- **Completion of types.** The names of the type assignments of the module are offered in every place where the builtin
  types are offered: behind the name of a value assignment, behind `::=` of a type assignment, behind `OF` and a tag,
  behind the name of a component, behind `INCLUDES` and `CONTAINING`, with the new type icon.
- **Unused type assignments.** A type assignment that no type reference of the module uses is reported as unused, with a
  quickfix that removes it. Exports are not supported yet, so a type assignment counts as used only inside its module.
- **Extract a type.** The intention *Extract the type into its own type definition* moves the type of a value assignment
  or of a type assignment, with its tags, constraints and component lists, into a type assignment of its own in front
  of it (`limit INTEGER (1..9) ::= 5` becomes `Limit ::= INTEGER (1..9)` and `limit Limit ::= 5`, `P ::= SEQUENCE { ... }`
  becomes `PType ::= SEQUENCE { ... }` and `P ::= PType`). Afterwards the caret stands in the name of the new type with
  the in place rename started, so the name can be typed right away; the proposed name is the name of the value
  assignment with an upper case first letter, for a type assignment its name with `Type` appended (`LimitType2` if
  taken). The new type can be extracted again, any number of times.
- **Replace the same type when extracting.** If the module writes the extracted type in further places, a dialog asks
  whether they are replaced by the new type as well, like the search for the same constant when a constant is
  introduced: *Replace identical types* replaces every place that writes exactly the same type, with the same tags and
  constraints (`INTEGER` does not match `INTEGER (1..9)`, whitespace and comments do not matter); *Replace complete
  types* (with a tooltip) also replaces the type inside of places that add tags or constraints, which stay
  (`INTEGER (1..9)` becomes `PersonType (1..9)`). Cancelling the dialog cancels the extraction; the choice is remembered.
- **Structures in value assignments.** A `SEQUENCE`, `SET` or `CHOICE` written out as the type of a value assignment is
  reported as weak warning, as structures should be defined as their own types. Its quickfix does the same as the
  intention above, which is therefore not offered there.
- **Type assignments in the editor.** Reformat Code, code folding, the tag inlay hints and intentions, the change of the
  tag default, sticky lines and the checks of constraints and tags work for the type of a type assignment exactly like
  for the type of a value assignment. The structure view, the breadcrumbs and the sticky lines show a type assignment
  with its own icon, whatever type it assigns. The structure view shows the components of a structure only where it is
  written out, not below a type that merely names a type assignment.
- **Object identifier errors in the editor.** The parts of an object identifier that break the rules of ITU-T X.660 and
  X.680 clause 32 are marked as error right at the wrong name or number, in the module header and in `OBJECT
  IDENTIFIER` values: a first arc that is not `itu-t(0)`, `iso(1)` or `joint-iso-itu-t(2)` (e.g. `itu(0)`), a second arc
  above 39 below the first two, a name without number that is not known, and a name and a number that contradict the
  known arcs. An arc that the registry does not know at its position (e.g. `{ 1 30 }`) is marked as weak warning, as
  it may still be correct. Arcs that refer to a value assignment, `RELATIVE-OID` values and incomplete object identifiers are not
  checked.
- **Object identifier editor in the gutter.** A new icon appears in front of every object identifier in the module
  header and in `OBJECT IDENTIFIER` values, but only if it can be read completely and without any error. A click opens
  the object identifier editor with the current arcs; with *OK* the object identifier in the code is replaced. The
  editor lists the arcs like a table, with a header and boxes of the same size in every row.
- **Inlay hints for object identifier arcs.** An arc written in short form is completed by an inlay hint, in the module
  header and in every `OBJECT IDENTIFIER` value: `iso` shows its number (`iso`‹`(1)`›) and `1` shows its name
  (‹`iso(`›`1`‹`)`›), for all arcs of the registry. Both kinds are switched on and off together under Settings > Editor >
  Inlay Hints > Other > ASN.1 > Object identifier arcs. Unknown names and numbers, arcs behind them, arcs that refer to
  a value assignment, `RELATIVE-OID` values and incomplete object identifiers get no hint.
- **New ASN.1 file dialog.** *New → ASN.1 File* in the project view (below *File*) asks for the module name and the
  properties of the module: the object identifier, the encoding reference, the tag default (`EXPLICIT TAGS`,
  `IMPLICIT TAGS`, `AUTOMATIC TAGS` or none, a single choice) and `EXTENSIBILITY IMPLIED`; and for the file name and
  extension (`.asn` or `.asn1`). The file name follows the module name as long as both are equal; once it differs,
  it is no longer changed with the module name. The object identifier is shown fully qualified
  (`iso(1) identified-organization(3)`) in a read-only field; the button `...` opens a dialog that composes it
  arc by arc, suggests the known arcs, offers only `itu-t(0)`, `iso(1)` and `joint-iso-itu-t(2)` as first arc,
  checks the second arc (0 to 39) and leaves unknown arcs open. A preview shows the new file. A module name that
  is not a valid module reference or a reserved word, an invalid or existing file name, an invalid object
  identifier and an invalid encoding reference are rejected.
- **Code formatter.** *Reformat Code* lays out the module header and the module body. Every value assignment stands in
  a line of its own, indented by one indent, `END` without indent; between braces the lines are indented by one more
  indent. Strings and comments are never changed. The page Settings > Editor > Code Style > ASN.1 sets the layout of
  the object identifier (in the line of the module name or in a new line; in one line or one component per line), of `DEFINITIONS` (in a new line, or in the line of
  the module name), of the elements behind it up to `::=` (always in one line, in one line if only one element is
  set, or always wrapped), of `::=` (in a new line, or behind the preceding element) and of `BEGIN` (in the line of `::=` or in a new
  line), the space around `::=`, the space within braces (`{ a }`, on by default) and within parentheses (`(a)`, off by
  default, also in `iso(1)`), the space within empty braces (`{ }`, on by default) and within empty parentheses
  (`()`, off by default), the right margin ("Hard wrap at", the global value by default; the formatter does not wrap at it yet) and the
  indent options of the IDE (4 spaces, continuation indent 8, no tabs, like Java). The number of blank lines behind
  `BEGIN` and in front of `END` is set in the tab Module (0 to 10, 1 by default); a switch there, on by default, keeps
  further blank lines that are written instead of removing them.
  Two braces or parentheses in a row follow the space within the pair (`{ { a } }`). The space in front of an opening
  brace (`SEQUENCE {`, on by default), in front of the parentheses of a constraint (`INTEGER (1..10)`, on) and of a
  named number (`iso(1)`, off) is set separately; it is never set twice (`{ {`) and never at the start of a line.
  The options of the module header and the number of blank lines are in the new tab Module of the code style page; the
  tab Wrapping and Braces only shows the right margin, the tab Blank Lines is no longer shown.
- **Blank lines around structures.** The tab Structures sets, for value assignments with a `SEQUENCE`, `SET` or
  `CHOICE`, an `ENUMERATED` or a `BIT STRING` type that has a list, the number of blank lines before and behind them
  (0 to 10, 1 by default, per kind). Between two structures the number stands once, never added up; with different
  numbers the greater one is used. Further blank lines that are written stay while the switch in the tab Module is on.
- **Layout of lists between braces.** The new tab Structures of the code style page sets, for the components of
  `SEQUENCE`, `SET` and `CHOICE`, for `ENUMERATED` and `BIT STRING` (type and value), for the values of `SEQUENCE`,
  `SET`, `SEQUENCE OF` and `SET OF`, for object identifier values and for the list of `WITH COMPONENTS`, whether a
  list stands in one line, is wrapped if it does not fit the right margin, is wrapped above a number of elements (1 to
  99) or is always wrapped, with one element per line. Defaults: structures and their values always wrapped,
  enumerations and bit strings above 3 elements, object identifier values and `WITH COMPONENTS` in one line. Values behind `DEFAULT` follow the same settings as values behind `::=`.
- **Spaces between tokens.** The formatter writes exactly one space between two tokens of a value assignment (strings,
  binary values and comments stay untouched, a minus sign has no space behind it). New options in the tab Spacing set
  the space around `..` (off by default), around `|` and `^` (on) and around `!` (on); the space before and behind a
  comma and a colon are the standard options of the IDE (none before, one behind).
- **Strings over several lines.** A character string that spans several lines is reported as a warning, because the
  line break and the spaces next to it are not part of its value (`"first line` + line break + `second line"` is
  `first linesecond line`). A quickfix writes the string in one line again with exactly the same value.
- **Code folding.** A module can be folded from `BEGIN` to `END` (both words included), a multi-line `SEQUENCE`,
  `SET` or `CHOICE` between its braces, which stay visible. The same applies to multi-line values behind `::=`
  (`SEQUENCE`/`SET` values and lists of `SEQUENCE OF`/`SET OF`), every nested structure on its own. A folded region
  is shown as `...`; these regions are expanded by default. A multi-line object identifier value, named bit value,
  named bit list (`BIT STRING { ... }`) or enumeration item list (`ENUMERATED { ... }`) can be folded as well; it keeps its content in one line (`{ iso(1) member-body(2) 113549 }`) and is collapsed by
  default, unless the line would become longer than the right margin of the code style. A constraint (`(0..9)`,
  `(SIZE (1..8) ^ FROM ("a".."z"))`) is always collapsed by default and shown as `(...)`, also if it stands in one
  line; only the outermost constraint folds.
- **Sticky lines.** While scrolling, the module and every nested `SEQUENCE`, `SET` and `CHOICE` (declarations and
  named values) stay visible at the top of the editor, each level with its own line. Values without a name (a bare
  `{ ... }`) are left out.
- **Breadcrumbs.** The breadcrumbs bar of the editor shows the path to the caret: module, value assignment,
  components, enumeration items, named bits and the parts of a value, e.g. the element `[1]` of a list. The tooltip
  of a declaration shows its type. The crumbs have the icons of the structure view.
- **Structure view.** The structure view shows the modules, their value assignments and the components and elements
  of `SEQUENCE`, `SET`, `CHOICE`, `SEQUENCE OF` and `SET OF`, with own icons for light and dark themes and
  alphabetical sorting. `OPTIONAL`/`DEFAULT`, constraints, values and compact nested lists can be switched in the
  view options. Errors and warnings of the editor are marked.
- **Constraints.** Types can be restricted (ITU-T X.680, clauses 49 to 53), e.g. `INTEGER (0..9)`, `SIZE`, `FROM`,
  `PATTERN`, `WITH COMPONENTS`, `SETTINGS`, `CONTAINING` and `CONSTRAINED BY`, combined with `UNION`,
  `INTERSECTION` and `EXCEPT`. A constraint that does not fit its type, a wrong value inside a constraint and a value
  violating a constraint are reported. The new keywords are highlighted and offered by completion.
  The special real values `PLUS-INFINITY`, `MINUS-INFINITY` and `NOT-A-NUMBER` are supported; an `INTEGER` value
  with a fraction or such a special value is reported.
- **`TIME` type.** The builtin type `TIME` is recognised.
- **Readable syntax errors.** Syntax errors name what is missing as it is written, e.g. `OF expected` or
  `<upper bound> expected`.
- **Highlighting of names.** Component names of `SEQUENCE`, `SET` and `CHOICE` types (and the element name of
  `SEQUENCE OF` / `SET OF`) are shown like fields, enumeration items and named bits like constants. References are
  shown like what they refer to, references to value assignments like static fields.
- **Commenting.** The marked lines can be commented and uncommented with *Comment with Line Comment*, and a
  selection with *Comment with Block Comment*. Lines get `--`; a line which contains `--` already is wrapped in
  `/* */`, because an ASN.1 line comment ends at the next `--`.
- **`SEQUENCE OF` and `SET OF`.** Both are now parsed with their element type, which may be any type, including a
  further collection, and may have a name (`SET OF port INTEGER`). Their value is a list of element values
  (`{ 1, 2 }`, `{ port 80 }`), checked against the element type, with references, rename and completion.
- **ASN.1 file type.** Files with the extensions `.asn` and `.asn1` are recognised as ASN.1 files and shown with
  a dedicated icon.
- **Module definition.** The module header (`Name { object identifier } DEFINITIONS ... ::= BEGIN ... END`) is
  parsed, including all forms of the object identifier and the encoding, tag and extension defaults. A wrong order
  or a repeated default and numbers with leading zeros are reported. The parser copes with incomplete text.
- **Syntax highlighting.** Keywords, `::=`, numbers, comments, braces, the module name and the arcs of the object
  identifier are highlighted with the colors of the standard color scheme; the colors can be changed in the color
  settings (*ASN.1*).
- **Brace matching.** `{` `}` and `(` `)` are matched.
- **Completion of the tag default.** Behind `DEFINITIONS` the tag defaults `EXPLICIT TAGS`, `IMPLICIT TAGS` and
  `AUTOMATIC TAGS` are offered.
- **Completion of module keywords.** `DEFINITIONS` behind the module name, `BEGIN` behind `::=` and `END` inside
  the module body are offered as long as the module does not contain them yet.
- **Completion of object identifier arcs.** Inside the object identifier of a module header the known arcs
  (`iso(1)`, `identified-organization(3)`, `dod(6)`, ...) are offered with number and description, depending on the
  arcs already written. The list is incomplete: it contains the three root arcs and the arcs fixed by standards.
- **Documentation of object identifier arcs.** The quick documentation (hover, `Ctrl+Q`) of an arc in the object
  identifier shows its description, name, number and dotted notation, e.g. `1.3.6` for `dod`. Only arcs of the
  incomplete registry are documented.
- **Value assignment.** The module body now parses value assignments (`name type ::= value`, ITU-T X.680 16.2).
  The type is a generic type reference, so a builtin type and a user defined type or class reference use the same
  syntax. A value of type `OBJECT IDENTIFIER` is parsed as a full object identifier value; every other value is
  accepted without checks. The name of a value assignment is highlighted as a static field.
- **Completion of builtin types.** Behind the name of a value assignment, and while a multi word type is still
  being typed, every builtin type (`BOOLEAN`, `INTEGER`, `OBJECT IDENTIFIER`, ...) is offered and highlighted as a
  keyword; see the new "Builtin Types" documentation page for the full list.
- **Simple values of a value assignment.** The value of a number type (`INTEGER`, `REAL`), a string type
  (`UTF8String`, ...), `BOOLEAN`, `NULL` and the simple literal form of `BIT STRING`/`OCTET STRING`
  (`'101'B`/`'A0'H`) is now checked and structured by the parser; a value that does not match the declared type
  is reported as an error. Numbers and quoted literals are highlighted with their own color; see the updated
  "Builtin Types" documentation page for the full list.
- **Completion of `TRUE`/`FALSE`/`NULL`.** Behind the `::=` of a `BOOLEAN` value assignment `TRUE` and `FALSE`
  are offered, behind the `::=` of a `NULL` value assignment `NULL` is offered.
- **String escape highlighting.** The doubled quote (`""`), the only escape sequence of an X.680 string value, is
  now highlighted separately from the plain text around it, with the standard "valid string escape" color.
- **Incremental highlighting of bit and octet strings.** `'101`, `'101'` and `'101'B` are all highlighted as soon
  as they are typed, instead of only once the whole literal, including its `B`/`H` suffix, is complete.
- **Tolerant module name casing.** A module name starting with a lowercase letter is still parsed as a complete
  module (ITU-T X.680 12.3 requires an uppercase start); the wrong case is reported as an error instead of
  breaking the whole module into unrelated junk.
- **`BIT STRING` named bits.** A `BIT STRING` type may now declare a named bit list (`{ urgent(0), active(1) }`,
  ITU-T X.680 22.1), and its value may be given as the list of its set named bits (`{ urgent, active }`, clause
  22.4) instead of only the simple literal form. A named bit value resolves to its declaration, offers completion
  of the declared names and supports rename refactoring. An unresolved name is shown in red letters; a named bit
  value list on a type other than `BIT STRING` is reported as an error. The comma separating list entries gets
  its own color, distinct from braces and the assignment operator.
- **Defined value references.** A bit position given by name (e.g. the `x` in `BIT STRING { urgent(x) }`, ITU-T
  X.680 clause 13.9) now resolves to the `INTEGER` value assignment it names, offers completion of the declared
  `INTEGER` names directly behind the opening `(` and supports rename refactoring. An unresolved name is shown in
  red letters, with its own dedicated, scheme-independent color so it is never mistaken for a keyword or another
  role; a name that resolves to a value assignment of a type other than `INTEGER` is reported as an error.
- **`ENUMERATED` enumeration items.** An `ENUMERATED` type may now declare an enumeration item list
  (`{ yes, no }` or `{ yes(1), no(2) }`, ITU-T X.680 clause 20), written inline on a value assignment; its value
  may be given as the name of one of its items (`no`) instead of only the tolerant placeholder. An item's value is
  optional and may be a literal number or a defined value reference. An enumerated value resolves to its
  declaration, offers completion of the declared names and supports rename refactoring. An unresolved name is
  shown in red letters; an enumerated value on a type other than `ENUMERATED` is reported as an error, as is a
  duplicate item name or a duplicate explicit value. An `ENUMERATED` type without its enumeration item list, or
  with an empty one (`{ }`), is reported as an error too (ITU-T X.680 clause 20.1 requires at least one
  enumeration item unconditionally, unlike `BIT STRING`'s named bit list, which is genuinely optional).
  reference that is merely unresolved never also gets that error's underline. This also applies to the equivalent
  object identifier arc number (`arc(some-value)`).
- **New file icon.** The icon of ASN.1 files has been redesigned.
- **New plugin logo.** The plugin icon, the readme and the documentation use the new ASN.1 logo; the documentation
  colour scheme (light and dark mode) follows the logo.
- **`SEQUENCE`, `SET` and `CHOICE` components.** These types may now declare their component list
  (`{ name UTF8String, age INTEGER OPTIONAL }`, ITU-T X.680 clauses 25, 26, 29), written inline on a value
  assignment. A component's type is a full type notation of its own and may recurse into any other builtin type,
  including a nested `SEQUENCE`, `SET` or `CHOICE`. A component may be marked `OPTIONAL` or given a `DEFAULT`
  value, both highlighted as keywords and offered by completion directly behind a `SEQUENCE`/`SET` component's
  type (never for `CHOICE`); both are reported as an error on a `CHOICE` component, which clause 29.1 forbids
  entirely. A duplicate component name is reported as an error, as is a `CHOICE` without at least one component
  (clause 29.1 requires one unconditionally, unlike `SEQUENCE`/`SET`, whose component list may be absent or
  empty). A `DEFAULT` without a value no longer swallows the comma or closing brace behind it into a bogus value,
  which used to desync the rest of the component list and everything after it; the missing value is now reported
  as a single, local error instead.
- **`SEQUENCE`, `SET` and `CHOICE` values.** The value of a `SEQUENCE`/`SET` is now a named value list
  (`{ name "Max", age 42 }`, ITU-T X.680 clauses 25.8/26.6), and the value of a `CHOICE` is now its chosen
  alternative (`telephone: "0123456789"`, clause 29.6), instead of only the tolerant placeholder. Each name
  resolves to its declaration in the component list of the value's own type notation, offers completion of the
  declared names and supports rename refactoring, the same reference pattern as a named bit or enumerated value.
  An unresolved name is shown in red letters; a named value list or chosen alternative written on a type other
  than the one it requires is reported as an error, as is a resolved name's own value not matching that
  component's declared type (checked recursively, so a nested `SEQUENCE`/`SET`/`CHOICE` value is checked the
  same way). Completion inside these braces (and the equivalent named bit, defined value and
  enumerated value completions above) no longer offers every declared name twice when retriggered with the
  caret inside an already typed name instead of at an empty insertion point. It also no longer offers object
  identifier arcs inside these braces, which could happen because the completion dummy identifier makes the
  parser fall back to the same tolerant structure an actual `OBJECT IDENTIFIER` value uses.
- **Missing mandatory `SEQUENCE`/`SET` component check.** A `SEQUENCE`/`SET` value that omits a component with
  no `OPTIONAL`/`DEFAULT` (ITU-T X.680 clauses 25.1/26.1) is now reported, by name, on its `namedValueList`. A
  quickfix inserts a placeholder value for every missing component, recursing into a missing nested
  `SEQUENCE`/`SET`/`CHOICE` component so its own mandatory sub-components are filled in completely by the same
  fix application. A component for which no valid placeholder can be formed (an `ENUMERATED` with no declared
  item) is skipped and stays reported for a follow-up fix.
- **Duplicate value assignment name check.** A module body (ITU-T X.680 clause 16.2) that declares two value
  assignments with the same name is now reported, by name, on every repeated declaration; the first declaration
  of a name is left unreported.
- **Quote handling.** Typing `"` or `'` now inserts its matching partner automatically (the "Insert pair quote"
  feature), and typing either one over a text selection wraps the selection in a pair of that quote instead of
  replacing it. The auto-close check only looks ahead on the same line, so an already complete, unrelated string
  or bit/octet string value further down in the file is never mistaken for the terminator of the one just opened.
- **Unused declaration check.** A value assignment, named bit, enumeration item or `SEQUENCE`/`SET`/`CHOICE`
  component that is never referenced anywhere in its own scope is now reported, with a weak warning and a struck
  through look. A quickfix removes the unused declaration, together with whichever neighboring comma separated it
  from the rest of its list, so no dangling or doubled comma is left behind.
- **Module and file name check.** A file whose first module is named differently from the file (without its
  extension) is reported with a weak warning on the module name. Quickfixes rename the module to the file name or
  the file to the module name, keeping the extension. A file name that is no valid module name is adapted, and module
  and file are renamed to it together, e.g. `test.asn` becomes `Test.asn` with the module `Test`.
- **One module per file check.** Every module behind the first one of a file is reported with a weak warning on its
  module name. A quickfix moves the module into a new file of its own, named like the module, in the same directory.
- Both checks are inspections and can be switched off or set to another severity under Settings > Editor >
  Inspections > ASN.1.
- **Paste modules as files.** ASN.1 text pasted into a directory of the project view (Ctrl+V) becomes one `.asn`
  file per module definition, named like the module, and the new files are opened. A comment in front of a module
  goes with that module. Nothing is created if a file of that name already exists or a module name occurs twice; an
  error names the conflict instead. Undo removes all new files in one step.
- **Tagging (X.680 clause 30).** Tagged types `[APPLICATION 5] IMPLICIT INTEGER` in front of every type, of
  components and of the element of `SEQUENCE OF`/`SET OF`, also several tags in a row (`[10] EXPLICIT [11] EXPLICIT
  INTEGER`); the number may name an `INTEGER` value. The classes `UNIVERSAL`, `APPLICATION` and `PRIVATE` are
  highlighted as keywords, `[` and `]` like braces and matched as a pair; classes and modes are completed.
- Errors for `IMPLICIT` in front of an untagged `CHOICE` (with a quickfix that removes it), a negative tag number and
  equal tags of `SET` components, `CHOICE` alternatives and optional `SEQUENCE` components (respecting automatic
  tagging); a warning for the class `UNIVERSAL`, with a quickfix that removes it (`[UNIVERSAL 2]` becomes `[2]`).
- A mode that the tag has anyway by the tag default of the module, and `EXPLICIT TAGS` in the module header, are greyed
  out, with a quickfix that removes them (inspection *Redundant tag mode or tag default*).
- Intentions to switch a tag between `IMPLICIT` and `EXPLICIT`, to change its class, to set or remove the tag default of
  the module, and to tag all components of a `SEQUENCE`/`SET`/`CHOICE` with `[0]`, `[1]`, ... or remove their tags.
- The formatter keeps a tag together with its mode in one line (`[APPLICATION 10] IMPLICIT`), without spaces inside
  the brackets.
- Changing the tag default of the module with an intention asks, if tags without `IMPLICIT`/`EXPLICIT` or
  automatically tagged component lists change their meaning, whether to keep their meaning (writing the previous mode
  or the automatic tags `[0]`, `[1]`, ...) or to change only the tag default; a checkbox also removes the modes that
  become redundant. Tags inside type assignments are changed as well.
- Inlay hints for tags, each with its own option under Settings > Editor > Inlay Hints > Other > ASN.1 > Tag modes:
  the mode a tag without `IMPLICIT`/`EXPLICIT` has by the tag default (`[0]`‹`EXPLICIT`›), the tags `AUTOMATIC TAGS`
  gives the components of a list without tags (‹`[0] IMPLICIT`›), and `EXPLICIT TAGS` in a module header without tag
  default. Ctrl+Click (Cmd+Click on macOS) on the hint of a tag or of the module header opens a popup with the intentions to switch the mode or
  to set the tag default. Tags inside type assignments get hints as well.

### Changed

- **Folding of an object in the raw notation.** A folded object body written in the raw notation shows its content like the
  notation of `WITH SYNTAX` of its class (`{ CODE 1 ARGUMENT BOOLEAN }`), cut at the right margin; a class without a
  `WITH SYNTAX` list shows `{...}`. A body in the notation of `WITH SYNTAX` is shown as before.

- **Used entries stay in the completion.** A field of an object or of a `WITH SYNTAX` list, a component of a
  `SEQUENCE`/`SET` value or of `WITH COMPONENTS` and a named bit of a `BIT STRING` value that is written already is no
  longer removed from the completion list: it stays in it, in red letters and behind the free entries. A name counts
  as written wherever it stands in the list, in front of the caret, behind it or at it (the entry the caret stands in), in every place alike.
- **Color settings in groups.** The page *Settings > Editor > Color Scheme > ASN.1* lists the highlightings in the groups
  *Literals*, *Comments*, *Operators and punctuation*, *Names* and *Errors and hints* instead of one long list.
- **One operator color.** The colors *Assignment operator* and *Constraint operator* are merged into *Operator*; `::=`
  and the operators of constraints use the same color. A color chosen for the assignment operator has to be set again.

### Fixed

- **Missing bracket or value while typing.** A missing bracket or value in one assignment no longer produces errors in the
  assignments behind it, and the types and classes declared there stay known. A value that is missing in front of the next
  assignment is reported. While the declaration of a class is edited, its objects and object sets stay intact.
- **Negative zero.** A zero with a minus sign (`-0`) is shown as a weak warning, with a quickfix that removes the minus
  sign.
- **Numbers in every form.** Every place that takes a number (tag number, bit number of a named bit, value of an
  enumeration item, arc of an object identifier) parses every form of a number (negative, real, with a leading zero);
  the annotator reports what is not allowed there: a negative tag number, bit number or arc, and a real number. The value
  of an `ENUMERATED` item may be negative (`low(-1)`, X.680 clauses 19.1 and 20.1); a duplicate value is found with
  its sign.
- **Minus sign.** The minus sign in front of a number (`-5`) is highlighted as an operator, like the other operators.

- **Keywords in the body of an object.** The words of a builtin type in the notation of `WITH SYNTAX` (`ARGUMENT INTEGER`,
  `OCTET STRING`) are highlighted as keywords, also in an inline object of an object set.

- The color setting *Class type field name and reference* is shown without the misleading `(&Name)` in its title.

- **Errors in the New ASN.1 File dialog and the object identifier editor.** Errors and missing inputs are now shown
  directly at the box they belong to (module name, file name, object identifier, encoding reference; name or
  number of an arc), all of them at once, and are checked again after every keystroke, so typing corrects them. Before,
  the New ASN.1 File dialog did not check again while typing. The preview of the New ASN.1 File dialog is now
  syntax highlighted.
- **Stray token inside a module body reported.** A token that cannot start a value assignment (e.g. a stray `,`)
  used to be silently accepted inside a module body, the same leniency the parser already needs to recover from
  one broken value assignment without losing the rest of the file. It is now reported as an unexpected token, the
  same diagnostic already shown for a stray token in front of or between modules.
- **`DEFAULT` value type check.** A component's `DEFAULT` value (`status UTF8String DEFAULT "active"`, ITU-T
  X.680 clauses 25.1/26.1) is now checked against its own declared type, the same check already applied to a
  value assignment's top level value and to a `namedValue`/`choiceValue` inside a `SEQUENCE`/`SET`/`CHOICE`
  value; a mismatch, e.g. `status UTF8String DEFAULT 42`, is now reported as an error instead of being silently
  accepted.
- **Empty `{ }` value accepted for `SEQUENCE`/`SET` and `BIT STRING`.** A `SEQUENCE`/`SET` whose components are
  all `OPTIONAL`/`DEFAULT` and omitted - including one with no components at all - is correctly valued as a
  literal empty brace pair (`{ }`, ITU-T X.680 clauses 25.8/26.6: the value notation lists only the components
  actually present), which used to be wrongly reported as a type mismatch. `BIT STRING`'s own, syntactically
  identical empty value form (clause 22.9) is accepted the same way; which of the two an empty `{ }` means is
  now decided by the declared type it is checked against, since `OBJECT IDENTIFIER` can never itself be empty
  (clause 32.3) and was therefore never a real alternative to begin with.
- **Missing or superfluous `,` in a braced list.** A missing `,` between two entries of a `componentTypeList`,
  `namedValueList`, named bit list or enumeration item list used to end that list right there, scattering
  everything behind it - including unrelated value assignments later in the same module - into single token
  junk instead of a local diagnostic. A missing `,` in one of these four lists is now reported as a single,
  local error and the list keeps parsing. A superfluous `,`, whether between two entries or directly in front
  of the closing `}`, is likewise reported instead of causing the same breakdown, in all five comma separated
  lists (the four above plus a named bit value list), and every one of several such commas in a row gets its
  own diagnostic. A *missing* `,` in a named bit value list is not covered: its entries are bare names with no
  value of their own, indistinguishable from `OBJECT IDENTIFIER`'s own bare name form, so it stays ambiguous
  and is parsed as `OBJECT IDENTIFIER` instead, unchanged from before.
- **`,` behind an `OBJECT IDENTIFIER` value in a list.** An `OBJECT IDENTIFIER` value used as a component's
  `DEFAULT` (`oid OBJECT IDENTIFIER DEFAULT { 1 2 },`) or inside a `SEQUENCE`/`SET` value used to swallow the
  following `,`, so a valid list was reported as an error.
- **Enumeration items and named bits in nested values.** Used as a `DEFAULT` or inside a `SEQUENCE`/`SET`/`CHOICE`
  value, they are now resolved against the type of their own component instead of being reported as an error.
- **Value references.** A value naming another value of the module (`DEFAULT maxAge`) is no longer reported as a
  misplaced enumeration item. It resolves to that value, supports rename, counts as its usage, and a value of
  another type is reported as an error.
- **Single named value read as `OBJECT IDENTIFIER`.** `{ state busy }` or `{ age 42 }` as the value of a
  `SEQUENCE`/`SET` is now read as a named value list, decided by the declared type.
- **Completion of values everywhere.** Enumeration items, named bits, `CHOICE` alternatives, `TRUE`/`FALSE`/`NULL`
  and the names of fitting values are offered in `DEFAULT` and nested values too, not only behind `::=`.
- **Value checking through a value field.** A type that names a value or value-set field of an information object
  class (ITU-T X.681 clause 9.4, e.g. `OPERATION.&code` for `&code INTEGER`) is now followed to that field's own
  declared type, so a value typed through it is checked the same way as a value of any other type, e.g.
  `x OPERATION.&code ::= "wrong"` is now reported as a type mismatch. A type field (an open type with no type of
  its own, e.g. `OPERATION.&Argument`) is unaffected, its value stays unchecked as before.
- **`objectClassFieldType` as the type of a type field.** A type field of an information object (`ARGUMENT`/
  `&Argument`) can now be given an `objectClassFieldType` (`OPERATION.&code`) in the notation of `WITH SYNTAX` as
  well as in the raw notation. The notation of `WITH SYNTAX` used to misread the "&" behind the "." as the start of
  an unrelated field setting of its own, breaking the whole object; it is now read as part of the type, the same two
  token lookahead already used for a type notation. Completion behind a type field offers the classes of the module
  as well, so a type there can also be started this way, the same as at every other place a type is written.
