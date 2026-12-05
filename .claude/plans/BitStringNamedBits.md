# BIT STRING – Benannte Bits (Named Bits)

## Kontext

* `BIT STRING` wird aktuell nur über die generische Regel `typeNotation` (zwei `UPPER_REFERENCE`-Token) erkannt
* Die X.680-Syntax für benannte Bits (`BIT STRING { urgent(0), active(1) }`) wird bisher NICHT strukturell geparst
* Werte, die per Namen auf solche Bits verweisen (`{ urgent, active }`), existieren ebenfalls nicht
* Es gibt aktuell NUR `valueAssignment` (`IDENTIFIER typeNotation ASSIGN valueNotation`), KEIN `typeAssignment`
    * `Flags ::= BIT STRING {...}` als eigenständige Typdefinition existiert NICHT und wird in diesem Schritt
      NICHT definiert oder implementiert
    * Die Referenzauflösung bezieht sich daher AUSSCHLIESSLICH auf die `namedBitList` der eigenen
      `typeNotation` innerhalb DERSELBEN `valueAssignment` (inline-Fall), keine Typname-Auflösung
* Ziel: Deklaration UND Referenzierung benannter Bits grammatikalisch abbilden, inklusive echter PSI-Referenz
  (Resolve, Auto-Completion auf den erwarteten Typ, Umbenennung, Fehlerdarstellung bei ungültiger Referenz)
* Ergebnis soll fehlertolerant sein (siehe `parsing.md`) und bestehende Muster wiederverwenden

## Grammatik (`language/src/main/resources/parsing/AsnGrammar.bnf`)

* Neues Token `COMMA = ","` im Tokens-Block ergänzen (bisher nicht vorhanden)
* Deklaration – `typeNotation` um eine optionale `namedBitList` erweitern:
    * `typeNotation ::= (UPPER_REFERENCE | NULL_KEYWORD)+ namedBitList?`
* `namedBitList` nach Vorbild von `objectIdentifierValue` (Zeile ~181):
    * `namedBitList ::= LBRACE namedBit (COMMA namedBit)* RBRACE { pin=1 recoverWhile=namedBitListRecover }`
    * `private namedBitListRecover ::= !(RBRACE | DEFINITIONS | ASSIGN | BEGIN | END | IDENTIFIER | UPPER_REFERENCE)`
* `namedBit` nach Vorbild von `nameAndNumberForm` (Zeile ~190), mit Mixin für Name/Rename:
    * `namedBit ::= IDENTIFIER LPAREN bitNumber RPAREN { pin=2 mixin="...psi.AsnNamedBitMixin" implements="...psi.AsnNamedBitNameOwner" }`
    * `bitNumber ::= NUMBER | definedValue` (bestehende `definedValue`-Regel wiederverwenden)
* Referenzierung – neue Wert-Syntax für benannte Bits (X.680 Clause 22.4, `IdentifierList`), analog `objectIdentifierValue`:
    * `namedBitValueList ::= LBRACE namedBitValueRef (COMMA namedBitValueRef)* RBRACE { pin=1 recoverWhile=namedBitListRecover extraRoot=true }`
    * `namedBitValueRef ::= IDENTIFIER { mixin="...psi.AsnNamedBitValueRefMixin" }`
    * Als zusätzliche Alternative in der bestehenden `valueNotation`-Regel ergänzen (dort, wo `binaryValue`
      aktuell als Wert zugelassen ist)
* Grammatik lässt für `IDENTIFIER` in `namedBit`/`namedBitValueRef` JEDEN syntaktisch gültigen Namen zu,
  keine Einschränkung in der Grammatik selbst – Validierung erfolgt im Annotator

## Lexer (`language/src/main/resources/parsing/AsnLexer.flex`)

* Lexer-Regel für `,` → `COMMA` ergänzen (neben bestehenden `LBRACE`/`RBRACE`/`LPAREN`/`RPAREN`-Regeln)

## Syntax-Highlighting (`AsnSyntaxHighlighter.kt`)

* `COMMA` ist weder Klammer (`BRACES_KEYS`) noch Operator (`ASSIGNMENT_KEYS`), sondern ein eigenständiges "Sign"
* Neuer `TextAttributesKey` `ASN1_COMMA` auf Basis `DefaultLanguageHighlighterColors.COMMA`
* Neuer Zweig in `getTokenHighlights`: `AsnTypes.COMMA -> SIGN_KEYS` (eigenes Array, analog `BRACES_KEYS`)

## PSI-Mixins & Referenzen (neues Package `language/.../language/feature/reference/`)

* `AsnNamedBitMixin.kt` + Interface `AsnNamedBitNameOwner : PsiNameIdentifierOwner`
    * `getNameIdentifier()`/`getName()`/`setName()` auf dem `IDENTIFIER`-Token der Deklaration → Basis für Umbenennung
* `AsnNamedBitValueReference.kt` (`PsiReferenceBase<PsiElement>`) für `namedBitValueRef`:
    * ermittelt die `namedBitList` der eigenen `typeNotation` innerhalb derselben umgebenden `valueAssignment`
      (Baumaufstieg zum `valueAssignment`-Vorfahren, dann `typeNotation.namedBitList`)
    * `resolve()` liefert den passenden `namedBit` (Name-Identifier) oder `null`, falls Name nicht enthalten
    * `getVariants()` liefert alle Namen der ermittelten `namedBitList` → Grundlage für Auto-Completion
* `AsnReferenceContributor.kt`: registriert die Referenz (`PsiReferenceContributor`, für `psiElement`
  innerhalb `namedBitValueRef`), in `language`-Plugin-Deklaration eingetragen

## Completion (`AsnCompletionContributor.kt`)

* Neuer `CompletionProvider`, Vorbild `ObjIdArcProvider` (Zeile ~213): für Position innerhalb `namedBitValueRef`
  werden die Varianten über `AsnNamedBitValueReference.getVariants()` geliefert
* Dadurch werden nur die Namen der `namedBitList` der eigenen `valueAssignment` vorgeschlagen (kontextsensitiv,
  "Soll-Typ" = die eigene `typeNotation`)

## Annotator (`language/src/main/kotlin/.../parser/AsnAnnotator.kt`)

* Neue Prüfmethode `checkNamedBitList` (Vorbild `checkHeaderDefaults`, Zeile ~139):
    * Doppelt vergebener Bit-Name innerhalb derselben `namedBitList` → `HighlightSeverity.ERROR`
    * Doppelt vergebene Bitnummer innerhalb derselben `namedBitList` → `HighlightSeverity.ERROR`
* Neue Prüfmethode `checkNamedBitValueRef` für Referenzen auf benannte Bits:
    * **Unaufgelöste Referenz** (`reference.resolve() == null`, Name kommt in der `namedBitList` nicht vor):
      KEINE Error-Annotation, sondern rote Schriftfarbe über einen neuen `TextAttributesKey`
      (Vorbild `color()`-Helper, Zeile ~119, `newSilentAnnotation` + `enforcedTextAttributes`),
      analog zur Darstellung unaufgelöster Symbole in Java
    * **Falsche Referenz** (Name wird gefunden, aber die eigene `typeNotation` ist gar keine `BIT STRING`):
      `HighlightSeverity.ERROR` → rote Unterwellung
* Neue Bundle-Keys in den Messages, Vorbild `annotator.module.default.duplicate`:
    * `annotator.named-bit.name.duplicate`, `annotator.named-bit.number.duplicate`, `annotator.named-bit.wrong-kind`
* Neuer `TextAttributesKey` (Vorbild bestehende Keys in `AsnColorSettingsPage.kt`/`AsnSyntaxHighlighter.kt`):
    * `UNRESOLVED_REFERENCE` mit roter Schriftfarbe, ohne Unterwellung

## Tests

* `language/src/test/kotlin/.../parser/AsnLexerTest.kt`: Test für `COMMA`-Token
* Neue Datei `AsnNamedBitListTest.kt` (Vorbild `AsnObjectIdentifierValueTest.kt`):
    * Vollständiges Beispiel: `flags BIT STRING { urgent(0), active(1), locked(7) } ::= { urgent, active }`
    * Benannte Bitnummer als `definedValue`: `flags BIT STRING { urgent(maxBit) } ::= { urgent }`
    * Jedes Präfix des vollständigen Beispiels muss ohne Exception parsen, Baum deckt gesamten Text ab
    * Leere Datei, nur Kommentar, nur öffnende Klammer `{`, Text endet mitten im Kommentar
* Neue Datei `AsnNamedBitValueReferenceTest.kt`:
    * Resolve auf eigene `namedBitList` (inline, gleiche `valueAssignment`)
    * Unaufgelöste Referenz (Name nicht in `namedBitList` enthalten)
    * Falsche Referenz (eigene `typeNotation` ist keine `BIT STRING`)
    * Umbenennung der Deklaration propagiert zur Nutzungsstelle (Rename-Test)
    * Auto-Completion liefert genau die Namen der eigenen `namedBitList`
* Ergänzung in `AsnAnnotatorTest.kt`:
    * Doppelter Bit-Name/Bitnummer wird als Fehler markiert
    * Unaufgelöste Referenz bekommt rote Schriftfarbe (keine Error-Annotation)
    * Falsche Referenz bekommt Error-Annotation
    * Gültige, eindeutige Liste erzeugt keine Annotation
* Jede Testmethode mit KDoc-Dokumentation gemäß `documentation.md`

## Dokumentation

* `plugin.xml`: Feature-Liste um "BIT STRING benannte Bits (Deklaration, Referenz, Rename, Completion)" ergänzen
* `README.md`: Implementation-Status-Tabelle aktualisieren (Skill `readme` beachten)
* `docs/` (MkDocs): betroffene Seite ergänzen (Skill `mkdocs` beachten)
* `CHANGELOG.md`: Eintrag unter `[UNRELEASED]`

## Verifikation

* Build mit Gradle-Target `build` über einen Agenten ausführen (NICHT `verifyPlugin`)
* Neue Tests müssen grün sein
* Manuelle Kontrolle im Editor:
    * `BIT STRING { a(0), b(1) }` ergibt vollständigen, fehlerfreien PSI-Baum auch bei unvollständiger Eingabe
    * Umbenennung von `a` propagiert zu allen Nutzungsstellen innerhalb derselben `valueAssignment`
    * Auto-Completion in `{ ... }` schlägt nur die Namen der eigenen `namedBitList` vor
    * Unbekannter Name erscheint rot (Schriftfarbe), falscher Typ erscheint rot unterwellt
