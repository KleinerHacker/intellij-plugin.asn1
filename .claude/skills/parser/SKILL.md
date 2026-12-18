---
name: parser
description: Error tolerance and the three-stage tolerance model of the ASN.1 parser (lexer, grammar, annotator). Use when changing AsnLexer.flex, AsnGrammar.bnf, AsnParserUtil, a PSI mixin or an annotator, or when a new construct or naming rule is added.
---

# Parser

The parser MUST be as tolerant as possible. A rule of the specification that is violated by the user is NEVER
a reason for the parser to fail; it is reported afterwards, on the finished PSI tree.

## Error tolerance

* Every part of the language support (lexer, parser, PSI access, annotators, completion, highlighting,
  brace matching) MUST ALWAYS expect incomplete or invalid text, at ANY time while the user is typing
    * NEVER throw an exception because of incomplete or invalid input
    * NEVER make an assumption about the existence of a child element or token (no `!!`, no unchecked casts)
* The lexer MUST be total
    * Every character is assigned to a token, a catch-all rule yields a bad-character token
    * An unterminated construct (e.g. a block comment) runs to the end of the input
* The parser MUST ALWAYS produce a complete PSI tree for ANY text, including an empty file
    * Missing parts are reported as errors, the already typed part stays in the tree
    * Use `pin` and `recoverWhile` so one broken construct does not swallow the rest of the file
    * A parser failure is EVERY one of: an error element (`PsiErrorElement`), a lost part of the text AND a token that
      stands loose in the module body (the annotator reports it as `annotator.unexpected-token`, "unexpected token"):
      the assignment it belongs to was not recognised, so all of its tokens are shown as errors and the highlighting of
      the rest of the file is gone. A test that only looks for error elements does NOT detect this
    * Content that violates the specification (a keyword written twice, a part in the wrong order, a wrong kind of
      part) MUST NEVER cause one of these failures: the grammar accepts it in ANY order and ANY number, the annotator
      reports the superfluous part (e.g. `SIZE SIZE (1)`, `UNIQUE UNIQUE`, `OPTIONAL DEFAULT 3`, `PRESENT PRESENT`)
* NEVER catch `ProcessCanceledException`
* `recoverWhile` runs also if the rule does NOT match at all (it then swallows the tokens at the current position): a
  rule that is only TRIED in front of other alternatives (a group, an optional part) MUST NOT have one, otherwise its
  failed attempt swallows a token that a later alternative would take (e.g. the stray `5` in the `WITH SYNTAX` list)
* A repeated keyword is consumed by a private helper rule that is listed in `consumeTokenMethod` (`consumeTokenFast`),
  so the repetition does not show up as "expected" token in the error messages of the grammar

## The three stages

* **Stage 1 - Lexer (`AsnLexer.flex`)**
    * Recognises words, numbers, strings and punctuation ONLY; it assigns NO meaning to them
    * The lexer MUST be total (see "Error tolerance")
    * NEVER split a word class by a specification rule that the user may violate (e.g. upper / lower case of
      the first letter)
* **Stage 2 - Grammar (`AsnGrammar.bnf`)** (spelling is made irrelevant by the zero width guards of `AsnParserUtil`, e.g.
  `typeNameWord`, `valueNameWord`, `componentNameWord`, `itemNameWord`, `bitNameWord`, `lowercaseTypeWord`: a guard
  accepts the word by its position and remaps the token with `remapCurrentToken`, so the tree always holds the token type
  the position needs - `UPPER_REFERENCE` for type names, `IDENTIFIER` for the other names - and no reader of the tree
  depends on the spelling)
    * Builds the PSI tree from the SHAPE of the text only (e.g. `<name> ::= <type>` is a type assignment,
      `<name> <type> ::= <value>` is a value assignment)
    * A number position accepts EVERY form of a number (sign, real number, leading zeros), NEVER only the form the
      specification demands there (rule `anyNumber`); a wrong sign or fraction is reported by the annotator
    * A name position accepts EVERY word of the lexer (any letters), NEVER only the spelling the specification demands
    * NEVER make a construct depend on the spelling of a name, so one wrong letter does not break the structure
      of the declaration, its references and everything behind it
    * Decide between alternatives by structure (following tokens, `::=`, brackets), NOT by spelling
        * Deliberate exception: an information object (`name Class ::= {`) and an information object set
          (`Name Class ::= {`) have the identical shape, so the first letter of the name decides (lowercase
          `IDENTIFIER` is an object, uppercase `UPPER_REFERENCE` a set); the wrong spelling only changes the
          kind, the annotator reports the content, the rest of the file stays intact
* **Stage 3 - Annotator (`AsnAnnotator` and the other annotators), on the PSI tree**
    * ONLY here are the rules of the specification checked and marked as error / warning
    * Examples: the first letter of a type name MUST be upper case, of a value name lower case (X.680 clause 12),
      reserved words as names, duplicate names, hyphen rules
    * The annotator expects an incomplete or odd tree at any time (see "Error tolerance")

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

* EVERY new grammar rule MUST be covered by tests with incomplete input
    * Every prefix of a complete example MUST parse without exception, and the tree MUST cover the whole text
    * Additionally: empty file, comment only, opening brace only, text ending inside a comment
* A test of the tolerance MUST fail on a loose token in the module body as well as on an error element (see the helper
  `errorsOf` of `AsnSemanticErrorsIT`); a check of the error elements alone is NOT enough
* Every new construct MUST be typed character by character in a test (every prefix of a one line and of a multi line
  example): from its first keyword on, no token of it may stand loose in the module body
    * Example: `testNoTokenIsLostWhileTheClassIsTyped` of `AsnClassAssignmentParserTest`
* Every keyword that the grammar accepts more than once MUST be written twice in `AsnSemanticErrors.asn`, together with
  the message of the annotator that reports it
* For every spelling rule a test MUST show that the wrong spelling still yields the full PSI structure (declaration,
  type, value, references) and ONLY the annotator error
* Cover both directions: lower case type name, upper case value name, digits / hyphen at the start, a mixture
* The samples `AsnCompleteSyntax.asn` and `AsnSemanticErrors.asn` MUST be kept up to date with every change, see rule
  `testing`; further test rules: skill `testing`
