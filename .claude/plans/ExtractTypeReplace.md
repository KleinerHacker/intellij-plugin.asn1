# Plan: Gleiche Typen beim Auslagern ersetzen (Overlay mit Checkboxen)

## 1 Testkorrektur der 6 offenen Fehlschläge (`AsnExtractTypeIntentionTest`)

* Hilfsfunktion `apply` ruft `AsnExtractTypeIntention` direkt auf: `isAvailable` prüfen, dann `invoke` am Element unter dem Caret.
* Ein eigener Test prüft die Registrierung über `findSingleIntention` und `launchAction`, genau ein Aufruf je Test.
* Nach jedem Auslagern das Template beenden und prüfen, dass `InplaceRefactoring.getActiveInplaceRenamer(editor)` leer ist.
* `testTypeAssignmentIsExtractedRecursively`: zweiter Aufruf im selben Editor ebenfalls direkt, Verfügbarkeit separat geprüft.
* Negativfälle (`assertDoesntContain`) zusätzlich über `isAvailable` prüfen, damit sie nicht leer bestehen.
* Nach der Korrektur Build erneut ausführen; bleibt ein Fehlschlag, Ursache an der Plattform-Intention-Liste gezielt eingrenzen.

## 2 Treffersuche (`language.feature.inspection`, neues internes Objekt `AsnExtractTypeMatcher`)

* `signatureOf(typeNotation)`: signifikante Kinder (Tags, Wörter, Listen, Constraints) ohne Leerraum und Kommentare, als Tokentext.
* Quelle ist der Typ der auslagernden Wert- oder Typzuweisung; Suche im ganzen Modul-Body über `SyntaxTraverser`.
* Kandidaten: jedes `TYPE_NOTATION` im Modul: Wert-/Typzuweisungen, Komponenten, Elementtypen; nicht die Quelle, nicht in der Quelle.
* Treffer `IDENTICAL`: Signatur gleich; Tags und Constraints gehören zum Typ, `INTEGER` trifft nicht `INTEGER (1..9)`.
* Treffer `EXTENDED`: Signatur der Quelle liegt zusammenhängend darin; davor nur Tags, dahinter nur Constraints (X.680 Kl. 49).
* Ersetzt wird bei `EXTENDED` nur der Teilbereich der Quelle; Tags und Constraints drumherum bleiben stehen.
* Äußerste Treffer zuerst, keine überlappenden Treffer; Typen mit Fehlerelementen oder leerem Text nie.
* Rückgabe: Liste von Treffern mit Art und Ersetzungsbereich, aufsteigend nach Offset.

## 3 Overlay (`AsnExtractTypeDialog`, Muster `AsnTagDefaultChangeDialog`)

* Modaler Dialog mit zwei Checkboxen: *Gleiche Typen ersetzen* (Anzahl) und *Vollständige Typen ersetzen* (Anzahl).
* Zweite Checkbox *Vollständige Typen ersetzen* bekommt einen Tooltip mit Erklärung und Beispiel (`INTEGER (1..9)` wird `PersonType (1..9)`).
* Tooltip nennt: Tags und Constraints am Treffer bleiben erhalten; ersetzt wird nur der gleiche Typanteil.
* Zweite Checkbox nur sichtbar bei Treffern der Art `EXTENDED`, die erste nur bei Treffern der Art `IDENTICAL`.
* Dialog erscheint nur, wenn es mindestens einen Treffer gibt; sonst wird sofort ausgelagert.
* Ergebnis `AsnExtractTypeChoice(replaceIdentical, replaceExtended)`; Abbrechen liefert `null` und ändert nichts.
* Gemerkter Zustand der Checkboxen über `PropertiesComponent`; Vorgabe erste Checkbox an, zweite aus.
* `answerInTests(disposable, answer)` und `@TestOnly`-Hook wie beim Tag-Default-Dialog.
* Im Unit-Test-Modus ohne Hook antwortet der Dialog mit den gemerkten Zuständen, ohne UI.

## 4 Ablauf (`AsnExtractTypeSupport.extract`)

* Treffer ermitteln, bei Treffern `AsnExtractTypeDialog.ask`; bei Abbruch endet `extract` ohne Änderung.
* Alle Änderungen in einem Schreibbefehl: Ersetzungen und Einfügung des neuen Typs, absteigend nach Offset.
* Quelle wird immer durch den neuen Namen ersetzt; gewählte Treffer durch den Namen bzw. den Teilbereich.
* `RangeMarker` auf der Einfügung statt fester Offsets für Formatierung und Wiederfinden der neuen Typzuweisung.
* Danach Commit, Formatierung des eingefügten Bereichs, Caret in den Namen, In-Place-Umbenennen wie bisher.
* Intention und Quickfix nutzen dieselbe Funktion; Typ→Typ und Wert→Typ verhalten sich identisch.

## 5 Texte (`AsnBundle.properties`)

* `dialog.extract-type.title`, `dialog.extract-type.identical` und `dialog.extract-type.complete` mit Anzahl (Singular/Plural).
* `dialog.extract-type.complete.tooltip` mit Erklärung und Beispiel; Tooltip über `setToolTipText` der Checkbox.
* Schaltflächentexte aus den Standardtexten der Plattform, keine neuen Schlüssel.

## 6 Tests (`language/src/test`, Package-Spiegel)

* Neu `AsnExtractTypeMatcherTest`: gleiche Tokens, Leerzeichen und Kommentare egal, `(1..9)` gleich `(1 .. 9)`, `INTEGER` gegen `INTEGER (1..9)`.
* Matcher: Tags, SEQUENCE mit anderem Komponentennamen, verschachtelte Treffer, Quelle ausgeschlossen, anderes Modul, unvollständige Typen.
* Neu `AsnExtractTypeDialogTest`: Texte, Tooltip der zweiten Checkbox, Sichtbarkeit, gemerkter Zustand, Abbrechen, OK je Kombination.
* Neu `AsnExtractTypeReplaceTest`: Matrix Wert→Typ und Typ→Typ gegen Fundstelle (Wertzuweisung, Typzuweisung, Komponente, Elementtyp).
* Matrix zusätzlich gegen Auswahl: nichts, nur gleiche, nur erweiterte, beide; jeweils über Intention und Quickfix.
* Prüft: Abbrechen ändert nichts; ohne Treffer kein Dialog; Werte bleiben über die neue Kette fehlerfrei geprüft.
* `Person ::= INTEGER` mit weiteren `INTEGER` und `INTEGER (1..9)`: genau die gewählten Stellen werden ersetzt.
* Bestehende Auslager-Tests bleiben grün; Dialog antwortet dort ohne Treffer nie.

## 7 Dokumentation

* `CHANGELOG.md` unter `[UNRELEASED]`: Ersetzen gleicher Typen mit Overlay, erweiterte Treffer, Abbrechen.
* `README.md`: Feature und Implementation-Status ergänzen (Skill `readme`).
* `plugin.xml`: Feature-Eintrag *Extract type* um das Ersetzen gleicher Typen erweitern.
* `docs/docs/type-assignment.md`: Abschnitt *Extract a Type* um das Overlay und die Treffer-Regeln erweitern.
* Intention-Beschreibung `AsnExtractTypeIntention/description.html` anpassen.
* KDoc für jedes neue öffentliche Mitglied, detailliertes KDoc für jede Testmethode.

## 8 Build und Git

* Gradle-Target `build` über einen Agent ausführen, nur das Ergebnis berichten; `verifyPlugin` NICHT ausführen.
* Fehlschläge zuerst beheben, bevor etwas als fertig gemeldet wird.
* Plan nach `.claude/plans/ExtractTypeReplace.md` kopieren und per `git add` stagen.
* Vor der Abschlussmeldung `git status` prüfen; jede berührte Datei per explizitem Pfad stagen.
* Keine Commits, Pushes oder sonstige Git-Server-Aktionen.
