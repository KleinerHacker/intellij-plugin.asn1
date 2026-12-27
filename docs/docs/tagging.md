# Tagging

Every type may be preceded by one or more tags (ITU-T X.680, clause 30). A tag consists of an optional class, a number
and an optional mode:

```asn1
Tagged-Module DEFINITIONS ::= BEGIN
    contextTag [0] INTEGER ::= 1
    applicationTag [APPLICATION 5] IMPLICIT INTEGER ::= 2
    privateTag [PRIVATE 1] EXPLICIT BOOLEAN ::= TRUE
    nestedTags [10] EXPLICIT [11] EXPLICIT INTEGER ::= 1
    record SEQUENCE {
        id [0] IMPLICIT INTEGER,
        name [1] UTF8String OPTIONAL
    } ::= { id 1 }
    list SEQUENCE OF [0] INTEGER ::= { 1, 2 }
END
```

| Part   | Meaning                                                                                               |
|--------|-------------------------------------------------------------------------------------------------------|
| Class  | `UNIVERSAL`, `APPLICATION` or `PRIVATE`; without a class the tag is context-specific (`[0]`)          |
| Number | A non-negative number, or the name of an `INTEGER` value of the module (`[APPLICATION tagNumber]`)    |
| Mode   | `IMPLICIT` or `EXPLICIT`; without a mode the tag default of the module decides                        |

Tags may stand in front of the type of a value assignment, of a component of `SEQUENCE`, `SET` and `CHOICE` and of the
element of `SEQUENCE OF` and `SET OF`. The value behind `::=` is written and checked as for the type behind the tags.

## Tag Default

The tag default of the [module header](module-definition.md) decides the mode of a tag without `IMPLICIT` or
`EXPLICIT` (X.680, clauses 12.2 and 30.6):

| Tag default                     | Mode of a tag without mode                                  |
|---------------------------------|-------------------------------------------------------------|
| none or `EXPLICIT TAGS`         | explicit                                                    |
| `IMPLICIT TAGS`                 | implicit, explicit in front of an untagged `CHOICE` or open type |
| `AUTOMATIC TAGS`                | implicit, explicit in front of an untagged `CHOICE` or open type |

An *open type* is a type field of an information object class, e.g. `OPERATION.&Argument`
(see [Information From Objects](information-from-objects.md)).

With `AUTOMATIC TAGS` the components of a `SEQUENCE`, `SET` or `CHOICE` without any written tag are tagged
automatically with `[0]`, `[1]`, ... (X.680, clauses 24.2, 26.2 and 28.2). As soon as one component is tagged, the
components keep the tags they are written with.

## Checks

| Check                                                                 | Severity | X.680       |
|-----------------------------------------------------------------------|----------|-------------|
| `IMPLICIT` in front of an untagged `CHOICE` (quickfix: remove it)     | Error    | 30.8        |
| `IMPLICIT` in front of an untagged open type (quickfix: remove it)    | Error    | X.681 14.2  |
| Negative tag number, also as a referenced value                       | Error    | 30.2        |
| Two alternatives of a `CHOICE` or two components of a `SET` with the same tag | Error | 26.3, 28.3 |
| An optional component of a `SEQUENCE` with the same tag as a following component up to the next mandatory one | Error | 24.5.1 |
| The class `UNIVERSAL`, which is reserved for X.680 itself (quickfix: remove it, the tag becomes context-specific) | Warning | 30.4 |

The tags are compared with the universal tags of the builtin types (`INTEGER` is `[UNIVERSAL 2]`, ...); an untagged
`CHOICE` counts with the tags of all of its alternatives. Components whose tag cannot be determined, e.g. a reference to
a type, are not compared.

## Redundant Modes

A mode that the tag has anyway is greyed out, with a quickfix to remove it:

* `EXPLICIT` in a module without tag default or with `EXPLICIT TAGS`, and in front of an untagged `CHOICE` or open type
* `IMPLICIT` in a module with `IMPLICIT TAGS` or `AUTOMATIC TAGS`
* The tag default `EXPLICIT TAGS` itself, which applies to a module without tag default anyway

The inspection is named *Redundant tag mode or tag default* (Settings > Editor > Inspections > ASN.1).

## Intentions

The following intentions are offered with Alt+Enter:

| Intention                                  | Where                                       | Effect                                                         |
|--------------------------------------------|---------------------------------------------|----------------------------------------------------------------|
| Make tag `IMPLICIT` / `EXPLICIT`           | In a tag                                    | Switches the mode or writes the opposite of the current mode; `IMPLICIT` is not offered in front of an untagged `CHOICE` |
| Change tag class to ... / Make tag context-specific | In a tag                           | Changes the class, number and mode are kept                    |
| Set tag default of the module to ...       | In the module header                        | Writes or replaces the tag default; see [Changing the Tag Default](#changing-the-tag-default) |
| Remove the tag default of the module       | In the module header                        | Removes the tag default, `EXPLICIT TAGS` applies; see [Changing the Tag Default](#changing-the-tag-default) |
| Tag all components consecutively           | On `SEQUENCE`/`SET`/`CHOICE` or in its list | Tags every component with `[0]`, `[1]`, ...; written tags are replaced |
| Remove the tags of all components          | On `SEQUENCE`/`SET`/`CHOICE` or in its list | Removes all tags, with their modes, of the components          |

## Changing the Tag Default

Changing the tag default with an intention changes the meaning of every tag without `IMPLICIT` or `EXPLICIT` whose
mode differs under the new tag default, and of the component lists that are tagged automatically before or after the
change. If the change touches such a tag or list, or makes a written mode redundant, a dialog names how many of them
are affected and offers:

| Button                 | Effect                                                                                     |
|------------------------|--------------------------------------------------------------------------------------------|
| Keep Meaning of Tags   | Changes the tag default and writes the previous mode behind every affected tag; a list that loses its automatic tags gets them written as `[0]`, `[1]`, ..., with `IMPLICIT` where the new tag default does not imply it |
| Change Default Only    | Changes only the tag default; the affected tags and lists change their meaning             |
| Cancel                 | Changes nothing                                                                            |

The checkbox *Remove the IMPLICIT or EXPLICIT that become redundant* is shown if the new tag default makes written
modes redundant; with *Keep Meaning of Tags* it removes them as well. Its state is remembered. All changes are undone
in one step. Without an affected tag or list the tag default is changed without asking.

Limits:

* A list without tags that `AUTOMATIC TAGS` tags automatically cannot keep its meaning; the dialog points this out.
* Tags inside type assignments (`T ::= SEQUENCE { ... }`) are changed like the ones of value assignments. A type
  reference takes the tags of the type assignment behind it; a reference that cannot be resolved has no known tags
  and is not compared.

## Inlay Hints

Inlay hints show how tags are tagged where the text does not say it. Each kind has its own option under
*Settings | Editor | Inlay Hints | Other | ASN.1 | Tag modes*; all are on by default.

| Option                                   | Hint                                                                                         |
|------------------------------------------|----------------------------------------------------------------------------------------------|
| Mode of tags without IMPLICIT or EXPLICIT | Behind the `]` of a tag without mode, the mode it has by the tag default: `[0]`‹`EXPLICIT`›  |
| Automatic tags                           | Under `AUTOMATIC TAGS`, in front of each component of a list without tags, the tag it gets: ‹`[0] IMPLICIT`›, ‹`[1] EXPLICIT`› for an untagged `CHOICE` |
| Tag default of the module                | In a module header without tag default, the one that applies: `DEFINITIONS`‹`EXPLICIT TAGS`› |

```asn1
Example DEFINITIONS AUTOMATIC TAGS ::= BEGIN
    count [0]‹IMPLICIT› INTEGER ::= 1
    person SEQUENCE {
        name ‹[0] IMPLICIT›UTF8String,
        contact ‹[1] EXPLICIT›CHOICE { phone ‹[0] IMPLICIT›INTEGER, mail ‹[1] IMPLICIT›UTF8String }
    } ::= { name "Ann", contact mail: "ann@example.org" }
END
```

Ctrl+Click (Cmd+Click on macOS) on the hint of a tag or of the module header opens a popup with the matching
intentions; while Ctrl is held, the hint is shown as a link. The popup offers behind a tag the switch to the
other mode (not offered where it is forbidden, e.g. `IMPLICIT` in front of an untagged `CHOICE`), in
the module header setting `EXPLICIT`, `IMPLICIT` or `AUTOMATIC TAGS`, with the dialog of
[Changing the Tag Default](#changing-the-tag-default). Tags inside type assignments get hints as well. All hints are
described on the page [Inlay Hints](inlay-hints.md).

## Editor Support

* The classes `UNIVERSAL`, `APPLICATION` and `PRIVATE` are highlighted as keywords, `[` and `]` like braces.
* The brackets of a tag are matched like braces and parentheses.
* Behind `[` the classes are completed, behind `]` the modes `IMPLICIT` and `EXPLICIT` and the builtin types, behind
  the mode the builtin types.
* The formatter keeps a tag in one line (see [Code Formatting](formatting.md#tags)).
* Incomplete tags (`[`, `[0`, `[APPLICATION]`) are reported, the type behind them is still recognised.
