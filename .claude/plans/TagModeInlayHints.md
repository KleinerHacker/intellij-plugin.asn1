# Inlay Hints für Tag-Modi und Tag-Default

* Zielablage: `.claude/plans/TagModeInlayHints.md`, per `git add` zusammen mit der Umsetzung.

## Aufgabe 1: Gemeinsame Tag-Logik (`parser/psi/AsnTagSupport.kt`)

* Neue Funktion `automaticModeOf(typeNotation)`: `EXPLICIT` vor ungetaggtem `CHOICE`, sonst `IMPLICIT` (X.680 24.2/28.2).
* Neue Funktion `automaticTagsOf(list)`: je getypter Komponente Index, `typeNotation` und automatischer Modus, leer ohne Auto-Tagging.
* Neue Funktion `tagDefaultAnchorOf(module)`: `ENCODING_REFERENCE_DEFAULT`, sonst `DEFINITIONS`, sonst `null`.
* `AsnTagDefaultRewriter` auf `automaticTagsOf` und `tagDefaultAnchorOf` umstellen, Verhalten unverändert.
* Bestehende Tests von Rewriter und Intentions bleiben unverändert grün.

## Aufgabe 2: Provider (`feature/editor/AsnTagModeInlayHintsProvider.kt`, neu)

* Deklarativer `InlayHintsProvider` mit `SharedBypassCollector`, nur öffentliche, nicht veraltete API.
* Option `written`: hinter `]` eines Tags ohne Modus Hint mit `AsnTagSupport.impliedModeOf`.
* Option `automatic`: vor jedem Komponententyp automatisch getaggter Listen Hint `[n] IMPLICIT` bzw. `[n] EXPLICIT`.
* Option `module`: Modulkopf ohne Tag-Default zeigt hinter `tagDefaultAnchorOf` den Hint `EXPLICIT TAGS` (X.680 12.2).
* Optionen per `sink.whenOptionEnabled(...)`, Position `InlineInlayPosition`, Format `HintFormat.default`.
* Hints von `written` und `module` klickbar per `InlayActionData` mit `PsiPointerInlayActionPayload`, nur wenn Intentions verfügbar.
* Unvollständiger Text: fehlendes `]`, Typ, Modul oder Anker ergibt keinen Hint, keine Ausnahme.
* KDoc für Klasse und alle öffentlichen Member, Konstanten für Provider-, Options- und Handler-IDs.

## Aufgabe 3: Klick auf Hint (`feature/editor/AsnTagModeInlayActionHandler.kt`, neu)

* `InlayActionHandler.handleClick(EditorMouseEvent, InlayActionPayload)`, nicht die veraltete Editor-Variante.
* Tag-Hint bietet `AsnToggleTagModeIntention`, Modul-Hint `AsnSetTagDefault{Explicit,Implicit,Automatic}Intention`, gefiltert per `isAvailable`.
* Auswahl als Popup (`JBPopupFactory`, `BaseListPopupStep`) an der Mausposition, Titel über `AsnBundle`.
* Ausführung: `startInWriteAction` in `WriteCommandAction`, sonst direkt; Tag-Default-Dialog läuft wie bei der Intention.
* Logik testbar getrennt: `actionsFor(element)` und `run(action, ...)`, Popup per `@TestOnly`-Hook ersetzbar.

## Aufgabe 4: Registrierung und Einstellungen

* `asn-1-language.xml`: `codeInsight.declarativeInlayProvider` für `ASN.1`, standardmäßig aktiv, Gruppe per Websuche prüfen.
* Drei `<option>`-Einträge `written`, `automatic`, `module`, standardmäßig aktiv, einzeln abschaltbar unter Editor > Inlay Hints.
* `codeInsight.inlayActionHandler` mit `handlerId` für den Klick-Handler registrieren.
* Bundle-Keys für Provider, Optionen und Popup-Titel in `AsnBundle.properties` (CRLF erhalten).
* Vorschau-Dateien `inlayProviders/<providerId>/preview.asn`, `written.asn`, `automatic.asn`, `module.asn` in `language`-Ressourcen.
* XML-Attribute, `InlayGroup`-Werte und Testmarker vor dem Schreiben per Websuche absichern.

## Aufgabe 5: Tests (`feature/editor`, neu)

* `AsnTagModeInlayHintsProviderTest` mit `DeclarativeInlayHintsProviderTestUtil.doTestProvider` und `enabledOptions`.
* Beispielmodul: Tag ohne/mit `IMPLICIT`/`EXPLICIT`, vor ungetaggtem `CHOICE`, Doppeltag, Listen mit/ohne Tags, verschachtelt.
* Gekreuzt: 4 Tag-Defaults (kein, `EXPLICIT`, `IMPLICIT`, `AUTOMATIC`) × 8 Optionskombinationen, je eigener erwarteter Text.
* Unvollständige Eingaben: jedes Präfix ohne Ausnahme, leere Datei, nur Kommentar; Vorschau-Dateien per `doTestPreview`.
* `AsnTagModeInlayActionHandlerTest`: Tag-Hint gekreuzt Tag-Defaults × Tagarten × Popup-Auswahl (Eintrag, Abbruch).
* Modul-Hint gekreuzt: 3 Popup-Einträge × 4 Dialogantworten, plus Popup-Abbruch; erwartete Texte je Kombination.
* `AsnTagSupport`-Tests um `automaticModeOf`, `automaticTagsOf`, `tagDefaultAnchorOf` ergänzen.
* KDoc mit Anwendungsfall für jede Testmethode.

## Aufgabe 6: Dokumentation

* `docs/docs/tagging.md`: Abschnitt „Inlay Hints“ mit drei Optionen, Klick-Popup, Abschaltort, Einschränkung auf Wertzuweisungen.
* README: Feature-Bullet und Zeile im Implementierungsstatus ergänzen.
* `CHANGELOG.md` unter `[Unreleased]`, Feature-Liste in `plugin/src/main/resources/META-INF/plugin.xml` ergänzen.

## Aufgabe 7: Abschluss

* Plan nach `.claude/plans/TagModeInlayHints.md` kopieren.
* Build `build` über einen Agenten ausführen, `verifyPlugin` nicht ausführen.
* `git status` prüfen, alle neuen und geänderten Dateien einzeln per `git add` stagen.
