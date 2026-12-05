# Echte Werte-Notation für SEQUENCE, SET und CHOICE

## Aufgabe 1: Grammatik - Werte-Notation für SEQUENCE/SET (`AsnGrammar.bnf`)

* Neuen Token `COLON = ":"` im Header ergänzen.
* Neue Regel `namedValueList ::= LBRACE (namedValue (COMMA namedValue)*)? RBRACE` mit `pin=1 recoverWhile=namedBitListRecover extraRoot=true`.
* Neue Regel `namedValue ::= namedValueRef valueNotation` mit `pin=2`.
* Neue Regel `namedValueRef ::= IDENTIFIER` mit Mixin-Verweis, Muster `namedBitValueRef`.
* Neue Alternative `(&<<isNamedValueListStart>> namedValueList)` in `valueNotation` vor `objectIdentifierValue` einfügen.
* Neues Prädikat `isNamedValueListStart` in `AsnParserUtil.kt`: Vorwärts-Suche nach Komma innerhalb der Klammerebene 1.
* Ohne Komma: Entscheidung über zweites Token (String/Zahl-negativ/TRUE/FALSE/NULL/Bitstring/Klammer = Liste, sonst Fallback `objectIdentifierValue`).

## Aufgabe 2: Grammatik - Werte-Notation für CHOICE (`AsnGrammar.bnf`)

* Neue Regel `choiceValue ::= choiceValueRef COLON valueNotation` mit `pin=2`.
* Neue Regel `choiceValueRef ::= IDENTIFIER` mit Mixin-Verweis, Muster `enumeratedValueRef`.
* Neuer Guard `private choiceValueGuard ::= IDENTIFIER COLON`.
* Neue Alternative `(&choiceValueGuard choiceValue)` in `valueNotation` vor `enumeratedValueRef` einfügen.

## Aufgabe 3: Lexer (`AsnLexer.flex`)

* Token-Regel `":" { return COLON; }` vor der generischen `OTHER_SYMBOL`-Regel einfügen.

## Aufgabe 4: PSI (Mixin, Support, Referenzen)

* Neue Mixin-Klassen `AsnNamedValueRefMixin.kt`, `AsnChoiceValueRefMixin.kt`, Muster `AsnNamedBitValueRefMixin`.
* `AsnComponentTypeSupport.kt`: neue Funktionen `componentTypeByName`, `isOwnerSequenceOrSet`.
* Neue Funktion `governingTypeNotation(valueNotation)`: liefert die Typ-Notation zu einer Werte-Notation.
* `governingTypeNotation` deckt ab: `VALUE_ASSIGNMENT`, `DEFAULT` (`COMPONENT_OPTIONALITY`), verschachtelt in `NAMED_VALUE`/`CHOICE_VALUE`.
* Neue Referenz-Klassen `AsnNamedValueReference.kt`, `AsnChoiceValueReference.kt`, Muster `AsnNamedBitValueReference`.

## Aufgabe 5: Annotator und Bundle (`AsnAnnotator.kt`)

* `checkValueType` zu wiederverwendbarer Methode `checkValueMatchesType(typeNotation, valueNotation, holder)` umbauen.
* `AsnValueCategory` um `NAMED_VALUE_LIST` (SEQUENCE/SET) und `CHOICE` erweitern.
* `AsnBuiltinType.valueCategory` für SEQUENCE/SET/CHOICE entsprechend setzen (bisher `null`).
* Jeden aufgelösten `namedValue`/`choiceValue` rekursiv per `checkValueMatchesType` gegen die Komponenten-Typ-Notation prüfen.
* Neuer Dispatch-Zweig `AsnTypes.NAMED_VALUE_LIST`: Duplikat-Prüfung der Namen, Analogie `checkComponentTypeListDuplicates`.
* Neue Dispatch-Zweige `NAMED_VALUE_REF`/`CHOICE_VALUE_REF`: unbekannter Name rot, falscher Eigentümer-Typ als Fehler.
* Neue Schlüssel `annotator.named-value.*`/`annotator.choice-value.*` in `PluginBundle.properties`.

## Aufgabe 6: Completion und Highlighting

* Neuer `CompletionProvider` für `namedValueRef` in den Klammern, Analogie `NamedBitValueRefProvider`.
* Neuer `CompletionProvider` für `choiceValueRef` hinter `::=`, Analogie `EnumeratedValueProvider`.
* Beide bieten nur die Namen der deklarierten Komponenten des eigenen Typs an.
* `COLON` dem bestehenden `ASSIGNMENT`-Key zuordnen (bindet Name an Wert, wie `::=`).

## Aufgabe 7: Tests

* Neue Parser-Tests für `namedValueList`/`choiceValue`: Beispiel, jedes Präfix, leere Liste, Komma-Mehrdeutigkeitsfälle.
* Erweiterung `AsnAnnotatorTest.kt`: Namensauflösung, Duplikat, falscher Typ, rekursive Typprüfung je Komponente.
* Erweiterung `AsnCompletionContributorTest.kt`: Vervollständigung für beide neuen Referenzarten.
* Erweiterung `AsnSyntaxHighlighterTest.kt`: `COLON`-Token.
* Jede Testmethode erhält KDoc mit Anwendungsfall nach Vorgabe.

## Aufgabe 8: Dokumentation

* Skill `readme` laden, Implementation-Status aktualisieren (Wert von SEQUENCE/SET/CHOICE jetzt geprüft).
* `plugin.xml`-Feature-Liste ergänzen.
* Skill `mkdocs` laden, `docs/docs/builtin-types.md` aktualisieren (Spalte "Value checked" auf "Yes").
* `CHANGELOG.md` unter `[UNRELEASED]` ergänzen, Eintrag in Englisch.

## Aufgabe 9: Build und Verifikation

* Build über Agent mit Gradle-Ziel `build` ausführen, niemals direkt im Shell-Hintergrund.
* `verifyPlugin` wird NICHT ausgeführt.
* Alle neuen und geänderten Dateien einzeln per `git add <Datei>` stagen.

## Abgrenzung

* Fehlende Pflichtkomponenten (kein `OPTIONAL`/`DEFAULT`) werden NICHT als Fehler geprüft (Exhaustiveness).
* `SEQUENCE OF`/`SET OF`-Werte werden NICHT umgesetzt.
* Einzeleintrag ohne Komma, dessen Wert selbst nur Zahl/Bezeichner ist, bleibt zugunsten von `OBJECT IDENTIFIER` aufgelöst.
* Eigenständige `TypeAssignment` bleibt unverändert nicht umgesetzt.
* Jeder Punkt dieser Abgrenzung wird als Vermerk in `CHANGELOG.md` und `docs/docs/builtin-types.md` festgehalten,
  nicht nur im Plan (Teil von Aufgabe 8).
