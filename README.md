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

**Notation** (see [Supported ASN.1 Notation](#implementation-status))

* Module header with object identifier, encoding reference, tag default and extension default
* Value assignments of every builtin type, with checked values for the common types, and type assignments, followed
  through any number of levels
* `BIT STRING`, `ENUMERATED`, `SEQUENCE`, `SET`, `CHOICE`, `SEQUENCE OF` and `SET OF` with their values; `DEFAULT`
  values and references to other values
* Tagged types (`[APPLICATION 5] IMPLICIT INTEGER`) with checks, intentions and quickfixes
* Constraints behind every type (`SIZE`, `FROM`, `PATTERN`, `WITH COMPONENTS`, set arithmetic, ...), checked against the
  type and against the values
* Information object classes, objects, object sets, information from objects (`OPERATION.&ArgumentType`) and table
  constraints (X.681, X.682)

**Highlighting**

* Keywords, literals, comments, operators and braces, with a color settings page
* Documentation comments `/** ... */` in the Javadoc color, with colored, checked and completed tags (`@field`, `@ref`
  and others), navigation and rename for the names behind `@field`, `@param` and `@ref`, and a quick fix which removes
  a tag where it does not fit
* Markdown in documentation comments (bold, italic, code, strikethrough, lists, links) is highlighted and can be written
  with a formatting toolbar which appears above the line of the caret or the selection
* Every kind of name in its own color, like what it stands for: modules and types like Java classes, values like static
  fields, components like fields, enumeration items and named bits like constants, class fields, objects and object sets
* Unresolved references in red letters, unused declarations struck through

**References**

* Navigation and rename of types, values, named bits, enumeration items, components, classes, class fields, objects and
  object sets, from both sides; type chains of any depth

**Structure**

* Structure view with own icons, view options and marked errors; breadcrumbs; sticky lines for modules, classes and
  nested structures
* Code folding of documentation comments, modules, structures, values, lists, classes, objects and constraints
  (collapsed by default)

**Formatting**

* *Reformat Code* for the module header and the module body, with a code style page: layout of the header, spaces,
  blank lines, layout of the lists between braces, alignment in columns, objects and object sets in phrases
* *Reformat Code* for documentation comments: the text on top, the tags below it as a table
* Warning and quickfix for a character string over several lines

**Inlay Hints**

* The mode of tags without `IMPLICIT`/`EXPLICIT`, the automatic tags of component lists and the tag default of a module
  header; the number behind a name and the name around a number of an object identifier arc

**General**

* ASN.1 file type for `.asn` and `.asn1`, error tolerant parsing while typing
* *New → ASN.1 File* dialog and paste of ASN.1 text as one file per module in the project view
* Completion of keywords, builtin types, declared names, values and object identifier arcs; quick documentation of arcs
* Quick documentation of definitions, members and modules from their documentation comments, with Markdown, tags and
  links to the definitions behind `@ref` and `@see`
* Object identifier editor in the gutter
* Inspections, intentions and quickfixes: module and file name, one module per file, tags, unused and missing
  declarations, wrong case of names, extract a type into a type assignment
* Brace matching, quote handling and commenting

### IDE Compatibility

* IntelliJ IDEA, Rider, CLion and GoLand, version 2026.3 and newer (build 263+)

## Implementation Status

Reference: [ITU-T X.680](https://www.itu.int/rec/T-REC-X.680), [ITU-T X.681](https://www.itu.int/rec/T-REC-X.681) and
[ITU-T X.682](https://www.itu.int/rec/T-REC-X.682) — last checked: 2026-12-27

### Supported ASN.1 Notation

| Notation (clause)                                                                         | Status      |
|--------------------------------------------------------------------------------------------|-------------|
| Module name, definitive object identifier, `DEFINITIONS`, `::=`, `BEGIN`, `END` (X.680 13) | Implemented |
| Encoding reference (`XER INSTRUCTIONS`), tag default, `EXTENSIBILITY IMPLIED` (13)         | Implemented |
| Exports and imports, IRI value behind the module object identifier (13)                    | Planned     |
| Value assignment `name type ::= value` for every builtin type (16, 17 to 36)               | Implemented |
| Values checked for `BOOLEAN`, `NULL`, number, string, bit/octet string (literal), `OBJECT IDENTIFIER`, `ENUMERATED`, `BIT STRING` (named bits), `SEQUENCE`, `SET`, `CHOICE`, `SEQUENCE OF`, `SET OF` | Implemented |
| Values of other types (`EXTERNAL`, `EMBEDDED PDV`, time types, `RELATIVE-OID`, ...)      | Partial (accepted without checks) |
| Value references (`DEFAULT maxAge`), defined value references (`urgent(x)`)                | Implemented |
| Type assignment `Name ::= Type` (16.1), references, chains of any depth, unused check     | Implemented |
| Parameterized type assignments, `Module.Type` references                                   | Planned     |
| `BIT STRING` named bits, `ENUMERATED` items, `SEQUENCE`/`SET`/`CHOICE` components, `OPTIONAL`/`DEFAULT` (20 to 29) | Implemented |
| Missing mandatory components (check and quickfix)                                          | Implemented |
| Tagging: class, number, `IMPLICIT`/`EXPLICIT`, tag default, `AUTOMATIC TAGS` (30)          | Implemented |
| Tag checks, redundant modes, intentions, tag default change keeping the meaning            | Implemented |
| Object identifier value: name, number, name and number forms (32)                          | Implemented |
| Object identifier checks against the registry; completion of known arcs                    | Partial (registry is incomplete) |
| Reference to a defined value as an object identifier component                             | Partial     |
| Constraints: single value, contained subtype, range, `SIZE`, `FROM`, `PATTERN`, `WITH COMPONENT(S)`, set arithmetic, extension marker, exception (49 to 53) | Implemented |
| `CONTAINING`, `ENCODED BY`, `CONSTRAINED BY`, `SETTINGS`, ranges of time types (not checked against values) | Partial |
| References to class definitions inside constraints (not resolved)                          | Partial     |
| Information object classes: value and type fields, `UNIQUE`, `OPTIONAL`, `DEFAULT`, `WITH SYNTAX` (X.681 9, 10) | Implemented |
| Other field kinds (object, object set, variable type value fields), parameterized classes  | Planned     |
| Information objects in the raw notation and in the notation of `WITH SYNTAX` (X.681 11)    | Implemented |
| Information object sets: elements, operators, extension marker, groups (X.681 12)          | Implemented |
| Parameterized object sets                                                                   | Planned     |
| Information from objects `Class.&field` as a type (X.681 14)                               | Implemented |
| Table constraints, simple and relational `@` (X.682 10 to 12)                              | Implemented |

### Editor Features

| Category      | Feature                                                                                   | Status      |
|---------------|--------------------------------------------------------------------------------------------|-------------|
| Highlighting  | Keywords, literals, comments, operators, braces, color settings page                       | Implemented |
| Highlighting  | Documentation comments `/** ... */` with tags                                             | Implemented |
| General       | Tags of documentation comments: checks, completion, navigation, rename                    | Implemented |
| General       | Tags of documentation comments in the quick documentation                                 | Implemented |
| Highlighting  | Markdown in documentation comments                                                        | Implemented |
| General       | Formatting toolbar of documentation comments                                              | Implemented |
| General       | Markdown of documentation comments in the quick documentation                             | Implemented |
| Highlighting  | Names by kind (module, type, value, component, constant, class, field, object, object set)  | Implemented |
| Highlighting  | Unresolved reference (red letters), unused declaration (struck through)                    | Implemented |
| References    | Navigation and rename of every declaration listed above, from both sides                   | Implemented |
| References    | Forward references, chains of type references of any depth                                  | Implemented |
| References    | References into other modules (`IMPORTS`)                                                   | Planned     |
| Structure     | Structure view: modules, assignments, components, elements, classes with fields, objects, object sets | Implemented |
| Structure     | View options (attributes, constraints, values, compact lists), marked errors and warnings   | Implemented |
| Structure     | Enumeration items and named bits as nodes                                                   | Planned     |
| Structure     | Breadcrumbs (all elements, parts of values, fields inside `WITH SYNTAX`)                    | Implemented |
| Structure     | Sticky lines for modules, classes and nested structures                                     | Implemented |
| Structure     | Folding of modules, structures, values, lists, classes, objects and object sets             | Implemented |
| Structure     | Folding of constraints (collapsed by default)                                               | Implemented |
| Structure     | Folding of documentation comments                                                           | Implemented |
| Formatting    | Module header, module body, spaces, blank lines, indent options                             | Implemented |
| Formatting    | Layout of lists between braces (one line, wrapped, above a number, always), alignment in columns | Implemented |
| Formatting    | Objects and object sets in phrases, tags in one line, constraint operators                  | Implemented |
| Formatting    | Warning and quickfix for a string over several lines                                        | Implemented |
| Formatting    | Layout of documentation comments: the text on top, the tags as a table                      | Implemented |
| Formatting    | Alignment of comments, blank lines between value assignments                                | Planned     |
| Inlay Hints   | Tag modes, automatic tags, tag default of the module (switchable, Ctrl+Click for intentions) | Implemented |
| Inlay Hints   | Object identifier arcs: number behind a name, name around a number                          | Implemented |
| General       | `.asn` / `.asn1` file types, error tolerant parsing                                         | Implemented |
| General       | New ASN.1 File dialog, paste module text as new files, object identifier editor in the gutter | Implemented |
| General       | Brace matching, quote handling, commenting                                                  | Implemented |
| General       | Completion of keywords, tag defaults, types, values, declared names, classes, fields        | Implemented |
| General       | Completion and quick documentation of object identifier arcs                                | Partial     |
| General       | Inspections (module and file name, one module per file, redundant tag mode), intentions, quickfixes | Implemented |
| General       | Extract a type into a type assignment, replacing the same type in the module                | Implemented |
| General       | Further completion, navigation, refactoring                                                 | Planned     |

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
