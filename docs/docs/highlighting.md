# Highlighting

The editor colors every token of an ASN.1 file by its lexical class and, once the text is parsed, every name by what
it stands for. The colors start from the standard color scheme (the Java / Kotlin look), for the light and the dark
theme, and are changed in *Settings → Editor → Color Scheme → ASN.1*. The page lists the colors in the groups
*Literals*, *Comments*, *Operators and punctuation*, *Names* and *Errors and hints*, with a preview.

## Supported Notation

| ASN.1 element                                                                             | Colored as                  | Status      |
|-------------------------------------------------------------------------------------------|-----------------------------|-------------|
| Reserved words: the builtin types, `DEFINITIONS`, `BEGIN`, `END`, `OPTIONAL`, `DEFAULT`, the tag defaults | Keyword | Implemented |
| Tag classes `UNIVERSAL`, `APPLICATION`, `PRIVATE` and the modes `IMPLICIT`, `EXPLICIT` (X.680 clause 30) | Keyword | Implemented |
| Constraint words: `SIZE`, `FROM`, `PATTERN`, `WITH COMPONENT(S)`, `CONTAINING`, `INCLUDES`, `MIN`, `MAX`, `UNION`, `EXCEPT`, ... (X.680 clauses 49 to 53) | Keyword | Implemented |
| Class words (X.681): `CLASS`, `UNIQUE`, `SYNTAX`, and builtin types inside a `WITH SYNTAX` list or an object | Keyword | Implemented |
| Numbers, also real numbers; the minus sign in front of a number                           | Number; the minus sign as operator | Implemented |
| Character strings (`"text"`), bit strings (`'101'B`) and hex strings (`'A0'H`)          | String                      | Implemented |
| The doubled quote `""` inside a character string                                         | Valid string escape         | Implemented |
| Line comments `-- ...` and nested block comments `/* ... */`                             | Line / block comment        | Implemented |
| Documentation comments `/** ... */`                                                       | Documentation comment (like Javadoc) | Implemented |
| `::=`, `..`, `...`, `\|`, `^`, `!`                                                        | Operator                    | Implemented |
| `{ }`, `( )`, `[ ]` (also the brackets of a tag and of a `WITH SYNTAX` group)             | Braces                      | Implemented |
| Comma, colon, dot                                                                         | Comma, colon and dot        | Implemented |
| Module name                                                                               | Module name (like a Java class) | Implemented |
| Arc names of an object identifier                                                         | Object identifier arc name  | Implemented |
| Name of a value assignment and every reference to it                                      | Value name (like a static field) | Implemented |
| Name of a type assignment and every reference to it                                       | Type name (like a Java class) | Implemented |
| Component names of `SEQUENCE`, `SET`, `CHOICE`, element name of `SEQUENCE OF` / `SET OF`, value field `&code` of a class | Component (field) name (like an instance field) | Implemented |
| Enumeration items and named bits                                                          | Named value (like a constant) | Implemented |
| Name of an information object class and its references                                   | Class name (starts like the type name) | Implemented |
| Type field `&Argument` of a class                                                         | Class type field name (like a Java generic type) | Implemented |
| Name of an information object and its references                                         | Object name (like a Java class, in italics) | Implemented |
| Name of an information object set and its references                                     | Object set name (like an object, additionally bold) | Implemented |
| Character that is no part of the notation                                                 | Bad character               | Implemented |

A reference is colored like what it refers to, so a name reads the same at its declaration and at every use.

## Documentation Comments

A block comment opened the JavaDoc way, with a second asterisk, is a documentation comment and gets the Javadoc color
of the color scheme. The empty comment `/**/` is none.

```asn1
/**
 * The speed of a vehicle.
 *
 * @field value: the measured speed
 * @field confidence: the confidence of the measurement
 */
Speed ::= SEQUENCE {
    value      INTEGER (0..16383),
    confidence INTEGER (1..127)
}
```

This is a convention of the plugin: ITU-T X.680 knows only comments without any meaning (clause 12.6), so every other
tool reads such a comment as an ordinary block comment. Tags such as `@field` are not evaluated or colored yet.

## Errors and Hints

| Case                                                       | Look                                                           |
|------------------------------------------------------------|----------------------------------------------------------------|
| Reference that resolves to nothing                         | Red letters, an own color that is never mistaken for a keyword |
| Declaration that nothing refers to                         | Struck through (weak warning), with a quickfix that removes it |
| Redundant tag mode or `EXPLICIT TAGS` (see [Tagging](tagging.md)) | Greyed out, with a quickfix                               |
| Entry that is written already, kept in the completion list | Red letters, behind the free entries                          |

## While typing

The lexer accepts every spelling and the parser every incomplete text, so what is written keeps its colors: `'101`,
`'101'` and `'101'B` are all colored as a bit string as soon as they are typed.

## Not supported yet

* Coloring of names behind `IMPORTS` (imports are not parsed yet, see [Module Definition](module-definition.md))
