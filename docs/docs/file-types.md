# File Types

| Extension | Description                |
|-----------|----------------------------|
| `.asn`    | ASN.1 module definition    |
| `.asn1`   | ASN.1 module definition    |

## Pasting Modules

ASN.1 text copied to the clipboard can be pasted directly into a directory of the project view (*Edit → Paste*,
Ctrl+V). Every module definition of the text becomes a new file `<module name>.asn` in that directory:

* Text in front of a module, e.g. a comment, goes into the file of that module; text behind the last module goes
  into the file of the last module.
* The new files are opened in the editor. *Undo* removes all of them in one step.
* Nothing is created if a file of one of these names already exists in the directory or a module name occurs more
  than once in the text; an error names the conflicting files or modules instead.
* Text without a module definition is pasted by the IDE as usual. A module counts once its name and the keyword
  `DEFINITIONS` are present, so Java or Kotlin code is still pasted as Java or Kotlin file.

## New ASN.1 File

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
