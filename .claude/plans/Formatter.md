# Formatter

## Entscheidungen

* Einstellung liegt unter Settings > Editor > Code Style > ASN.1 (CustomCodeStyleSettings)
* Alles kommt in das Modul `language` (Editor-Funktion); im Modul `plugin` ändert sich nichts
* Texte kommen in `AsnBundle.properties` im Modul `resources`
* Formatter (`AsnFormattingModelBuilder`) liegt im Package `language.feature.structure`
* Code-Style-Settings und Provider liegen im Package `language.settings`
* Annotator liegt in `language.parser`, Quickfix in `language.feature.quickfix`
* Testressourcen und Tests liegen im Modul `language`
* X.680 schreibt kein Layout vor (Klausel 5.6, 11.1.3 bis 11.1.6); die Standardwerte sind eine eigene Konvention
* Formatter ändert nur Whitespace, nie Tokens; Kommentare und Strings bleiben erhalten
* Kein automatischer String-Umbruch; stattdessen Warnung und Quickfix auf die einzeilige Form

## Schritt 1: Modul-Header, Modul-Inhalt, Strings (umgesetzt)

* Option 1 OID: a) eine Zeile (Standard), b) umgebrochen
* Option 2 Elemente hinter `DEFINITIONS`: a) immer eine Zeile, b) eine Zeile wenn höchstens ein Element (Standard), c) immer umgebrochen
* Option 3 Indent: Standard der IDE, Java-Werte (4 / Fortsetzung 8 / keine Tabs)
* Option 4 `BEGIN`: a) in der Zeile von `::=` (Standard), b) neue Zeile
* Option 5 Boolean: Leerzeichen um `::=`, Standard ja
* Modul-Inhalt: jedes Member 1 Indent (fest), `END` ohne Indent, Zeilen zwischen Klammern ein Indent mehr
* Warnung für mehrzeilige Strings samt Quickfix, Testressourcen `AsnUnformatted.asn` und `AsnFormatted.asn`

## Schritt 2: Leerzeichen bei Klammern

### Entscheidungen

* Klammerarten getrennt einstellbar: geschweift `{ }` und rund `( )`; alle Optionen sind Boolean
* Option A, Innenabstand: `{ a }` / `( a )` statt `{a}` / `(a)`; Standard für `{ }` an, für `( )` aus
* Option C, leeres Paar: `{ }` bzw. `( )` statt `{}` bzw. `()`; Standard `{` mit Lücke, `(` ohne Lücke
* Option C hat Vorrang vor Option A
* Aufeinanderfolgende gleiche Klammern (`{ {`, `} }`, `((`, `))`) haben keine eigene Option und folgen Option A
* Gemischte Paare (`{(`, `)}`) folgen Option A der jeweils äußeren Klammer
* Vier Optionen insgesamt: je Klammerart A und C
* A als Standard-Optionen der IDE `SPACE_WITHIN_BRACES` und `SPACE_WITHIN_PARENTHESES` (Tab Spacing, Gruppe Within)
* Standard der IDE für `SPACE_WITHIN_BRACES` ist aus; der ASN.1-Standard (an) wird in `customizeDefaults` gesetzt
* C als eigene Boolean-Felder in `AsnCodeStyleSettings`, Tab Spacing, Gruppe Empty brackets
* Folge: Standardausgabe des Headers bleibt `Sample-Module { iso(1) identified-organization(3) dod 6 }`
* Folge: `iso(1)` bleibt standardmäßig eng, mit Option A für `( )` wird es `iso( 1 )`
* Zeilenumbruch nach öffnender und vor schließender Klammer bleibt erhalten, ebenso die umgebrochene OID (Option 1b)
* Kommentar neben einer Klammer behält genau ein Leerzeichen

### 1. Settings

* Namen der Standard-Optionen und die Wirkung von `customizeDefaults` vor der Umsetzung per Web-Recherche der Plattform-API prüfen
* `AsnCodeStyleSettings`: zwei Boolean-Felder `SPACE_IN_EMPTY_BRACES` (Standard true) und `SPACE_IN_EMPTY_PARENTHESES` (Standard false)
* Feldnamen als `FIELD_*`-Konstanten, KDoc für alle Felder
* `AsnLanguageCodeStyleSettingsProvider`: im Tab Spacing `showStandardOptions` für A und `showCustomOption` für C
* `customizeDefaults`: `SPACE_WITHIN_BRACES = true`, `SPACE_WITHIN_PARENTHESES = false`
* Texte der Optionen und der Gruppe in `AsnBundle.properties`
* KDoc des Providers aktualisieren; Code-Beispiel der Vorschau um verschachtelte und leere Klammern erweitern

### 2. Formatter

* `AsnFormattingOptions` um vier Werte erweitern, A aus den Common-Settings, C aus `AsnCodeStyleSettings`
* `AsnFormattingBlock`: neue Funktion `bracketSpacing` für alle Abstände zwischen und neben Klammern
* Reihenfolge: leeres Paar (C), danach Innenabstand (A) für Klammer-Folgen und alle übrigen Fälle
* Zeilenumbrüche bleiben über `keepLineBreaks` erhalten
* `bracketSpacing` in die allgemeine Spacing-Regel und die Modul-Inhalt-Regel nach `commentSpacing` einhängen
* `DEFINITIVE_IDENTIFIER` einzeilig und `DEFINITIVE_NAME_AND_NUMBER_FORM` ebenfalls über `bracketSpacing`
* KDoc von `AsnFormattingBlock` und `AsnFormattingOptions` aktualisieren

### 3. Tests

* `AsnFormatterTest`: Erwartungen mit `{ a 1, b 2 }` prüfen; sie bleiben mit dem neuen Standard gleich, leere Klammern ergänzen
* Neue Tests je Option A und C und je Klammerart, jeweils an und aus
* Neue Tests: Vorrang C vor A, aufeinanderfolgende Klammern folgen A, gemischte Paare, Zeilenumbrüche bleiben, umgebrochene OID, Kommentar neben Klammer
* Idempotenztest um alle vier Optionen erweitern
* `AsnFormatted.asn` um verschachtelte und leere Klammern erweitern; Header und Werte bleiben mit dem Standard gleich
* `AsnCodeStyleSettingsTest`: Spacing-Tab meldet alle Optionen, Standardwerte von A und C, Schreiben und Lesen der neuen Felder
* Alle neuen Testmethoden mit KDoc zum Use Case

### 4. Dokumentation und Git

* README: Tabelle Formatting um die Klammer-Optionen ergänzen, Datum prüfen
* `plugin.xml` Description: Formatter-Eintrag um die Klammer-Optionen ergänzen
* `docs/docs/formatting.md`: Optionstabelle, neuer Abschnitt Klammern mit Vorrangregel
* `module-definition.md` und `index.md` auf Konsistenz prüfen
* CHANGELOG.md: Eintrag unter `[Unreleased]`
* Kopie des Plans nach `.claude/plans/Formatter.md`
* Alle geänderten Dateien einzeln mit `git add` stagen
* Build mit Gradle-Target `build` über Agent ausführen

## Später (nicht Teil dieses Schritts)

* Einrückung innerhalb der Member (SEQUENCE, CHOICE, Werte, Constraints)
* Behandlung von `IMPORTS` / `EXPORTS` im Modul-Inhalt
* Weitere Formatter-Punkte
