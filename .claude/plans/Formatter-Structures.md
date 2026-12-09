# Formatter: Umbruch von Listen, Leerzeichen, Constraints, Tabs "Module" und "Structures"

## Entscheidungen Tabs

* Zwei eigene Tabs unter Code Style > ASN.1: "Module" und "Structures"; Reihenfolge: Standard-Tabs, Module, Structures
* Standard-Tabs bleiben für Einrückung, Abstände (Spacing) und den rechten Rand (Hard wrap at, Tab Wrapping and Braces)
* Grund für eigene Tabs: Wrapping and Braces kennt für eigene Optionen nur Schalter und Auswahllisten, keine Zahlenfelder
* Beide Tabs teilen sich eine Basisklasse für Vorschau, Highlighter und Zeilen aus Beschriftung und Feld
* Es ändert sich nur, wo die Optionen der Moduldefinition angezeigt werden; Feldnamen und gespeicherte Werte bleiben gleich

## Entscheidungen Tab "Module"

* Enthält: Position des OID, Layout des OID, Position von `DEFINITIONS`, Layout der Elemente dahinter, Position von `::=`, Position von `BEGIN`
* Enthält außerdem: Leerzeilen hinter `BEGIN`, Leerzeilen vor `END` (Zahlenfelder, 0 bis 10, Standard 1) und den Schalter für weitere Leerzeilen (Standard aus)
* Der Schalter für weitere Leerzeilen wird unverändert übernommen
* Aus den Tabs Wrapping and Braces und Blank Lines werden diese Optionen entfernt; Wrapping and Braces zeigt nur noch den rechten Rand
* Leerzeichen um `::=` bleibt im Tab Spacing, weil es überall im Text gilt
* Der OID der Moduldefinition behält seine Optionen (eine Zeile oder umgebrochen, Standard eine Zeile)

## Entscheidungen Tab "Structures"

* Sieben getrennt einstellbare Gruppen in drei Abschnitten: Typen, Werte, Constraints
* Typen: SEQUENCE / SET / CHOICE, ENUMERATED, BIT STRING
* Werte: SEQUENCE / SET (inklusive SEQUENCE OF / SET OF), BIT STRING, Object Identifier
* Constraints: Liste von `WITH COMPONENTS { ... }`
* Jede Gruppe hat dieselben vier Modi: 1 immer eine Zeile, 2 nur umbrechen wenn zu lang, 3 umbrechen ab mehr als x Elementen, 4 immer umbrechen
* x ist je Gruppe ein Zahlenfeld, gültig 1 bis 99, Standard 3; nur bei `WITH COMPONENTS` ist der Standard 1
* Standard: Typ SEQUENCE / SET / CHOICE und Wert SEQUENCE / SET Modus 4; Typ und Wert BIT STRING sowie Typ ENUMERATED Modus 3; Wert Object Identifier und `WITH COMPONENTS` Modus 1
* Standard `WITH COMPONENTS`: Modus 1 (immer eine Zeile); x ist 1, falls der Modus 3 gewählt wird
* Werte von ENUMERATED (`no`) und CHOICE (`a: 5`) haben keine Klammerliste: dafür gibt es keine Option
* Werte hinter `DEFAULT` folgen denselben Gruppen wie Werte hinter `::=`; die Gruppe richtet sich nur nach dem Typ des Werts
* Modus 2 und 3 brechen immer alles um: jedes Element eine Zeile; Modus 2: passt die Liste nicht in den rechten Rand
* Umgebrochen heißt: nach `{` neue Zeile, jedes Element eine Zeile, `}` eine Zeile, Elemente ein Indent eingerückt
* `{` bleibt in der Zeile des Typs bzw. hinter `::=`; das Komma bleibt am Element
* Object Identifier meint den Wert `{ iso(1) member-body(2) }`, Element ist ein Arc, ohne Komma; unabhängig vom OID der Moduldefinition
* `...,` in `WITH COMPONENTS { ..., a PRESENT }` zählt als Element und steht umgebrochen in einer eigenen Zeile
* x zählt nur die direkten Elemente, verschachtelte Listen entscheiden selbst; leere Liste `{ }` wird nie umgebrochen
* Zeilenkommentar erzwingt immer einen Umbruch dahinter, auch bei Modus 1; Blockkommentare bleiben in der Zeile

## Entscheidungen Leerzeichen und Constraints

* Ein Leerzeichen: zwischen zwei Tokens einer Zeile steht genau eines, ohne Einstellung; Zeilenumbrüche bleiben
* Ausnahmen: eigene Regeln (Klammern, Komma, Operatoren, `::=`), Kommentare, Strings, Binärwerte, fehlerhafter Text
* Ein Minus vor einer Zahl (`-5`) steht ohne Leerzeichen dahinter
* Constraint-Operatoren als Schalter im Tab Spacing, Gruppe Constraints: Leerzeichen um `..` (Standard aus), um `|` und `^` (Standard an), um `!` (Standard an)
* Operatoren als Wort (`UNION`, `INTERSECTION`, `EXCEPT`) haben immer ein Leerzeichen
* Komma, Doppelpunkt: Standard-Optionen der IDE im Tab Spacing (vor und hinter Komma, vor und hinter Doppelpunkt)
* Standard Komma: vorher kein, hinterher ein Leerzeichen; Doppelpunkt (`a: 5`, `Type : value`): vorher kein, hinterher ein Leerzeichen
* Die Komma-Optionen gelten überall: in Listen, Constraints und `, ...`

## Schritt 1: Einstellungen

* Neues Enum `AsnListWrap` mit Ids 1 bis 4 und Text-Schlüssel, analog `AsnBeginWrap`
* `AsnCodeStyleSettings`: je Gruppe ein Modus-Feld und ein Int-Feld für x (sieben Gruppen) mit den Standardwerten
* `AsnCodeStyleSettings`: drei Boolean-Felder für die Constraint-Operatoren mit den Standardwerten
* `FIELD_*`-Konstanten, Grenzen als Konstanten, KDoc für alle Felder
* `AsnFormattingOptions`: Modus und x je Gruppe (x auf 1 bis 99 begrenzt), Operatoren, Komma und Doppelpunkt aus den Common-Settings
* `customizeDefaults`: Standard der IDE für Komma und Doppelpunkt setzen, falls abweichend
* Texte für beide Tabs, Abschnitte, Gruppen, Modi, Zahlenfelder und Operatoren in `AsnBundle.properties`

## Schritt 2: Basisklasse und Provider

* Web-Recherche vor der Umsetzung: `CodeStyleAbstractPanel` und `TabbedLanguageCodeStylePanel` auf Internal-Markierungen prüfen
* Basisklasse `AsnCodeStyleTabPanel` (Package `language.settings`): Vorschau, Highlighter, Dateityp, rechter Rand
* Hilfen in der Basisklasse: Auswahlliste für ein Enum-Feld, `IntegerField` für ein Int-Feld, Schalter für ein Boolean-Feld
* `AsnCodeStylePanel` in `AsnCodeStyleSettingsProvider` überschreibt `initTabs`: Standard-Tabs, dann Module, dann Structures
* `AsnLanguageCodeStyleSettingsProvider`: Module-Optionen aus Wrapping and Braces und Blank Lines entfernen, rechten Rand behalten
* `AsnLanguageCodeStyleSettingsProvider`, Tab Spacing: Operatoren (Gruppe Constraints) und Standard-Optionen für Komma und Doppelpunkt
* Vorschautext des Tabs Spacing um Constraints, Komma und CHOICE-Wert erweitern
* Settings-Suche der IDE: Optionen der eigenen Tabs über `processListOptions` auffindbar machen, falls mit öffentlicher API möglich

## Schritt 3: Tabs "Module" und "Structures"

* `AsnModuleCodeStylePanel`: sechs Auswahllisten, zwei Zahlenfelder, ein Schalter; Vorschau mit Modulkopf, Leerzeilen, Zuweisung und `END`
* `AsnStructuresCodeStylePanel`: sieben Gruppen in drei Abschnitten, je Auswahlliste der Modi und `IntegerField`
* Zahlenfeld einer Gruppe nur im Modus 3 aktiv
* Vorschautext mit Typen, Werten und `WITH COMPONENTS`, auch verschachtelt
* Beide Panels: `apply`, `isModified`, `resetImpl`, `getPanel`, `getTabTitle` über die Hilfen der Basisklasse

## Schritt 4: Formatter

* `AsnFormattingBlock`: Listenknoten einheitlich behandeln, je Knotentyp die Gruppe zuordnen
* Typen: `COMPONENT_TYPE_LIST`, `ENUMERATION_ITEM_LIST`, `NAMED_BIT_LIST`; Constraint: `MULTIPLE_TYPE_CONSTRAINTS`
* Werte: `NAMED_VALUE_LIST`, `VALUE_LIST`, `NAMED_BIT_VALUE_LIST`, `OBJECT_IDENTIFIER_VALUE`
* Entscheidung "umgebrochen" je Liste aus Modus der Gruppe und Anzahl der direkten Elemente
* Spacing in der Liste: Zeilenumbruch nach `{`, nach Komma bzw. zwischen Arcs und vor `}` wenn umgebrochen; sonst eine Zeile
* Modus 2: gemeinsames `Wrap` (`CHOP_DOWN_IF_LONG`, erstes Element mit) für Elemente und `}`
* Zusammenspiel von Wrap, `keepLineBreaks=false` und Verschachtelung per Test prüfen, Ergebnis muss idempotent sein
* Letzte Regel des Spacings: ein Leerzeichen zwischen Tokens; keine Regel in Strings, Binärwerten, Kommentaren und Fehlerknoten
* Regeln für Operatoren, Komma, Doppelpunkt und Minus ergänzen; `DEFINITIVE_IDENTIFIER` bleibt unberührt
* KDoc von `AsnFormattingBlock`, `AsnFormattingOptions` und `AsnFormattingModelBuilder` aktualisieren

## Schritt 5: Tests

* `AsnFormatterTest`: jeder Modus je Gruppe; Modus 3 an den Grenzen x-1, x, x+1; Modus 2 mit kurzem und langem Text
* Weitere Fälle: verschachtelte Typen und Werte, SEQUENCE OF Werte, Werte hinter `DEFAULT`, `WITH COMPONENTS` mit `...,`, Kommentare, leere Liste
* Tests: Object Identifier im Modul-Inhalt und in der Moduldefinition verschieden eingestellt; Typ und Wert derselben Art verschieden eingestellt
* Tests Leerzeichen: mehrfache Leerzeichen, Strings und Binärwerte bleiben unverändert, Minus vor Zahl, Kommentar bleibt
* Tests Operatoren: je Schalter an und aus, Komma und Doppelpunkt je Option, Constraint mit Ausnahme und Erweiterung
* Idempotenz je Modus; bestehende Tests, `AsnFormatted.asn` und `AsnUnformatted.asn` an neue Standards angleichen
* `AsnFormatterRobustnessIT`: alle Modi und Operator-Optionen über unvollständige Texte
* `AsnCodeStyleSettingsTest`: Standardwerte, Schreiben und Lesen, Enum-Ids, Begrenzung von x, Tabs Wrapping and Braces und Blank Lines
* Neue Tests `AsnModuleCodeStylePanelTest` und `AsnStructuresCodeStylePanelTest`; `AsnCodeStyleSettingsProviderTest` prüft Reihenfolge der Tabs
* Alle neuen Testmethoden mit KDoc zum Use Case

## Schritt 6: Dokumentation und Git

* README: Tabelle Formatting um beide Tabs, Umbruch von Listen, Leerzeichen und Constraint-Operatoren ergänzen
* `plugin.xml` Description: Formatter-Eintrag ergänzen
* `docs/docs/formatting.md`: neuer Ort der Module-Optionen, Abschnitte Strukturen, Leerzeichen und Constraints mit Standardwerten und Beispielen
* `CHANGELOG.md`: Eintrag unter `[Unreleased]`; Verschiebung der Module-Optionen vermerken
* Kopie des Plans nach `.claude/plans/Formatter-Structures.md`
* Alle geänderten Dateien einzeln mit `git add` stagen, kein Commit
* Build mit Gradle-Target `build` über Agent ausführen

## Später (nicht Teil dieses Schritts)

* Vier Modi auch für den Object Identifier der Moduldefinition, falls gewünscht
* Leerzeilen zwischen Wert-Zuweisungen und Modulen
* Ausrichtung in Spalten (Namen, Typen, `OPTIONAL`, Zeilenkommentare)
* `IMPORTS`, `EXPORTS`, Typ-Zuweisungen und Tags, sobald der Parser sie kennt
