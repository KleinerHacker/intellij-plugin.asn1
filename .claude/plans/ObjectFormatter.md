# Plan: Formatter für Objektzuweisungen

## 1. Einstellungen (eigene, nach Vorbild von WITH SYNTAX)

* `AsnCodeStyleOptions`: neuer Abschnitt `AsnListSection.OBJECTS` (`codestyle.list-section.objects`)
* `AsnCodeStyleOptions`: neue Gruppe `AsnListGroup.OBJECT` (`codestyle.list-group.object`), Standard `ALWAYS_WRAPPED`, Anzahl 3 (wie `WITH_SYNTAX`)
* `AsnCodeStyleSettings`: Felder `OBJECT_WRAP`, `OBJECT_WRAP_COUNT` und Schalter `ALIGN_OBJECTS` (Standard `true`) mit `FIELD_ALIGN_OBJECTS`
* `AsnCodeStyleSettings`: `setListWrap`, `setListWrapCount`, `storedWrap`, `storedWrapCount`, `alignInColumns` um `OBJECT` ergänzen (alle `when` bleiben erschöpfend)
* `AsnLanguageCodeStyleSettingsProvider`: Checkbox `codestyle.option.align-objects` in der Gruppe "Align" auf der Seite Wrapping and Braces; Vorschautexte um ein Objekt ergänzen
* `AsnStructuresCodeStylePanel`: Zeile für `OBJECT` erscheint automatisch über den neuen Abschnitt; Vorschau `SAMPLE` um eine Klasse mit `WITH SYNTAX` und je ein Objekt in Raw- und Syntax-Schreibweise ergänzen
* `AsnBundle.properties`: Schlüssel `codestyle.list-section.objects`, `codestyle.list-group.object`, `codestyle.option.align-objects`
* Zusätzlich eine Einstellung für die Phrase selbst (die Teile einer Phrase: Wörter, Werte, Typen; die erste Wörter-Gruppe am Zeilenanfang zählt mit)
    * Auswahl wie bisher über `AsnListWrap`: immer in eine Zeile zwingen, nur in eine Zeile solange sie passt (Standard), immer umbrechen, ab einer Anzahl von Teilen umbrechen
    * Felder `OBJECT_PHRASE_WRAP` (Standard `WRAP_IF_LONG`) und `OBJECT_PHRASE_WRAP_COUNT` (Standard 3) in `AsnCodeStyleSettings`, Zugriff über `objectPhraseWrap()` und `objectPhraseWrapCount()` mit Begrenzung auf `MIN_LIST_WRAP_COUNT` bis `MAX_LIST_WRAP_COUNT`
    * `AsnStructuresCodeStylePanel`: zweite Zeile im Abschnitt Objekte (`codestyle.object-phrase`) mit Auswahl und Anzahl; die Anzahl ist nur bei "ab Anzahl" aktiv, wie bei den Listen
    * Bundle-Schlüssel `codestyle.object-phrase`; die Texte der vier Auswahlpunkte gibt es schon
    * `AsnFormattingOptions`: neue Felder `objectPhraseWrap` (Typ `AsnListWrapOption`)
* Keine Einstellung für Leerzeilen um Objekte; Leerzeilen um Zuweisungen bleiben wie bei Wertzuweisungen

## 2. Formatter (`AsnFormattingBlock`, `AsnFormattingOptions`)

* `AsnFormattingOptions`: liest die neue Gruppe über die vorhandenen Maps (`listWraps`, `alignGroups`); keine neuen Konstruktorparameter nötig
* `LIST_GROUPS`: `AsnTypes.OBJECT_BODY` auf `AsnListGroup.OBJECT`
* `isAssignment`: `OBJECT_ASSIGNMENT` ergänzen, damit das Objekt eine eigene Zeile bekommt und eingerückt wird
* Eine Zeile je "Phrase" des Objektkörpers, wie bei `WITH SYNTAX`; die Phrasen bestimmt eine neue Funktion `objectPhraseStarts` einmal je Körper
    * Raw: jede `objectFieldSetting` beginnt eine Phrase; das Komma bleibt am Ende der vorigen Zeile
    * WITH SYNTAX: der Anfang jeder Phrase ist das Wort, mit dem `AsnObjectSupport.layoutOf` einen Eintrag beginnt; so zählt die Klasse und nicht eine Heuristik
    * Ohne Klasse, mit verschachteltem Körper oder bei unvollständigem Baum: nur das erste Element beginnt eine Phrase; es gibt keinen weiteren Umbruch und keinen Fehler
* `buildChildren`: Phrasenmodus nicht mehr nur für `SYNTAX_LIST`, sondern auch für `OBJECT_BODY`; `startsPhrase` kommt für Objekte aus `objectPhraseStarts`, für `WITH SYNTAX` weiter aus `endsPhrase`
* `isCommaWord` auch für `OBJECT_WORD` mit Komma als erstem Blatt; Leerzeichen vor und nach dem Komma wie bisher aus den Einstellungen
* `elementCount`: Objektkörper in Phrasen zählen (mindestens 1), damit "umbrechen ab Anzahl" wie bei `WITH SYNTAX` rechnet
* `listSpacing`: neuer Zweig für `OBJECT_BODY` (Zeilenumbruch vor einer Phrase, solange gewrappt; sonst ein Leerzeichen; in einer Phrase ein Leerzeichen, vor `{` die Einstellung für Leerzeichen vor Klammern)
* Spalten (Raw): `OBJECT_FIELD_SETTING` in `TABLE_ELEMENTS`, `OBJECT_FIELD_REF` in `NAME_PARTS`, `OBJECT_BODY` und `VALUE_NOTATION` in `BODY_PARTS`; Name und Wert stehen dann in Spalten
* Spalten (Syntax): `phraseCellAlignment` für `OBJECT_BODY` wiederverwenden, die Wörter einer Phrase sind die Spalten
* `columnSpacing`: Zeilenumbrüche im Objektkörper nicht behalten (wie bei `WITH SYNTAX`)
* `AMPERSAND_OWNERS`: `OBJECT_FIELD_SETTING` ergänzen, damit kein Leerzeichen hinter `&` steht
* Umbruch innerhalb einer Phrase nach der Einstellung `objectPhraseWrap`
    * `SINGLE_LINE`: alle Teile einer Phrase in einer Zeile, Zeilenumbrüche im Text werden entfernt, auch wenn die Zeile zu lang wird
    * `WRAP_IF_LONG` (Standard): die Teile hinter dem ersten teilen sich einen `Wrap` (`CHOP_DOWN_IF_LONG`), passt die Phrase nicht in den rechten Rand, steht jedes Teil in einer eigenen Zeile
    * `ALWAYS_WRAPPED`: jedes Teil hinter dem ersten steht in einer eigenen Zeile
    * `WRAP_ABOVE_COUNT`: wie `ALWAYS_WRAPPED`, aber nur wenn die Phrase mehr Teile hat als die Anzahl
    * Fortsetzungszeilen sind um eine Stufe eingerückt; ein Zeilenumbruch im Text vor einem Teil bleibt nur bei `WRAP_IF_LONG` nicht erhalten, die Phrase wird neu verteilt
    * Teile, die selbst umbrechen (verschachtelter Körper), zählen als ein Teil
    * Spalten: eine Phrase, die sicher umbricht, nimmt nicht an den Spalten teil (wie `row.broken` heute); bei `SINGLE_LINE` und `WRAP_IF_LONG` bleibt die Ausrichtung aktiv
* KDoc der Klasse (Aufzählung "What is laid out") um Objekte ergänzen

## 3. Tests

* Neu `AsnObjectFormatterTest` im Paket `feature.structure`, orientiert an `AsnClassFormatterTest`; jede Methode mit KDoc "Use case" und "Expected"
    * Raw, gewrappt: eine Einstellung je Zeile, Komma am Zeilenende, `&` klebt am Namen
    * WITH SYNTAX, gewrappt: Wörter vor einem Feld bleiben in der Zeile, jede Phrase eine Zeile, optionale Phrasen und Kommawörter
    * Einzeilig bei `SINGLE_LINE`, Umbruch ab Anzahl, Umbruch bei Länge; leerer Körper `{ }` und `{}`
    * Phrase: alle vier Einstellungen, jeweils zu kurz, zu lang, genau an der Anzahl und eins darüber, Raw und Syntax
    * Phrase mit Kommentar zwischen den Teilen und mit verschachteltem Körper
    * Spalten an und aus, Raw und Syntax, zusammen mit jeder Phrase-Einstellung
    * Verschachtelter Körper als Wert, Objekt ohne Klasse und unvollständige Objekte: keine Ausnahme, Text unverändert außer Leerraum
    * Idempotenz: zweimal formatieren ergibt dasselbe
* `AsnCodeStyleSettingsTest`, `AsnAlignSettingsTest`, `AsnCodeStyleSettingsProviderTest`: neue Gruppe, Standardwerte, Speichern, Checkbox
* `AsnFormatted.asn` und `AsnUnformatted.asn`: Objekte in beiden Schreibweisen ergänzen (Klasse mit `WITH SYNTAX` darin)
* `AsnFormatterRobustnessIT`: Objektzuweisung in die Präfix- und Suffixprüfung aufnehmen, soweit sie nicht schon über das Beispiel läuft
* Alle Prüfungen nur über die Pipeline (Draft-PR #30), nichts lokal

## 4. Dokumentation

* `docs/docs/formatting.md`: Abschnitt für Objekte, die neue Gruppe und die Checkbox
* `docs/docs/object-assignment.md`: Hinweis auf die Formatierung
* `README.md`: Zeile "Formatting of objects" auf Implemented, Datum prüfen
* `CHANGELOG.md`: Eintrag unter `[Unreleased]`
* `plugin.xml`: Feature-Liste (Formatter) ergänzen
* Plan nach `.claude/plans/ObjectFormatter.md` kopieren und mit `git add` stagen

## 5. Ablauf

* Eine Schreiboperation je Datei
* Dateien einzeln mit `git add <Pfad>` stagen, vorher `git status`
* Commit und Push auf `claude/serene-fermi-cku4un`, danach Pipeline prüfen und Fehler beheben; `verifyPlugin` nie lokal
