# OID-Icon im Gutter mit OID-Editor

## Aufgabe 1: Neues Icon

* Neue Dateien `asn1-oid.svg` und `asn1-oid_dark.svg` in `resources/src/main/resources/icons`.
* Stil wie `asn1-value.svg`: Navy-Kachel, Violett-Blau-Rand, weißes Motiv, magentafarbener Akzent.
* Motiv: Baum mit drei Ästen, der die Bogenfolge einer OID darstellt.
* Dark-Variante mit aufgehellter Kachel wie bei den anderen Icons.
* `AsnIcons.OID` in `AsnIcons.kt` ergänzen, mit KDoc.
* Icon-Test ergänzen, falls für andere Icons vorhanden (PluginIconTest prüfen).

## Aufgabe 2: OID-Dialog nach `language` verschieben

* Verschieben per `git mv` nach `language/.../language/feature/editor`: `AsnObjectIdentifierDialog`, `AsnObjectIdentifierSupport`, `AsnOidArc`.
* `AsnTextChangeSupport` wandert mit, weil der Dialog `onTextChange` nutzt.
* `AsnOidArc` aus `AsnObjectIdentifierSupport.kt` in eine eigene Datei auslagern.
* Paketnamen und Imports in `AsnNewFileDialog`, `AsnObjectIdentifierField`, `AsnNewFileValidator` und weiteren Nutzern anpassen.
* Zugehörige Tests nach `language/src/test/.../feature/editor` verschieben und Pakete anpassen.
* Kein neues Unterpaket; Ablage unter `feature.editor`, `architecture.md` um diese Ausnahme ergänzen.

## Aufgabe 3: OID-Fundstellen im PSI

* Neue Klasse `AsnOidLocator` in `language.feature.editor`, null-sicher, keine Annahmen über Kinder.
* Treffer: `DEFINITIVE_IDENTIFIER` im Modulkopf und `OBJECT_IDENTIFIER_VALUE` in Wertzuweisungen.
* Auch verschachtelte OID-Werte in strukturierten Werten zählen, sofern erwarteter Typ OID oder unbestimmbar.
* Harte Bedingung: Marker entsteht NUR, wenn die OID komplett fehlerfrei geparst werden kann; im Zweifel kein Marker.
* Zusätzlich muss `AsnObjectIdentifierSupport.errors` für alle gelesenen Bögen leer sein, damit der Dialog ohne Fehler startet.
* Kein Treffer bei `PsiErrorElement` innerhalb der OID, auch nicht direkt hinter der schließenden Klammer.
* Kein Treffer bei fehlender `RBRACE`, leerer Klammer oder Bogen mit Verweis auf anderen Wert (`definedValue`).
* Jeder Bogen muss Namens-, Nummern- oder Name-und-Nummer-Form sein; Rücklesen mit `parse` muss den Quelltext ergeben.
* Liefert Klammerpaar, Innentext und Startzeile; Text wird mit `AsnObjectIdentifierSupport.parse` gelesen.
* Vorhandene Logik aus `AsnObjIdSupport` wiederverwenden, nicht duplizieren.

## Aufgabe 4: Gutter-Marker

* Neue Klasse `AsnOidLineMarkerProvider` in `language.feature.editor`, Marker am `LBRACE`-Blatt der Fundstelle.
* Icon `AsnIcons.OID`, Ausrichtung links, Tooltip aus `AsnBundle`.
* Nur nicht veraltete API verwenden; Signatur vorab per Web-Recherche prüfen.
* Registrierung als `codeInsight.lineMarkerProvider` für Sprache `ASN.1` in `asn-1-language.xml`.
* Name für die Gutter-Einstellungen über `getName` aus `AsnBundle`.
* Mehrere OIDs in einer Zeile ergeben einen Marker je Zeile, Klick wirkt auf die angeklickte OID.

## Aufgabe 5: Klick öffnet OID-Editor

* Klick öffnet `AsnObjectIdentifierDialog` mit den Bögen der OID im Code als Startwert.
* Bei OK ersetzt eine Schreibaktion den Text zwischen den Klammern durch ` <Ergebnis> `.
* Ersetzung in einem `WriteCommandAction` mit Beschriftung, damit Undo funktioniert.
* Leeres Ergebnis (alle Bögen offen) ändert den Code nicht.
* Abbrechen ändert nichts.
* Fundstelle wird vor dem Schreiben erneut geprüft, falls der Text sich inzwischen geändert hat.

## Aufgabe 6: Tests

* `AsnOidLocatorTest`: Modulkopf, Wertzuweisung, verschachtelt, Fehlerfall, Verweis, leere und unvollständige Eingaben.
* Marker verschwindet bei jedem Parserfehler in der OID und erscheint wieder, sobald sie fehlerfrei ist.
* `AsnOidLineMarkerProviderTest`: Marker an Modulkopf und OID-Wert, keiner bei Nicht-OID-Werten.
* Test der Ersetzung: Text wird aktualisiert, Undo stellt ihn wieder her, Abbruch ändert nichts.
* Robustheitstest: jedes Präfix eines Beispiels ohne Ausnahme, leere Datei, offene Klammer.
* Jede Testmethode mit KDoc „Use case:“/„Expected:“.
* Bestehende Tests nach dem Verschieben unverändert grün.

## Aufgabe 7: Dokumentation

* README: Feature-Liste und Implementation-Status um OID-Marker ergänzen.
* `plugin.xml`: Feature-Liste der Beschreibung ergänzen.
* MkDocs `docs/docs`: Abschnitt zum OID-Marker und OID-Editor in `module-definition.md`.
* `CHANGELOG.md` unter `[Unreleased]` → `### Added`, auf Englisch.
* `.claude/rules/architecture.md`: Ausnahme für OID-Dialog in `language.feature.editor` eintragen.
* `.github`-Pipelines prüfen; Modulumzug betrifft sie voraussichtlich nicht.

## Aufgabe 8: Prüfung und Git

* Kein lokaler Build, Prüfung nur über die GitHub-Pipeline nach freigegebenem Push.
* `verifyPlugin` wird nicht ausgeführt.
* Plan nach `.claude/plans/OidGutterEditor.md` kopieren und per `git add` stagen.
* `git status` prüfen, jede Datei einzeln per `git add <Datei>` stagen.
* Kein Commit und kein Push ohne ausdrückliche Freigabe.

## Abgrenzung

* Kein Inlay, nur Gutter-Icon.
* Der Neue-Datei-Dialog bleibt unverändert, nutzt aber den verschobenen OID-Dialog.
