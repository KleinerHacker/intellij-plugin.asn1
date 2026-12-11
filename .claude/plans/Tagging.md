# Tagging nach X.680 Klausel 30

* Zielablage: `.claude/plans/Tagging.md`, per `git add` zusammen mit der Umsetzung.

## Aufgabe 1: Lexer (`AsnLexer.flex`)

* Tokens `LBRACKET` (`[`) und `RBRACKET` (`]`) vor `OTHER_SYMBOL` einfügen.
* `OTHER_SYMBOL` ohne `[` und `]`, Kommentar zu `OTHER_SYMBOL` anpassen.
* Schlüsselwörter `UNIVERSAL_KEYWORD`, `APPLICATION_KEYWORD`, `PRIVATE_KEYWORD` ergänzen.

## Aufgabe 2: Grammatik (`AsnGrammar.bnf`)

* Neue Tokens in `tokens`, `bodyToken`, `valuePlaceholderToken` und passende Recover-Regeln aufnehmen.
* `typeNotation ::= tag* typeBody constraint*`.
* `tag ::= LBRACKET tagClass? tagNumber RBRACKET tagMode?`, `pin=1`, eigene `recoverWhile`-Regel.
* `tagClass ::= UNIVERSAL_KEYWORD | APPLICATION_KEYWORD | PRIVATE_KEYWORD`.
* `tagNumber ::= MINUS? NUMBER | definedValue`; `MINUS` nur tolerant, Meldung durch Annotator.
* `tagMode ::= IMPLICIT | EXPLICIT`.
* `name(...)` für verständliche Fehlermeldungen („tag number“, „tag class or number“) setzen.
* Prüfen, dass `isBehindValueAssignmentType` und die Typ-Prädikate hinter Tags weiter greifen.

## Aufgabe 3: Typ-Leser anpassen

* `AsnExpectedTypeScanner`: Tag-Folgen `[ … ] IMPLICIT|EXPLICIT?` beim Rückwärts- und Vorwärtsscannen überspringen.
* `AsnParserUtil`: Lookaheads (`isValueListStart`, `isNamedValueListStart`) mit getaggten Typen absichern.
* `AsnBuiltinType.typeTokensOf`: bestätigen, dass das zusammengesetzte `tag`-Element ausgeschlossen bleibt.
* Regressionstests für Werte, Constraints und Referenzen hinter getaggten Typen.

## Aufgabe 4: Tag-Modell (`types`, `parser/psi`)

* `types/AsnTagClass` (Enum `UNIVERSAL`, `APPLICATION`, `CONTEXT_SPECIFIC`, `PRIVATE`) und `types/AsnTagValue` (Klasse, Nummer).
* `types/AsnTagDefault` (Enum `EXPLICIT`, `IMPLICIT`, `AUTOMATIC`), fehlender Default gilt als `EXPLICIT` (12.2).
* `AsnBuiltinType`: Universal-Tag-Nummer je Typ nach X.680 8.4, `CHOICE` ohne eigenen Tag.
* `parser/psi/AsnTagSupport`: Klasse, Nummer (inkl. `DefinedValue` über `AsnValueEvaluator`), Modus eines `AsnTag`.
* `AsnTagSupport`: Tag-Default des umschließenden Moduls ermitteln.
* `AsnTagSupport`: effektiver Modus nach 30.6 inkl. Sonderfall ungetaggtes `CHOICE` (30.6 c).
* `AsnTagSupport`: Tag-Menge eines Typs; ungetaggtes `CHOICE` liefert Tags aller Alternativen, unbekannte Typen „unbestimmt“.
* `AsnTagSupport`: automatisches Tagging einer Komponentenliste erkennen (24.2, 28.2).
* Bei mehreren Tags zählt das äußerste Tag als Tag des Typs, z. B. für Eindeutigkeitsprüfungen.
* 30.6 c und 30.8 beziehen sich auf den Typ hinter dem jeweiligen Tag, ggf. selbst getaggt.

## Aufgabe 5: Prüfungen (`parser/AsnTagAnnotator.kt`, neu)

* Fehler 30.8: `IMPLICIT` vor ungetaggtem `CHOICE`, Quickfix „`IMPLICIT` entfernen“.
* Warnung 30.4: Klasse `UNIVERSAL`.
* Fehler 30.2: negative Nummer bzw. `DefinedValue`, der kein nicht-negativer `INTEGER` ist.
* Fehler 26.3/28.3: doppelte Tags in `SET`-Komponenten bzw. `CHOICE`-Alternativen.
* Fehler 24.5.1: doppelte Tags in `OPTIONAL`/`DEFAULT`-Folgen einer `SEQUENCE` inkl. folgender Komponente.
* Eindeutigkeit nur prüfen, wenn kein automatisches Tagging greift; unbestimmte Tags überspringen.
* Meldung am Tag bzw. am Komponentennamen des zweiten Vorkommens, Texte über `AsnBundle`.
* Registrierung in `asn-1-language.xml`.

## Aufgabe 6: Redundanter Tag-Modus (`feature.inspection`)

* `AsnRedundantTagModeInspection`: `EXPLICIT` redundant bei Default `EXPLICIT`/leer oder vor ungetaggtem `CHOICE`.
* `IMPLICIT` redundant bei Default `IMPLICIT`/`AUTOMATIC`, außer vor ungetaggtem `CHOICE`.
* Hervorhebung `LIKE_UNUSED_SYMBOL`, Registrierung als `localInspection`, Beschreibung `AsnRedundantTagMode.html`.
* `AsnRemoveTagModeFix`: entfernt `IMPLICIT`/`EXPLICIT` samt Leerraum; auch von Aufgabe 5 genutzt.
* Modulkopf: `EXPLICIT TAGS` als redundant ausgrauen, da ein fehlender Tag-Default als `EXPLICIT TAGS` gilt (12.2).
* `AsnRemoveTagDefaultFix`: entfernt den Tag-Default samt Leerraum, Formatierung des Modulkopfs bleibt gültig.

## Aufgabe 7: Intentions (`feature.inspection`)

* `AsnToggleTagModeIntention`: vorhandenen Modus umschalten, fehlenden Modus als Gegenteil des effektiven Modus einfügen.
* Kein Angebot von `IMPLICIT` vor ungetaggtem `CHOICE`.
* Abstrakte `AsnSetTagClassIntention` mit je einer Unterklasse pro Klasse, nur bei abweichender Klasse angeboten.
* Abstrakte `AsnSetTagDefaultIntention` am Modulkopf: `EXPLICIT`/`IMPLICIT`/`AUTOMATIC TAGS` setzen oder Default entfernen.
* Umstellen des Modul-Defaults ändert nur den Default, keine Anpassung bestehender Tags.
* `AsnNumberComponentTagsIntention`: alle Komponenten einer `SEQUENCE`/`SET`/`CHOICE` mit `[0]`, `[1]`, … taggen.
* Bestehende Tags der Komponenten werden dabei ersetzt.
* `AsnRemoveComponentTagsIntention`: alle Tags der direkten Komponenten entfernen.
* Registrierung in `asn-1-language.xml`, `intentionDescriptions` mit Beschreibung und Vorher/Nachher-Beispiel, Texte in `AsnBundle`.

## Aufgabe 8: Editor-Unterstützung

* `AsnSyntaxHighlighter`: Klassen als `KEYWORD`, `[`/`]` als Klammer-Schlüssel.
* `AsnColorSettingsPage`: Demo-Text um getaggten Typ erweitern.
* `AsnBraceMatcher`: `BracePair(LBRACKET, RBRACKET, false)`.
* `AsnCompletionContributor`: Klassen hinter `[`, `IMPLICIT`/`EXPLICIT` hinter `]`.
* `AsnFormattingBlock`: kein Leerzeichen innen an `[`/`]`, je ein Leerzeichen zwischen Klasse, Nummer, Tag, Modus und Typ.
* `AsnFormattingBlock`: Tag samt Modus immer in einer Zeile, Blockkommentare darin anfügen, nur Zeilenkommentar bricht um.

## Aufgabe 9: Tests

* `AsnLexerTest`, `AsnSyntaxHighlighterTest`: neue Tokens und Farben.
* Neuer `AsnTaggedTypeTest`: alle Formen, mehrfache Tags, Tags in Komponenten, `SEQUENCE OF`, Wertzuweisungen.
* Robustheit: jedes Präfix eines getaggten Beispiels, `[` allein, `[` ohne `]`, Text endet im Kommentar.
* `AsnCompleteSyntax.asn` um getaggte Typen erweitern, fehlerfrei.
* `x [10] EXPLICIT [11] EXPLICIT INTEGER ::= 1` als Komplettsyntax-, Parser-, Annotator- und Inspection-Fall unter allen Tag-Defaults.
* `[0] IMPLICIT [1] CHOICE {…}` ohne Fehler, `[0] IMPLICIT CHOICE {…}` mit Fehler nach 30.8.
* `AsnTagAnnotatorTest`, Inspection-, Quickfix- und Intention-Tests je Klasse in den gespiegelten Paketen.
* Tests für `AsnTagSupport` (effektiver Modus, Tag-Mengen, Universal-Tags) und den Scanner hinter Tags.
* Completion-, Brace-Matcher- und Formatter-Tests ergänzen.

## Aufgabe 10: Dokumentation

* KDoc für alle öffentlichen Member und Testmethoden.
* Neue MkDocs-Seite `docs/docs/tagging.md`, Navigation in `mkdocs.yml`, Querverweis aus `module-definition.md`.
* README: Feature-Liste und Implementation Status (Skill `readme`).
* `CHANGELOG.md` unter `[UNRELEASED]`, Feature-Liste in `plugin/src/main/resources/META-INF/plugin.xml`.

## Aufgabe 11: Abschluss

* Build `build` über einen Agenten ausführen, `verifyPlugin` nicht ausführen.
* `git status` prüfen, alle neuen und geänderten Dateien einzeln per `git add` stagen.
