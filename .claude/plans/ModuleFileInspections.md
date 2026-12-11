# Inspections für Dateiname und mehrere Module pro Datei

## Aufgabe 1: Paketumzug `feature.quickfix` → `feature.inspection`

* Die drei Fixes `AsnRemoveUnusedDeclarationFix`, `AsnJoinMultiLineStringFix` und `AsnAddMissingMandatoryComponentsFix` per `git mv` nach `language/.../feature/inspection/` verschieben.
* Die drei zugehörigen Tests per `git mv` nach `language/src/test/.../feature/inspection/` verschieben.
* In den verschobenen Dateien nur die `package`-Zeile ändern, nichts neu schreiben.
* Imports in `AsnAnnotator.kt` und `AsnMultiLineStringAnnotator.kt` auf das neue Paket umstellen.
* `.claude/rules/architecture.md`: Eintrag `feature.quickfix` durch `feature.inspection` ersetzen (Inspections, Intentions, Quickfixes).
* Bestehende Pläne in `.claude/plans` bleiben unverändert.

## Aufgabe 2: Inspection Dateiname (`AsnModuleFileNameInspection.kt`, neu, `feature.inspection`)

* Klasse erbt von `LocalInspectionTool`; `buildVisitor` prüft die Datei einmal per `visitFile`.
* Nur die erste `AsnModuleDefinition` (`PsiTreeUtil.getChildOfType`) wird geprüft.
* Namenselement: `moduleIdentifier.upperReference ?: moduleIdentifier.identifier`; fehlt es, keine Meldung.
* Vergleich mit dem Dateinamen ohne Erweiterung (`FileUtilRt.getNameWithoutExtension`), Groß-/Kleinschreibung beachtend.
* Bei Abweichung `registerProblem` auf dem Namenselement mit Meldung inklusive Modul- und Dateiname.
* Fix „Modul umbenennen“ nur anbieten, wenn der Dateiname eine gültige `modulereference` ist (X.680 12.5).
* Fix „Datei umbenennen“ nur anbieten, wenn im Verzeichnis keine Datei mit dem Zielnamen existiert.

## Aufgabe 3: Inspection mehrere Module (`AsnMultipleModulesInspection.kt`, neu, `feature.inspection`)

* Klasse erbt von `LocalInspectionTool`; `buildVisitor` prüft die Datei per `visitFile`.
* Alle `AsnModuleDefinition`-Kinder der Datei sammeln, das erste überspringen.
* Jede weitere Moduldefinition: Meldung nur auf dem Modulnamen, ohne Namen keine Meldung.
* Fix „In eigene Datei auslagern“ nur anbieten, wenn Verzeichnis vorhanden und Zieldatei nicht existiert.

## Aufgabe 4: Quickfix Modul umbenennen (`AsnRenameModuleToFileNameFix.kt`, neu, `feature.inspection`)

* Implementiert `LocalQuickFix`, Konstruktor nimmt den Zielnamen (Dateiname ohne Erweiterung) entgegen.
* `applyFix`: Text des Namenselements per `Document.replaceString` ersetzen, danach `commitDocument`.
* Ungültiges oder verändertes Element: Fix bricht ohne Exception ab.
* Text und Family-Name über `AsnBundle`, Text mit Zielnamen als Platzhalter.

## Aufgabe 5: Quickfix Datei umbenennen (`AsnRenameFileToModuleNameFix.kt`, neu, `feature.inspection`)

* Implementiert `LocalQuickFix`, Konstruktor nimmt den Modulnamen entgegen.
* `applyFix`: `PsiFile.setName("<Modulname>.<bisherige Erweiterung>")`, Erweiterung bleibt (`asn`/`asn1`).
* Vor dem Umbenennen erneut prüfen, ob die Zieldatei inzwischen existiert; dann abbrechen.
* `generatePreview` liefert `IntentionPreviewInfo.EMPTY`, da keine Textänderung stattfindet.

## Aufgabe 6: Quickfix Modul auslagern (`AsnMoveModuleToFileFix.kt`, neu, `feature.inspection`)

* Implementiert `LocalQuickFix`, Zieldatei `<Modulname>.<Erweiterung der Quelldatei>` im selben Verzeichnis.
* Neue Datei per `PsiFileFactory.createFileFromText` mit dem Text der Moduldefinition, dann `directory.add`.
* Moduldefinition samt folgendem Whitespace per `Document.deleteString` aus der Quelldatei entfernen.
* Vor dem Anlegen erneut prüfen, ob die Zieldatei existiert; dann abbrechen.
* `generatePreview` liefert `IntentionPreviewInfo.EMPTY`.

## Aufgabe 7: Registrierung und Texte

* `asn-1-language.xml`: zwei `localInspection`-Einträge, `language="ASN.1"`, `level="WEAK WARNING"`, `enabledByDefault="true"`.
* Anzeigename und Gruppe über `bundle="messages.AsnBundle"`, `key`, `groupKey` (Gruppe „ASN.1“).
* Beschreibungen `inspectionDescriptions/AsnModuleFileName.html` und `AsnMultipleModules.html` unter `language/src/main/resources`.
* `AsnBundle.properties`: Schlüssel `inspection.group`, `inspection.module.file-name.*`, `inspection.module.multiple.*`.
* `AsnBundle.properties`: Schlüssel `quickfix.module.rename`, `quickfix.file.rename`, `quickfix.module.move-to-file`.

## Aufgabe 8: Tests (`language/src/test/.../feature/inspection/`)

* `AsnModuleFileNameInspectionTest.kt`: gleicher Name → keine Meldung, abweichender Name → `WEAK_WARNING` auf dem Modulnamen.
* Nur das erste Modul geprüft; Groß-/Kleinschreibung; ungültiger Dateiname → kein Modul-Umbenennen-Fix.
* `AsnMultipleModulesInspectionTest.kt`: ein Modul → keine Meldung, drei Module → zwei Meldungen auf den Namen.
* Unvollständige Eingaben: leere Datei, nur Kommentar, Modulkopf ohne Namen, abgebrochenes zweites Modul.
* `AsnRenameModuleToFileNameFixTest.kt`: Modulname danach gleich Dateiname, Rest unverändert.
* `AsnRenameFileToModuleNameFixTest.kt`: Datei heißt danach wie das Modul, Erweiterung `asn`/`asn1` bleibt.
* `AsnMoveModuleToFileFixTest.kt`: neue Datei mit Modultext, Quelldatei ohne das Modul; Zieldatei vorhanden → kein Fix.
* Inspections per `myFixture.enableInspections`, Fixes per `getAllQuickFixes`/`launchAction`.
* Jede Testmethode mit KDoc im Format „Use case:“/„Expected:“.

## Aufgabe 9: Dokumentation

* Skill `readme` laden, Implementation-Status-Tabelle „Module Definition“ um beide Prüfungen ergänzen.
* `plugin.xml`-Feature-Liste um beide Prüfungen und die drei Quickfixes ergänzen.
* Skill `mkdocs` laden, `docs/docs/module-definition.md` um Abschnitt zu Dateiname und Modulen pro Datei ergänzen.
* `CHANGELOG.md` unter `[Unreleased]` → `### Added` ergänzen (Englisch).

## Aufgabe 10: Build und Git

* Diese Plan-Datei nach `.claude/plans/ModuleFileInspections.md` kopieren und per `git add` stagen.
* Build über einen Agent mit dem Gradle-Ziel `build`, nicht im Shell-Hintergrund.
* `verifyPlugin` wird NICHT ausgeführt.
* `git status` prüfen, alle neuen/geänderten Dateien einzeln per `git add <Datei>` stagen.

## Abgrenzung

* Die Grammatik kennt noch kein `IMPORTS`; es gibt keine Modulverweise, die beim Umbenennen anzupassen wären.
* Keine Änderung an Grammatik oder `AsnCompleteSyntax.asn`, da keine neue Syntax hinzukommt.
* Die ausgelagerte Datei wird nicht automatisch im Editor geöffnet.
