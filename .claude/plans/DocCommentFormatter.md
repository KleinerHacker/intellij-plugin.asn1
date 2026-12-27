# Formatierung der Dokumentationskommentare

## 1. Aufbau des formatierten Kommentars

- Oben der Text, dann genau eine Leerzeile, darunter die Tags
- Zwei Spalten: Tag samt Name links, Werte beginnen alle in derselben Spalte
- Wertspalte: längster Tag samt Name plus zwei Leerzeichen
- Reihenfolge der Tags bleibt, Leerzeilen zwischen Tags und Doppelpunkte entfallen
- Folgezeilen eines Tags stehen in der Wertspalte, eigene Einrückung bleibt zusätzlich erhalten
- `@brief` und `@details` gelten als Text und stehen oben
- Jede Zeile beginnt mit ` * ` unter der Einrückung des Kommentars
- Markdown im Text bleibt unverändert, auch verschachtelte Listen und Codeblöcke
- Einzeilige, unfertige oder hinter Code beginnende Kommentare bleiben unverändert
- Lange Zeilen werden nicht umgebrochen

## 2. Anbindung an den Formatter

- Gemeinsame Zerlegung in Zeilen und Tag-Abschnitte aus `AsnDocCommentMarkdown` nach `parser.psi` verschieben
- Neues `AsnDocCommentFormatting` in `feature.structure`: reine Textumformung
- Neuer `AsnDocCommentPostFormatProcessor`, als `postFormatProcessor` in `asn-1-language.xml` registriert
- Wirkt bei *Reformat Code*, auch auf eine Markierung
- Ein Rückgängig-Schritt zusammen mit der übrigen Formatierung
- Nur öffentliche Schnittstellen, keine internen oder veralteten

## 3. Code-Style-Einstellung

- Schalter „Dokumentationskommentare formatieren“, Standard an
- In `AsnCodeStyleSettings` und `AsnLanguageCodeStyleSettingsProvider`, Text in `AsnBundle`
- Vorschau der Einstellungsseite enthält einen Kommentar mit Tags

## 4. Quick Documentation anpassen

- Einrückung bis zur Wertspalte beim Lesen der Folgezeilen entfernen
- Sonst würden eingerückte Absätze und Listen als Code angezeigt

## 5. Tests und Beispiele

- Developer-Tests für jede Regel, auch unbekannte Tags und Kommentare ohne Sterne
- Zweimaliges Formatieren ändert nichts
- Quick Documentation vor und nach dem Formatieren ist gleich
- *Reformat Code* mit Markierung und mit ausgeschaltetem Schalter
- Integrationstest: `AsnCompleteSyntax.asn` formatieren, ohne Parserfehler, Tags unverändert
- Unformatierte Kommentare zum Ausprobieren bleiben in den Beispielen
- Prüfung nur über die GitHub-Pipeline

## 6. Dokumentation und Abschluss

- `documentation-comments.md` mit Vorher-Nachher-Beispiel, `formatting.md` ergänzen
- README, `plugin.xml`, CHANGELOG ergänzen
- Plan nach `.claude/plans/DocCommentFormatter.md` kopieren und stagen
- Commit und Push in PR #37, danach PR-Beschreibung ergänzen

## Nicht Teil des Plans

- Automatisches Formatieren beim Tippen
- Automatisches ` * ` nach *Enter*
- Umbruch am rechten Rand
- Sortieren oder Gruppieren der Tags
