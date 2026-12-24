# Plan: Information aus Objekten in Typen (X.681 Klausel 14, X.682 Table Constraints)

## 1. Lexer und Token

* `AsnLexer.flex`: Token `DOT` für `.` vor der Behandlung von `REAL_NUMBER`/`OTHER_SYMBOL` anlegen
* `AsnLexer.flex`: Token `AT_SIGN` für `@` vor der `OTHER_SYMBOL`-Regel anlegen
* `AsnGrammar.bnf`: beide Token in `tokens=[...]`, `bodyToken`, `valuePlaceholderToken`, `syntaxJunkToken` eintragen
* `AsnParserUtil.TOKENS_AWAITING_CONTENT` um `DOT` und `AT_SIGN` erweitern
* `AsnSyntaxHighlighter`: `DOT` wechselt in dieselbe Gruppe wie `COMMA` und `COLON`; `COLON` zieht von der Operator- in diese Gruppe um
* `AsnColorSettingsPage`/Bundle-Text der Gruppe passend auf Komma, Doppelpunkt und Punkt erweitern; bestehende Highlighting-Tests auf `COLON` anpassen
* `AsnSyntaxHighlighter`: `AT_SIGN` wie `PIPE`/`CARET`/`EXCLAMATION` in die Operator-Gruppe einstufen

## 2. Grammatik: ObjectClassFieldType

* Neue Regel `objectClassFieldType ::= definedClass DOT objectClassFieldRef` mit `pin=2`
* Guard `objectClassFieldTypeGuard ::= UPPER_REFERENCE DOT`, analog zu `choiceValueGuard`
* In `typeBody` vor `genericTypeNotation` einhängen: `(&objectClassFieldTypeGuard objectClassFieldType)`
* `definedClass` unverändert wiederverwenden, damit Klassenauflösung und Highlighting identisch bleiben
* `objectClassFieldRef ::= AMPERSAND? (IDENTIFIER | UPPER_REFERENCE)` mit Mixin, fehlendes `&` toleriert
* Gilt automatisch an jeder `typeNotation`-Stelle (Typzuweisung, Komponente, Element von SEQUENCE OF/SET OF, getaggter Typ, `containedSubtype`, `typedException`)
* Keine neue Robustheitsregel nötig: `typeBody`-Alternativen sind bereits per Guard getrennt

## 3. Grammatik: Table Constraint (X.682)

* Neue Regel `tableConstraint ::= LBRACE definedObjectSetRef RBRACE relationalConstraint?`
* Guard `tableConstraintGuard ::= LBRACE (IDENTIFIER | UPPER_REFERENCE) RBRACE`, analog zu `namedBitValueListGuard`
* In `constraintSpec` vor `elementSetSpecs` einhängen: `(&tableConstraintGuard tableConstraint) | ...`
* `relationalConstraint ::= LBRACE AT_SIGN componentRef RBRACE` mit `pin=1`
* `definedObjectSetRef ::= IDENTIFIER | UPPER_REFERENCE` mit Mixin, Auflösung wie `objectSetElementRef`
* `componentRef ::= IDENTIFIER` mit Mixin, löst auf Komponente der umgebenden Struktur auf
* Verschachtelte/parametrisierte Object Sets und mehrstufige `{@.Komponente}`-Pfade bleiben außen vor

## 4. PSI und Support (Modul `language`)

* `AsnObjectClassFieldTypeMixin` nach Muster bestehender Typ-Knoten, kein `NameOwner`
* Neue Hilfsfunktion in `AsnClassSupport`: Klasse eines `objectClassFieldRef` über das Geschwisterelement `definedClass`
* `AsnClassSupport.typeNotationOf(field)` liefert bei einem Wertfeld den resultierenden Typ wieder
* `AsnConstraintComponentRefMixin`/`AsnConstraintComponentReference` als Vorbild für `componentRef` prüfen und wiederverwenden wo möglich
* Keine Änderung an `AsnObjectSupport`/`AsnObjectSetSupport` nötig, nur Aufruf ihrer bestehenden Auflösung

## 5. Referenzen

* Neue `AsnObjectClassFieldReference` für `objectClassFieldRef`: Klasse über `AsnDefinedClassReference` des Geschwisterelements, Feld über `AsnClassSupport.fieldByName`
* `definedClass` in `objectClassFieldType` nutzt die bestehende `AsnDefinedClassReference` unverändert
* `definedObjectSetRef` nutzt dieselbe Auflösung wie `AsnObjectSetElementReference` (Objekt oder Set)
* Neue `AsnTableConstraintComponentReference` für `componentRef`: löst auf die Komponente der umgebenden `componentTypeList` auf
* Rename, Strg+Klick und Find Usages funktionieren für alle vier Referenzen wie bei bestehenden Konstrukten
* Registrierung aller neuen Referenzen in `AsnReferenceContributor`

## 6. Annotatoren

* Erweiterung von `AsnClassAnnotator`: unbekannte Klasse vor `.`, fehlendes `&`, unbekanntes Feld als Fehler
* Erweiterung von `AsnConstraintAnnotator`: Object Set einer anderen Klasse als die des referenzierten Feldes: Fehler
* `AsnConstraintAnnotator`: Table Constraint an einem Typ, der kein `objectClassFieldType` ist: Fehler
* `AsnConstraintAnnotator`: relationale Referenz außerhalb einer Struktur (kein umgebender `componentTypeList`): Fehler
* Unaufgelöste Referenzen (Klasse, Feld, Object Set, Komponente) werden wie gewohnt rot markiert
* Texte in `AsnBundle.properties` mit `.family`

## 7. Highlighting

* Klassenname in `objectClassFieldType` färbt sich automatisch wie jede `definedClass`-Referenz (`CLASS_NAME`)
* `AsnNameHighlightingAnnotator`: neuen Fall für `objectClassFieldRef` ergänzen, der auf `keyOfReference` verweist
* Damit übernimmt das Feld automatisch `TYPE_FIELD_NAME` oder `FIELD_NAME`, je nach Feldart der Klasse
* `definedObjectSetRef` übernimmt `OBJECT_NAME`/`OBJECT_SET_NAME` des aufgelösten Ziels wie `objectSetElementRef`
* `componentRef` der relationalen Referenz übernimmt `FIELD_NAME` wie `constraintComponentRef`
* Keine neuen Highlighting-Keys, keine Änderung an `ASN1.xml`/`ASN1Darcula.xml` nötig

## 8. Completion

* Typposition: `BuiltinTypeProvider.addTypeAssignments` um deklarierte Klassen erweitern
* Neuer Provider: hinter `KLASSE.` die Felder dieser Klasse als `&name`/`&Name` anbieten, Ampersand automatisch einfügen
* Neuer Provider: innerhalb der ersten Klammer der Table Constraint Objekte und Object Sets der passenden Klasse anbieten
* Neuer Provider: hinter `@` die Komponenten der umgebenden Struktur anbieten
* Icon und Typtext je Vorschlag wie bei bestehenden Providern
* `AsnCompletionContributor.invokeAutoPopup`: bei `.` Autopopup auslösen, respektiert die globale IntelliJ-Einstellung

## 9. Formatierung

* Neue Option `SPACE_AROUND_DOT` in `AsnCodeStyleSettings`, Standard `false`, mit `FIELD_SPACE_AROUND_DOT`-Konstante
* `AsnLanguageCodeStyleSettingsProvider`: Option registrieren, Bundle-Schlüssel `codestyle.option.space-around-dot`, Vorschautext ergänzen
* `AsnFormattingBlock`: Leerzeichen um `DOT` nach `SPACE_AROUND_DOT`, kein Leerzeichen hinter `AT_SIGN`
* Klammern der Table Constraint wie bestehende `{ }`-Listen behandelt, keine weiteren neuen Code-Style-Optionen
* `AsnFormatted.asn`/`AsnUnformatted.asn` um ein Beispiel mit `KLASSE.&Feld` und Table Constraint erweitern
* `AsnCodeStyleSettingsTest`: neue Option mit beiden Werten testen
* Keine neue Folding-Region: beide Konstrukte sind kurze Einzeiler ohne mehrzeiligen Körper

## 10. Tests

* `AsnCompleteSyntax.asn`: `objectClassFieldType` an Typzuweisung, Komponente, SEQUENCE OF-Element; Table Constraint mit und ohne relationaler Referenz
* `AsnSemanticErrors.asn`: je neue Bundle-Meldung ein Fehlerfall ohne Parserfehler
* Neuer Parser-Test: jedes Präfix/Suffix beider Konstrukte, leere Datei, nur `.`, nur `{`
* Referenz-, Completion- und Annotator-Tests als Matrix aus Feldart, Klassenübereinstimmung, Auflösung
* Highlighting-Test: Klassen-, Feld-, Object-Set- und Komponentenfarbe entspricht der jeweiligen Deklaration
* `AsnEditingStabilityIT`: beide Konstrukte als neues Szenario ergänzen
* Jede Testmethode mit KDoc nach Schema `Use case` / `Expected`

## 11. Dokumentation

* `AsnBundle.properties`: neue Schlüssel für Annotator und Completion
* `plugin.xml`: Feature-Liste aktualisieren
* `README.md`: Implementation-Status-Zeile ergänzen, Datum anpassen
* MkDocs: Abschnitt in `types.md` oder vergleichbarer Seite, `formatting.md` um Beispiel ergänzen
* `CHANGELOG.md`: Eintrag unter `[UNRELEASED]`
* KDoc für alle neuen public Member

## 12. Nicht enthalten

* Verschachtelte/parametrisierte Object Sets, mehrstufige `{@.Komponente}`-Pfade
* Tiefe Werttyp-Prüfung eines Objekts gegen einen über `objectClassFieldType` abgeleiteten Typ
* Struktur-Ansicht, Breadcrumbs, Icons: unverändert, da keine neue Zuweisungsart entsteht

## 13. Build und Git

* Gradle `build` über genau einen Agenten ausführen; `verifyPlugin` nie; Fehler beheben bis grün
* Pro Datei genau ein Schreibvorgang
* Plan nach `.claude/plans/InformationFromObjects.md` kopieren
* Dateien einzeln mit `git add <Pfad>` stagen, vorher `git status`; kein Commit, kein Push
