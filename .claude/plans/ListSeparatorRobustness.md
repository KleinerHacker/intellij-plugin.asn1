# Komma-Robustheit in SEQUENCE/SET/CHOICE-Listen

## Aufgabe 1: Externe Parser-Regeln (`AsnParserUtil.kt`)

* Neue externe Regel `listSeparator`: fehlt `,` und folgt ein `IDENTIFIER`: lokaler Fehler ohne
  Tokenverbrauch, Rückgabe `true` (bisheriges Verhalten sonst unverändert, Rückgabe `false`).
* Steht ein `,` an: dieses eine Komma gilt als das echte Trennzeichen, konsumieren, kein Fehler.
* Direkt danach in einer Schleife jedes weitere unmittelbar folgende `,` konsumieren und als
  "überzähliges Trennzeichen" melden, bis kein `,` mehr folgt.
* Neue externe Regel `noTrailingComma`: in einer Schleife jedes an dieser Stelle stehende `,`
  konsumieren und als "Trennzeichen vor `}` nicht erlaubt" melden, Rückgabe immer `true`.
* Beide Regeln melden Fehler über `PluginBundle`, kein hartkodierter Text.
* Damit werden auch mehrere `,` in Folge (zwischen zwei Einträgen und vor der schließenden Klammer)
  einzeln gemeldet, nicht nur ein einzelnes überzähliges Komma.

## Aufgabe 2: Grammatik (`AsnGrammar.bnf`)

* In `componentTypeList`, `namedValueList`, `namedBitList`, `enumerationItemList`, `namedBitValueList`.
* Das `COMMA` der jeweiligen Wiederholung durch `<<listSeparator>>` ersetzen.
* Vor dem abschließenden `RBRACE` jeder der fünf Regeln `<<noTrailingComma>>` einfügen.
* Bestehende Kommentare zu `pin`/`recoverWhile` um die neue Toleranz ergänzen.

## Aufgabe 3: Bundle (`PluginBundle.properties`)

* Neuer Schlüssel `parser.list.separator-missing` für das fehlende Komma.
* Neuer Schlüssel `parser.list.trailing-separator` für das überzählige Komma.

## Aufgabe 4: Tests

* `AsnComponentTypeListTest.kt`: Test für fehlendes Komma zwischen zwei Komponenten.
* `AsnComponentTypeListTest.kt`: Test für ein überzähliges Komma vor der schließenden Klammer.
* `AsnComponentTypeListTest.kt`: Test für mehrere `,` in Folge zwischen zwei Komponenten (z. B. `, ,`).
* `AsnComponentTypeListTest.kt`: Test für mehrere `,` in Folge vor der schließenden Klammer.
* Gleiches Testquartett für `AsnNamedValueListTest.kt`, `AsnNamedBitListTest.kt`, `AsnEnumerationItemListTest.kt`.
* Jeder Test prüft: Anzahl der Fehler passend zur Anzahl überzähliger/fehlender Kommas, alle Einträge
  bleiben erhalten, kein Zerfall in Einzel-Token-Junk.
* `AsnParserRobustnessTest.kt`: ein modulweiter Fall mit fehlendem Komma, Rest des Moduls bleibt intakt.
* Bestehende "jeder Prefix parst fehlerfrei"-Tests dürfen sich nicht ändern.

## Aufgabe 5: Dokumentation

* Skill `mkdocs` laden, `docs/docs/builtin-types.md` um die neue Fehlertoleranz ergänzen.
* `CHANGELOG.md` unter `[Unreleased]` → `### Fixed` ergänzen.

## Aufgabe 6: Build und Verifikation

* Ausnahmsweise die gesamte Test-Suite über Gradle-Ziel `build` ausführen (Anweisung des Nutzers
  für diese größere Änderung), nicht nur die neuen/geänderten Tests.
* `verifyPlugin` wird NICHT ausgeführt.
* Plan-Datei zusätzlich nach `.claude/plans/` im Projekt kopieren und per `git add` stagen.
* Alle neuen/geänderten Dateien einzeln per `git add <Datei>` stagen.

## Abgrenzung

* `objectIdentifierValue`/`definitiveIdentifier` sind nicht betroffen, sie kennen kein Komma als Trennzeichen.
* Ein fehlendes Komma wird nur erkannt, wenn der nächste Token ein `IDENTIFIER` ist, dem Starttoken aller
  betroffenen Listeneinträge; andere Abbrüche verhalten sich wie bisher.
* Folgt auf eine Kommafolge weder ein gültiger Listeneintrag noch die schließende Klammer (z. B. Komma(s)
  gefolgt von einem völlig unpassenden Token), greift für den Rest weiterhin die bestehende
  `recoverWhile`-Behandlung statt einer lokalen Meldung.
* Ein führendes Komma direkt nach der öffnenden Klammer (`{ , a INTEGER }`) ist nicht Teil dieser Änderung.
* Bei `namedBitValueList` wird ein komplett fehlendes Komma NICHT erkannt: `namedBitValueListGuard`
  verlangt weiterhin ein Komma direkt nach dem ersten Eintrag, um die Liste von einem `OBJECT IDENTIFIER`-Wert
  mit bloßen Namensformen zu unterscheiden; ohne jegliches Komma bleibt dies wie bisher ambig und wird als
  `OBJECT IDENTIFIER` geparst (per Test erkannt und entsprechend korrigiert).
