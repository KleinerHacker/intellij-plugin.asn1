# SEQUENCE, SET, CHOICE als strukturierte Typen (inline)

## Aufgabe 1: Grammatik (`AsnGrammar.bnf`)

* Regel `typeNotation` um Alternative mit Prädikat `isStructuredKeyword` für `structuredTypeNotation` erweitern.
* Neue Regel `structuredTypeNotation ::= typeNotationPhrase componentTypeList?` ergänzen (X.680 Klausel 25, 26, 29).
* Neue Regel `componentTypeList ::= LBRACE (componentType (COMMA componentType)*)? RBRACE` mit `pin=1 recoverWhile=namedBitListRecover extraRoot=true`.
* Neue Regel `componentType ::= IDENTIFIER typeNotation componentOptionality?` mit `pin=1` und Mixin-Verweis.
* Neue Regel `componentOptionality ::= OPTIONAL_KEYWORD | DEFAULT_KEYWORD valueNotation` ergänzen.
* Token-Liste im Header um `OPTIONAL_KEYWORD` und `DEFAULT_KEYWORD` erweitern.
* Rekursion über bestehende Regel `typeNotation` nutzen, keine neue Parallelstruktur aufbauen.
* `SEQUENCE OF`/`SET OF` und eigenständige `TypeAssignment` bleiben unverändert außen vor.

## Aufgabe 2: Lexer (`AsnLexer.flex`)

* Token-Regel `"OPTIONAL" { return OPTIONAL_KEYWORD; }` vor der generischen `UPPER_REFERENCE`-Regel einfügen.
* Token-Regel `"DEFAULT" { return DEFAULT_KEYWORD; }` ebenfalls vor `UPPER_REFERENCE` einfügen.
* `SEQUENCE`, `SET`, `CHOICE` bleiben bewusst generische `UPPER_REFERENCE`, wie bereits bei `ENUMERATED`.

## Aufgabe 3: Parser-Util (`AsnParserUtil.kt`)

* Neue Methode `isStructuredKeyword(builder, level)` nach Muster `isEnumeratedKeyword` ergänzen.
* Methode prüft `builder.tokenText` gegen die Menge `{SEQUENCE, SET, CHOICE}`.

## Aufgabe 4: PSI (Mixin, Support)

* Neue Mixin-Klasse `AsnComponentTypeMixin.kt` nach Muster `AsnNamedBitMixin`/`AsnEnumerationItemMixin` anlegen.
* Neues Support-Objekt `AsnComponentTypeSupport.kt` nach Muster `AsnNamedBitSupport`/`AsnEnumerationSupport` anlegen.
* Hilfsfunktionen ergänzen: `isOwnerChoice`, `componentTypesOf`, `nameOf`.
* Bestehende Funktionen `AsnBuiltinType.phraseOf`/`ofPhrase` zur Typbestimmung wiederverwenden.

## Aufgabe 5: Annotator (`AsnAnnotator.kt`) und Bundle

* Dispatch-Zweig `AsnTypes.TYPE_NOTATION` um Aufruf `checkChoiceHasComponents` erweitern.
* Neuer Dispatch-Zweig `AsnTypes.COMPONENT_TYPE_LIST` für die Duplikat-Prüfung.
* Neuer Dispatch-Zweig `AsnTypes.COMPONENT_OPTIONALITY` für die CHOICE-Prüfung.
* `checkChoiceHasComponents`: Fehler, wenn `CHOICE` keine Komponente besitzt (Analogie zu `ENUMERATED`).
* `checkComponentTypeListDuplicates`: Fehler bei doppeltem Komponentennamen, Analogie zu Named-Bit/Enum-Item.
* `checkOptionalityNotAllowedInChoice`: Fehler bei `OPTIONAL`/`DEFAULT` innerhalb einer `CHOICE`-Komponente.
* Neue Schlüssel unter Namensraum `annotator.component-type.*` in `PluginBundle.properties` ergänzen.
* Hinweis: `checkComponentTypeListOwner` (Komponentenliste an Nicht-Strukturtyp) wurde VERWORFEN, da die
  Grammatik dies nie erzeugen kann (siehe Abweichungen unten).

## Aufgabe 6: Tests

* Neue Parser-Tests `AsnComponentTypeListTest.kt` nach Muster `AsnEnumerationItemListTest`/`AsnNamedBitListTest`.
* Abdeckung: vollständiges Beispiel, jedes Präfix, leere Datei, nur `{`, Kommentarende, verschachtelte Typen.
* Erweiterung `AsnAnnotatorTest.kt`: `OPTIONAL`/`DEFAULT` in `CHOICE` erzeugt Fehler.
* Erweiterung: `OPTIONAL`/`DEFAULT` in `SEQUENCE`/`SET` erzeugt keinen Fehler.
* Erweiterung: leere `CHOICE` erzeugt Fehler, leere `SEQUENCE`/`SET` erzeugt keinen Fehler.
* Erweiterung: doppelter Komponentenname erzeugt Fehler.
* Erweiterung: verschachtelte `SEQUENCE`/`SET`/`CHOICE` ohne Falschmeldung.
* Jede Testmethode erhält KDoc mit Anwendungsfall nach Vorgabe.

## Aufgabe 7: Dokumentation

* Skill `readme` laden, Implementation-Status-Tabelle für SEQUENCE/SET/CHOICE-Typdefinition aktualisieren.
* `plugin.xml`-Feature-Liste um die neue Typdefinition ergänzen.
* Skill `mkdocs` laden, `docs/docs/builtin-types.md` an neue Struktur anpassen.
* `CHANGELOG.md` unter `[UNRELEASED]` mit der Änderung ergänzen, Eintrag in Englisch.

## Aufgabe 8: Build und Verifikation

* Build über Agent mit Gradle-Ziel `build` ausführen, niemals direkt im Shell-Hintergrund.
* `verifyPlugin` wird NICHT ausgeführt.
* Alle neuen und geänderten Dateien einzeln per `git add <Datei>` stagen.

## Abgrenzung

* `SEQUENCE OF`/`SET OF` werden in diesem Schritt NICHT umgesetzt.
* Eigenständige `TypeAssignment` wird NICHT umgesetzt, nur Inline-Verwendung über `ValueAssignment`.
* Value-Notation für `CHOICE`/`SET`/`SEQUENCE` bleibt toleranter Platzhalter, unverändert.
* Erweiterungsmarker (`...`) und `COMPONENTS OF` werden NICHT umgesetzt.
* Abweichung von der ursprünglichen Freigabe: die Annotator-Prüfung "Komponentenliste an einem
  Nicht-Strukturtyp" (`checkComponentTypeListOwner`) wurde NICHT umgesetzt, da `componentTypeList`
  grammatikalisch ausschließlich unter `SEQUENCE`/`SET`/`CHOICE` entstehen kann (gesteuert durch
  `isStructuredKeyword`); an einem generischen Typ wie `INTEGER` würde `{ ... }` stattdessen als
  `namedBitList` interpretiert und bei Nichtpassen einen Parser-Fehler erzeugen, nicht den vorgesehenen
  Annotator-Fehler. Der zugehörige Test wurde ebenfalls nicht geschrieben.
