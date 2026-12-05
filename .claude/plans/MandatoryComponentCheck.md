# Prüfung fehlender Pflichtkomponenten bei SEQUENCE/SET-Werten

## Aufgabe 1: PSI-Unterstützung (`AsnComponentTypeSupport.kt`)

* Neue Funktion `isMandatory(componentType)`: true, wenn kein `COMPONENT_OPTIONALITY`-Kind vorhanden ist.
* Neue Funktion `namedValuesOf(namedValueList)`: alle `NAMED_VALUE`-Kinder, ersetzt den bisherigen Inline-Filter.
* Neue Funktion `ownerComponentTypeListOfNamedValueList(namedValueList)`: Komponentenliste über `governingTypeNotation`.
* `ownerComponentTypeListOfNamedValueRef` auf die neue Funktion umstellen, um Code-Duplikation zu vermeiden.
* `checkNamedValueListDuplicates` in `AsnAnnotator.kt` auf `namedValuesOf` umstellen.

## Aufgabe 2: Platzhalterwerte (`AsnDefaultValueSupport.kt`, neu)

* Neues Objekt `AsnDefaultValueSupport` im Paket `language.parser.psi`.
* Funktion `placeholderValueTextFor(typeNotation): String?`, Rückgabe je `AsnValueCategory`.
* Zuordnung: NUMBER→`0`, STRING→`""`, BOOLEAN→`FALSE`, NULL→`NULL`, BINARY→`''H`, BIT_STRING→`{ }`, OBJECT_IDENTIFIER→`{ 0 }`.
* Sonderfall ENUMERATED: Name des ersten deklarierten Items, sonst `null` (keine Items vorhanden).
* Sonderfall SEQUENCE/SET: rekursiver Aufbau `{ name wert, ... }`, nur Pflichtkomponenten, leer wenn keine.
* Sonderfall CHOICE: erste Alternative als `name: wert`, sonst `null` (keine Alternative vorhanden).
* Nicht-Builtin-Typ oder Builtin ohne Kategorie (z. B. `SEQUENCE OF`): Platzhalter `{ }`.
* Ein `null`-Ergebnis wird vom Aufrufer übersprungen statt als Text eingefügt.

## Aufgabe 3: Annotator-Prüfung (`AsnAnnotator.kt`)

* Neue Methode `checkMissingMandatoryComponents(namedValueList, holder)`.
* Abbruch ohne ermittelbare Komponentenliste oder wenn deren Eigentümer-Typ nicht SEQUENCE/SET ist.
* Fehlende Namen = Pflichtkomponenten der Typdeklaration minus vorhandene Namen in `namedValueList`.
* Bei Treffern: eine Annotation auf dem gesamten `namedValueList`, Namen in der Meldung aufgelistet.
* Aufruf im `NAMED_VALUE_LIST`-Dispatch-Zweig zusätzlich zu `checkNamedValueListDuplicates`.
* QuickFix per `.withFix(...)` an die Annotation anhängen.

## Aufgabe 4: QuickFix (`AsnAddMissingMandatoryComponentsFix.kt`, neu)

* Neues Paket `language.feature.quickfix`, Klasse implementiert `IntentionAction`.
* Konstruktor nimmt `namedValueList` und die Liste der fehlenden `componentType`-Elemente entgegen.
* `invoke`: Einfügetext aus Name + `placeholderValueTextFor`, `null`-Ergebnisse werden übersprungen.
* Einfügen per `Document.insertString` vor der schließenden `RBRACE`.
* Führendes Komma nur, wenn bereits Werte in der Liste vorhanden sind.
* `startInWriteAction()` liefert `true`, Text/Family-Name über `PluginBundle`.

## Aufgabe 5: Bundle (`PluginBundle.properties`)

* Neuer Schlüssel `annotator.named-value-list.missing-mandatory` mit `{0}`-Platzhalter für die Namen.
* Neuer Schlüssel `quickfix.named-value-list.add-missing-mandatory` für den QuickFix-Text.

## Aufgabe 6: Tests

* `AsnAnnotatorTest.kt`: fehlende Pflichtkomponente wird gemeldet, vorhandene/OPTIONAL/DEFAULT nicht.
* Verschachtelter Fall: fehlende Pflichtkomponente in innerer SEQUENCE/SET wird separat gemeldet.
* Neue Testklasse für den QuickFix, Muster `getAllQuickFixes`/`launchAction`, Ergebnistext nach Anwendung geprüft.
* Fälle: einfacher Typ, verschachtelte SEQUENCE/SET (rekursiv vollständig ausgefüllt), CHOICE-Komponente.
* Fall ENUMERATED ohne Items: Komponente wird beim Einfügen übersprungen.
* Jede Testmethode mit KDoc im Format "Use case:"/"Expected:".

## Aufgabe 7: Dokumentation

* Skill `readme` laden, Implementation-Status aktualisieren.
* `plugin.xml`-Feature-Liste um Pflichtfeld-Prüfung und QuickFix ergänzen.
* Skill `mkdocs` laden, `docs/docs/builtin-types.md` entsprechend aktualisieren.
* `CHANGELOG.md` unter `[Unreleased]` → `### Added` ergänzen (Eintrag auf Englisch).

## Aufgabe 8: Build und Verifikation

* Plan-Datei zusätzlich nach `.claude/plans/` im Projekt kopieren und per `git add` staging.
* Build über Agent mit Gradle-Ziel `build` ausführen, nicht im Shell-Hintergrund.
* `verifyPlugin` wird NICHT ausgeführt.
* Alle neuen/geänderten Dateien einzeln per `git add <Datei>` stagen.

## Abgrenzung

* `CHOICE`-Werte werden nicht geprüft, dort gibt es grammatikalisch keine fehlenden Pflichtkomponenten.
* Platzhalterwerte sind syntaktisch gültig, aber nicht garantiert fachlich sinnvoll (z. B. `0` für INTEGER).
* Nicht-Builtin-Typreferenzen erhalten den generischen Platzhalter `{ }`, da keine Typdefinition aufgelöst wird.
