# Plan: Klassenzuweisung (CLASS, Felder, WITH SYNTAX)

## 1. Lexer und Token

* `AsnLexer.flex`: Token `AMPERSAND` für `&` vor der `OTHER_SYMBOL`-Regel anlegen
* `AsnLexer.flex`: Schlüsselwörter `CLASS`, `UNIQUE`, `SYNTAX` als `CLASS_KEYWORD`, `UNIQUE_KEYWORD`, `SYNTAX_KEYWORD` ergänzen
* `WITH_KEYWORD` existiert bereits und wird wiederverwendet
* `AsnGrammar.bnf`: Neue Token in `tokens=[...]`, `bodyToken`, `valuePlaceholderToken` und Recover-Listen eintragen
* `AsnParserUtil.TOKENS_AWAITING_CONTENT` um die neuen Keywords und `AMPERSAND` erweitern
* `AsnSyntaxHighlighter`: `CLASS`, `UNIQUE`, `SYNTAX` als Keyword-Token färben
* Prüfen: `AsnTypeIndex` und `startsValueAssignmentWithWrongName` behandeln `X ::= CLASS {...}` ohne Fehlverhalten

## 2. Grammatik

* `classAssignment` vor `typeAssignment` in `assignment` einhängen, Guard: Name, `ASSIGN`, `CLASS_KEYWORD` per Lookahead
* `classAssignment ::= <<typeNameWord>> UPPER_REFERENCE ASSIGN CLASS_KEYWORD classFieldList withSyntaxClause?` mit `pin`
* `classFieldList`: `{ classField (, classField)* }` nach Muster `componentTypeList`, mit `pin`, `recoverWhile`, `noTrailingComma`
* `classField ::= AMPERSAND? Name typeNotation? UNIQUE_KEYWORD? classFieldOptionality?`; `UNIQUE` grammatisch bei jeder Feldart erlaubt
* Feldname (`IDENTIFIER` oder `UPPER_REFERENCE`) ohne `&` bleibt parsbar; Typ optional, damit fehlende Typen den Baum nicht brechen
* `classFieldOptionality`: `OPTIONAL` oder `DEFAULT` mit generischem Wert
* `withSyntaxClause ::= WITH_KEYWORD SYNTAX_KEYWORD syntaxList`; `syntaxList` ist `{ syntaxItem* }` mit `pin`
* `syntaxItem`: `syntaxGroup` (`[ syntaxItem* ]`, rekursiv), `syntaxFieldRef` (`AMPERSAND? Name`) oder `syntaxWord`
* `AsnParserUtil`: neue Guards für Feldnamen und Feldtrenner, die Tolerierung eines fehlenden `,` und `&` abdecken
* Recover-Listen: `UNIQUE_KEYWORD`, `AMPERSAND`, `LBRACKET`, `RBRACKET` als Stopp-Token berücksichtigen

## 3. PSI, Support und Referenzen (Modul `language`)

* `AsnClassAssignmentMixin` und `AsnClassFieldMixin` nach Muster `AsnTypeAssignmentMixin` mit `PsiNameIdentifierOwner`
* `AsnClassSupport`: Felder einer Klasse, Feldart (Wertfeld bei Kleinbuchstabe, Typfeld bei Großbuchstabe), `hasAmpersand`
* `AsnClassSupport`: Namen eines Feldes ohne `&` liefern; `setName` erhält ein vorhandenes `&`
* `AsnClassSupport.fieldOf(syntaxElement)`: Feld der umschließenden Gruppe oder der folgenden bzw. vorherigen Referenz ermitteln
* `syntaxFieldRef` erhält ein Mixin mit `ContributedReferenceHost`, Registrierung im `AsnReferenceContributor`
* `AsnClassFieldReference.resolve`: `syntaxFieldRef` löst auf das gleichnamige Feld der eigenen Klasse auf, mit und ohne `&`
* Navigation per Strg+Klick vom `WITH SYNTAX` zum Feld; unaufgelöste Referenz wird rot markiert
* `AsnClassFieldReference.handleElementRename` und Feld-Rename halten Feld und alle Syntax-Referenzen konsistent, `&` bleibt erhalten
* `AsnClassFieldReference.getVariants`: alle Felder der eigenen Klasse, Basis der Completion in `WITH SYNTAX`
* Klassenname teilt den Namensraum mit Typzuweisungen (Duplikatprüfung `checkModuleBodyDuplicates`)

## 4. Annotatoren und Quickfixes

* Neuer `AsnClassAnnotator`, registriert in `asn-1-language.xml`
* Feldname ohne `&`: Fehler plus `AsnAddAmpersandFix`; gilt für Felddeklaration und `WITH SYNTAX`
* Wertfeld (`&klein`) ohne Typ: Fehler; Typfeld (`&Groß`) mit Typ: Fehler plus `AsnRemoveFieldTypeFix`
* `UNIQUE` an einem Typfeld: Fehler plus `AsnRemoveUniqueFix`, der das Schlüsselwort entfernt
* Doppelter Feldname: Fehler (Muster `checkComponentTypeListDuplicates`)
* `CLASS` ohne Feldliste oder `WITH SYNTAX` ohne Liste: Fehler nach Muster `checkEnumeratedHasItemList`
* `WITH SYNTAX`: Großes Wort ohne `&`, das einem Typfeldnamen entspricht, als fehlendes `&` melden (Quickfix)
* `WITH SYNTAX`: Kleines Wort ohne `&` als fehlendes `&` melden; unbekanntes Feld ist unaufgelöste Referenz
* `checkNameSpelling`: Klassenname in `CLASS_ASSIGNMENT` verlangt Großbuchstaben, Fix `AsnCapitalizeTypeNameFix`
* Texte in `AsnBundle.properties` mit `.family`; keine Unused-Warnung für Klassen und Felder; Prüfungen ohne `!!`

## 5. Highlighting

* `AsnNameHighlightingAnnotator`: Klassenname wie Typname (`TYPE_NAME`, `CLASS_NAME`)
* Wertfeld inklusive `&` wie Java-Klassenfeld (`FIELD_NAME`, Fallback `INSTANCE_FIELD`)
* Neuer Key `ASN1_TYPE_FIELD_NAME` für Typfeld inklusive `&`, Fallback `TYPE_PARAMETER`
* Referenzen im `WITH SYNTAX` übernehmen die Farbe der aufgelösten Felddeklaration
* `AsnSyntaxHighlighter` und `AsnColorSettingsPage`: Descriptor, `DEMO_TEXT`, Tag-Map und Bundle-Eintrag ergänzen
* `ASN1.xml` und `ASN1Darcula.xml` prüfen, ob Farbdefaults nötig sind

## 6. Completion

* Hinter `::=` im Modulkörper zusätzlich `CLASS` anbieten (eigener Provider, nicht über `AsnBuiltinType`)
* Nach Wertfeldname: Builtin-Typen und Typzuweisungen anbieten (Erweiterung `isTypePosition`, `&` überspringen)
* Nach Typfeldname: keine Typen anbieten
* Nach Wertfeldtyp: `UNIQUE`, `OPTIONAL`, `DEFAULT`; nach Typfeld nur `OPTIONAL`, `DEFAULT`
* Hinter der Feldliste `WITH SYNTAX` anbieten; nach `WITH` nur `SYNTAX`
* In `WITH SYNTAX`: Felder der eigenen Klasse anbieten, Typtext Wert-/Typfeld, Icon je Feldart (Basis `getVariants`)
* Eingabe mit oder ohne `&` fügt immer `&name` bzw. `&Name` ein (`InsertHandler`), auch in verschachtelten `[ ]`-Gruppen
* `AsnExpectedTypeScanner`: `AMPERSAND` vor Namen in Klassenfeldlisten berücksichtigen (`entries`, Eltern-Erkennung)
* Optionalitäts-Position (`ComponentOptionalityProvider`) für Klassenfelder erweitern

## 7. Folding

* `AsnFoldingBuilder.structuresOf`: `AsnClassFieldList` und `AsnSyntaxList` aufnehmen, Standard aufgeklappt, Platzhalter `{...}`
* `AsnSyntaxGroup` (`[ ... ]`) als eigene Region mit eckigen Klammern, Standard aufgeklappt
* `braceRange` auf `LBRACKET` und `RBRACKET` erweitern, mindestens zwei Zeilen erforderlich
* Verschachtelte `[ ]`-Gruppen falten unabhängig voneinander

## 8. Formatierung

* Neue `AsnListGroup`: `CLASS_TYPE` (Sektion TYPES, wie `STRUCTURE_TYPE`) und `WITH_SYNTAX`; `LIST_GROUPS` ergänzen
* `AsnCodeStyleSettings`: Felder, die fünf `when`-Blöcke, Panel-Sample, Code-Samples und Bundle-Keys `codestyle.list-group.*`
* Neue Optionen für `[ ]` nach Vorbild `( )`: Space innerhalb, Space in leeren Klammern, Space davor
* `[ ]` des Tags bleibt über `tagSpacing` unverändert; neue Regel greift nur in `SYNTAX_GROUP`
* Kein Space hinter `AMPERSAND`; Leerzeilen um Klassenzuweisung wie bei Strukturtypen
* `AsnFormattingBlock`: Klammerpaar-Handling in `listSpacing` auf `[ ]` verallgemeinern, Einrückung und Enter-Verhalten wie `{ }`
* Verschachtelte Gruppen rücken nach bestehendem System ein und brechen nach `WRAP_*`-Einstellung um
* `AsnFormatted.asn` und `AsnUnformatted.asn` um Klassenbeispiele erweitern

## 9. Icons (Modul `resources`)

* Neues Icon `class` für die Klassenzuweisung, Dateien `asn1-class.svg` und `asn1-class_dark.svg`
* Neues Icon `type-field` für Typfelder, Dateien `asn1-type-field.svg` und `asn1-type-field_dark.svg`
* Wertfelder verwenden das vorhandene Icon `COMPONENT`
* Gestaltung nach Skill `icons` (16x16, Markenfarben, Gradient `asn1Border`), Delegation an Agent `Icons`
* `AsnIcons.CLASS` und `AsnIcons.TYPE_FIELD` mit KDoc ergänzen

## 10. Struktur-Ansicht, Breadcrumbs, Sticky Header (Modul `plugin`)

* `AsnStructureKind`: `CLASS` und `TYPE_FIELD` ergänzen; `icon`-`when` und `structureKindOf` anpassen
* `AsnStructureNode`: Klassenzuweisung als Zuweisung mit Kind `CLASS`; Kinder sind die Felder, aufklappbar
* Feldzeile: Name mit `&`, ` : Typ`, `UNIQUE`/`OPTIONAL`/`DEFAULT` nach Option Attribute
* Neuer `AsnStructurePartKind.SYNTAX`, grau dargestellt: Synonym aus `WITH SYNTAX`, z. B. `[NAME &name]`
* `AsnClassSupport.syntaxOf(field)`: umschließende Gruppe, sonst Literalwörter vor der Referenz samt Referenz; `WITH SYNTAX` ist kein eigener Knoten
* `AsnStructureViewModel.getSuitableClasses`: Klassenzuweisung und Klassenfeld ergänzen
* Caret in `WITH SYNTAX`: Structure View selektiert über `fieldOf` das zugehörige Feld der Klasse
* `AsnBreadcrumbsProvider.getParent`: Elemente in `WITH SYNTAX` auf das zugehörige Feld umleiten; Pfad Modul, Klasse, Feld
* `labelOf`, `kindOf`, Tooltip für Klasse und Feld; `WITH SYNTAX` und `[ ]` erzeugen keinen eigenen Crumb
* `acceptStickyElement`: nur `CLASS`; Felder und `WITH SYNTAX` nicht anheften

## 11. Tests

* Parser-Test `AsnClassAssignmentParserTest`: jeder Präfix, jedes Suffix, leere Datei, nur Kommentar, `{`, Text endet im Kommentar
* Parser: Feld ohne `&`, ohne Typ, falsche Schreibweise, verschachtelte Gruppen; Baum bleibt vollständig, nur Annotator meldet
* `AsnCompleteSyntax.asn`: Klasse mit allen Feldarten, `UNIQUE`, `OPTIONAL`, `DEFAULT`, `WITH SYNTAX` und geschachtelten `[ ]`
* `AsnLexerTest` und `AsnSyntaxHighlighterTest`: `&`, `CLASS`, `UNIQUE`, `SYNTAX`; bestehende `OTHER_SYMBOL`-Tests anpassen
* Annotator- und Quickfix-Tests mit Matrix aus Feldart, `&` vorhanden/fehlend, Typ vorhanden/fehlend, `UNIQUE` inklusive Entfernen-Fix
* Completion- und Referenztests: Auflösung, Rename, Variants, Groß-/Kleinschreibung, `WITH SYNTAX`-Felder, mit und ohne `&`
* Folding-Test, Erweiterung `AsnFoldingRobustnessIT`; Formatter-Tests, `AsnFormatterFileTest`, Idempotenz, Optionen für `[ ]`
* `plugin`: Struktur-, Breadcrumbs-, Sticky-Lines-, Robustheitstests inklusive Caret in `WITH SYNTAX`; `AsnIconsTest` erweitern
* Highlighting-Test: Farbschlüssel für Wertfeld, Typfeld und Klasse
* Jede Testmethode mit KDoc nach Schema `Use case` / `Expected`

## 12. Dokumentation und Texte

* `AsnBundle.properties`: Schlüssel für Annotator, Quickfix, Completion, Code-Style, Color-Settings
* `plugin.xml`: Feature-Liste unter Language und Navigation aktualisieren
* `README.md`: Feature-Bullet und Tabelle `Information Object Class Assignment (X.681)` in Implementation Status; Datum anpassen
* MkDocs: neue Seite `class-assignment.md`, Eintrag in `mkdocs.yml` und `index.md`
* MkDocs: `structure-view.md`, `breadcrumbs.md`, `sticky-lines.md`, `folding.md`, `formatting.md` ergänzen
* `CHANGELOG.md`: Einträge unter `[Unreleased]` / `Added` für Parser, Editor-Features, Fehlerprüfung, Struktur
* KDoc für alle neuen public Member

## 13. Build und Git

* Gradle `build` über einen Agenten ausführen (Parser- und Lexer-Generierung inklusive Tests); `verifyPlugin` nie
* Fehler im Build beheben, bis `build` grün ist; Ergebnis berichten
* Pro Datei genau ein Schreibvorgang; Plan nach `.claude/plans/ClassAssignment.md` kopieren
* Alle neuen und geänderten Dateien einzeln mit `git add <Pfad>` stagen, vorher `git status` prüfen
* Kein Commit, kein Push
