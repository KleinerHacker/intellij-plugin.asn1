# Plan: ENUMERATED mit Wertezuweisung (X.680 clause 20)

## Abgrenzung

- Nur Inline-Deklaration innerhalb einer `valueAssignment` wird unterstützt, z. B. `x ENUMERATED { yes, no } ::= no`
- Eine eigenständige Typzuweisung (`X ::= ENUMERATED { yes, no }`) wird NICHT integriert, da `typeAssignment` grammatikalisch noch nicht existiert

## Grammatik (`language/src/main/resources/parsing/AsnGrammar.bnf`)

- `typeNotation` ergänzen um optionales `enumerationItemList?` (wie `namedBitList?`)
- Neue Regel `enumerationItemList ::= LBRACE enumerationItem (COMMA enumerationItem)* RBRACE` mit `pin=1 recoverWhile=namedBitListRecover extraRoot=true` (bestehende Recover-Regel wiederverwenden)
- Neue Regel `enumerationItem ::= IDENTIFIER (LPAREN enumerationValue RPAREN { pin=1 })?` mit `mixin=AsnEnumerationItemMixin implements=AsnEnumerationItemNameOwner`
- Neue Regel `enumerationValue ::= NUMBER | definedValue` (analog `bitNumber`)
- Neuer Guard `private enumeratedValueRefGuard ::= IDENTIFIER` nicht nötig; `enumeratedValueRef ::= IDENTIFIER { mixin=AsnEnumeratedValueRefMixin }` als zusätzliche Alternative in `valueNotation` nach `binaryValue`, vor `valuePlaceholder` ergänzen
- Kommentare je Regel analog zu den bestehenden `namedBit`-Kommentaren mit Verweis auf X.680 clause 20

## PSI-Klassen (Package `language.parser.psi`)

- `AsnEnumerationItemNameOwner.kt` – Marker-Interface analog `AsnNamedBitNameOwner`
- `AsnEnumerationItemMixin.kt` – `PsiNameIdentifierOwner`-Implementierung analog `AsnNamedBitMixin`
- `AsnEnumeratedValueRefMixin.kt` – `ContributedReferenceHost` analog `AsnNamedBitValueRefMixin`
- `AsnEnumerationSupport.kt` – null-sichere Queries analog `AsnNamedBitSupport`:
  - `ownerTypeNotation`, `ownerEnumerationItemList`, `isOwnerEnumerated`
  - `enumerationItemsOf`, `nameOf`, `enumerationItemByName`
  - `enumerationItemListForValuePosition` (für Completion, falls benötigt)

## Referenzen (Package `language.feature.reference`)

- `AsnEnumeratedValueReference.kt` analog `AsnNamedBitValueReference.kt`: `resolve()`, `getVariants()`, `isOwnerEnumerated()`, `handleElementRename()`
- `AsnReferenceContributor.kt`: `psiElement(AsnEnumeratedValueRef::class.java)` registrieren

## Annotator (`AsnAnnotator.kt`)

- Dispatch ergänzen: `ENUMERATION_ITEM_LIST -> checkEnumerationItemList`, `ENUMERATED_VALUE_REF -> checkEnumeratedValueRef`
- `checkEnumerationItemList`: eindeutige Namen prüfen (wie bei `checkNamedBitList`); eindeutige explizite Werte textbasiert prüfen, NUR unter Items mit explizitem Wert (kein Auto-Nummer-Resolver, Werte ohne Angabe gelten als automatisch frei von Kollision laut X.680 20)
- `checkEnumeratedValueRef`: wrong-kind/unresolved analog `checkNamedBitValueRef`
- `checkValueType`: `AsnValueCategory.ENUMERATED` behandeln, erwartetes Kind `ENUMERATED_VALUE_REF`
- `containsOwnReference`: `ENUMERATED_VALUE_REF` ergänzen

## Typen (`AsnBuiltinType.kt`)

- `AsnValueCategory` um `ENUMERATED` ergänzen
- `AsnBuiltinType.ENUMERATED.valueCategory` von `null` auf `AsnValueCategory.ENUMERATED` setzen

## Completion (`AsnCompletionContributor.kt`)

- Neuer `EnumeratedValueProvider` analog `LiteralValueProvider`: bietet Item-Namen direkt hinter `::=` einer `ENUMERATED`-Wertzuweisung an (kein Klammer-Scan nötig, da Werte ohne `{ }` geschrieben werden)
- Im `init`-Block registrieren

## Lokalisierung (`language/src/main/resources/messages/PluginBundle.properties`)

- `annotator.enumeration-item.name.duplicate`
- `annotator.enumeration-item.value.duplicate`
- `annotator.enumeration-item.wrong-kind`

## Tests (gespiegelt unter `language/src/test/kotlin/...`)

- `parser/AsnEnumerationItemListTest.kt` – Standalone-Parsing analog `AsnNamedBitListTest.kt` (mit/ohne Wert, gemischt, KDoc Use-case/Expected pro Testmethode)
- `parser/AsnAnnotatorTest.kt` – Fälle für doppelten Namen, doppelten Wert, wrong-kind, Typ-Mismatch ergänzen
- `parser/AsnParserRobustnessTest.kt` – `testEveryPrefixAndSuffixOfEnumeratedValueAssignment()` und `testIncompleteEnumerationItemList()` nach bestehendem Muster
- `feature/reference/AsnEnumeratedValueReferenceTest.kt` – Resolve/Rename/wrong-kind analog `AsnNamedBitValueReferenceTest.kt`
- `feature/completion/AsnCompletionContributorTest.kt` – Testfall für `EnumeratedValueProvider` ergänzen

## Dokumentation

- `CHANGELOG.md`: neuer Eintrag unter `[Unreleased]` / `### Added`, analog bestehendem BIT-STRING-Eintrag, mit Verweis auf X.680 clause 20
- `README.md`: Feature-Bullet ergänzen + Zeile in der Implementation-Status-Tabelle
- `plugin/src/main/resources/META-INF/plugin.xml`: `<li>`-Eintrag in der Feature-Liste ergänzen

## Build

- Nach Abschluss aller Änderungen Gradle-Target `build` über einen Agent ausführen (gemäß Concurrency-Regel)
- `verifyPlugin` NICHT ausführen
