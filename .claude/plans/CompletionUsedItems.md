# CompletionUsedItems

## Hilfsobjekt in `AsnCompletionContributor`

* Neues `object UsedItems` mit KDoc, verschachtelt in `AsnCompletionContributor`
* `mark(builder)`: setzt rote Schrift (`withItemTextForeground(JBColor.RED)`) und Priorität -10 (benutzte Einträge hinter den freien)
* `namesIn(tokens, opener)`: Namen am Anfang eines Eintrags (hinter `{` oder `,`) auf Klammertiefe 0
* Import `com.intellij.ui.JBColor`; KDoc der Klasse um den Hinweis auf benutzte Einträge ergänzen

## Objekte und Klassen

* `ObjectProvider.addRawFields`: kein `continue` mehr für benutzte Felder, benutzte Felder mit `UsedItems.mark`
* `ObjectProvider.addSyntaxWords`: Wörter benutzter Felder bleiben, nur Duplikate gleichen Textes entfallen, benutzte rot
* Die Auswahl der Notation (Raw oder WITH SYNTAX nach der ersten Einstellung) bleibt unverändert
* `ClassProvider.addSyntaxFields`: benutzte Felder der `WITH SYNTAX`-Liste bleiben, rot markiert
* KDoc der betroffenen Methoden anpassen ("not used yet" entfällt)

## Werte-Listen

* `ValueProvider.addCompletions`: benutzte Namen über `UsedItems.namesIn` ermitteln, am `{` und am `,` der Liste
* `ValueProvider.entriesOf` erhält die benutzten Namen und gibt `List<LookupElement>` zurück
* `SEQUENCE`/`SET`: bereits geschriebene Komponentennamen rot
* `BIT STRING`: bereits geschriebene benannte Bits rot

## Bewusst unverändert

* `SEQUENCE OF` und `SET OF`: Elemente dürfen sich wiederholen, keine Rotfärbung, Angebot wie bisher
* `ENUMERATED`: ein Wert ist genau ein Item, nichts kann "benutzt" sein, Angebot wie bisher
* `CHOICE`: ein Wert ist genau eine Alternative, Angebot wie bisher
* Objektfeld vom Typ `ENUMERATED`: Items als Wert eines Feldes, Angebot wie bisher
* Schlüsselwörter von Constraints (`SIZE`, `FROM`, `PATTERN`, `INCLUDES` ...): Wiederholung ist gültig, Angebot wie bisher
* Werte in Wertemengen von Constraints (`ENUMERATED (off | on)`): Angebot wie bisher, keine Rotfärbung
* Presence-Constraints `PRESENT`, `ABSENT`, `OPTIONAL` hinter einem Komponentennamen: Angebot wie bisher
* Deklaration `ENUMERATED { ... }` und `BIT STRING { ... }`: keine Completion vorhanden, nichts zu ändern

## WITH COMPONENTS

* `ConstraintProvider.addCompletions`: bereits geschriebene Komponentennamen innerhalb `WITH COMPONENTS { ... }` ermitteln
* Neue Hilfsfunktion `usedComponents(tokens)` prüft `{` und `COMPONENTS` vor dem Opener
* Benutzte Namen rot, `PRESENT`, `ABSENT`, `OPTIONAL` unverändert

## Tests

* `AsnObjectCompletionTest.testNotationStaysFixed`: benutzte Felder bleiben enthalten, Element ist rot
* `AsnObjectCompletionTest.testFieldsBehindAmpersand`: `code` bleibt enthalten und ist rot
* `AsnClassCompletionTest.testUsedFieldsAreNotOfferedAgain` umbenennen: `code` bleibt, rot; `Arg` nicht rot; Fremdfeld fehlt
* Neue Testklasse `AsnUsedItemsCompletionTest` mit Prüfung über `LookupElementPresentation.renderElement`
* Fälle: Objekt roh, Objekt WITH SYNTAX, `WITH SYNTAX`-Liste, `SEQUENCE`-Wert, `SET`-Wert, `BIT STRING`-Wert
* Fälle: `WITH COMPONENTS`, verschachtelte Klammer (Name im Unterwert zählt nicht), Präfix getippt, Sortierung (frei vor benutzt)
* Negativfälle: `SEQUENCE OF`, `SET OF`, `ENUMERATED` und `CHOICE` bieten Einträge ohne Rotfärbung an
* Bestehende Tests `AsnClassCompletionTest.testSyntaxFieldsAtEveryTypingStep` und Collection-/Value-Tests laufen unverändert

## Dokumentation

* `docs/docs/object-assignment.md`: Abschnitt Completion, benutzte Felder bleiben in Rot sichtbar
* `docs/docs/class-assignment.md`: Abschnitt Completion, `WITH SYNTAX`-Felder bleiben, benutzte in Rot
* `docs/docs/builtin-types.md` und `docs/docs/constraints.md`: benannte Bits, Komponenten, `WITH COMPONENTS` benutzt in Rot
* `CHANGELOG.md`: Eintrag unter `[Unreleased]`, Abschnitt Changed
* `README.md` und `plugin.xml`: Completion-Eintrag prüfen, bei Bedarf anpassen

## Abschluss

* Test `AsnCodeStyleSettingsTest.testObjectSettings` ist korrigiert (Default von `WITH_SYNTAX`), im nächsten Build prüfen
* Plan nach `.claude/plans/CompletionUsedItems.md` kopieren und mit `git add` aufnehmen
* Alle geänderten Dateien einzeln mit `git add <Pfad>` stagen, danach `git status`
* Genau ein Build-Agent mit `build`, kein `verifyPlugin`, Ergebnis abwarten
* Hinweis an den Nutzer: Rotfärbung und Sortierung nur in der Sandbox-IDE visuell prüfbar
