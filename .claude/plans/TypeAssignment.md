# Plan: Typzuweisung (Type Assignment, X.680 Klausel 16.1)

## Abgrenzung

- Nur `Name ::= Type` im selben Modul; parametrisierte Typen, IMPORTS/EXPORTS und `Modul.Typ` sind nicht Teil.
- Es gibt keinen Export: jede nicht referenzierte Typzuweisung gilt als unused (Entscheidung des Benutzers).
- Die Typauflösung ist rekursiv über beliebig viele Ebenen; die 5 Ebenen sind nur ein expliziter Test.
- Es entsteht kein zweiter Typ-Parser: `typeAssignment` verwendet die bestehende Regel `typeNotation` unverändert.

## 1 Grammatik (`language/src/main/resources/parsing/AsnGrammar.bnf`)

- `assignment ::= valueAssignment | typeAssignment | assignmentJunk` ergänzen, Kommentare je Regel mit Verweis auf X.680 16.1.
- `typeAssignment ::= UPPER_REFERENCE ASSIGN <<inTypeAssignment typeNotation>>` mit `pin=2`, Mixin `AsnTypeAssignmentMixin`, Interface `AsnTypeAssignmentNameOwner`.
- `name("typeAssignment")` und Fehlertexte ergänzen; ein fehlender Typ hinter `::=` wird lokal gemeldet, Getipptes bleibt im Baum.
- `typeNotationPhrase` wird zu Wörtern: `typeWord ::= builtinTypeWord | definedType`; `NULL_KEYWORD` bleibt Builtin-Wort.
- Neue Regel `definedType ::= UPPER_REFERENCE` mit Mixin `AsnDefinedTypeMixin`, analog `definedValue`.
- `AsnParserUtil.isBuiltinTypeWord`: Wort kommt in einer Phrase von `AsnBuiltinType` vor; alles andere wird `definedType`.
- `AsnParserUtil.inTypeAssignment(builder, level, parser)`: setzt Zustand im Builder und stellt ihn in `finally` wieder her.
- `AsnParserUtil.isTypeWordAllowed`: in einer Typzuweisung beendet `UPPER_REFERENCE ASSIGN` die Phrase (Name der nächsten Zuweisung).
- `isBehindValueAssignmentType` und zugehörige Kommentare anpassen: Komponenten einer Typzuweisung sind nicht mehr „nicht unterstützt“.
- Generierte Parser-/PSI-Klassen über den bestehenden Gradle-Lauf erzeugen, nicht von Hand ändern.

## 2 Token-Ebene des Parsers (`AsnExpectedTypeScanner.kt`, `AsnParserUtil.kt`)

- Neue Klasse `AsnTypeIndex`: lext den Modultext einmal, ordnet Typnamen die Tokens ihrer rechten Seite zu.
- Der Index umfasst nur das Modul um die Position (nächstes `BEGIN` davor bis `END` danach).
- Die rechte Seite endet vor `Name ::=`, vor einem Wertzuweisungsnamen oder `END`; Klammern und Tags werden balanciert übersprungen.
- `AsnPrecedingTokens` trägt den Index lazy; `of(builder)` nutzt `originalText` (pro Builder gecacht), `of(position)` den Dateitext.
- `ScannedType` hält seine eigene Token-Quelle; `entries` und `memberType` lesen daraus statt aus den Eingabe-Tokens.
- `typeStartingAt`: ein Einzelwort ohne Builtin-Phrase wird über den Index aufgelöst, iterativ, mit Besucher-Menge gegen Zyklen.
- `typeOfValueAt`: das `::=` einer Typzuweisung (Name hinter Typlauf ohne führenden `IDENTIFIER`, auch hinter `SET OF name`) liefert keinen Wertetyp.
- Dadurch entscheidet `isValueListStart`/`isNamedValueListStart` auch für `x MyList ::= { 1, 2 }` richtig, ohne PSI.

## 3 PSI und Typauflösung (`language.parser.psi`)

- `AsnTypeAssignmentSupport`: `typeAssignmentsOf`, `nameOf`, `typeAssignmentByName`, `typeNotationOf`, analog `AsnDefinedValueSupport`.
- `AsnTypeResolver.resolve(typeNotation)`: folgt `definedType`-Ketten iterativ; Ergebnis mit Status (aufgelöst, unaufgelöst, Zyklus), Ziel und Kette.
- `AsnTypeResolver.effective(typeNotation)`: die `typeNotation` am Kettenende, die Builtin-Phrase und Listen trägt; sonst die Eingabe selbst.
- Ergebnisse pro `typeNotation` über `CachedValuesManager` und `PsiModificationTracker` cachen.
- `AsnTypeResolver.writtenTypeOf`: Builtin-Phrase oder Name des Typverweises, für Struktur-Ansicht, Breadcrumb-Tooltip und Meldungen.
- `AsnTypeResolver.constraintsAlongChain`: Constraints aller Kettenglieder für die Wertprüfung gegen Constraints.
- `AsnBuiltinType.typeTokensOf`/`phraseOf` bleiben auf die geschriebenen Blatt-Tokens beschränkt; ein `definedType` ist kein Teil der Phrase.

## 4 Migration der bestehenden Typprüfer

- `AsnConstraintSupport.builtinTypeOf` löst über `effective`; Tags, Struktur-Ansicht, Completion und Annotator erben das.
- `AsnComponentTypeSupport.governingTypeNotation` liefert die effektive `typeNotation`: `enumeratedValueRef`, `namedValueRef`, `choiceValueRef`, `namedBitValueRef` lösen durch Ketten.
- `AsnCollectionTypeSupport.elementTypeNotationOf` und `namedElementOf` lösen ihre Eingabe zuerst auf.
- `AsnConstraintSupport.governorOfType`, `componentTypeListOf` und `AsnConstraintEvaluator` arbeiten auf dem effektiven Typ samt Kettenconstraints.
- `AsnAnnotator.checkValueMatchesType`, `isCompatibleType`, `AsnDefinedValueSupport.isInteger`, `AsnEnumerationSupport.isOwnerEnumerated`, `AsnNamedBitSupport.isOwnerBitString` lösen auf.
- `AsnValueEvaluator`, `AsnDefaultValueSupport` und `AsnAddMissingMandatoryComponentsFix` verwenden den effektiven Typ.
- `AsnTagSupport.tagsOfType`, `automaticModeOf`, `isUntaggedChoiceBehind`: ein Verweis ohne eigenes Tag übernimmt Ziel-Tags; Zyklus ergibt `null`.
- `AsnTagEditing` (`UPPER_REFERENCE` unter `TYPE_NOTATION`) auf `definedType` anpassen; `AsnTagDefaultRewriter` auf Tags in Typzuweisungen prüfen.
- `AsnCompletionContributor.isComponentOptionalityPosition` und `isTypePosition` kennen `definedType` als Typwort.

## 5 Referenzen und Umbenennen

- `AsnDefinedTypeReference`: `resolve` liefert die Typzuweisung gleichen Namens im selben Modul, `getVariants` alle Typnamen, `handleElementRename`.
- `AsnTypeAssignmentMixin`: `PsiNameIdentifierOwner`, Name ist das erste `UPPER_REFERENCE` direkt unter der Typzuweisung.
- `AsnReferenceContributor`: `AsnDefinedType` registrieren.
- Umbenennen der Typzuweisung ändert alle Typverweise; Umbenennen eines Verweises ändert die Typzuweisung.
- Eine Typzuweisung, die auf sich selbst zeigt, löst auf, wird aber als Zyklus gemeldet.

## 6 Highlighting und Annotator

- `AsnSyntaxHighlighter.TYPE_NAME` (Fallback `CLASS_NAME`, wie eine Java-Klasse); Name der Typzuweisung und jeder aufgelöste Typverweis nutzen ihn.
- `AsnColorSettingsPage`: Eintrag, Demo-Tag und Bundle-Schlüssel `color-settings.type-name`.
- Nicht auflösbarer `definedType`: rote Buchstaben (`UNRESOLVED_REFERENCE`), analog `checkDefinedValue`; nicht als Typ gefärbt.
- Rot unterstrichener Fehler: zyklische Kette (alle Beteiligten), Typname gleich einem Builtin-Typ, doppelter Typname im Modul.
- `checkBuiltinType` färbt nur geschriebene Builtin-Wörter als Keyword; ein `definedType` bekommt nie Keyword-Farbe.
- `AsnNameHighlightingAnnotator`: Verweise auf Komponenten, Items und Bits einer Kette färben wie ihre Deklaration.
- `checkEnumeratedHasItemList` und `checkChoiceHasComponents` gelten unverändert für `X ::= ENUMERATED`/`CHOICE`.
- Wertprüfung: `x TypeE ::= 5` meldet Typkonflikt über die Kette, bleibt still bei unaufgelöstem Typ.
- Neue Meldungen in `resources/src/main/resources/messages/AsnBundle.properties`.

## 7 Unused-Prüfung

- Typzuweisung ohne Typverweis im Modul: `WEAK_WARNING` mit `AsnRemoveUnusedDeclarationFix` auf dem Namen.
- `enclosingValueAssignment` wird zu `enclosingAssignment` (Wert- oder Typzuweisung).
- Items, Komponenten und Named Bits einer Typzuweisung gelten als benutzt, wenn ein Wert im Modul sie über die Kette referenziert.
- Der Suchbereich für Items, Komponenten und Bits einer Typzuweisung ist der gesamte Modul-Body.
- `AsnRemoveUnusedDeclarationFix` entfernt auch eine Typzuweisung ohne Komma-Nachbarn; KDoc anpassen.
- `checkModuleBodyDuplicates` prüft Typnamen getrennt von Wertnamen.

## 8 Completion (`AsnCompletionContributor.kt`)

- `BuiltinTypeProvider` bietet zusätzlich die Typnamen des Moduls an jeder Typposition an, mit eigenem Typtext und Typ-Icon.
- Typposition umfasst auch `Name ::= <caret>`, Elementtyp hinter `OF`, Komponententyp, hinter Tag und `INCLUDES`/`CONTAINING`.
- `isTypePosition` erkennt `Name ::=` im Body auch im kaputten Baum (nur Tokens).
- Die gerade geschriebene Typzuweisung wird nicht als eigener Verweis angeboten.
- `ValueProvider`: Enumeration-Items, `CHOICE`-Alternativen, Komponenten, Named Bits und Literale über aufgelöste Typen (`AsnExpectedType` aus dem Index).
- `fits` und `declaredNamesOf` vergleichen über effektive Typen; Wertzuweisungen mit Typverweis werden passend angeboten.
- `ComponentOptionalityProvider` bietet `OPTIONAL`/`DEFAULT` auch hinter einem `definedType`-Komponententyp an.

## 9 Plugin-Modul: neues Icon, Struktur-Ansicht, Breadcrumbs, Sticky Header

- Neues Icon `asn1-type.svg` über Skill `icons` und Agent `Icons`; `AsnIcons.TYPE` im Modul `resources`, auch Dark-Variante.
- Jede Typzuweisung zeigt immer `AsnIcons.TYPE`, unabhängig von ihrem aufgelösten Typ; Komponenten behalten ihre Struktur-Icons.
- `AsnStructureKind.TYPE` mit Icon-Zuordnung in `AsnStructureNode`, `AsnBreadcrumbsProvider` und `AsnStructureViewElement`.
- `AsnStructureNode`: Kinder des Moduls sind Wert- und Typzuweisungen in Dateireihenfolge; Name aus `UPPER_REFERENCE`.
- Der Typ-Teil des Labels nutzt `AsnTypeResolver.writtenTypeOf`; Komponenten- und Elementknoten kommen aus dem effektiven Typ.
- `AsnBreadcrumbsProvider`: `TYPE_ASSIGNMENT` für Label, Icon, Tooltip, `acceptElement` und Container-Logik.
- Sticky Header (`AsnStickyLines`-Quelle) nehmen Typzuweisungen mit Icon und Label auf; Struktur-Optionen wirken wie bei Wertzuweisungen.
- `AsnStructureViewModel`: `AsnTypeAssignment` in die Elementklassen; `AsnStructureProblems` markiert Fehler an Typzuweisungen.

## 10 Editor-Features 1:1 für Typzuweisungen (`language.feature`)

- `AsnFormattingBlock`: `bodySpacing`, `structureSpacing`, `assignmentAt`, `typeListGroup` behandeln `TYPE_ASSIGNMENT` wie `VALUE_ASSIGNMENT`.
- Jede Typzuweisung beginnt in eigener Zeile mit einem Einzug; Leerzeilen um Strukturen, Listen-Umbruch, Klammer- und Operator-Leerzeichen identisch.
- `AsnFormattingBlock`-KDoc und Texte der Code-Style-Panels („value assignment“) auf „assignment“ erweitern.
- `AsnFoldingBuilder` ist elementtyp-basiert: Regionen für Komponentenlisten, Content-Listen und Constraints in Typzuweisungen per Test absichern.
- Tag-Modus-Inlay-Hints (geschrieben, automatisch, Modul-Default) und Tag-Intentionen wirken in Typzuweisungen.
- `AsnTagDefaultRewriter` und Dialog ändern auch Tags in Typzuweisungen.
- Brace Matcher, Quote Handler, Commenter, Inspektionen des Moduls: unverändert, nur per Test auf Typzuweisungen geprüft.
- OID-Annotator und OID-Inlays: Wert einer Wertzuweisung mit Typverweis auf `OBJECT IDENTIFIER` funktioniert über die Kette.

## 11 Dokumentation

- `CHANGELOG.md`: Eintrag unter `[UNRELEASED]`, sichtbare Änderungen (Typzuweisung, Verweise, Completion, Highlighting, Unused, Icon).
- `README.md`: Feature-Bullet und Zeilen der Implementation-Status-Tabelle (Skill `readme`).
- `plugin/src/main/resources/META-INF/plugin.xml`: Feature-Liste ergänzen.
- `docs/docs/type-assignment.md` neu, `mkdocs.yml`-Navigation ergänzen (Skill `mkdocs`).
- `docs/docs/module-definition.md`, `formatting.md`, `breadcrumbs.md`, `index.md`, `builtin-types.md`: Texte und Farbtabelle anpassen.
- KDoc für jedes neue öffentliche Mitglied, KDoc mit Use-Case für jede Testmethode.

## 12 Pflicht-Testmatrix (jeweils mindestens für Typzuweisungen)

- Highlighting: Name, Typverweis, Builtin-Keywords, unaufgelöst rot, Items/Komponenten/Bits über Ketten; `AsnSyntaxHighlighterTest`, `AsnNameHighlightingAnnotatorTest`, `AsnColorSettingsPageTest`.
- Annotator-Prüfung: Wertkonflikt über Ketten, Zyklus, Duplikat, Builtin-Name, Unused, `ENUMERATED`/`CHOICE` leer; `AsnAnnotatorTest`.
- Auto Completion: Typnamen an allen Typpositionen, Werte, Items, Komponenten, `OPTIONAL`/`DEFAULT`, Tag-Klassen, Constraint-Schlüsselwörter; `AsnCompletionContributorTest` und Spezialtests.
- Referencing: Auflösen, Umbenennen in beide Richtungen, Varianten, Vorwärtsverweis, Ketten bis 5 Ebenen; `AsnDefinedTypeReferenceTest` und bestehende Referenztests.
- Folding: Modul, Komponentenliste, Item-/Bit-Listen mit Inhalt, Constraints, verschachtelt; `AsnFoldingBuilderTest`, `AsnFoldingRobustnessIT`.
- Formatting: Äquivalenz Wert- zu Typzuweisung für jede Typart und Option, Dateitest, Tags, Robustheit; `AsnFormatterTest`, `AsnFormatterFileTest`, `AsnFormatterTagTest`, `AsnFormatterRobustnessIT`.
- Inlay Hints: Tag-Modus geschrieben, automatisch und Modul-Default in Typzuweisungen samt Aktionshandler; `AsnTagModeInlayHintsProviderTest`, `AsnTagModeInlayActionHandlerTest`.
- `DEFAULT`/`OPTIONAL` + Typerkennung: Komponente mit Typverweis, `DEFAULT`-Wert gegen aufgelösten Typ (5 Ebenen), `OPTIONAL` in `CHOICE` verboten, Pflichtkomponenten-Quickfix; `AsnComponentTypeListTest`, `AsnAddMissingMandatoryComponentsFixTest`.
- Tagging: Tags auf Typzuweisung und Typverweis, `IMPLICIT`/`EXPLICIT`/Default, automatische Tags, Duplikate, Tag-Intentionen, Default-Wechsel; `AsnTaggedTypeTest`, `AsnTagAnnotatorTest`, `AsnTagIntentionsTest`, `AsnTagDefaultRewriterTest`.
- Constraints: alle Constraint-Arten auf Typzuweisung und über Ketten (`TypeA ::= INTEGER (1..5)`, `x TypeB ::= 9`), Anwendbarkeit, Evaluator; `AsnConstraintParserTest`, `AsnConstraintAnnotatorTest`, `AsnConstraintApplicabilityTest`, `AsnConstraintRobustnessIT`.

## 13 Tests: Parser und Auflösung (Package-Spiegel unter `language/src/test`)

- `AsnCompleteSyntax.asn` um Typzuweisungen aller Arten ergänzen (einfach, Constraint, Tag, SEQUENCE, SET, CHOICE, ENUMERATED, BIT STRING, `SEQUENCE OF`, Verweis).
- `parser/AsnTypeAssignmentParserTest`: jede Typart, mehrere Typzuweisungen ohne Trenner, `TypeA ::= INTEGER TypeB ::= TypeA`.
- `AsnParserRobustnessTest`: jedes Präfix und Suffix jeder Typzuweisung; leer, nur Name, nur `::=`, Kommentar, offene Klammer.
- `parser/AsnTypeResolverTest`: Ketten mit 1 bis 5 Ebenen (`TypeA ::= INTEGER`, `TypeB ::= TypeA` bis `TypeE ::= TypeD`) lösen auf `INTEGER` auf.
- Dieselbe 5-Ebenen-Kette für ENUMERATED, SEQUENCE, SET, CHOICE, BIT STRING, `SEQUENCE OF`, OBJECT IDENTIFIER, Strings, Tags und Constraints.
- Zyklen (`A ::= B`, `B ::= A`, `A ::= A`), unaufgelöstes Kettenende und Vorwärtsverweise (Verwendung vor Deklaration).
- Tiefe Kette mit 200 Gliedern ohne Stack-Überlauf; Ergebnis nach einer Änderung neu berechnet (Cache).
- `AsnExpectedTypeScannerTest`: Typ eines Wertes über Typverweis, Vorwärtsverweis, Zyklus, mehrere Module in einer Datei.
- Wertparser mit Typverweis: `{ 1, 2 }`, `{ age 42 }`, `{ a, b }`, `telephone: "1"` über 5 Ebenen als richtige Wertform erkannt.

## 14 Tests: Plugin-Modul und weitere Editor-Features

- Plugin: `AsnStructureViewTest`, `AsnStructureNodeTest`, `AsnBreadcrumbsProviderTest`, `AsnStickyLinesTest`: Typzuweisung zeigt `AsnIcons.TYPE` (Struktur, Breadcrumb, Sticky Header).
- Plugin: `AsnStructureProblemsTest` und `AsnStructureRobustnessTest` mit unvollständigen Typzuweisungen und Ketten.
- `AsnIconsTest` und `PluginIconTest` für das neue Icon (Hell und Dunkel).
- `AsnBraceMatcherTest`, `AsnQuoteHandlerTest`, `AsnCommenterTest` mit Typzuweisungen.
- Matrix-Test für jede Nutzerwahl: jede Typposition gegen jede Typart, jede Wertposition gegen jede Kettenlänge.

## 15 Build und Git

- Gradle-Target `build` über einen Agent ausführen, nur das Ergebnis berichten; `verifyPlugin` NICHT ausführen.
- Fehlschläge der Tests zuerst beheben, bevor etwas als fertig gemeldet wird.
- Plan nach `.claude/plans/TypeAssignment.md` kopieren; vor der Abschlussmeldung `git status` prüfen und jede berührte Datei per `git add <Pfad>` stagen.
- Keine Commits, Pushes oder sonstige Git-Server-Aktionen.

## 16 Status

Stand: 2026-12-15, Build 3 grün: `resources` 6, `language` 918, `plugin` 106 Tests, keine Fehlschläge.

### Erledigt

- Grammatik, Parser, `AsnTypeIndex`, PSI (`AsnTypeAssignmentMixin`, `AsnDefinedTypeMixin`), `AsnTypeResolver` (Abschnitte 1 bis 3).
- Migration der Typprüfer auf den Resolver: Constraints, Komponenten, Collections, Tags, Defaults, Annotator (Abschnitt 4).
- `AsnDefinedTypeReference`, Umbenennen, Highlighting `TYPE_NAME`, Farbseite, Annotator-Meldungen, Unused-Prüfung (Abschnitte 5 bis 7).
- Completion für Typnamen und Werte über Ketten (Abschnitt 8).
- Neues Icon `AsnIcons.TYPE` (hell und dunkel), Struktur-Ansicht, Breadcrumbs, Sticky Lines (Abschnitt 9).
- Formatter, Folding, Inlay Hints für Typzuweisungen (Abschnitt 10).
- Doku: `CHANGELOG.md`, `README.md`, `plugin.xml`, MkDocs inklusive `type-assignment.md` (Abschnitt 11).
- Build 1: Kompilierung erfolgreich, 835 Tests im Modul `language` mit 5 Fehlschlägen, `plugin` und `resources` ohne Fehlschlag.
- 4 der 5 Fehlschläge behoben: `AsnColorSettingsPageTest`, `AsnAnnotatorTest` (2 Tests), `AsnParserErrorMessageTest`.
- Fünfter Fehlschlag (`AsnCompleteSyntaxTest`) durch erweiterte `AsnCompleteSyntax.asn` behoben.
- Build 2: 9 Fehlschläge in neuen Tests (falsche Testannahmen, kein Produktionsfehler), alle behoben; Build 3 grün.
- Neue Tests geschrieben: `AsnTypeAssignmentParserTest`, `AsnTypeResolverTest`, `AsnDefinedTypeReferenceTest`, `AsnTypeAssignmentAnnotatorTest`, `AsnTypeAssignmentCompletionTest`.
- Neue Tests geschrieben: `AsnTypeAssignmentFormatterTest`, `AsnTypeAssignmentEditorTest` (Folding, Inlay Hints), `AsnTypeAssignmentEditingTest`.
- Neue Tests geschrieben: `AsnTypeAssignmentStructureTest`, `AsnTypeAssignmentStructureProblemsTest`, Erweiterung von `AsnIconsTest` und `AsnCompleteSyntaxTest`.

### Offen

- Tests der Matrix aus Abschnitt 12 prüfen: Tagging- und Constraint-Fälle bisher nur im Annotator-Test, ggf. eigene Tests in `AsnTagAnnotatorTest` und `AsnConstraintAnnotatorTest` ergänzen.
- Zusätzliche Tests: `AsnExpectedTypeScannerTest`, Wertformen über Typverweise, `AsnTagModeInlayActionHandlerTest`, `AsnAddMissingMandatoryComponentsFixTest` mit Typverweisen.
- Abschlusskontrolle: `git status`, alle berührten Dateien per `git add <Pfad>` stagen, keine Commits.

### Abweichungen

- Completion bietet am Anfang eines Komponententyps (`a <caret>`) weiterhin keine Typen an, auch keine Builtin-Typen; unverändert gelassen.
- Mehrere Dateien wurden in mehr als einem Aufruf geändert: `AsnParserUtil.kt`, `AsnExpectedTypeScanner.kt`, `AsnTagSupport.kt`, `AsnConstraintAnnotator.kt`, `AsnBundle.properties`.
- Neue Testdateien mit Nachbesserung: `AsnTypeAssignmentFormatterTest.kt`, `AsnTypeAssignmentAnnotatorTest.kt`, `AsnTypeAssignmentStructureProblemsTest.kt`.
- Dieser Status steht auf ausdrücklichen Wunsch des Benutzers im Plan, außerhalb des Plan Modes.
