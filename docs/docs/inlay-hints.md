# Inlay Hints

Inlay hints show information that ASN.1 leaves out of the text: what a short form stands for. They are no text of the
file and are not copied. Each kind is switched on and off under *Settings → Editor → Inlay Hints → Other → ASN.1*; all are
on by default.

## Supported Notation

| Hint                                        | Where                                                       | Spec            | Option                 | Status      |
|---------------------------------------------|-------------------------------------------------------------|-----------------|------------------------|-------------|
| Mode of a tag without `IMPLICIT`/`EXPLICIT` | Behind the tag, also in type assignments                    | X.680 clause 30 | Tag modes              | Implemented |
| Tags that `AUTOMATIC TAGS` gives to untagged components | In front of the component, also in type assignments | X.680 clause 30 | Tag modes              | Implemented |
| Tag default of a module header without one  | Behind `DEFINITIONS`                                        | X.680 clause 13 | Tag modes              | Implemented |
| Number behind the name of an object identifier arc | Module header, `OBJECT IDENTIFIER` values            | X.680 clause 32 | Object identifier arcs | Implemented |
| Name around the number of an object identifier arc | Module header, `OBJECT IDENTIFIER` values            | X.680 clause 32 | Object identifier arcs | Implemented |
| Type a reference stands for                 | Behind a type reference in type assignments                 | X.680 clause 16, X.681 clause 14 | Resolved types | Implemented |

## Tag modes

Each kind of tag hint is an option of its own.

| Option                                    | Hint                                                                                         |
|-------------------------------------------|----------------------------------------------------------------------------------------------|
| Mode of tags without IMPLICIT or EXPLICIT | Behind the `]` of a tag without mode, the mode it has by the tag default: `[0]`‹`EXPLICIT`›  |
| Automatic tags                            | Under `AUTOMATIC TAGS`, in front of each component of a list without tags, the tag it gets: ‹`[0] IMPLICIT`›, ‹`[1] EXPLICIT`› for an untagged `CHOICE` |
| Tag default of the module                 | In a module header without tag default, the one that applies: `DEFINITIONS`‹`EXPLICIT TAGS`› |

```asn1
Example DEFINITIONS AUTOMATIC TAGS ::= BEGIN
    count [0]‹IMPLICIT› INTEGER ::= 1
    person SEQUENCE {
        name ‹[0] IMPLICIT›UTF8String,
        contact ‹[1] EXPLICIT›CHOICE { phone ‹[0] IMPLICIT›INTEGER, mail ‹[1] IMPLICIT›UTF8String }
    } ::= { name "Ann", contact mail: "ann@example.org" }
END
```

*Ctrl+Click* (*Cmd+Click* on macOS) on the hint of a tag or of the module header opens a popup with the matching
intentions; while Ctrl is held, the hint is shown as a link. Behind a tag the popup offers the switch to the other mode
(not offered where it is forbidden, e.g. `IMPLICIT` in front of an untagged `CHOICE`), in the module header it sets
`EXPLICIT TAGS`, `IMPLICIT TAGS` or `AUTOMATIC TAGS`, with the dialog of
[Changing the Tag Default](tagging.md#changing-the-tag-default). See [Tagging](tagging.md).

## Resolved types

Behind a type reference of a type assignment (also of a component or a collection element inside of it) the type at the
end of all references is shown, so the chain need not be followed by hand:

```asn1
OPERATION ::= CLASS { &Argument, &code INTEGER }
Level ::= INTEGER (0..9)
Argument ::= OPERATION.&Argument
Grade ::= Level‹(INTEGER)›
Call ::= SEQUENCE {
    code OPERATION.&code‹(INTEGER)›,
    argument Argument‹(OPERATION.&Argument)›
}
```

* A builtin type or a structure is named by its keywords (`INTEGER`, `SEQUENCE OF`, ...).
* A chain that ends in an [open type](information-from-objects.md#open-types) is named by the class field.
* No hint where the text says it already, and none for an unresolved name, a cycle or an unknown class field.

## Object identifier arcs

An arc written in short form is completed, in the module header and in every `OBJECT IDENTIFIER` value. Both kinds are
one option, *Object identifier arcs*.

| Arc written as | Hint                                          |
|----------------|-----------------------------------------------|
| Name only      | Behind the name, its number: `iso`‹`(1)`›     |
| Number only    | Around the number, its name: ‹`iso(`›`1`‹`)`› |

```asn1
Example { iso‹(1)› ‹identified-organization(›3‹)› dod(6) } DEFINITIONS ::= BEGIN
    id OBJECT IDENTIFIER ::= { ‹iso(›1‹)› ‹identified-organization(›3‹)› dod‹(6)› internet‹(1)› }
END
```

* Only arcs the registry knows at their position get a hint; an unknown name, an unknown number and every arc behind
  them stay without one. An arc written as `name(number)` needs none.
* No hints for `RELATIVE-OID` values, values of an unknown type, arcs that refer to a value assignment of the module
  (and the arcs behind them) and object identifiers that are incomplete or contain a syntax error.
* The registry (`oid-registry.yaml`) is not complete, see
  [Module Definition](module-definition.md#object-identifier-editor).
