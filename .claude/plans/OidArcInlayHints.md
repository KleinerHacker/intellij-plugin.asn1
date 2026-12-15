# Inlay Hints für Object-Identifier-Arcs

* Zielablage: `.claude/plans/OidArcInlayHints.md`, per `git add` zusammen mit der Umsetzung.

## Aufgabe 1: Gemeinsame Logik (`parser/psi/AsnObjIdSupport.kt`, `parser/AsnObjectIdentifierAnnotator.kt`)

* Neue öffentliche Funktion `AsnObjIdSupport.isObjectIdentifierValueAt(openBrace)`: Deklarierter Typ ist genau `OBJECT IDENTIFIER`, kein `RELATIVE-OID`.
* Logik 1:1 aus privater `isObjectIdentifierValue` des Annotators übernehmen; Annotator ruft die neue Funktion auf.
* Verhalten des Annotators bleibt unverändert, bestehende Annotator-Tests bleiben grün.

## Aufgabe 2: Hint-Datenklasse (`feature/editor/AsnOidArcHint.kt`, neu)

* `data class AsnOidArcHint(offset, relatedToPrevious, text, tooltip)`, analog `AsnTagModeHint`, ohne Klickziel.
* KDoc für Klasse und alle Properties.

## Aufgabe 3: Provider (`feature/editor/AsnOidArcInlayHintsProvider.kt`, neu)

* Deklarativer `InlayHintsProvider` mit `SharedBypassCollector`, Provider-ID `asn1.oid.arcs`, Konstante für die Provider-ID, keine Einzeloptionen.
* Betrachtet Elemente `DEFINITIVE_OBJ_ID_COMPONENT` (Modulkopf) und `OBJ_ID_COMPONENTS` (Wert) einzeln.
* Voraussetzung: Container ohne Parserfehler, mit `RBRACE`; Wert nur bei `isObjectIdentifierValueAt`, sonst kein Hint.
* Arc nur mit Namen (`iso`) bekommt hinter dem Namen den Hint `(1)`, `relatedToPrevious = true`.
* Arc nur mit Zahl (`1`) bekommt vor der Zahl den Hint `iso(` und dahinter den Hint `)`.
* Beide Arten werden gemeinsam über einen einzigen Schalter des Providers ein- und ausgeschaltet.
* Auflösung über `AsnOidRegistryService.registry.resolve(Pfad + Schlüssel)`; Pfad aus den vorherigen Arcs (Zahl, sonst Name).
* Unbekannter Name, unbekannte Zahl, unbekannter Vorgänger-Arc oder Verweis auf Wertzuweisung (`valueAssignmentByName`): kein Hint.
* Arcs mit Name und Zahl (`iso(1)`), Arcs mit `definedValue` als Zahl und unvollständiger Text: kein Hint, keine Ausnahme.
* Bündel-Funktion `hintsOf(element)` öffentlich testbar; KDoc für alle öffentlichen Member.

## Aufgabe 4: Registrierung, Texte und Vorschau

* `asn-1-language.xml`: `codeInsight.declarativeInlayProvider` für `ASN.1`, Gruppe `OTHER_GROUP`, standardmäßig aktiv, Provider-ID `asn1.oid.arcs`.
* Keine `<option>`-Einträge: Ein Schalter für beide Hint-Arten unter Editor > Inlay Hints.
* Bundle-Keys für Name, Beschreibung und beide Tooltips in `AsnBundle.properties` (CRLF erhalten).
* Vorschau-Datei `inlayProviders/asn1.oid.arcs/preview.asn` in `language`-Ressourcen.
* Vorschau enthält Modulkopf und `OBJECT IDENTIFIER`-Wert.

## Aufgabe 5: Tests (`feature/editor`, neu)

* `AsnOidArcInlayHintsProviderTest` mit Aufzeichnungs-Sink wie in `AsnTagModeInlayHintsProviderTest`.
* Beispielmodul mit Modulkopf und zwei Werten, gemeinsame Hints beider Arten, eigener erwarteter Text.
* Beispiele: nur Name, nur Zahl, Name mit Zahl, unbekannte Namen/Zahlen, tiefe Pfade, Kommentare zwischen Arcs.
* Negativfälle: `RELATIVE-OID`, unbekannter Typ, Verweis auf Wertzuweisung, `name(wert)`, Arc hinter unbekanntem Arc.
* Unvollständige Eingaben: jedes Präfix des Beispiels ohne Ausnahme, leere Datei, nur Kommentar, offene Klammer.
* Vorschau-Datei per Test gegen den Provider prüfen.
* `AsnObjIdSupport`-Test für `isObjectIdentifierValueAt` (`OBJECT IDENTIFIER`, `RELATIVE-OID`, unbekannt).
* KDoc mit Anwendungsfall für jede Testmethode.

## Aufgabe 6: Dokumentation

* `docs/docs/module-definition.md`: Abschnitt „Object Identifier Inlay Hints“ mit gemeinsamem Schalter, Beispiel, Abschaltort, Einschränkungen.
* README: Feature-Bullet und Zeilen im Implementierungsstatus (Modulkopf und Object Identifier Value) ergänzen.
* `CHANGELOG.md` unter `[Unreleased]` / `Added`, Feature-Liste in `plugin/src/main/resources/META-INF/plugin.xml` ergänzen.

## Aufgabe 7: Abschluss

* Plan nach `.claude/plans/OidArcInlayHints.md` kopieren.
* Build `build` über einen Agenten ausführen, `verifyPlugin` nicht ausführen.
* `git status` prüfen, alle neuen und geänderten Dateien einzeln per `git add` stagen.
