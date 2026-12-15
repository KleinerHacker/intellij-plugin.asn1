---
name: parser
description: Three-stage tolerance model of the ASN.1 parser (lexer, grammar, annotator). Use when changing AsnLexer.flex, AsnGrammar.bnf, a PSI mixin or the AsnAnnotator, or when a new construct or naming rule is added.
---

# Parser

The parser MUST be as tolerant as possible. A rule of the specification that is violated by the user is NEVER
a reason for the parser to fail; it is reported afterwards, on the finished PSI tree.

## The three stages

* **Stage 1 - Lexer (`AsnLexer.flex`)**
    * Recognises words, numbers, strings and punctuation ONLY; it assigns NO meaning to them
    * The lexer MUST be total (see rule `parsing`)
    * NEVER split a word class by a specification rule that the user may violate (e.g. upper / lower case of
      the first letter)
* **Stage 2 - Grammar (`AsnGrammar.bnf`)** (spelling is made irrelevant by the zero width guards of `AsnParserUtil`, e.g.
  `typeNameWord`, `valueNameWord`, `componentNameWord`, `itemNameWord`, `bitNameWord`, `lowercaseTypeWord`: a guard
  accepts the word by its position and remaps the token with `remapCurrentToken`, so the tree always holds the token type
  the position needs - `UPPER_REFERENCE` for type names, `IDENTIFIER` for the other names - and no reader of the tree
  depends on the spelling)
    * Builds the PSI tree from the SHAPE of the text only (e.g. `<name> ::= <type>` is a type assignment,
      `<name> <type> ::= <value>` is a value assignment)
    * A name position accepts EVERY word of the lexer (any letters), NEVER only the spelling the specification demands
    * NEVER make a construct depend on the spelling of a name, so one wrong letter does not break the structure
      of the declaration, its references and everything behind it
    * Decide between alternatives by structure (following tokens, `::=`, brackets), NOT by spelling
* **Stage 3 - Annotator (`AsnAnnotator` and the other annotators), on the PSI tree**
    * ONLY here are the rules of the specification checked and marked as error / warning
    * Examples: the first letter of a type name MUST be upper case, of a value name lower case (X.680 clause 12),
      reserved words as names, duplicate names, hyphen rules
    * The annotator expects an incomplete or odd tree at any time (see rule `parsing`)

## Rules

* A new naming or spelling rule goes into the annotator with a message in `AsnBundle`, NEVER into lexer or grammar
* An existing annotator check (e.g. `annotator.module.name.lowercase`) is the model for a new one
* If a PSI element is found by its name token, search for the generic name token (every word), NOT for one
  spelling class
* Features that rely on the name (rename, reference, completion, structure view, intentions) MUST work for a
  name with a wrong spelling too, as soon as the shape is a declaration
* Proposed names (rename, extract, quick fixes) MUST follow the spelling rule, but their absence MUST NOT hinder the
  feature

## Tests

* For every spelling rule a test MUST show that the wrong spelling still yields the full PSI structure (declaration,
  type, value, references) and ONLY the annotator error
* Cover both directions: lower case type name, upper case value name, digits / hyphen at the start, a mixture
* Further test rules: see rules `parsing` and skill `testing`
