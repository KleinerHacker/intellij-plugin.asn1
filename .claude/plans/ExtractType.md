# Plan: Typ auslagern (Intention, Weak Warning, In-Place-Umbenennen)

## 1 Gemeinsame Logik (`language.feature.inspection`)

* Neues internes Objekt `AsnExtractTypeSupport` mit der gesamten Auslagerungslogik für Intention und Quickfix.
* `typeNotationOf(valueAssignment)`: der Typ der Wertzuweisung samt Tags, Constraints und Komponentenlisten.
* `isInlineStructure(typeNotation)`: geschriebene Builtin-Phrase ist SEQUENCE, SET oder CHOICE; Verweise und `SEQUENCE OF` zählen nicht.
* `suggestName(valueAssignment)`: Wertname mit großem Anfangsbuchstaben; bei Kollision Suffix `Type`, danach Nummer (`PersonType`, `PersonType2`).
* Kollisionsprüfung gegen alle Typnamen des Moduls über `AsnTypeAssignmentSupport.typeAssignmentsOf`.
* `extract(project, editor, valueAssignment)`: fügt `Name ::= <Typtext>` samt Leerzeile vor der Wertzuweisung ein.
* Der Typ der Wertzuweisung wird durch `Name` ersetzt; Einfügen und Ersetzen in einem Dokument-Schritt, ein Undo.
* Eingefügten Bereich per `CodeStyleManager` formatieren; danach Dokument committen.
* Anschließend Caret in den Namen der neuen Typzuweisung setzen und In-Place-Umbenennen starten.
* Unvollständige Bäume (fehlender Typ, fehlendes `::=`) liefern `null`; es wird nichts angeboten, nichts geworfen.

## 2 In-Place-Umbenennen

* Neue Klasse `AsnRefactoringSupportProvider` in `language.feature`, Registrierung als `refactoring.supportProvider` in `asn-1-language.xml`.
* `isMemberInplaceRenameAvailable` liefert `true` nur für `AsnTypeAssignmentNameOwner`; andere Elemente behalten den Dialog.
* `AsnExtractTypeSupport` startet `MemberInplaceRenameHandler().doRename(element, editor, null)` außerhalb der Write-Action.
* Vorab per Websuche geprüft: Klasse trägt laut Quelltext kein `@ApiStatus.Internal`; vor Umsetzung nochmals prüfen.
* Der Start des In-Place-Umbenennens erfolgt nach dem Commit des Dokuments, auf dem EDT.
* Der vorgeschlagene Name steht markiert im Editor; Umbenennen ändert Typzuweisung und Verweis über `AsnDefinedTypeReference`.

## 3 Intention (`language.feature.inspection`)

* Neue Klasse `AsnExtractTypeIntention` (`PsiElementBaseIntentionAction`), `startInWriteAction = false`.
* Verfügbar mit Caret irgendwo im Typ einer Wertzuweisung, auch in verschachtelten Typen; immer der gesamte Typ wird ausgelagert.
* Verfügbar für jeden Typ, auch `INTEGER`, `ENUMERATED`, `SEQUENCE OF` und einen Typverweis.
* Nicht verfügbar im Wert, im Namen, in Typzuweisungen und bei direkter Struktur (dort bietet die Weak Warning die Aktion).
* `generatePreview` liefert `IntentionPreviewInfo.EMPTY`, da das In-Place-Umbenennen keine Kopie verträgt.
* Registrierung in `asn-1-language.xml` als `intentionAction` mit `intention.category`.
* Beschreibungsordner `intentionDescriptions/AsnExtractTypeIntention` mit `description.html`, `before.asn.template`, `after.asn.template`.

## 4 Weak Warning und Quickfix

* Neue Klasse `AsnExtractTypeFix` (`IntentionAction`), ruft dieselbe `AsnExtractTypeSupport.extract` wie die Intention.
* `AsnAnnotator`: neue Prüfung `checkInlineStructure` im Zweig `VALUE_ASSIGNMENT`, nur ein Aufruf zusätzlich.
* Meldung `WEAK_WARNING` auf den Typ-Tokens der Struktur (`AsnBuiltinType.typeTokensOf`), mit `AsnExtractTypeFix`.
* Die Prüfung nutzt dasselbe `isInlineStructure` wie die Intention; Intention und Warnung schließen sich dadurch aus.
* Keine Warnung bei Typverweisen, `SEQUENCE OF`, `SET OF`, Builtin-Typen und Komponenten innerhalb von Strukturen.
* Keine Warnung bei unvollständigem oder fehlerhaftem Typ; Parser-Fehler bleiben unverändert.

## 5 Texte (`AsnBundle.properties`)

* `intention.type.extract` und `intention.type.extract.family` für die Intention.
* `quickfix.type.extract` für den Quickfix der Weak Warning.
* `annotator.value-assignment.structure-inline` mit dem Hinweis, dass Strukturen als eigene Typen definiert sein sollten.
* Alle Texte nur in `resources`, Zugriff über `AsnBundle`.

## 6 Tests (`language/src/test`, Package-Spiegel)

* Neu `feature/inspection/AsnExtractTypeIntentionTest`: Matrix Typart (INTEGER, ENUMERATED, BIT STRING, `SEQUENCE OF`, Verweis, getaggt, Constraint) gegen Caret-Position.
* Prüft pro Fall: Intention verfügbar oder nicht, ausgelagerter Typtext vollständig, Wertzuweisung zeigt auf neuen Namen.
* Prüft Standardname: Großschreibung, Kollision mit vorhandenem Typ, `Type`-Suffix, Nummer, mehrere Module.
* Prüft In-Place-Umbenennen: aktiver Renamer, Caret im Namen, Umbenennen ändert Typzuweisung und Verweis.
* Prüft Ergebnis ohne Fehler: Wert wird weiter über die Typkette geprüft; Undo stellt den Ausgangstext her.
* Neu `feature/inspection/AsnExtractTypeFixTest`: Weak Warning bei SEQUENCE, SET, CHOICE, getaggt und mit Constraint; Quickfix wirkt wie die Intention.
* Prüft Ausschluss: bei direkter Struktur ist die Intention nicht in der Liste, die Warnung bietet den Fix.
* Prüft keine Warnung bei Verweis, `SEQUENCE OF`, Builtin-Typ, Komponenten und Typzuweisungen.
* Robustheit: leere Datei, Wertzuweisung ohne Typ, ohne `::=`, offene Klammer; kein Wurf, keine Aktion.
* Bestehende Tests anpassen, die jetzt zusätzliche Weak Warnings für Strukturen in Wertzuweisungen erhalten (z.B. `AsnAnnotatorTest`, `AsnCompleteSyntaxTest`).

## 7 Dokumentation

* `CHANGELOG.md` unter `[UNRELEASED]`: Intention, Weak Warning, In-Place-Umbenennen.
* `README.md`: Feature und Implementation-Status gemäß Skill `readme` ergänzen.
* `plugin.xml`: Feature-Liste um das Auslagern von Typen erweitern.
* MkDocs: passende Seite unter `docs/docs` ergänzen oder neue Seite samt `mkdocs.yml`-Navigation, gemäß Skill `mkdocs`.
* KDoc für jedes neue öffentliche Mitglied, detailliertes KDoc für jede Testmethode.

## 8 Erweiterung: Typzuweisungen rekursiv auslagern

* `AsnExtractTypeSupport.valueAssignmentAt` wird zu `assignmentAt`: liefert Wert- oder Typzuweisung, in deren Typ das Caret steht.
* `isExtractable` und `suggestName` lesen den Namen je Art: `IDENTIFIER` bei Wert-, `UPPER_REFERENCE` bei Typzuweisung.
* Vorschlagsname einer Typzuweisung `Person`: `PersonType`, bei Kollision `PersonType2`; ein erneutes Auslagern ergibt `PersonTypeType`.
* `isInlineStructure` und `structureRangeOf` gelten nur für Wertzuweisungen; Typzuweisungen bekommen keine Weak Warning.
* `AsnExtractTypeIntention` ist damit an jedem Typ einer Typzuweisung verfügbar, auch an SEQUENCE, SET und CHOICE.
* `extract` fügt den neuen Typ vor der auslagernden Typzuweisung ein; die Typzuweisung zeigt danach auf den neuen Namen.
* Tests: `AsnExtractTypeIntentionTest` um Typzuweisungen erweitern (jede Typart, Struktur, zweifache Auslagerung, Kollision, Caret im Namen).
* Test `testNotOfferedOutsideOfTheTypeOfAValueAssignment` anpassen: Typzuweisung ist nicht mehr ausgeschlossen.
* Dokumentation: CHANGELOG, README, `type-assignment.md`, `plugin.xml` und Intention-Beschreibung um Typzuweisungen ergänzen.

## 9 Build und Git

* Gradle-Target `build` über einen Agent ausführen, nur das Ergebnis berichten; `verifyPlugin` NICHT ausführen.
* Fehlschläge zuerst beheben, bevor etwas als fertig gemeldet wird.
* Plan nach `.claude/plans/ExtractType.md` kopieren und per `git add` stagen.
* Vor der Abschlussmeldung `git status` prüfen; jede berührte Datei per explizitem Pfad stagen.
* Keine Commits, Pushes oder sonstige Git-Server-Aktionen.
