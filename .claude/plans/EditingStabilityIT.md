# Plan: Editier-Stabilitätstests (Tippen und Bearbeiten)

## 1. Testdatei und Geltungsbereich

* Neue Klasse `AsnEditingStabilityIT` im Paket `language.parser`, Datei `AsnEditingStabilityIT.kt`
* Erbt `BasePlatformTestCase`, Namensendung `IT` lässt sie im Task `integrationTest` laufen
* Nutzt die bestehende `AsnCompleteSyntax.asn` als gültiges, komplexes Ausgangsskript
* Keine neue Sample-Datei, keine Änderung an Produktionscode

## 2. Gemeinsame Hilfsmethoden

* `assertErrorsStayLocal(file)`: sammelt `PsiErrorElement`, prüft deren Eingrenzung
* Eingrenzung: Fehler bleibt innerhalb umschließender Zuweisung, Komponente oder Klammerstruktur
* Struktur über `PsiTreeUtil.getParentOfType` auf Zuweisungs- und Klammerelemente ermitteln
* Ohne umschließende Struktur darf der Fehler die eigene Zeile nicht verlassen
* Von allen folgenden Tests (Sweep, Mutation, Struktur) gemeinsam genutzt

## 3. Test: Schreiben eines gültigen Skripts

* `testTypingCompleteSampleStaysStable` baut den Sample-Text schrittweise über `myFixture.type()` auf
* Schnittpunkte wie in `AsnSemanticErrorsIT.testEveryPrefixIsCovered`: Zeilenumbruch, Leerzeichen, `{`, `}`
* An jedem Schnittpunkt `completeBasic()` auslösen, kein Absturz erwartet
* An jedem Schnittpunkt `assertErrorsStayLocal` auf den Zwischenstand anwenden
* Am Ende: Text entspricht exakt dem Sample, keine Fehlerelemente, wie `AsnCompleteSyntaxTest`

## 4. Erschöpfender Zeichen-Sweep über das gesamte Sample

* Hilfsmethode wendet an jeder Zeichenposition der Sample eine lokale Änderung an
* Änderung: Zeichen an der Position löschen und identisch neu einfügen
* Nutzt `PsiFileFactory.createFileFromText` wie `AsnSemanticErrorsIT`, kein Editor-Fixture, wegen Geschwindigkeit
* `testEveryCharacterSurvivesLocalEdit`: Schleife über jede Position des Samples
* An jeder Position: keine Exception, `assertErrorsStayLocal` auf das Ergebnis
* Deckt Tags, Zahlen, Bezeichner, Strings, Kommentare und Klammern gleichermaßen ab

## 5. Gezielte Mutation aller Zahlen und Bezeichner

* Hilfsmethode findet jede Zahl im Sample per Regex: Tags, Bit-/Enum-Werte, Constraints, OID-Arcs, Konstanten
* `testEditingEveryNumberLiteral`: je Fundstelle Ziffer anhängen, entfernen, Vorzeichen wechseln
* Deckt ausdrücklich die Zahl im Tag ab (`[0]` ↔ `[05]`), der beobachtete Fehlerfall
* Hilfsmethode findet jede Bezeichner-/Referenzstelle (Typ-, Wert-, Feldname) im Sample
* `testEditingEveryIdentifier`: je Fundstelle Zeichen einfügen und wieder löschen
* Beide Tests nutzen `myFixture.configureByText` und echtes Tippen, Completion wird einbezogen
* Je Fundstelle: Exception, `completeBasic()`-Ergebnis, `assertErrorsStayLocal` geprüft

## 6. Strukturelle Änderungen an kritischen Konstrukten

* Je Szenario: Sample per `configureByText` laden, Caret an die kritische Stelle setzen
* `testEditingNestedComponentList`: neue Komponente in die verschachtelte `address`-SEQUENCE von `person` einfügen
* `testEditingChoiceAlternative`: neue Alternative in die verschachtelte `polygon`-CHOICE von `shape` einfügen
* `testEditingModuleBoundary`: neues Modul zwischen `Explicit-Module` und `Implicit-Module` einfügen
* `testEditingInformationObjectSyntax`: optionale Gruppe `RESULT`/`FALLBACK` in `syntaxOperation` ändern
* Jedes Szenario prüft Exception, erwartete Completion-Einträge an der Editierstelle, Fehler-Eingrenzung

## 7. Dokumentation der Tests

* Jede Testmethode mit KDoc nach Schema `Use case` / `Expected`
* Klassen-KDoc beschreibt Zweck: Stabilität von Parser und Completion beim Tippen und Editieren

## 8. Prüfung bestehender Dokumentation

* README, CHANGELOG, MkDocs, `plugin.xml`: prüfen, keine Änderung erwartet, da kein neues Feature

## 9. Build und Git

* Gradle `build` über genau einen Agenten ausführen, `verifyPlugin` nie
* Pro Datei genau ein Schreibvorgang
* Plan nach `.claude/plans/EditingStabilityIT.md` kopieren
* Datei einzeln mit `git add <Pfad>` stagen, vorher `git status`; kein Commit, kein Push
