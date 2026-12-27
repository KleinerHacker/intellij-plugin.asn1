# Schnellformatierungsleiste für Dokumentationskommentare

## 1. Markdown erkennen und hervorheben

- Neues `AsnDocMarkdownSupport` in `parser.psi`: findet Formate zeilenweise, ohne Präfix `*`
- Formate: `**fett**`, `*kursiv*`, `_kursiv_`, `` `Code` ``, `~~durchgestrichen~~`, `[Text](Adresse)`
- Innerhalb von `` `Code` `` keine weiteren Formate
- Neue Farbschlüssel `DOC_COMMENT_BOLD`, `_ITALIC`, `_STRIKETHROUGH`, `_CODE`, `_LINK` in `AsnSyntaxHighlighter`
- Schriftstile in `colorSchemes/ASN1.xml` und `ASN1Darcula.xml`
- `AsnDocCommentAnnotator` färbt die Formate, Zeichen bleiben sichtbar
- Einträge samt Vorschau in `AsnColorSettingsPage`

## 2. Text umformen

- Neues `AsnDocMarkdownEditing` in `feature.editor`: liefert neuen Text und neue Markierung
- Mit Markierung: Zeichen umschließen den Text, erneutes Anwenden entfernt sie
- Ohne Markierung: Zeichenpaar einfügen, Cursor steht in der Mitte
- Ohne Markierung zwischen leerem Zeichenpaar: erneutes Anwenden entfernt das Paar
- Mehrzeilige Markierung: jede Zeile einzeln umschließen
- Präfix `*`, Kommentargrenzen sowie Tag samt Name bleiben außerhalb
- Aufzählung `- ` und Nummerierung `1. ` je Zeile umschalten, ohne Markierung Cursorzeile
- Zeilen mit Tag bekommen kein Listenzeichen
- Link mit Markierung: `[Text](url)`, `url` markiert; nur einzeilig
- Link ohne Markierung: `[](url)`, Cursor zwischen den eckigen Klammern

## 3. Aktionen

- Sieben Aktionen in `feature.editor`, registriert in `asn-1-language.xml`
- Verfügbar bei Cursor oder Markierung innerhalb eines einzigen `/** */`-Kommentars
- Nicht verfügbar in schreibgeschützten Dateien
- Jede Aktion ist ein einzelner Rückgängig-Schritt

## 4. Leiste

- Eigene Leiste: `ActionToolbar` in einem `LightweightHint`, ohne Fokus
- Sichtbar, solange der Cursor in einem `/** */`-Kommentar steht
- Steht über der Cursorzeile und wandert mit
- Mit Markierung: über der ersten markierten Zeile
- Ohne Platz darüber: unter der Zeile
- Ausgeblendet bei offener Completion-Liste oder herausgescrollter Zeile
- Escape blendet aus, bis der Cursor den Kommentar verlässt
- Anbindung je Editor über `editorFactoryListener`
- Nur öffentliche Schnittstellen, keine internen oder veralteten

## 5. Icons und Texte

- Sieben Icons, hell und dunkel, in `resources`, Zugriff über `AsnIcons`
- Namen und Beschreibungen der Aktionen in `AsnBundle`

## 6. Tests und Beispiele

- Developer-Tests für Erkennung, Umformen, Hervorhebung und Verfügbarkeit der Aktionen
- Aktionen im Testeditor mit und ohne Markierung ausführen
- Sichtbarkeit und Zielzeile der Leiste als eigene Logik testen
- Unvollständige Zeichenpaare und leere Kommentare ohne Fehler
- `AsnCompleteSyntax.asn`: Kommentar mit allen Formaten
- Prüfung nur über die GitHub-Pipeline

## 7. Dokumentation und Abschluss

- `documentation-comments.md` und `highlighting.md` ergänzen
- README, `plugin.xml`, CHANGELOG ergänzen
- Plan nach `.claude/plans/DocCommentFormatting.md` kopieren und stagen
- Commit und Push in PR #37, danach PR-Beschreibung ergänzen

## Nicht Teil des Plans

- Unterstreichen
- Darstellung des Markdown in der Quick Documentation
- Tastenkürzel
