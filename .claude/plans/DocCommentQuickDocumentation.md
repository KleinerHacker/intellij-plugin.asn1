# Quick Documentation (Strg+Q) und Prüfung der Tag-Positionen

## 1. Kommentar zum Element finden

- Neues `AsnDocumentationSupport` in `feature.documentation`: Umkehrung von `documentedElementOf`
- Elemente: Typ, Wert, Klasse, Objekt, Objektmenge, Komponente, Aufzählungswert, Bit, Klassenfeld, Modul
- Mitglied ohne eigenen Kommentar: Text aus `@field`/`@param` der umgebenden Definition
- Wirkt an Deklaration und Verwendungsstellen, auch hinter `@ref` und `@field`

## 2. Dokumentation als Markdown

- Neues `AsnDocCommentMarkdown`: setzt Kommentartext ohne `*`-Präfix zu Markdown zusammen
- Umwandlung für das Fenster durch den Plattform-Konverter `DocMarkdownToHtmlConverter`
- Kein eigener HTML-Erzeuger
- Gesamtes Markdown gilt, auch Überschriften, Tabellen, Zitate und Codeblöcke
- Gilt für Fließtext und für die Texte aller Tags
- Links auf Definitionen als Markdown-Link `[Name](psi_element://Name)`
- Bei Bedarf Plattformmodul `intellij.platform.markdown.utils` in `build.gradle.kts` eintragen

## 3. Aufbau des Fensters

- Kopf: Deklaration in einer Zeile, bei `{` gekürzt, darunter Modulname
- Text: `@brief`, dann Fließtext, dann `@details`
- `@brief` endet an der ersten Leerzeile, der Rest ist Fließtext
- Abschnitte: Fields, Category, Class, Note, Revision, See also
- `@field` und `@param` gemeinsam unter Fields, Namen verlinkt
- `@ref` im Fließtext wird Link; am Zeilenanfang steht es unter See also
- Unbekannte Tags: eigener Abschnitt mit Tag-Namen, etwa `@unit`
- Tags vor unpassendem Element werden nicht angezeigt, Tags im Fließtext bleiben Text
- Unbekannter Name hinter `@field` oder `@ref`: Text ohne Link
- Ohne Kommentar erscheint nur der Kopf

## 4. Documentation Provider

- Neuer `AsnDocCommentDocumentationProvider` in `feature.documentation`, als `lang.documentationProvider` registriert
- `generateDoc` liefert das Fenster, `getQuickNavigateInfo` die Kopfzeile
- `getCustomDocumentationElement` für den Modulnamen
- `getDocumentationElementForLink` für `psi_element://`-Links innerhalb des Moduls
- Rahmen und Abschnitte über `DocumentationMarkup` der Plattform, wie bei KDoc
- Bisheriger `AsnDocumentationProvider` bleibt für Objektidentifier-Bögen und hat Vorrang
- Abschnittsüberschriften in `AsnBundle`
- Nur öffentliche Schnittstellen, keine internen oder veralteten

## 5. Falsch platzierte Tags melden

- Neu: bekannte Tags mitten im Fließtext gelb als Warnung unterstreichen
- Gilt für `@field`, `@param`, `@category`, `@note`, `@revision`, `@class`, `@see`, `@brief`, `@details`
- `@ref` bleibt im Fließtext erlaubt, auch als `{@ref Name}`
- Keine Meldung in `` `Code` ``, in Codeblöcken oder bei E-Mail-Adressen
- Tag-Zeilen in Codeblöcken zählen nicht als Tags
- Bestehende Warnung bei unpassendem Element bleibt, mit Quick Fix zum Entfernen
- Alle Meldungstexte nennen ausdrücklich die falsche Position und die erlaubte Stelle

## 6. Tests und Beispiele

- Developer-Tests für Markdown-Aufbau, jeden Tag und jede Elementart
- Fertiges Fenster: jedes Format kommt dargestellt an
- Verwendungsstellen, Links und `@field`-Rückgriff testen
- Warnung je Tag im Fließtext, keine Meldung bei erlaubten Fällen
- `AsnSemanticErrors.asn` und `AsnAnnotatorCatalogIT` um die neue Meldung ergänzen
- Unvollständige Kommentare, unbekannte Namen und zyklische Typen ohne Fehler
- Integrationstest: Dokumentation aller Deklarationen aus `AsnCompleteSyntax.asn`
- Prüfung nur über die GitHub-Pipeline

## 7. Dokumentation und Abschluss

- `documentation-comments.md`: Abschnitt Quick Documentation und Tag-Positionen, "Not supported yet" bereinigen
- `general.md`, README, `plugin.xml`, CHANGELOG ergänzen
- Plan nach `.claude/plans/DocCommentQuickDocumentation.md` kopieren und stagen
- Commit und Push in PR #37, danach PR-Beschreibung ergänzen

## Nicht Teil des Plans

- Gerenderte Kommentare direkt im Editor
- Editor-Hervorhebung und Leiste für die zusätzlichen Markdown-Elemente
- Quick Fix für Tags im Fließtext
- `@ref` auf andere Module
- Kommentare mit `--` oder `/*`
