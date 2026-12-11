# Tag-Default umstellen mit Erhalt der Bedeutung

* Zielablage: `.claude/plans/TagDefaultMeaning.md`, per `git add` zusammen mit der Umsetzung.

## Aufgabe 1: Umschreibe-Logik (`feature/inspection/AsnTagDefaultRewriter.kt`, neu)

* Ermittelt aus dem PSI vor der Änderung alle Textänderungen für einen Wechsel von altem zu neuem Default.
* Tags ohne Modus: alten impliziten Modus schreiben, wenn er vom neuen abweicht (`AsnTagDefault.impliedMode`).
* Vor ungetaggtem `CHOICE` nichts schreiben, dort gilt immer `EXPLICIT` (`AsnTagSupport.isUntaggedChoiceBehind`).
* Weg von `AUTOMATIC`: automatisch getaggte Listen (`isAutomaticallyTagged`) bekommen `[0]`, `[1]`, … ausgeschrieben.
* Ausgeschriebene Auto-Tags erhalten `IMPLICIT` nur, wenn der neue Default es nicht ohnehin impliziert.
* Hin zu `AUTOMATIC`: ungetaggte Komponentenlisten zählen, sie ändern sich unvermeidbar (X.680 24.2).
* Option „redundante Modi entfernen“: geschriebene Modi gleich dem neuen impliziten Modus entfernen.
* Ergebnis: Anzahl betroffener Tags, Anzahl betroffener Listen, Liste der Textänderungen.
* Anwenden von hinten nach vorne, danach Modulkopf ändern, alles in einem `WriteCommandAction` (ein Undo-Schritt).

## Aufgabe 2: Dialog (`feature/inspection/AsnTagDefaultChangeDialog.kt`, neu)

* `DialogWrapper` mit Titel „Change Tag Default“ und Text nach Variante A.
* Text: neuer Default, Anzahl Tags ohne Modus mit Bedeutungsänderung, Hinweis auf ungeparste Typzuweisungen.
* Bei Wechsel zu `AUTOMATIC` zusätzlicher Hinweis auf automatisch getaggte Komponentenlisten.
* Checkbox „Remove IMPLICIT and EXPLICIT that become redundant“, Zustand über `PropertiesComponent` gemerkt.
* Buttons „Keep Meaning of Tags“, „Change Default Only“, „Cancel“.
* Ergebnis als Enum bzw. Datenklasse: Bedeutung erhalten (mit Checkbox-Wert), nur Default, Abbruch.
* Testersatz: `@TestOnly`-Hook für eine vorgegebene Antwort, im Testmodus statt des echten Dialogs.
* Texte über `AsnBundle`, API-Details (`DialogWrapper`, Aktionen, `PropertiesComponent`) per Websuche prüfen.

## Aufgabe 3: `AsnSetTagDefaultIntention` anpassen

* `startInWriteAction()` liefert `false`, Dialog außerhalb der Schreibaktion.
* Dialog nur zeigen, wenn Tags, Listen oder redundante Modi betroffen sind; sonst direkt umstellen.
* „Change Default Only“ entspricht dem bisherigen Verhalten, Abbruch ändert nichts.
* Vorschau (`generatePreview`) zeigt nur die Änderung des Modulkopfs, ohne Dialog.
* KDoc der Klasse an neues Verhalten anpassen.

## Aufgabe 4: Tests

* Gekreuzt: alle 12 Wechsel (Ausgang kein/`EXPLICIT`/`IMPLICIT`/`AUTOMATIC` × Ziel der vier Intentions).
* Gekreuzt mit allen 4 Auswahlen: Erhalten mit Haken, Erhalten ohne Haken, Nur Default, Abbruch.
* Tabellengetrieben über ein Beispielmodul, jede der 48 Kombinationen mit eigenem erwarteten Text.
* Beispielmodul: Tag ohne/mit `IMPLICIT`/`EXPLICIT`, vor ungetaggtem `CHOICE`, mehrfache Tags, Listen mit/ohne Tags.
* Zusätzlich je Wechsel: Modul ohne Betroffene zeigt keinen Dialog, Zählung im Dialogtext stimmt.
* `AsnTagDefaultRewriterTest`: verschachtelte Listen, unvollständige Tags, Module ohne Körper ohne Ausnahme.
* Haken-Zustand: Merken über `PropertiesComponent` prüfen.
* Bestehende Tests `testSetTagDefault*` unverändert grün halten.

## Aufgabe 5: Dokumentation

* KDoc für alle öffentlichen Member und Testmethoden.
* `docs/docs/tagging.md`: Abschnitt zum Umstellen des Tag-Defaults mit Dialog und Einschränkung bei Typzuweisungen.
* `intentionDescriptions` der vier Tag-Default-Intentions um den Dialog ergänzen.
* README, `CHANGELOG.md` unter `[UNRELEASED]`, Feature-Liste in `plugin.xml` prüfen und anpassen.

## Aufgabe 6: Abschluss

* Plan nach `.claude/plans/TagDefaultMeaning.md` kopieren.
* Build `build` über einen Agenten ausführen, `verifyPlugin` nicht ausführen.
* `git status` prüfen, alle neuen und geänderten Dateien einzeln per `git add` stagen.
