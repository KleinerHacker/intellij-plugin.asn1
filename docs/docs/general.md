# General

What the plugin adds to the IDE around the language itself: the file type, the project view, completion, inspections,
intentions, refactoring and the settings pages. It runs in IntelliJ IDEA, Rider, CLion and GoLand, version 2026.3 and
newer.

## Supported Notation

| Feature                                                          | Spec                | Status      |
|------------------------------------------------------------------|---------------------|-------------|
| `.asn` / `.asn1` file type with icon                             | -                   | Implemented |
| Error tolerant parsing of incomplete text                        | -                   | Implemented |
| Brace matching `{ }`, `( )`, `[ ]`, quote handling, commenting   | X.680 clause 12     | Implemented |
| Completion of keywords, tag defaults, builtin types, values      | X.680 clauses 13, 16 | Implemented |
| Completion of declared names (types, values, components, ...)    | X.680 clauses 16 to 30 | Implemented |
| Completion of object identifier arcs, quick documentation        | X.680 clause 32     | Partial (registry is incomplete) |
| Completion of classes, fields, `WITH SYNTAX` words, objects      | X.681               | Implemented |
| Object identifier editor in the gutter                           | X.680 clause 32     | Implemented |
| Tags of [documentation comments](documentation-comments.md)      | -                   | Implemented |
| Quick documentation of definitions, members and modules          | -                   | Implemented |
| Checks (errors, warnings) and quickfixes                         | X.680, X.681, X.682 | Implemented |
| Intentions for tags, extract type                                | X.680 clauses 16.1, 30 | Implemented |
| Rename of every declaration                                      | see [References](references.md) | Implemented |
| Further refactoring, navigation to other modules                 | -                   | Planned     |

## File Types

| Extension | Description                |
|-----------|----------------------------|
| `.asn`    | ASN.1 module definition    |
| `.asn1`   | ASN.1 module definition    |

## Project View

### Pasting Modules

ASN.1 text copied to the clipboard can be pasted directly into a directory of the project view (*Edit → Paste*,
Ctrl+V). Every module definition of the text becomes a new file `<module name>.asn` in that directory:

* Text in front of a module, e.g. a comment, goes into the file of that module; text behind the last module goes
  into the file of the last module.
* The new files are opened in the editor. *Undo* removes all of them in one step.
* Nothing is created if a file of one of these names already exists in the directory or a module name occurs more
  than once in the text; an error names the conflicting files or modules instead.
* Text without a module definition is pasted by the IDE as usual. A module counts once its name and the keyword
  `DEFINITIONS` are present, so Java or Kotlin code is still pasted as Java or Kotlin file.

### New ASN.1 File

*New → ASN.1 File* in the context menu of a directory of the project view (below *File*) opens a dialog that creates
a new module file. Every input is validated while typing; an error is shown directly at the box it belongs to, all errors at once, and
disappears as soon as the input is corrected. OK is only possible if all inputs are valid.

| Input               | Meaning                                                                                  |
|---------------------|------------------------------------------------------------------------------------------|
| Module name         | A module reference: upper case letter first, letters, digits and single hyphens, none at the end; reserved words are rejected |
| Object identifier   | Optional; shown fully qualified, e.g. `iso(1) identified-organization(3)`, composed with the button `...` |
| Encoding reference  | Optional, e.g. `XER` for `XER INSTRUCTIONS`                                              |
| Tag default         | `EXPLICIT TAGS`, `IMPLICIT TAGS`, `AUTOMATIC TAGS` or none; exactly one, they exclude each other |
| Extensibility       | `EXTENSIBILITY IMPLIED` on or off, independent of the tag default                        |
| File name           | Follows the module name as long as both are equal; once it differs it stays as typed. Extension `.asn` (default) or `.asn1` |

A preview shows the text of the new file, highlighted like an ASN.1 file in the editor. The file is created in one undoable step and opened; an existing file is
never overwritten, the dialog rejects its name instead.

### Composing the Object Identifier

The button `...` next to the object identifier opens a dialog with one row per arc. Each row offers the arcs known at
that position and takes a name and a number. The rows look like a table: under a header with the column titles the
selection, the name and the number have the same fixed width in every row, whatever they contain.

* The first arc can only be `itu-t(0)`, `iso(1)` or `joint-iso-itu-t(2)`; it is selected, not typed.
* Below `itu-t(0)` and `iso(1)` the second arc is a number from 0 to 39.
* A position with exactly one known arc is preset with it.
* A name known at a position takes its registered number; a different number is rejected.
* An arc that follows the rules but that the registry does not know at its position (e.g. `30` below `iso(1)`) is
  accepted; the dialog only shows a warning at its box, like the editor does with a weak warning.
* Unknown arcs stay open. The object identifier ends in front of the first open arc, the dialog shows how many are
  left out.

The same editor opens from the gutter icon in front of every object identifier of the editor, see
[Module Definition](module-definition.md#object-identifier-editor).

## Editor

| Feature          | Behavior                                                                                           |
|------------------|----------------------------------------------------------------------------------------------------|
| Brace matching   | `{ }`, `( )` and `[ ]` are matched; the brackets of a tag and of a `WITH SYNTAX` group as well     |
| Quote handling   | Typing `"` or `'` inserts its partner; typed over a selection it wraps the selection               |
| Commenting       | *Comment with Line Comment* (`Ctrl+/`) uses `--`, *Comment with Block Comment* (`Ctrl+Shift+/`) uses `/* */`; a line that contains `--` already is wrapped in `/* */`, because a line comment ends at the next `--` |
| Incomplete text  | Missing brackets, values and commas are reported locally, the rest of the file keeps its colors and structure |
| Color settings   | *Settings → Editor → Color Scheme → ASN.1*, see [Highlighting](highlighting.md)                    |
| Code style       | *Settings → Editor → Code Style → ASN.1*, see [Code Formatting](formatting.md)                     |

## Completion

* The tag default (`EXPLICIT TAGS`, `IMPLICIT TAGS`, `AUTOMATIC TAGS`) behind `DEFINITIONS`, and the keywords
  `DEFINITIONS`, `BEGIN` and `END` where they are missing.
* The builtin types and the type assignments of the module wherever a type is written; the classes of the module behind
  a name and, behind `.`, the fields of a class (the list pops up on typing `.`).
* Values wherever they are written, also in `DEFAULT` and nested values: `TRUE`/`FALSE`/`NULL`, enumeration items,
  named bits, `CHOICE` alternatives, declared component names, the names of fitting values.
* Tag classes behind `[`, tag modes behind `]`.
* The known object identifier arcs inside the object identifier of a module header, with number and description.
* The fields (inserted with their ampersand), the words of `WITH SYNTAX`, types and values inside an information object.
* Where a name may be written only once, names that are written already stay in the list, in red letters, behind the
  free ones.

The *quick documentation* (hover or `Ctrl+Q`) of an object identifier arc shows its description, name, number and the
dotted notation of its path, e.g. `1.3.6` for `dod`. Only arcs of the registry are documented.

Declarations show their [documentation comment](documentation-comments.md#quick-documentation).

## Inspections

The inspections are listed in *Settings → Editor → Inspections → ASN.1*; they can be switched off or set to another severity.

| Inspection                          | Reports                                                              | Quickfixes                                    |
|-------------------------------------|----------------------------------------------------------------------|-----------------------------------------------|
| Module name differs from the file name | The first module is named differently from its file (weak warning) | Rename the module to the file name, rename the file to the module name (keeping the extension); a file name that is no valid module name is adapted, module and file together |
| More than one module in a file      | Every module behind the first one (weak warning)                     | Move the module into a file of its own named like it |
| Redundant tag mode or tag default   | A mode the tag has anyway, `EXPLICIT TAGS` (greyed out)              | Remove it                                     |

All other checks (syntax and type checks of values, constraints, tags, classes, objects, object sets, object identifiers,
duplicates and unused declarations) are always on and described on the page of the notation they belong to. The quickfixes
among them:

| Quickfix                                         | Reported case                                                  |
|--------------------------------------------------|----------------------------------------------------------------|
| Write the missing mandatory components / fields  | A `SEQUENCE`/`SET` value or an information object that omits them |
| Remove an unused declaration                     | Value assignment, type assignment, object, object set, named bit, enumeration item, component |
| Capitalize / lowercase a name                    | Wrong case of a type, module, value or component name          |
| Write `&`, remove the type, remove `UNIQUE`     | Mistakes of a class field                                      |
| Remove `UNIVERSAL`, `IMPLICIT`, a redundant mode | Tag mistakes, see [Tagging](tagging.md)                        |
| Remove the minus sign                            | `-0` (weak warning)                                            |
| Write the string in one line                     | A character string over several lines (warning)               |
| Extract the type                                 | A structure written out in a value assignment (weak warning)  |

## Intentions

| Intention                                                         | Does                                                          |
|-------------------------------------------------------------------|---------------------------------------------------------------|
| Make tag `IMPLICIT` / `EXPLICIT`                                  | Switches the mode of a tag                                    |
| Change tag class                                                  | `UNIVERSAL`, `APPLICATION`, `PRIVATE` or context-specific     |
| Set / remove the tag default of the module                        | Asks whether the tags keep their meaning                      |
| Tag all components consecutively / remove the tags of all components | `[0]`, `[1]`, ... resp. none                              |
| Extract the type into its own type definition                     | Moves a type into a type assignment of its own, with the in place rename started, optionally replacing the same type everywhere in the module (dialog) |

## Refactoring

Rename (*Shift+F6*) works for every declaration and its references, see [References](references.md). The intention
*Extract the type* is described in [Type Assignments](type-assignment.md#extract-a-type).

## Not supported yet

* Navigation and refactoring across modules (`IMPORTS`/`EXPORTS`)
* Further completion, navigation and refactoring
