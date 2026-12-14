# Dialog „Neue ASN.1-Datei“

## Ablage

* Modul `plugin`, Paket `org.pcsoft.intellij.plugin.asn1.action` (IDE-Aktionen außerhalb des Editors, neben `AsnFilePasteProvider`).
* Aktion, Dialoge, Eingabekomponenten und Validatoren liegen dort; kein neues Unterpaket.
* `language` bleibt unberührt, genutzt werden nur `AsnModuleFileSupport`, `AsnTagDefault`, `AsnOidRegistryService`.
* Texte kommen in `resources` (`AsnBundle.properties`), das Datei-Icon `AsnIcons.FILE` wird wiederverwendet.

## Aufgabe 1: Eingabekomponenten (je eine Klasse, Paket `action`)

* `AsnModuleNameField`: Modulname, validiert mit `AsnModuleFileSupport.isValidModuleReference`.
* `AsnFileNameField`: Dateiname ohne Endung, folgt dem Modulnamen, solange er ihm gleicht.
* `AsnFileExtensionComboBox`: `asn` oder `asn1`, Standard `asn`.
* `AsnTagDefaultComboBox`: `EXPLICIT TAGS`, `IMPLICIT TAGS`, `AUTOMATIC TAGS` aus `AsnTagDefault`, dazu „keine Angabe“.
* Tag-Default ist eine Einzelauswahl: `EXPLICIT`, `IMPLICIT` und `AUTOMATIC` schließen sich nach X.680 Klausel 13.1 aus.
* `AsnExtensibilityCheckBox`: unabhängiger Schalter für `EXTENSIBILITY IMPLIED`.
* OID-Textfeld im Hauptdialog bleibt schreibgeschützt, Änderung nur über den „...“-Dialog.
* `AsnObjectIdentifierField`: Textfeld mit „...“-Knopf (`TextFieldWithBrowseButton`), zeigt die OID voll qualifiziert.
* `AsnEncodingReferenceField`: optionaler Encoding-Verweis (`XER INSTRUCTIONS`), nur der Name in Großbuchstaben.
* Jede Komponente liefert Wert und Validierungsmeldung und hat KDoc.

## Aufgabe 2: Dateiname folgt dem Modulnamen

* Interner Zustand „Dateiname gekoppelt“, Startwert `true`.
* Ändert sich der Modulname und gleicht der Dateiname vor der Änderung dem alten Modulnamen, wird er mitgeführt.
* Weicht der Dateiname vom Modulnamen ab, bleibt er bei weiteren Änderungen des Modulnamens unverändert.
* Wird der Dateiname von Hand wieder dem Modulnamen angeglichen, ist er wieder gekoppelt.
* Gleichheit wird exakt verglichen, Groß- und Kleinschreibung zählt.
* Reine Logik in `AsnFileNameSync`, ohne UI, direkt testbar.

## Aufgabe 3: OID-Bearbeitungsdialog (`AsnObjectIdentifierDialog.kt`, neu)

* Textfeld im Hauptdialog zeigt z. B. `iso(1) identified-organization(3) dod(6)`, nur lesbar, Änderung über „...“.
* „...“ öffnet einen modalen `DialogWrapper`, Startwert ist die aktuelle OID.
* Der Dialog zeigt eine Zeile je Arc: Name-Feld, Nummer-Feld und Auswahl der bekannten Arcs.
* Vorschläge je Ebene aus `AsnOidRegistryService.registry.childrenOf(pfad)`, Anzeige `name(number)` mit Beschreibung.
* Gibt es auf einer Ebene nur einen Vorschlag, wird er vorbelegt; ist nach X.660 nichts anderes erlaubt, ist er gesperrt.
* X.660-Regeln: erster Arc nur `itu-t(0)`, `iso(1)`, `joint-iso-itu-t(2)`; zweiter Arc unter 0 und 1 nur 0 bis 39.
* Ebenen ohne Vorschlag bleiben offen: leere Zeile mit Hinweis, nichts wird erfunden.
* Offene Arcs erscheinen nicht im Ergebnis; die OID endet beim letzten gefüllten Arc, der Dialog weist darauf hin.
* Nummer: nicht negativ, ganzzahlig; Name: Kleinbuchstabe am Anfang, Buchstaben, Ziffern, einzelne Bindestriche; Duplikate je Ebene nicht erlaubt.
* Knöpfe: Arc anhängen, letzten Arc entfernen, alles löschen; OK übernimmt, Abbrechen verwirft.

## Aufgabe 4: Validatoren (`AsnNewFileValidator.kt`, neu)

* Reine Funktionen ohne UI, Rückgabe `ValidationInfo` oder `null`.
* Modulname: nicht leer, Großbuchstabe am Anfang, nur Buchstaben, Ziffern, einzelne Bindestriche, keiner am Ende.
* Dateiname: nicht leer, keine Pfadtrenner, nur gültige Zeichen über `PathUtil.isValidFileName`.
* Dateiname: Zieldatei mit gewählter Endung darf im Verzeichnis noch nicht existieren.
* OID: Arcs werden mit `PsiFileFactory` als Modulkopf geparst, jeder `PsiErrorElement` ergibt einen Fehler.
* Encoding-Verweis: gültiger Verweis in Großbuchstaben, sonst Fehler.
* Meldungen aus `AsnBundle`.

## Aufgabe 5: Hauptdialog (`AsnNewFileDialog.kt`, neu)

* `DialogWrapper` mit Kotlin-UI-DSL, Gruppen „Datei“ und „Modul“.
* Reihenfolge: Modulname, Dateiname mit Endung, OID, Tag-Default, Extensibility, Encoding-Verweis.
* `doValidate` ruft alle Validatoren auf, Fehler erscheinen am Feld, OK bleibt dabei gesperrt.
* Schreibgeschützte Vorschau zeigt den erzeugten Modultext live.
* Zuletzt gewählte Werte (Tag-Default, Extensibility, Endung) bleiben per `PropertiesComponent` erhalten.

## Aufgabe 6: Texterzeugung und Aktion

* `AsnModuleTemplate`: erzeugt `Name { oid } DEFINITIONS [Encoding INSTRUCTIONS] [Tag-Default] [EXTENSIBILITY IMPLIED] ::= BEGIN`, Leerzeile, `END`.
* Erzeugter Text parst ohne Parser- und Annotatorfehler.
* `AsnNewFileAction`: `AnAction`, `DumbAware`, `getActionUpdateThread` liefert `BGT`, sichtbar nur mit Zielverzeichnis in `IDE_VIEW`.
* Datei wird in einem `WriteCommandAction` angelegt, danach im Editor geöffnet; vorhandene Dateien werden nie überschrieben.
* `plugin.xml`: `<action>` in Gruppe `NewGroup`, `anchor="after"`, `relative-to-action="NewFile"`.

## Aufgabe 7: Tests (`plugin/src/test/kotlin/.../action`)

* `AsnFileNameSyncTest`: gekoppelt, abgewichen, wieder angeglichen, Groß-/Kleinschreibung.
* `AsnNewFileValidatorTest`: gültige und ungültige Modulnamen, Dateinamen, existierende Zieldatei, OID, Encoding-Verweis.
* `AsnModuleTemplateTest`: alle Eigenschaftskombinationen, Text parst ohne Fehler, genau ein Modul mit dem Namen.
* `AsnObjectIdentifierDialogTest`: Vorschläge je Ebene, gesperrte Ebenen, offene Ebenen, Ergebnistext, ungültige Eingaben.
* `AsnNewFileActionTest`: sichtbar mit Verzeichnis, unsichtbar ohne; Datei angelegt; Undo entfernt sie; vorhandene Datei bleibt.
* Jede Testmethode mit KDoc „Use case:“/„Expected:“.

## Aufgabe 8: Dokumentation

* README: Feature-Liste und Implementation-Status ergänzen.
* `plugin.xml`: Feature-Liste der Beschreibung ergänzen.
* `docs/docs/file-types.md`: Abschnitt „New ASN.1 File“; `docs/docs/module-definition.md`: Verweis.
* `CHANGELOG.md` unter `[Unreleased]` → `### Added`, auf Englisch.

## Aufgabe 9: Build und Git

* Plan nach `.claude/plans/NewAsnFileDialog.md` kopieren und per `git add` stagen.
* Build mit Gradle-Ziel `build` über einen Agent; `verifyPlugin` wird NICHT ausgeführt.
* `git status` prüfen, jede Datei einzeln per `git add <Datei>` stagen; kein Commit, kein Push.

## Abgrenzung

* Kein neues Icon, `AsnIcons.FILE` wird übernommen.
* Keine Imports und Exports im Modulkopf, die Grammatik unterstützt sie nicht.
* Keine Verwaltung über „File and Code Templates“.
