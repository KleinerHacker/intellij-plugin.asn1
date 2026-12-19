# Formatter: Strukturen in Spalten ausrichten

## Entscheidungen

* Drei Schalter im Tab "Wrapping and Braces", Gruppe "Align in columns"
* `ALIGN_STRUCTURES`: gilt für `STRUCTURE_TYPE` und `STRUCTURE_VALUE`, Standard `true`
* `ALIGN_CLASSES`: gilt für `CLASS_TYPE` und `WITH_SYNTAX`, Standard `true`
* `ALIGN_WITH_COMPONENTS`: gilt für `WITH_COMPONENTS`, Standard `false`
* Nicht betroffen: `ENUMERATED`, `BIT STRING`, Object Identifier (je Element nur ein Wort)
* Ausgerichtet wird nur, wenn die Liste umgebrochen ist; einzeilige Listen bleiben unverändert
* Spalten: Komponente = Name, Typ, `OPTIONAL` bzw. `DEFAULT x`; Wert = Name, Wert; Klassenfeld = `&Name`, Typ, Modifikatoren
* Spalten `WITH COMPONENTS`: Name, Constraint, `PRESENT`/`ABSENT`/`OPTIONAL`; `...,` ist keine Zeile der Tabelle
* Spalten `WITH SYNTAX`: je Phrase Schlüsselwort, Feldverweis; optionale Gruppe `[ ... ]` zählt als eine Zelle
* Spalte 0 (Name) wird nicht ausgerichtet, sie beginnt die Zeile; ab Spalte 1 wird mit Leerzeichen aufgefüllt
* Zeilenkommentare am Zeilenende werden nicht ausgerichtet (bleibt "später")
* Reihe mit mehrzeiliger Zelle (umgebrochene verschachtelte Liste): spätere Spalten dieser Reihe nehmen nicht teil

## Schritt 1: Technische Absicherung

* Web-Recherche: `Alignment` für Blöcke mitten in der Zeile und `Spacing` mit `maxSpaces`
* Kurzer Test mit `Alignment.createAlignment(true)` je Spalte, geteilt von allen Elementen einer Liste
* Prüfen: Spacing mit `Integer.MAX_VALUE` als Maximum erlaubt das Auffüllen der Leerzeichen
* Prüfen: mehrere Blöcke derselben Ausrichtung in einer Zeile (Modus "umbrechen wenn zu lang", nicht umgebrochen)
* Ergebnis entscheidet, ob `WRAP_IF_LONG` ausgerichtet wird oder nur sicher umgebrochene Listen

## Schritt 2: Einstellungen

* `AsnCodeStyleSettings`: drei Felder mit KDoc und Standardwerten, Konstanten `FIELD_ALIGN_*`
* `AsnCodeStyleSettings`: Hilfsfunktion `alignInColumns(group)` liefert den Schalter je `AsnListGroup`
* `AsnFormattingOptions`: Eigenschaft `alignGroups` (Gruppe auf Boolean) samt KDoc, Lesen in `of`
* `AsnLanguageCodeStyleSettingsProvider`: drei `showCustomOption` im Tab `WRAPPING_AND_BRACES_SETTINGS`
* `AsnBundle.properties`: Texte für Gruppe und die drei Optionen
* Vorschautext im Provider um Komponenten mit `OPTIONAL` und `DEFAULT` sowie `WITH COMPONENTS` erweitern
* Vorschautext von `AsnStructuresCodeStylePanel` entsprechend anpassen

## Schritt 3: Formatter

* `AsnFormattingBlock`: neuer Konstruktorparameter `alignment`, an `AbstractBlock` durchreichen
* Neuer Parameter `columns` (geteilte Liste von `Alignment`) nur für Elementblöcke einer betroffenen Liste
* Listenblock legt Spaltenausrichtungen an, wenn Schalter der Gruppe an und Liste umgebrochen
* Tabellenelemente: `COMPONENT_TYPE`, `NAMED_VALUE`, `CLASS_FIELD`, `NAMED_CONSTRAINT`
* Elementblock vergibt je Zelle ab Spalte 1 die Ausrichtung seiner Spalte; Kommentare zählen nicht als Zelle
* `&` und Name eines Klassenfelds bilden eine Zelle; `SYNTAX_LIST` zählt Zellen je Phrase und setzt sie zurück
* `getSpacing`: bei ausgerichteter Zelle `Spacing.createSpacing(1, Int.MAX_VALUE, 0, true, keepBlankLines)`
* Minimum 0 statt 1, wenn die Zelle mit `{` beginnt und kein Leerzeichen vor Klammern eingestellt ist
* Ausrichtung entfällt für Zellen hinter einer Zelle mit umgebrochener oder mehrzeiliger verschachtelter Liste
* KDoc von `AsnFormattingBlock` und `AsnFormattingModelBuilder` um die Ausrichtung ergänzen

## Schritt 4: Tests

* Neuer Test `AsnColumnFormatterTest` im Package `language.feature.structure`, jede Methode mit KDoc zum Use Case
* Fälle: Typ, Wert, Klasse, `WITH SYNTAX` und `WITH COMPONENTS` je mit Schalter an und aus
* Fälle: Matrix der drei Schalter gegeneinander; jeder Schalter wirkt nur auf seine Gruppen
* Fälle: alle vier Umbruchmodi je Gruppe; einzeilige Liste bleibt ohne Auffüllung
* Fälle: `OPTIONAL`, `DEFAULT`, `...,`, verschachtelte Struktur in einer Reihe, Kommentare, leere Liste
* Fälle: Idempotenz, Kombination mit Einstellungen für Leerzeichen vor Klammern und Komma
* Bestehende Tests, `AsnFormatted.asn` und `AsnUnformatted.asn` an die neuen Standards anpassen
* `AsnFormatterRobustnessIT`: alle Schalterkombinationen über unvollständige Texte
* `AsnCodeStyleSettingsTest` und `AsnCodeStyleSettingsProviderTest`: Standardwerte, Speichern, Laden, Optionen im Tab sichtbar
* `AsnStructuresCodeStylePanelTest`: Vorschau mit neuem Beispieltext

## Schritt 5: Dokumentation und Git

* README: Tabelle Formatting um die Ausrichtung in Spalten ergänzen
* `plugin.xml`: Beschreibung der unterstützten Features ergänzen
* `docs/docs/formatting.md`: drei Optionen in die Tabelle, neuer Abschnitt mit Beispiel und Standardwerten
* `CHANGELOG.md`: Eintrag unter `[UNRELEASED]`, sichtbar für den Nutzer
* Plan nach `.claude/plans/Formatter-Columns.md` kopieren
* Alle geänderten und neuen Dateien einzeln mit `git add` stagen, kein Commit
* Build mit Gradle-Target `build` über einen Agenten ausführen, `verifyPlugin` nie

## Verifikation

* Alle neuen und bestehenden Formatter-Tests laufen im Build grün
* Formatieren ist idempotent: zweites Formatieren ändert nichts
* Standard-Einstellungen: `SEQUENCE`-Typ zeigt Name, Typ und `OPTIONAL` in Spalten, `WITH COMPONENTS` bleibt unausgerichtet
