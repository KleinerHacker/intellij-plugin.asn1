# Testing

## Complete sample

* EVERY newly supported syntax (grammar rule, token, builtin type, value notation) MUST be added to the complete
  sample `language/src/test/resources/parsing/AsnCompleteSyntax.asn`, checked by `AsnCompleteSyntaxTest`
    * The sample MUST stay valid ASN.1 without any parser or annotator error

## Error sample

* EVERY change of the language support MUST also be reflected in the error sample
  `language/src/test/resources/parsing/AsnSemanticErrors.asn`, checked by `AsnSemanticErrorsIT`
    * It contains syntactically correct but semantically wrong content and guards that such content NEVER makes the
      parser report an error element or lose text
    * EVERY new or changed check of an annotator or inspection (every new message of the bundle) MUST get its mistake
      in this sample; `AsnSemanticErrorsIT` fails as long as a message is not provoked
    * EVERY new grammar rule MUST get its typical content mistakes there (wrong kind, wrong type, duplicate, missing or
      superfluous part), each written so that the grammar still accepts it
    * A mistake that makes the parser report an error is NOT added to the sample, the grammar MUST be made tolerant
      instead (see skill `parser`)

## Editing stability sample

* EVERY newly supported syntax added to the complete sample MUST also be exercised by
  `AsnEditingStabilityIT` (`language/src/test/kotlin/.../language/parser/AsnEditingStabilityIT.kt`)
    * The exhaustive character sweep and the number/identifier mutation tests cover new syntax automatically, since
      they run over the whole complete sample without listing individual constructs
    * EVERY new kind of critical, hand-picked structure (a new brace/bracket construct whose edit behaviour is not yet
      represented) MUST get its own dedicated scenario there, next to the existing ones for nested components, CHOICE
      alternatives, module boundaries and `WITH SYNTAX` groups
    * Kept in sync with the complete sample and the error sample the same way they are kept in sync with each other
