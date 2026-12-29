# Tags in Dokumentationskommentaren

## 1. Tags erkennen

- Enum `AsnDocTag` in `types`: `field`, `ref`, `category`, `note`, `revision`, `class`, `param`, `see`, `brief`, `details`
- `@unit` gilt als unbekannt
- `AsnDocCommentSupport` in `parser.psi`: liefert Tags und Werte samt Textbereichen aus `/** */`
- Block-Tags nur am Zeilenanfang, optional hinter `*`
- `@ref` zusätzlich mitten im Text
- Sonstiges `@` im Fließtext ignorieren, etwa `{@opcode}` oder E-Mail-Adressen
- Doppelpunkt hinter Tag und Wert ist optional

## 2. Highlighting und Warnung

- Neue Farbschlüssel mit Fallback `DOC_COMMENT_TAG` und `DOC_COMMENT_TAG_VALUE`
- Zwei Einträge samt Vorschau auf der Farbseite ergänzen
- `AsnDocCommentAnnotator`: Tags und die Werte hinter `@ref` und `@field` einfärben
- Unbekannter Block-Tag: Weak Warning mit Hinweis auf rein native Darstellung ohne konkrete Ordnung
- Nicht auflösbares `@ref` oder `@field`: Fehler wie bei anderen ungelösten Referenzen
- Meldungen in `AsnBundle`

## 3. Referenzen

- Eigenes PSI für Blockkommentare über `lang.ast.factory`, Token-Typ bleibt `BLOCK_COMMENT`
- `@ref`: Typen, Werte, Klassen, Objekte und Objektmengen des eigenen Moduls
- Dokumentiert wird die nächste Zuweisung oder Komponente direkt hinter dem Kommentar
- `@field`: Komponenten, Enumerationswerte, benannte Bits und Klassenfelder des dokumentierten Typs
- Typketten über `AsnTypeResolver` folgen
- Navigation und Umbenennen über `ElementManipulator`
- Kommentar-Referenzen zählen nicht als Verwendung, Unused-Warnungen bleiben

## 4. Auto Completion

- Neuer `AsnDocCommentCompletionContributor` in `feature.completion`
- Hinter `@` alle bekannten Tags anbieten
- Hinter `@ref` die Definitionen des Moduls anbieten
- Hinter `@field` die noch nicht beschriebenen Namen anbieten
- Automatisches Popup bei `@` und beim Leerzeichen hinter `@ref` und `@field`
- `CompletionConfidence`, damit das Popup in Dokumentationskommentaren nicht unterdrückt wird

## 5. Tests und Beispiele

- Developer-Tests für Tag-Erkennung, Annotator, Referenzen, Rename, Completion und Popup
- Unvollständige Kommentare zeichenweise tippen und prüfen
- `AsnCompleteSyntax.asn`: alle bekannten Tags mit gültigen `@ref` und `@field`
- `AsnSemanticErrors.asn`: unbekannter Tag, `@unit`, ungelöstes `@ref` und `@field`
- Vorschau der Farbeinstellungen um `@ref` und `@category` erweitern

## 6. Dokumentation

- Neue MkDocs-Seite zu Dokumentationskommentaren, Verweis aus `highlighting.md`
- README: Feature-Liste und Implementierungsstatus
- `plugin.xml` und CHANGELOG ergänzen

## 7. Abschluss

- Plan nach `.claude/plans/DocCommentTags.md` kopieren und stagen
- Geänderte Dateien einzeln per `git add` stagen
- Keine lokalen Builds, Prüfung nur über die GitHub-Pipeline
- Commit und Push in PR #37 erst nach deiner Zustimmung

## Nicht Teil des Plans

- Darstellung der Tags in der Quick Documentation
- `@ref` auf Definitionen anderer Module oder Dateien
