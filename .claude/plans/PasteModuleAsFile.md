# Einfügen von ASN.1-Modultext als neue Datei im Projektbaum

## Aufgabe 1: Paste-Provider (`AsnFilePasteProvider.kt`, neu, Modul `plugin`, Paket-Root `org.pcsoft.intellij.plugin.asn1`)

* Klasse implementiert `com.intellij.ide.PasteProvider`; `getActionUpdateThread` liefert `ActionUpdateThread.BGT`.
* Zwischenablage per `CopyPasteManager.getContents(DataFlavor.stringFlavor)`, Zeilenenden per `StringUtil.convertLineSeparators` vereinheitlichen.
* Text als Wegwerfdatei per `PsiFileFactory.createFileFromText` mit `AsnLanguage` parsen.
* Module und Namen über `AsnModuleFileSupport.modules`/`nameElement` aus `language` ermitteln, Module ohne Namen ignorieren.
* `isPastePossible`/`isPasteEnabled`: Projekt, `LangDataKeys.IDE_VIEW` mit Verzeichnis und mindestens ein benanntes Modul vorhanden.
* Dateiliste in der Zwischenablage (`DataFlavor.javaFileListFlavor`): Provider nicht aktiv, normales Einfügen der IDE greift.

## Aufgabe 2: Aufteilung und Anlegen der Dateien

* Pro Modul eine Datei `<Modulname>.asn` im Verzeichnis aus `ideView.getOrChooseDirectory()`.
* Textabschnitt je Modul: vom Ende des vorigen Moduls bis zum eigenen Ende, Kommentare davor gehören dazu.
* Text hinter dem letzten Modul wird dem letzten Abschnitt angehängt; Abschnitte getrimmt, mit Zeilenumbruch am Ende.
* Vorab prüfen: existiert eine Zieldatei oder kommt ein Modulname doppelt vor, wird nichts angelegt.
* In diesem Fall Fehlerdialog per `Messages.showErrorDialog` mit den betroffenen Dateinamen.
* Anlegen in einem `WriteCommandAction` mit `withGlobalUndo`, Befehlsname aus `AsnBundle`, Strg+Z macht alles rückgängig.
* Danach alle neuen Dateien per `FileEditorManager` öffnen, die erste erhält den Fokus.

## Aufgabe 3: Registrierung und Texte

* `plugin/src/main/resources/META-INF/plugin.xml`: `<filePasteProvider implementation="org.pcsoft.intellij.plugin.asn1.AsnFilePasteProvider"/>`.
* `AsnBundle.properties`: Schlüssel `paste.command.name`, `paste.error.title`, `paste.error.file-exists`, `paste.error.duplicate-module`.

## Aufgabe 4: Tests (`plugin/src/test/kotlin/org/pcsoft/intellij/plugin/asn1/AsnFilePasteProviderTest.kt`)

* `DataContext` per `SimpleDataContext.builder()` mit `CommonDataKeys.PROJECT` und Test-`IdeView` auf das Temp-Verzeichnis.
* Zwischenablage per `CopyPasteManager.setContents(StringSelection(...))` füllen.
* Ein Modul → eine Datei `<Modul>.asn` mit dem kompletten Text inklusive führendem Kommentar.
* Drei Module → drei Dateien, Kommentare zwischen Modulen beim folgenden Modul.
* Kein Modul, leerer Text, Modul ohne Namen, unvollständiger Text → `isPasteEnabled` liefert `false` bzw. nur benannte Module.
* Zieldatei existiert → keine Datei angelegt, Fehlermeldung per `TestDialogManager` abgefangen und geprüft.
* Doppelter Modulname → keine Datei angelegt, Fehlermeldung geprüft.
* Ohne `IDE_VIEW` oder Projekt → `isPasteEnabled` liefert `false`.
* Jede Testmethode mit KDoc im Format „Use case:“/„Expected:“.

## Aufgabe 5: Dokumentation

* README: Feature-Liste und Implementation-Status-Tabelle „File Types“ um das Einfügen ergänzen.
* `plugin.xml`-Feature-Liste um das Einfügen als neue Datei ergänzen.
* `docs/docs/file-types.md` um Abschnitt „Pasting Modules“ ergänzen.
* `CHANGELOG.md` unter `[Unreleased]` → `### Added` ergänzen (Englisch).

## Aufgabe 6: Build und Git

* Diese Plan-Datei nach `.claude/plans/PasteModuleAsFile.md` kopieren und per `git add` stagen.
* Build über einen Agent mit dem Gradle-Ziel `build`, nicht im Shell-Hintergrund; `verifyPlugin` wird NICHT ausgeführt.
* `git status` prüfen, alle neuen/geänderten Dateien einzeln per `git add <Datei>` stagen.

## Abgrenzung

* Die neue Datei bekommt immer die Erweiterung `.asn`, nicht `.asn1`.
* Kein Überschreiben vorhandener Dateien, kein Umbenennungsdialog.
* Einfügen im Editor bleibt unverändert, nur der Projektbaum ist betroffen.
