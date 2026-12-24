# Plan: Object-Set-Zuweisung (X.681, Klausel 12)

## 1. Grammatik und Erkennung

* `AsnParserUtil.isObjectSetAssignmentStart`: Guard `UPPER_REFERENCE UPPER_REFERENCE ASSIGN LBRACE`, zweites Wort ist eine deklarierte Klasse
* Erkennung nach Token-Typ des Namens: Großanfang ist Object Set, Kleinanfang bleibt Objekt (`isObjectAssignmentStart`)
* `AsnGrammar.bnf`: `assignment` um `(&<<isObjectSetAssignmentStart>> objectSetAssignment)` hinter dem Objekt-Guard erweitern
* `objectSetAssignment ::= UPPER_REFERENCE definedClass ASSIGN objectSetBody` mit `pin=3`, Mixin und `NameOwner` wie bei Objekten
* `definedClass` der Objektzuweisung unverändert wiederverwenden
* `objectSetBody ::= LBRACE objectSetItem* RBRACE` mit `pin=1`, `extraRoot=true`, ohne `recoverWhile`
* `objectSetItem`: `objectSetElementRef`, `objectSetOperator`, `ELLIPSIS`, `COMMA`, geschachtelte Klammer, Junk; flach und tolerant
* `objectSetOperator ::= PIPE | UNION_KEYWORD | CARET | INTERSECTION_KEYWORD | EXCEPT_KEYWORD | ALL_KEYWORD` als eigene Rule
* Geschachteltes `{` parst als `objectBody` (Inline-Objektdefinition) oder als `objectSetBody`; runde Klammern `( ... )` gruppieren
* `isAssignmentAhead` um `UPPER_REFERENCE UPPER_REFERENCE ASSIGN` erweitern; Rules in `name(...)` und `consumeTokenMethod` eintragen

## 2. PSI und Support (Modul `language`)

* Neue `AsnObjectSetAssignmentMixin` und `AsnObjectSetAssignmentNameOwner` (`PsiNameIdentifierOwner`, Name ist `UPPER_REFERENCE`)
* Neue `AsnObjectSetElementRefMixin` für `objectSetElementRef ::= IDENTIFIER | UPPER_REFERENCE`, unabhängig von der Schreibweise
* Neue `AsnObjectSetSupport`: `objectSetAssignmentByName`, `nameOf`, `bodyOf`, `definedClassOf`, `classOf`, `elementsOf`
* `AsnObjectSetSupport.resolveElement`: Element löst auf Objektzuweisung oder Object-Set-Zuweisung des Moduls auf
* `AsnObjectSetSupport.classOfElement`: Klasse eines aufgelösten Elements für den Klassenvergleich
* `AsnObjectSupport.classOfDefinedClass` und `classAssignmentByName` für die Klasse des Sets wiederverwenden
* `AsnTypeIndex` prüfen: Set wird bereits als Wertzuweisung übersprungen, Typ-Ende davor bleibt unverändert; Test ergänzen

## 3. Referenzen

* Neue `AsnObjectSetElementReference`: löst auf Objekt oder Set auf, Rename ersetzt das Blatt, Strg+Klick und Find Usages
* `AsnReferenceContributor`: Provider für `objectSetElementRef` registrieren
* `AsnDefinedClassReference` gilt auch für die Klasse einer Set-Zuweisung; Rename der Klasse zieht Sets nach
* Rename eines Objekts oder Sets ändert alle Elementreferenzen in Sets mit
* Unaufgelöste Elemente werden als `UNRESOLVED_REFERENCE` markiert
* `AsnRefactoringSupportProvider` und Rename-Handler für den Set-Namen prüfen

## 4. Annotatoren

* Neuer `AsnObjectSetAnnotator`, registriert in `asn-1-language.xml`; Texte in `AsnBundle.properties` mit `.family`
* Klasse unbekannt oder kein Klassenname: Fehler, wie `annotator.object.class-unknown`
* Name doppelt: `AsnAnnotator.checkModuleBodyDuplicates` fasst Set, Typ- und Klassenzuweisung im Namensraum der Großnamen zusammen
* Element unbekannt oder weder Objekt noch Set (z. B. Wertzuweisung, Typ): Fehler am Element
* Element hat eine andere Klasse als das Set: Fehler am Element
* Set verweist direkt oder über andere Sets auf sich selbst: Fehler
* Operator ohne linken oder rechten Operanden, zwei Operatoren hintereinander, `EXCEPT` ohne Operand: Fehler am Operator
* `...` mehrfach, `,` ohne `...`, `...` ohne umgebendes Komma, leerer Körper `{}`: Fehler laut `ObjectSetSpec`
* Ungenutztes Set: Weak Warning, ausgegraut, `AsnRemoveUnusedDeclarationFix` wiederverwenden (zählt Verwendungen in anderen Sets)
* `AsnAnnotator.checkNameSpelling` und `checkTypeAssignmentName` um Set-Zuweisung ergänzen

## 5. Highlighting

* Neuer Key `ASN1_OBJECT_SET_NAME` in `AsnSyntaxHighlighter`, Fallback `OBJECT_NAME`
* `ASN1.xml` und `ASN1Darcula.xml`: Highlighting wie Objektdefinition (gleiche Farbe, kursiv), zusätzlich fett (`FONT_TYPE=3`)
* Gilt für Deklaration und Referenzen des Sets; Objekte bleiben unverändert nur kursiv
* `AsnAnnotator`: `UPPER_REFERENCE` unter Set-Zuweisung mit `OBJECT_SET_NAME` färben
* `AsnNameHighlightingAnnotator.keyOfReference`: aufgelöstes Set übernimmt `OBJECT_SET_NAME`, aufgelöstes Objekt `OBJECT_NAME`
* `AsnColorSettingsPage`: Descriptor, `DEMO_TEXT`, Tag-Map, Bundle-Eintrag `color-settings.object-set-name`
* Klassenname im Set wie Klassenname der Objektzuweisung färben

## 6. Completion

* Klassenposition hinter großem Namen in `ObjectProvider.addClasses`: Klassen des Moduls anbieten
* Neuer `ObjectSetProvider` im `AsnCompletionContributor`, Position innerhalb `objectSetBody`, vor den stoppenden Providern
* Am Anfang und hinter einem Operator: Objekte und Sets derselben Klasse anbieten, eigener Name ausgenommen
* Hinter einem Element: `|`, `UNION`, `^`, `INTERSECTION`, `EXCEPT` und, solange noch nicht vorhanden, `, ...`
* Am Anfang des Körpers zusätzlich `...` anbieten; Typtext und Icon je Objekt oder Set
* Wiederholte Elemente bleiben gültig und werden ohne Rotfärbung angeboten

## 7. Folding und Formatierung

* `AsnFoldingBuilder`: `objectSetBody` falten wie der Körper einer Objektdefinition in der Notation `WITH SYNTAX`, nur bei mindestens zwei Zeilen
* Platzhalter zeigt den Inhalt in einer Zeile, wie ihn der Formatter bei erzwungener Einzeiligkeit schreibt (`{ read | write }`)
* Passt die Zeile nicht vor den rechten Rand des Code-Styles, kürzen hinter dem letzten passenden Wort mit Ellipse (`{ read |...}`)
* Passt nicht einmal das erste Wort, zeigt der Platzhalter nur die Ellipse; Standard aufgeklappt
* Platzhalter-Logik (`objectPlaceholder`) mit dem Objektkörper teilen, keine zweite Implementierung; `AsnObjectSetFoldingTest` mit Randfällen
* `AsnFormattingBlock`: Set-Zuweisung in `isAssignment` aufnehmen, Leerzeilen wie bei Objekten
* `objectSetBody`: Einzug wie `objectBody`, Operatoren mit Leerzeichen, Umbruch vor dem Operator, Folgezeile eingerückt
* `...` und Kommas im Set wie in Constraints setzen
* `AsnFormatted.asn` und `AsnUnformatted.asn` um Sets erweitern; Idempotenz sichern

## 7a. Code-Style-Optionen für Object Sets

* Neue `AsnListGroup.OBJECT_SET` in `AsnCodeStyleOptions`, Bereich `AsnListSection.OBJECTS`, Titel `codestyle.list-group.object-set`
* Standard `AsnListWrap.WRAP_IF_LONG`: alles in einer Zeile, solange es vor den rechten Rand passt; Anzahl-Standard 3
* Wie bei allen Strukturen wählbar: eine Zeile, umbrechen wenn zu lang, immer umbrechen, umbrechen über Elementanzahl
* Elementanzahl zählt die Operanden des Sets (Objekte, Sets, Inline-Objekte), nicht Operatoren und `...`
* `AsnCodeStyleSettings`: Felder `OBJECT_SET_WRAP` und `OBJECT_SET_WRAP_COUNT` mit KDoc, Zuordnung in den `when`-Zweigen der Gruppen
* `AsnFormattingOptions`: Gruppe in die Layout-Map aufnehmen; `AsnFormattingBlock` liest sie für `objectSetBody`
* `AsnStructuresCodeStylePanel` zeigt die Gruppe automatisch im Bereich Objekte; Vorschautext um ein Set ergänzen
* `AsnLanguageCodeStyleSettingsProvider`: Demo-Text um ein Set ergänzen; Bundle-Schlüssel in `AsnBundle.properties`
* Eigene Option getrennt von `OBJECT_RAW` und `OBJECT_SYNTAX`, ohne Spaltenausrichtung
* Tests: `AsnCodeStyleSettingsTest`, `AsnStructuresCodeStylePanelTest`, Formatter-Matrix aus Layout, Zähler, Randbreite und Idempotenz

## 8. Icons (Modul `resources`)

* Neues Icon `object-set`: `asn1-object-set.svg` und `asn1-object-set_dark.svg` nach Skill `icons`
* Erstellung über den Agenten `Icons`
* `AsnIcons.OBJECT_SET` mit KDoc, `AsnIconsTest` erweitern

## 9. Struktur, Breadcrumbs, Sticky Lines (Modul `plugin`)

* `AsnStructureKind.OBJECT_SET` mit Icon `AsnIcons.OBJECT_SET` in `AsnStructureKinds`
* `AsnStructureNode`: Set-Zuweisung als Knoten `Name : KLASSE`, Kinder sind die Elemente
* `AsnStructureViewModel.getSuitableClasses` um `AsnObjectSetAssignment` ergänzen
* `AsnBreadcrumbsProvider`: Label, Kind und Tooltip; Pfad Modul, Set
* `acceptStickyElement`: Set nicht anheften

## 10. Tests

* `AsnCompleteSyntax.asn`: Sets mit Objekten, Sets, `|`, `UNION`, `^`, `INTERSECTION`, `EXCEPT`, `ALL EXCEPT`, `...`, Inline-Objekt
* `AsnSemanticErrors.asn`: je neue Bundle-Meldung ein Fehlerfall, der den Parser nie zu Fehlerelementen führt
* Neuer `AsnObjectSetAssignmentParserTest`: jedes Präfix, leere Datei, nur Kommentar, `{`, Zeichen-für-Zeichen-Eingabe
* Abgrenzung: Groß- und Kleinanfang trennen Set und Objekt; Typzuweisung davor und Zuweisung danach bleiben unberührt
* `AsnObjectSetAnnotatorTest`: Matrix aus Operator, Operand, Klasse, Erweiterung, Selbstverweis
* Referenztests: Element auf Objekt und Set, Klasse, Rename aller Seiten, Find Usages, ungenutztes Set
* Completion-, Folding-, Formatter-, Highlighting- und `AsnColorSettingsPageTest` erweitern
* Plugin-Tests: Struktur, Breadcrumbs, Sticky Lines, Robustheit; Icons-Test
* Jede Testmethode mit KDoc nach Schema `Use case` / `Expected`

## 11. Dokumentation

* Neue Seite `docs/docs/object-set-assignment.md`; `mkdocs.yml` und `index.md` ergänzen
* `object-assignment.md`, Farbseite, Struktur, Breadcrumbs, Folding ergänzen; `formatting.md` um Abschnitt Object Sets mit Option und Standard
* `README.md`: Feature-Bullet, Implementation-Status-Zeile "Information object sets" von Planned auf Implemented, Datum anpassen
* `plugin.xml`: Feature-Liste um Object Sets erweitern
* `CHANGELOG.md`: Einträge unter `[UNRELEASED]`
* Skill `parser`: Erkennung von Set und Objekt nach Namensanfang als bewusste Ausnahme notieren
* KDoc für alle neuen public Member

## 12. Nicht enthalten

* Parametrisierte Object Sets und `ObjectSetFromObjects` (`Obj.&Field`)
* Class-Felder der Art Objekt und Object Set, Verwendung in Table Constraints (X.682)

## 13. Build und Git

* Gradle `build` über genau einen Agenten ausführen; `verifyPlugin` nie; Fehler beheben bis grün
* Pro Datei genau ein Schreibvorgang
* Plan nach `.claude/plans/ObjectSetAssignment.md` kopieren
* Dateien einzeln mit `git add <Pfad>` stagen, vorher `git status`; kein Commit, kein Push
