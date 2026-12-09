# Constraints (X.680 Abschnitte 49–53, X.682 ohne Tabellen-Constraints)

## 1. Lexer (`AsnLexer.flex`, Token-Liste in `AsnGrammar.bnf`)

- Schlüsselwörter: `SIZE FROM PATTERN SETTINGS INCLUDES WITH COMPONENT COMPONENTS PRESENT ABSENT MIN MAX`
- Weitere: `UNION INTERSECTION EXCEPT ALL CONTAINING ENCODED BY CONSTRAINED PLUS-INFINITY MINUS-INFINITY NOT-A-NUMBER`
- Operatoren als eigene Token: `..`, `...`, `|`, `^`, `<`, `!`
- Neue Token in `bodyToken`, `valuePlaceholderToken` und die Recover-Regeln aufnehmen

## 2. Grammatik (`AsnGrammar.bnf`)

- Beliebig viele `constraint` hinter jedem `typeNotation`, unabhängig vom Typ
- `SEQUENCE`/`SET`: `Constraint` oder `SIZE`-Constraint vor `OF`
- Regeln für Mengenoperatoren, Klammerung, `ALL EXCEPT`, Erweiterungsmarker und Ausnahmekennung
- Regeln je Art: Einzelwert, Bereich, enthaltener Subtyp, `SIZE`, `FROM`, `PATTERN`, `SETTINGS`
- Regeln für `WITH COMPONENT(S)`, `CONTAINING`, `ENCODED BY`, `CONSTRAINED BY`
- Constraint-Werte als `valueNotation`, ohne dass der Platzhalter Trennzeichen verschluckt
- `pin`/`recoverWhile` je Regel; Listen hinter Typen nur bei `{` versuchen
- `PLUS-INFINITY`, `MINUS-INFINITY`, `NOT-A-NUMBER` als Zahlenwerte
- Keine Typzuweisungen; eigene Typnamen nur wie bisher als generischer Typ

## 3. Typermittlung

- `AsnParserUtil.isCollectionKeyword`: Constraint zwischen `SEQUENCE`/`SET` und `OF` überspringen
- `AsnExpectedTypeScanner`: Constraints hinter Typen überspringen, Klammern bei Listeneinträgen beachten
- `AsnExpectedTypeScanner`: erwarteten Typ an Wertpositionen innerhalb von Constraints liefern
- Neue `AsnConstraintSupport` in `parser/psi`: Constraints eines Typs, geltender Typ je Constraint-Wert
- Geltender Typ: `SIZE` → `INTEGER`, `FROM` → Elterntyp, `WITH COMPONENT(S)` → Komponententyp
- Referenzauflösung und `governingTypeNotationOfReference` auf Constraint-Werte erweitern
- Neuer Builtin-Typ `TIME` in `AsnBuiltinType`

## 4. Referenzen

- Komponentennamen in `WITH COMPONENTS`: Referenz, Umbenennen, Completion-Varianten
- Diese Verwendungen zählen bei der Prüfung ungenutzter Komponenten
- `AsnNameHighlightingAnnotator`: neue Referenz wie Feldnamen färben

## 5. Annotator: Verträglichkeit (neuer `AsnConstraintAnnotator`)

- Enum `AsnConstraintKind` mit Anwendbarkeit nach X.680 Tabellen 11 und 12
- Fehler, wenn Constraint-Art nicht zum Typ passt
- `CONTAINING`/`ENCODED BY` nur bei `BIT STRING` und `OCTET STRING`
- Innerhalb von `FROM` nur Einzelwert, enthaltener Subtyp, Bereich, `SIZE`
- Unbekannte eigene Typen: keine Verträglichkeitsfehler
- Annotator in `asn-1.language.xml` registrieren

## 6. Annotator: Werte im Constraint

- Werttyp passt zum geltenden Typ, z. B. `INTEGER ("a")` ist Fehler
- Bereich: untere Grenze kleiner gleich obere, nicht leer
- `SIZE` nicht negativ; `FROM`-Bereichsgrenzen genau ein Zeichen
- Werte erfüllen vorher angewendete Constraints desselben Typs
- Enthaltener Subtyp: gleicher eingebauter Basistyp
- `WITH COMPONENTS`: Name existiert, eindeutig, Reihenfolge bei `SEQUENCE`
- `PRESENT`/`ABSENT`/`OPTIONAL` nach 51.8.10 prüfen
- `PATTERN`: gültiger ASN.1-Ausdruck nach Anhang A
- `SETTINGS`: gültige Eigenschaftsnamen und -werte, jeder Name höchstens einmal
- Spezielle Real-Werte nur bei `REAL`

## 7. Zugewiesene Werte gegen Constraints

- `AsnValueEvaluator`: Werte lesen, Wertreferenzen mit Zyklenschutz auflösen
- `AsnConstraintEvaluator`: Ergebnis erfüllt, verletzt oder unbekannt
- `AsnPatternTranslator`: ASN.1-Ausdruck in Kotlin-`Regex` übersetzen
- Prüfung für Zuweisung, `DEFAULT`, verschachtelte Werte und Listenelemente
- Mengenoperatoren, serielle Constraints, `SIZE` je Typ-Einheit, `FROM`, `WITH COMPONENTS`
- Verletzung ist Fehler, bei erweiterbarem Constraint (`...`) nur Warnung
- Nur „verletzt“ wird gemeldet
- Quickfix für fehlende Komponenten: Platzhalter passend zum Constraint wählen

## 8. Nicht gegen zugewiesene Werte geprüft

- `TIME`-Bereiche und `SETTINGS`
- `CONSTRAINED BY`, `CONTAINING`, `ENCODED BY`
- Verweise auf eigene Typen
- `\N{...}` und `{Referenz}` innerhalb von `PATTERN`

## 9. Highlighting und Completion

- Neue Schlüsselwörter als `KEYWORD`; neuer Schlüssel `ASN1_OPERATOR` samt Farbeinstellungsseite
- In Klammern nur zum Typ passende Constraint-Schlüsselwörter vorschlagen
- `UNION`, `INTERSECTION`, `EXCEPT` hinter Elementen; `MAX` hinter `..`
- `SIZE` hinter `SEQUENCE`/`SET`; `PRESENT`/`ABSENT`/`OPTIONAL` und Namen in `WITH COMPONENTS`
- Typen hinter `INCLUDES`/`CONTAINING`; spezielle Werte bei `REAL`
- `OPTIONAL`/`DEFAULT` und Wertvorschläge auch hinter Constraints
- Meldungen und Typtexte in `PluginBundle.properties`

## 10. Tests

- Lexer-, Highlighter- und Parsertests für jede neue Regel
- Jedes Präfix eines Beispiels, leere Klammer, Ende im Kommentar parst ohne Ausnahme
- `AsnCompleteSyntax.asn` um jede neue Syntax erweitern, ohne Fehler
- Annotator-Tests: je Art passender und unpassender Typ
- Annotator-Tests: gültige und ungültige Werte, Referenzen, Zyklen
- Completion-, Referenz- und Umbenennen-Tests
- KDoc für jede Testmethode, Skill `testing` beachten

## 11. Dokumentation und Abschluss

- `README.md` Implementation Status, Skill `readme`
- Neue Seite `docs/docs/constraints.md`, `mkdocs.yml`, `builtin-types.md`, Skill `mkdocs`
- Feature-Liste in `plugin.xml` und `CHANGELOG.md` unter `[UNRELEASED]`
- Plan nach `.claude/plans/Constraints.md` kopieren, alle Dateien per `git add`
- Gradle `build` über einen Agenten ausführen, kein `verifyPlugin`
