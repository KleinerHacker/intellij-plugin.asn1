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
