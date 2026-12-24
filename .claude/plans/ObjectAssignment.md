# Plan: Objektzuweisung (X.681, Raw- und WITH-SYNTAX-Notation)

## 1. Grammatik und Erkennung

* `AsnGrammar.bnf`: `objectAssignment` vor `valueAssignment` in `assignment` einhängen, Guard `<<isObjectAssignmentStart>>`
* Guard in `AsnParserUtil`: `IDENTIFIER UPPER_REFERENCE ASSIGN LBRACE`, wobei das Wort eine deklarierte Klasse ist
* `AsnTypeIndex`: Klassenzuweisungen (`Name ::= CLASS`) erfassen, neue Methode `declaresClass(name)`
* `AsnTypeIndex`: Objektzuweisung wie Wertzuweisung überspringen, damit Typ-Ende-Erkennung unverändert bleibt
* `objectAssignment ::= IDENTIFIER definedClass ASSIGN objectBody` mit `pin`, Mixin `AsnObjectAssignmentMixin` (`PsiNameIdentifierOwner`)
* `definedClass ::= UPPER_REFERENCE` mit Mixin als Referenz auf die Klassenzuweisung
* `objectBody ::= LBRACE objectItem* RBRACE` mit `pin=1`, `recoverWhile`, `extraRoot=true`; tolerant, nie Fehlerelemente
* Raw: `objectFieldSetting ::= AMPERSAND Name setting`, Trenner über `<<listSeparator>>`; Setting ist Wert oder Typ
* WITH SYNTAX: `objectSyntaxWord` (Großwort, Komma) und `objectSyntaxValue` (Wert oder Typ); Modus entscheidet erstes Token
* Neue Rules in `name(...)`, `consumeTokenMethod` und Recover-Listen eintragen; `AsnExpectedTypeScanner` kennt Objekt-Wertposition
* Robustheit zuerst (Skill `parser`): Grammatik akzeptiert jede Schreibweise und Reihenfolge, Fehler meldet nur der Annotator
* Unbekannte Klasse, Mischform, fehlende oder doppelte Felder, falsche Wörter erzeugen nie ein Fehlerelement und verlieren keinen Text
* Fehlendes `,`, überzählige `,` und fehlende `&` toleriert der Parser lokal; Struktur nach dem Objekt bleibt unberührt
* Jedes Präfix und Suffix einer Objektzuweisung muss ohne `PsiErrorElement` parsen; abgesichert durch Parser- und Robustheitstests

## 2. PSI und Support (Modul `language`)

* `AsnObjectSupport`: Klasse des Objekts auflösen, Settings lesen, Modus (Raw, WITH SYNTAX, leer) bestimmen
* `AsnObjectSyntaxMatcher`: Syntaxliste der Klasse gegen die Einträge des Objekts abgleichen, Gruppen optional, Wörter literal
* Matcher liefert je Wert das zugehörige Klassenfeld, unbekannte Wörter und den nächsten erwarteten Eintrag
* `AsnObjectSupport.fieldOf(element)`: Klassenfeld zu Setting oder Syntaxwert, auch bei unvollständigem Objekt
* `AsnObjectSupport.missingFields`: Pflichtfelder ohne `OPTIONAL`/`DEFAULT`, die das Objekt nicht setzt
* `AsnDefinedValueSupport`: Objektzuweisungen als auflösbare Werte neben Wertzuweisungen berücksichtigen
* Objektname teilt den Namensraum mit Wertzuweisungen (Duplikatprüfung `checkModuleBodyDuplicates`)

## 3. Referenzen

* `AsnDefinedClassReference`: `definedClass` löst auf `classAssignment` auf; Rename der Klasse zieht Objekte nach
* `AsnObjectFieldReference`: `&name` im Raw-Objekt löst auf das Klassenfeld auf; Rename hält `&` und Konsistenz
* Syntaxwort und Syntaxwert lösen per Matcher auf das Klassenfeld auf; Strg+Klick springt zum Feld
* `AsnDefinedValueReference` und `AsnEnumeratedValueReference`: Auflösung auch auf `objectAssignment`
* Objektreferenzen in Feldwerten (Wertfeld mit Klassentyp, Objekt in Objekt) unterstützen Navigation und Find Usages
* Unaufgelöste Referenzen werden rot markiert; Registrierung in `AsnReferenceContributor`
* `AsnRefactoringSupportProvider` und Rename-Handler für Objektname und Feldreferenzen prüfen

## 4. Annotatoren und Quickfixes

* Neuer `AsnObjectAnnotator`, registriert in `asn-1-language.xml`; Texte in `AsnBundle.properties` mit `.family`
* Klasse unbekannt oder Name bezeichnet keinen Klassentyp: Fehler
* Objektname mit Großbuchstaben: Fehler, Fix `AsnLowercaseNameFix` wiederverwenden
* Unbekanntes Feld, doppeltes Feld, fehlendes Pflichtfeld: Fehler; Fix `AsnAddMissingObjectFieldsFix` ergänzt Pflichtfelder
* Wertfeld ohne Wert, Typfeld mit Wert statt Typ: Fehler; Wert gegen Feldtyp prüfen, soweit vorhandene Prüfung reicht
* `UNIQUE`-Feld: doppelter Wert in anderen Objekten derselben Klasse melden
* Mischung aus Raw und WITH SYNTAX sowie Syntaxform ohne `WITH SYNTAX` der Klasse melden
* Syntaxwort passt nicht zur Syntaxliste der Klasse: Fehler mit Hinweis auf das erwartete Wort
* Unused-Prüfung: ungenutzte Objekte wie Wertzuweisungen melden; `AsnRemoveUnusedDeclarationFix` erweitern

## 5. Highlighting

* Neuer Key `ASN1_OBJECT_NAME` in `AsnSyntaxHighlighter`, Fallback `TYPE_PARAMETER`
* `ASN1.xml` und `ASN1Darcula.xml`: Default identisch zur Farbe von `ASN1_TYPE_FIELD_NAME` (Generic)
* `AsnAnnotator`: Objektname in der Deklaration mit `OBJECT_NAME` färben
* `AsnNameHighlightingAnnotator`: Objektreferenzen übernehmen die Farbe des aufgelösten Objekts
* Raw-Feldnamen im Objekt (`&code`) übernehmen die Farbe des aufgelösten Klassenfeldes
* Klassenname im Objekt (`definedClass`) wie Typname färben
* `AsnColorSettingsPage`: Descriptor in passender Gruppe, `DEMO_TEXT`, Tag-Map und Bundle-Eintrag `color-settings.object-name`

## 6. Completion (Raw und WITH SYNTAX)

* Klassenposition hinter dem Objektnamen: Klassenzuweisungen anbieten (`isTypePosition`, `addTypeAssignments` erweitern)
* Neuer `ObjectProvider` in `AsnCompletionContributor`, Position innerhalb `objectBody`, vor den stoppenden Providern
* Leerer Körper: beide Formen anbieten, Raw-Felder als `&name` und die erste Syntaxform der Klasse
* Raw: nur noch nicht gesetzte Felder, Pflichtfelder zuerst; `AmpersandInsertHandler` ergänzt `&` auch bei Eingabe ohne
* WITH SYNTAX: nächste erwartete Wörter aus der Syntaxliste der Klasse per `AsnObjectSyntaxMatcher`, Gruppen als optional
* Nach Feld oder Syntaxwort: Typfeld bietet Builtin-Typen und Typzuweisungen, Wertfeld Werte und Objekte nach Feldtyp
* Der gewählte Modus bleibt nach dem ersten Eintrag fest; Mischvorschläge entfallen
* Icon und Typtext je Feldart; Objekt-Icon in der Klassenauswahl; `stopHere` gegen doppelte Vorschläge
* `AsnExpectedTypeScanner.typeOfValueAt`: Feldtyp der Klasse für Werte in Objekten liefern

## 7. Folding und Formatierung

* `AsnFoldingBuilder`: `objectBody` falten, Platzhalter `{...}`, Standard aufgeklappt, mindestens zwei Zeilen
* `AsnFormattingBlock`: `objectBody` wie `namedValueList` einrücken und umbrechen; kein Space hinter `&`
* Leerzeilen um Objektzuweisungen wie bei Wertzuweisungen
* `AsnFormatted.asn` und `AsnUnformatted.asn` um Raw- und WITH-SYNTAX-Objekte erweitern
* Keine neuen Code-Style-Optionen; bestehende Listen-Optionen gelten

## 8. Icons (Modul `resources`)

* Neues Icon `object`: `asn1-object.svg` und `asn1-object_dark.svg`, Gestaltung nach Skill `icons`
* Delegation an Agent `Icons`; `AsnIcons.OBJECT` mit KDoc ergänzen
* `AsnIconsTest` um das neue Icon erweitern

## 9. Struktur, Breadcrumbs, Sticky Lines (Modul `plugin`)

* `AsnStructureKind.OBJECT` mit Icon; `structureKindOf` und `AsnStructureNode` für Objektzuweisung anpassen
* Zeile zeigt `name : KLASSE`; Kinder sind die gesetzten Felder, im Raw-Modus mit `&`
* `AsnStructureViewModel.getSuitableClasses` um Objektzuweisung ergänzen
* `AsnBreadcrumbsProvider`: Label, Kind und Tooltip für Objekt; Pfad Modul, Objekt
* `acceptStickyElement`: Objekt nicht anheften

## 10. Tests

* `AsnCompleteSyntax.asn`: Objekte in Raw- und WITH-SYNTAX-Form, mit optionalen Gruppen, Typfeldern, Objektreferenzen
* `AsnSemanticErrors.asn`: je neue Bundle-Meldung ein Fehlerfall, der den Parser nie zu Fehlerelementen führt
* `AsnObjectAssignmentParserTest`: jeder Präfix und jedes Suffix, leere Datei, nur Kommentar, `{`, Text endet im Kommentar
* Annotator- und Quickfix-Tests als Matrix aus Feldart, Modus, fehlend, doppelt, unbekannt
* Referenztests: Klasse, Feld Raw, Syntaxwort, Objekt in Objekt, Rename, Find Usages
* Completion-Tests: Raw, WITH SYNTAX, leerer Körper, Gruppen, `&` ergänzen, Typfeld, Wertfeld, Klassenauswahl
* Highlighting-Tests: Schlüssel, Fallback, Farbdefaults in beiden Schemata; `AsnColorSettingsPageTest` erweitern
* Folding-, Formatter- und Idempotenztests; Robustheitstests in `plugin` für Struktur, Breadcrumbs, Sticky Lines
* Jede Testmethode mit KDoc nach Schema `Use case` / `Expected`

## 11. Dokumentation

* `AsnBundle.properties`: Schlüssel für Annotator, Fixes, Completion, Color-Settings, Struktur
* `plugin.xml`: Feature-Liste aktualisieren
* `README.md`: Feature-Bullet und Tabelle in Implementation Status, Datum anpassen (Skill `readme`)
* MkDocs: neue Seite `object-assignment.md`, Eintrag in `mkdocs.yml` und `index.md`; Farbseite, Struktur, Folding, Formatting ergänzen
* `CHANGELOG.md`: Einträge unter `[UNRELEASED]`
* Skill `parser` ergänzen, falls Objektzuweisung neue Toleranzregeln einführt; KDoc für alle neuen public Member

## 12. Build und Git

* Gradle `build` über einen Agenten ausführen; `verifyPlugin` nie; Fehler beheben bis grün
* Pro Datei genau ein Schreibvorgang
* Plan nach `.claude/plans/ObjectAssignment.md` kopieren
* Dateien einzeln mit `git add <Pfad>` stagen, vorher `git status` prüfen; kein Commit, kein Push
