<p align="center">
  <img src="docs/docs/assets/images/logo-header.png" alt="ASN.1" width="128"/>
</p>

# ASN.1 – JetBrains Plugin

Language support for ASN.1 (Abstract Syntax Notation One, ITU-T X.680) module definition files in all JetBrains
IDEs.

> [!NOTE]
> **AI transparency notice:** the code and documentation of this project were largely created with AI assistance
> (transparency notice pursuant to the EU AI Act). The object identifier registry used for completion
> (`oid-registry.yaml`) was compiled with AI assistance and checked against public OID repositories; it is incomplete,
> so verify an arc against the official registry before relying on it.

## Documentation

* User documentation (MkDocs, published on GitHub Pages): <https://kleinerhacker.github.io/intellij-plugin.asn1/>
* Run locally: `./gradlew runDocs`
* API documentation (Dokka) and licence report are part of the published documentation

## About

### Features

* ASN.1 file type for `.asn` and `.asn1` files with a dedicated icon
* Parsing of the module header (module name, object identifier, encoding, tag and extension defaults)
* Syntax highlighting, color settings page, brace matching and quote handling (auto-close and surround selection
  for `"`/`'`)
* Highlighting of component names like fields, enumeration items and named bits like constants and value
  assignments like static fields, in declarations and references
* Commenting and uncommenting of the marked lines (`--`) or of a selection (`/* */`)
* Completion of the tag default (`EXPLICIT TAGS`, `IMPLICIT TAGS`, `AUTOMATIC TAGS`)
* Tagged types (`[APPLICATION 5] IMPLICIT INTEGER`, also several tags in a row) in front of every type, component
  and collection element, with highlighting, bracket matching, completion of classes and modes and formatting in one
  line
* Tag checks: `IMPLICIT` in front of an untagged `CHOICE` (with quickfix), negative tag numbers, duplicate tags in
  `SET`, `CHOICE` and optional `SEQUENCE` components, warning for the class `UNIVERSAL` (with quickfix); redundant modes and a redundant
  `EXPLICIT TAGS` are greyed out with a quickfix
* Tag intentions: switch `IMPLICIT`/`EXPLICIT`, change the class, set or remove the tag default of the module (asking
  whether the tags keep their meaning), number all components with `[0]`, `[1]`, ... or remove their tags
* Tag inlay hints, each switchable under Settings | Editor | Inlay Hints: the mode of tags without `IMPLICIT`/`EXPLICIT`,
  the automatic tags of component lists and the tag default of a module header without one; Ctrl+Click on a mode or tag
  default hint offers the matching intentions
* Completion of the module keywords `DEFINITIONS`, `BEGIN` and `END`
* Completion of the known object identifier arcs (`iso(1)`, `identified-organization(3)`, `dod(6)`, ...) inside
  the object identifier of a module header, based on the registry `oid-registry.yaml`
* Quick documentation of the known object identifier arcs (description, number, dotted notation)
* Inlay hints completing object identifier arcs in short form (module header and `OBJECT IDENTIFIER` values),
  switchable as a whole under Settings | Editor | Inlay Hints: the number behind a name (`iso`‹`(1)`›) and the name around
  a number (‹`iso(`›`1`‹`)`›), for the arcs of the registry
* Value assignments in the module body (`name type ::= value`), with checked values for `OBJECT IDENTIFIER`,
  number, string, `BOOLEAN`, `NULL` and simple bit/octet string values; a duplicate value assignment name within
  a module is reported as an error
* Completion of the builtin types (`BOOLEAN`, `INTEGER`, `OBJECT IDENTIFIER`, ...) and of the type assignments of the
  module wherever a type is written, and of the `TRUE`/`FALSE`/`NULL` literal values
* Type assignments (`Name ::= Type`), highlighted like a Java class, with references (resolve, rename) from every
  type position, followed through any number of further type assignments: values, `DEFAULT` values, constraints,
  tags and components of a type reference are checked against the type at the end of the chain; an unresolved
  reference is shown in red letters, a cyclic chain, a duplicate name and a name of a builtin type as error; an unused
  type assignment is reported, with a removal quickfix
* Information object class assignments (`Name ::= CLASS { &code INTEGER UNIQUE, &Argument OPTIONAL } WITH SYNTAX { CODE &code [ARGUMENT &Argument] }`,
  X.681): value fields (`&lower`, highlighted like a Java field) and type fields (`&Upper`, like a Java generic type),
  `UNIQUE`/`OPTIONAL`/`DEFAULT`, the optional and nested `[ ]` groups of `WITH SYNTAX`, references from `WITH SYNTAX` to the
  fields (navigation, rename, unresolved ones in red letters), completion everywhere (types only for value fields, fields
  inserted with their ampersand), checks with quickfixes (missing `&`, a type on a type field, `UNIQUE` on a type field),
  folding, formatting, structure view, breadcrumbs and sticky lines for classes
* Information object assignments (`read OPERATION ::= { CODE 1 ARGUMENT INTEGER }` or `{ &code 1, &Argument INTEGER }`,
  X.681 clause 11): the raw notation and the notation of `WITH SYNTAX`, references to the class, the fields and other
  objects (navigation, rename), an own color for objects (like a Java class, in italics), completion of the class, the fields
  (inserted with their ampersand), the words of `WITH SYNTAX`, types and values, checks (unknown, duplicate and missing
  fields, wrong words, commas, `UNIQUE` values) and folding
* Information object set assignments (`Operations OPERATION ::= { read | write ^ Other, ... }`, X.681 clause 12): elements
  (objects, other sets, inline objects), the operators `|`/`UNION`, `^`/`INTERSECTION`, `EXCEPT` and `ALL EXCEPT`, the
  extension marker and groups in parentheses, references (navigation, rename), an own color (like an object, additionally
  bold), completion of the classes, elements and operators, checks (unknown element, other class, cycle, missing operand
  or operator, extension marker), an unused warning with quickfix, folding, an own formatter option (one line as long as it
  fits), structure view, breadcrumbs
* Information from objects (`OPERATION.&ArgumentType`, X.681 clause 14) as a type wherever a type is written, including
  inline component types: a type field yields its type directly, a value or value-set field the type it was declared
  with; references to the class and the field (navigation, rename, unresolved ones in red), the same highlighting as
  the class and field definitions, completion of the classes, the fields behind `.` and, with autopopup on typing `.`
* Table constraints (`OPERATION.&ArgumentType ({Operations}{@opcode})`, X.682 clauses 10 to 12): a simple table
  constraint restricting the field to an information object set of the right class, and a relational (`@`) constraint
  naming a sibling component; references, completion and checks (unknown class, unknown or wrong class of object set,
  unresolved or misplaced relational reference) for both
* Intention to extract the type of a value assignment or type assignment (again and again) into a type assignment of its
  own, with the in place rename started on the new name, optionally replacing the same type everywhere in the module
  (dialog with identical and complete types); a `SEQUENCE`, `SET` or `CHOICE` written out in a value assignment is reported as weak warning
  with the same action as quickfix
* `BIT STRING` named bit list (`{ urgent(0), active(1) }`) and named bit values (`{ urgent, active }`), with
  reference resolution, rename support and completion of the declared names
* Defined value references (`urgent(x)`, `arc(some-value)`) resolving a bit position or object identifier arc
  number by name to its `INTEGER` value assignment, with rename support
* `ENUMERATED` enumeration item list (`{ yes, no }`, `{ yes(1), no(2) }`) and enumerated values (`no`), with
  reference resolution, rename support and completion of the declared names
* A value may name another value of the module (`DEFAULT maxAge`), with a type check, reference resolution,
  rename support and completion
* Completion of values wherever they are written, including `DEFAULT` and nested values
* `SEQUENCE`, `SET` and `CHOICE` component list (`{ name UTF8String, age INTEGER OPTIONAL }`), written inline on
  a value assignment, with a component's type recursing into any other builtin type
* `SEQUENCE OF`/`SET OF` with any element type, also nested or named (`SET OF port INTEGER`), and their value lists
  (`{ 1, 2 }`), with checks, reference resolution and completion of the elements
* Values of `SEQUENCE`/`SET` (`{ name "Max", age 42 }`) and `CHOICE` (`telephone: "0123456789"`), checked against
  the declared component list, with reference resolution, rename support and completion of the declared names
* A missing mandatory `SEQUENCE`/`SET` component is reported, with a quickfix that inserts placeholder values for
  every missing component, recursing into nested structures
* An unused value assignment, named bit, enumeration item or `SEQUENCE`/`SET`/`CHOICE` component is reported, with
  a quickfix that removes it
* A first module named differently from its file is reported as weak warning, with quickfixes that rename the module
  to the file name or the file to the module name (keeping the extension)
* Every module behind the first one of a file is reported as weak warning, with a quickfix that moves it into a file
  of its own named like the module
* ASN.1 text pasted into a directory of the project view (Ctrl+V) becomes one `.asn` file per module, named like the
  module; nothing is created if a file of that name already exists
* *New → ASN.1 File* in the project view asks for the module name, the object identifier (composed in a dialog
  with the known arcs), the encoding reference, the tag default and `EXTENSIBILITY IMPLIED`, and for the file
  name, which follows the module name until it is changed; all inputs are validated
* A gutter icon in front of every object identifier (module header, `OBJECT IDENTIFIER` values) that can be read
  without any error; a click opens the object identifier editor with the current arcs and writes the result back
* Constraints behind every type (`INTEGER (0..9)`, `SIZE`, `FROM`, `PATTERN`, `WITH COMPONENTS`, `CONTAINING`,
  set arithmetic, extension marker, ...), checked for whether they fit the type, with highlighting and completion
* Values written in a constraint and values of a constrained type are checked, e.g. `INTEGER (0..9) ::= 10` is
  reported
* Error tolerant parsing: incomplete text never breaks the editor
* Structure view with the modules, their value and type assignments and the components and elements of `SEQUENCE`,
  `SET`, `CHOICE`, `SEQUENCE OF` and `SET OF`, with own icons (a type assignment always has its own one) for light and
  dark themes and alphabetical sorting; classes with their fields (the phrase of the `WITH SYNTAX` list in gray behind
  the field)
* Switchable details in the structure view: `OPTIONAL`/`DEFAULT` (on by default), constraints, values and compact
  nested lists (off by default)
* Errors and warnings of the editor are marked in the structure view
* Breadcrumbs with the path from the module to the element at the caret, with the icons of the structure view
* Sticky lines for the module, every class assignment and every nested `SEQUENCE`, `SET` and `CHOICE` (declarations,
  type assignments and named values)
* Code folding of a module (`BEGIN` ... `END`), of multi-line `SEQUENCE`, `SET` and `CHOICE` structures and of their multi-line values (between the braces), expanded by default; multi-line object identifier values, named bit values, named bit lists and enumeration item lists (content kept in one line, collapsed by default up to the right margin); constraints (between their parentheses, `(...)`), always collapsed by default; the field list and the `WITH SYNTAX` list of a class and every `[ ]` group in it, expanded by default
* Code formatter (Reformat Code) for the module header (object identifier, the elements behind `DEFINITIONS`, `::=`,
  `BEGIN`) and the module body (one indent per value assignment, `END` without indent), with a code style page
  (Settings > Editor > Code Style > ASN.1) for the position and the layout of the object identifier, of the elements behind
  `DEFINITIONS`, of `DEFINITIONS` itself, of `::=` and of `BEGIN`, the space around `::=`, within braces and within parentheses
  (also when empty), in front of opening braces and parentheses (braces, constraints, named numbers), the right margin
  (hard wrap), the number of blank lines behind `BEGIN` and in front of `END` (with a switch to keep further ones) and the indent options of the IDE;
  the tab Module holds the layout of the module header and the blank lines, the tab Structures the layout of the lists between braces
  (types, values, constraints: always in one line, wrap if it does not fit, wrap above a number of elements, always wrap),
  and the tab Spacing the spaces around the constraint operators (`..`, `|`, `^`, `!`), the comma and the colon, and the
  spaces within, in front of and within empty `[ ]` of a `WITH SYNTAX` group; class fields and `WITH SYNTAX` are laid out
  like structures
* A character string spanning several lines is reported (the line break and the spaces next to it are not part of its
  value), with a quickfix that writes it in one line with the same value

### IDE Compatibility

* IntelliJ IDEA, Rider, CLion and GoLand, version 2026.3 and newer (build 263+)

## Implementation Status

Reference: [ITU-T X.680](https://www.itu.int/rec/T-REC-X.680) and [ITU-T X.681](https://www.itu.int/rec/T-REC-X.681) — last checked: 2026-12-18

### Breadcrumbs

| Feature                                                          | Status      |
|------------------------------------------------------------------|-------------|
| Modules, value assignments and components, nested               | Implemented |
| Enumeration items, named bits and parts of values                | Implemented |
| Type assignments, with their own icon                            | Implemented |
| Classes and class fields (also from inside `WITH SYNTAX`)        | Implemented |

### Structure View

| Feature                                                          | Status      |
|------------------------------------------------------------------|-------------|
| Modules and value assignments                                    | Implemented |
| Components of `SEQUENCE`, `SET` and `CHOICE`, nested             | Implemented |
| Element type and elements of `SEQUENCE OF` and `SET OF`          | Implemented |
| View options (attributes, constraints, values, compact lists)    | Implemented |
| Marked errors and warnings                                       | Implemented |
| Enumeration items and named bits as nodes                        | Planned     |
| Type assignments, with their own icon (also in breadcrumbs and sticky lines) | Implemented |
| Classes with their fields, the `WITH SYNTAX` phrase as gray tail text (also in breadcrumbs, sticky line for the class) | Implemented |

### File Types

| Feature                     | Status      |
|-----------------------------|-------------|
| `.asn` / `.asn1` file types | Implemented |
| Paste module text as new files in the project view | Implemented |
| New ASN.1 file dialog (module name, object identifier, tag default, ...) | Implemented |
| Gutter icon with object identifier editor                           | Implemented |

### Module Definition (X.680, clause 13)

| Feature                                                          | Status      |
|------------------------------------------------------------------|-------------|
| Module name and definitive object identifier (all forms)         | Implemented |
| `DEFINITIONS`, `::=`, `BEGIN`, `END`                             | Implemented |
| Encoding reference default (`XER INSTRUCTIONS`)                  | Implemented |
| Tag default (`EXPLICIT`, `IMPLICIT`, `AUTOMATIC TAGS`)           | Implemented |
| Extension default (`EXTENSIBILITY IMPLIED`)                      | Implemented |
| IRI value behind the object identifier                           | Planned     |
| Module body (exports, imports, assignments)                      | Partial     |
| Hint: module name differs from the file name (first module)      | Implemented |
| Hint: more than one module in a file                             | Implemented |

### Value Assignment (X.680, clause 16)

| Feature                                                | Status      |
|---------------------------------------------------------|-------------|
| `name type ::= value` as a generic type reference        | Implemented |
| Builtin types, see [Builtin Types](https://kleinerhacker.github.io/intellij-plugin.asn1/builtin-types/) | Implemented |
| Value of type `OBJECT IDENTIFIER`                         | Implemented |
| Value of number types (`INTEGER`, `REAL`)                 | Implemented |
| Value of string types (`UTF8String`, ...)                 | Implemented |
| Value of `BOOLEAN` and `NULL`                              | Implemented |
| Value of `BIT STRING`/`OCTET STRING` (simple literal form) | Implemented |
| `BIT STRING` named bit list (declaration, named bit value, reference, rename, completion) | Implemented |
| `ENUMERATED` enumeration item list (declaration, enumerated value, reference, rename, completion) | Implemented |
| Value references (`DEFAULT maxAge`): type check, reference, rename, completion | Implemented |
| Value completion in `DEFAULT` and nested values | Implemented |
| `SEQUENCE`/`SET`/`CHOICE` component list, written inline (declaration, nesting, `OPTIONAL`/`DEFAULT`) | Implemented |
| Value of `SEQUENCE`/`SET` (named value list) and `CHOICE` (chosen alternative), with reference, rename, completion | Implemented |
| Missing mandatory `SEQUENCE`/`SET` component (check and quickfix, recursing into nested structures) | Implemented |
| Unused value assignment, named bit, enumeration item or component (check and removal quickfix) | Implemented |
| `SEQUENCE OF`/`SET OF` (element type, named element, value list, checks, completion) | Implemented |

### Type Assignment (X.680, clause 16.1)

| Feature                                                                                  | Status      |
|-------------------------------------------------------------------------------------------|-------------|
| `Name ::= Type` with every type of a value assignment (builtin, tagged, constrained, structured) | Implemented |
| Reference to another type assignment, resolved through any number of levels               | Implemented |
| Reference (resolve, rename in both directions), forward references                        | Implemented |
| Highlighting like a Java class, unresolved reference in red letters                       | Implemented |
| Cyclic chain, duplicate name, name of a builtin type (errors)                             | Implemented |
| Values, `DEFAULT` values and constraints checked through the chain                        | Implemented |
| Components, enumeration items and named bits of a referenced type (references, completion) | Implemented |
| Unused type assignment (check and removal quickfix)                                        | Implemented |
| Extract the type of a value or type assignment into a type assignment (intention, in place rename) | Implemented |
| Weak warning for a structure written out in a value assignment, with the extract quickfix   | Implemented |
| Replace the same type in the module when extracting (identical or complete types, dialog)   | Implemented |
| Completion of the type names, wherever a builtin type is offered                          | Implemented |
| Exports and imports of type assignments, `Module.Type` references                         | Planned     |
| Parameterized type assignments                                                             | Planned     |

### Information Object Class Assignment (X.681, clauses 9 and 10)

| Feature                                                                                   | Status      |
|--------------------------------------------------------------------------------------------|-------------|
| `Name ::= CLASS { ... }` with the keywords `CLASS`, `UNIQUE`, `SYNTAX`                      | Implemented |
| Value fields (`&name Type`) and type fields (`&Name`), `UNIQUE`, `OPTIONAL`, `DEFAULT`        | Implemented |
| `WITH SYNTAX` list with literal words, fields and optional, nested `[ ]` groups               | Implemented |
| Missing ampersand (error, quickfix), type on a type field, missing type on a value field     | Implemented |
| `UNIQUE` on a type field (error, quickfix), duplicate field, `CLASS` or `WITH SYNTAX` without list | Implemented |
| Fields in `WITH SYNTAX` resolve to the class fields (navigation, rename, unresolved in red)   | Implemented |
| Highlighting: value field like a Java field, type field like a Java generic type              | Implemented |
| Completion: `CLASS`, field types (value fields only), `UNIQUE`/`OPTIONAL`/`DEFAULT`, `WITH SYNTAX`, fields | Implemented |
| Folding of the field list, the `WITH SYNTAX` list and its groups, formatting like `SEQUENCE`  | Implemented |
| Information objects in the raw notation (`{ &code 1 }`) and in the notation of `WITH SYNTAX`    | Implemented |
| Object name, class, fields and used objects resolve (navigation, rename), own color for objects | Implemented |
| Checks: unknown class or field, duplicate or missing field, value or type missing, unknown word, commas, `UNIQUE` value | Implemented |
| Completion of the class, fields (raw), words of `WITH SYNTAX`, types and values; folding of the body | Implemented |
| Completion keeps entries that are used already (fields, components, named bits) in red letters | Implemented |
| Structure view and breadcrumbs of objects (own icon, `name : Class`)                           | Implemented |
| Formatting of objects (phrases per line, own layout of body and phrase for raw and WITH SYNTAX notation, columns) | Implemented |
| Quickfix for missing fields, unused warning of objects, value checked against the field type  | Implemented |
| Information object sets (`{ a \| b ^ C EXCEPT d, ... }`), elements, operators, groups, extension marker | Implemented |
| Object set elements resolve (navigation, rename), own color (bold), completion, checks, unused warning | Implemented |
| Folding, formatting (own option), structure view and breadcrumbs of object sets                 | Implemented |
| Information from objects (`Operation.&ArgumentType`, X.681 clause 14) as a type, including inline component types | Implemented |
| Table constraints (`Operation.&ArgumentType ({Operations}{@opcode})`, X.682 clauses 10 to 12), relational reference | Implemented |
| Parameterized object sets                                                                    | Planned     |
| Field kinds beyond type and value fields (object, object set, variable type value fields)     | Planned     |

### Tagging (X.680, clause 30)

| Feature | Status |
|---------|--------|
| Tagged types with class, number (literal or value reference) and mode, several tags in a row | Implemented |
| Tags of components and collection elements, values checked against the type behind the tags | Implemented |
| Effective mode from the tag default, automatic tagging of component lists | Implemented |
| Checks: `IMPLICIT` on untagged `CHOICE`, negative number, duplicate tags, class `UNIVERSAL` | Implemented |
| Greyed out redundant mode and `EXPLICIT TAGS`, with quickfix | Implemented |
| Intentions: mode, class, tag default, number or remove component tags | Implemented |
| Changing the tag default keeps the meaning of the tags (value assignments) | Implemented |
| Changing the tag default keeps the meaning of tags in type assignments | Implemented |
| Inlay hints for implied modes, automatic tags and the tag default (value assignments) | Implemented |
| Inlay hints for tags in type assignments | Implemented |
| Tags of referenced types (type assignments) in the duplicate check | Implemented |

### Constraints (X.680, clauses 49 to 53; X.682)

| Feature | Status |
|---------|--------|
| Single value, contained subtype, value range | Implemented |
| `SIZE`, `FROM`, `PATTERN` | Implemented |
| `WITH COMPONENT`, `WITH COMPONENTS` | Implemented |
| Set arithmetic, serial constraints, extension marker, exception identification | Implemented |
| `SETTINGS` and ranges of time types (not checked against values) | Partial |
| `CONTAINING`, `ENCODED BY`, `CONSTRAINED BY` (not checked against values) | Partial |
| References to type assignments inside constraints (`INCLUDES`) | Implemented |
| References to class definitions inside constraints (not resolved) | Partial |
| Table constraints (information object classes), simple and relational (`@`) | Implemented |

### Object Identifier Value (X.680, clause 32)

| Feature                                         | Status      |
|-------------------------------------------------|-------------|
| Name, number and name with number forms         | Implemented |
| Reference to a defined value as component       | Partial     |
| Completion of the known arcs (partial registry) | Partial     |
| Errors for a wrong first arc, second arc above 39, unknown name without number and name/number contradicting the registry | Implemented |
| Weak warning for an arc the registry does not know at its position | Implemented |
| Inlay hints for the number of a name and the name of a number (known arcs, module header and value) | Implemented |

### Formatting

| Feature                                                                         | Status      |
|---------------------------------------------------------------------------------|-------------|
| Layout of the module header (object identifier, `DEFINITIONS` and its elements, `BEGIN`) | Implemented |
| Blank lines behind `BEGIN` and in front of `END` (number, keep further ones)    | Implemented |
| Blank lines before and behind structures, enumerations and bit strings (number per kind, never doubled) | Implemented |
| Space around `::=`                                                              | Implemented |
| Space within braces and parentheses, also when empty                            | Implemented |
| Space in front of opening braces and parentheses (constraint, named number)     | Implemented |
| Layout of the lists between braces (structures, enumerations, bit strings, object identifier values, `WITH COMPONENTS`): in one line, wrapped, above a number of elements | Implemented |
| One space between tokens, spaces around constraint operators, comma and colon   | Implemented |
| Indent options of the IDE (indent, continuation indent, tabs)                   | Implemented |
| Indent of the module body, `END` without indent                                 | Implemented |
| Indent between braces                                                           | Implemented |
| Warning and quickfix for a string over several lines                            | Implemented |
| Alignment of wrapped lists in columns (names, types, `OPTIONAL`; switches for structures, classes and `WITH COMPONENTS`) | Implemented |
| Alignment of comments, blank lines between value assignments                    | Planned     |

### Editor Features

| Feature                                                     | Status      |
|-------------------------------------------------------------|-------------|
| Syntax highlighting and color settings page                 | Implemented |
| Brace matching                                              | Implemented |
| Quote handling (auto-close, surround selection for `"`/`'`) | Implemented |
| Commenting with line and block comments                     | Implemented |
| Completion of the tag default                               | Implemented |
| Completion of `DEFINITIONS`, `BEGIN` and `END`              | Implemented |
| Completion of known object identifier arcs                  | Partial     |
| Completion of builtin types and type assignments            | Implemented |
| Quick documentation of known object identifier arcs         | Partial     |
| Error tolerant parsing while typing                         | Implemented |
| Sticky lines for modules, `SEQUENCE`, `SET` and `CHOICE`    | Implemented |
| Code folding of modules, structures and their values         | Implemented |
| Code folding of object identifier, named bit and enumeration lists | Implemented |
| Code folding of constraints (collapsed by default)          | Implemented |
| Further completion, navigation, refactoring                 | Planned     |

## Getting Started (Development)

### Prerequisites

* JDK 25 (resolved automatically by the Gradle toolchain)
* Internet access for the IntelliJ Platform download

### Build

```shell
git clone https://github.com/KleinerHacker/intellij-plugin.asn1.git
cd intellij-plugin.asn1
./gradlew build            # compile, test, assemble
./gradlew developerTest    # fast tests (all classes not named *IT)
./gradlew integrationTest  # tests named *IT
./gradlew buildPlugin      # plugin ZIP in plugin/build/distributions
```

### Run in a sandboxed IDE

```shell
./gradlew runIde
```

In IntelliJ IDEA the shared run configurations `Run Plugin`, `Run Tests` and `Run Verifications` in `.run` can be
used.

### Project Structure

```
asn-1
├── buildSrc    Gradle convention plugins
├── resources   Icons and localized texts shared by language and plugin
├── language    The ASN.1 language itself (never depends on plugin)
├── plugin      IDE specific extensions (settings, build, tool windows); depends on language
├── docs        MkDocs documentation
└── .github     CI and release pipelines
```

## Manual Installation

1. Build the plugin with `./gradlew buildPlugin` or download the ZIP from the GitHub release page.
2. In the IDE: *Settings → Plugins → ⚙ → Install Plugin from Disk…* and select the ZIP.

## Contributing

Issues and pull requests are welcome. Please use the issue templates in `.github/ISSUE_TEMPLATE`.

## Trademarks & Disclaimer

ASN.1 is standardised by the ITU-T. This project is not affiliated with or endorsed by the ITU.
JetBrains and IntelliJ are trademarks of JetBrains s.r.o.

## Licenses

Licensed under the [Apache License, Version 2.0](LICENSE). Third-party licences are listed in the published
documentation.
