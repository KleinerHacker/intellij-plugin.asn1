# Plan: Wertprüfung und Objekt-Typfeld-Completion für ObjectClassFieldType (X.681 Klausel 9.4 und 14)

## 1. Resolver-Kern

* `AsnObjectClassFieldSupport`: neue Funktion `fixedTypeNotationOf(typeNotation)` ergänzen
* Liefert die `typeNotation` eines Wertfelds (`&id INTEGER`), `null` bei Typfeld, unbekannter Klasse oder unbekanntem Feld
* `AsnTypeResolver.resolve`: Kurzschluss-Prüfung um `fixedTypeNotationOf` erweitern
* `AsnTypeResolver.follow`: Kettenschritt um `fixedTypeNotationOf` erweitern, direkt nach dem `definedType`-Zweig
* Verkettung, Zyklenerkennung und Caching bleiben unverändert, sie arbeiten bereits generisch auf `PsiElement`
* Ein Typfeld bleibt wie bisher `RESOLVED` auf sich selbst, also ungeprüft (offener Typ, X.681 Klausel 14)
* KDoc von `resolve`/`follow` um den neuen Kettenschritt ergänzen

## 2. Wirkung an den bestehenden Prüfstellen

* Keine Änderung an `AsnAnnotator.checkValueMatchesType`, `checkComponentDefaultValueType`, `checkNamedValue` nötig
* Keine Änderung an `isCompatibleType`, `AsnTagSupport`, `AsnConstraintSupport`/`AsnConstraintEvaluator` nötig
* Alle nutzen bereits `AsnTypeResolver` und profitieren automatisch von der Kettenerweiterung
* Damit wirkt die Prüfung überall, wo `objectClassFieldType` als Typ steht (Zuweisung, Komponente, `SEQUENCE OF`, DEFAULT)

## 3. Tests

* `AsnTypeResolverTest`: Wertfeld mit festem Typ wird zu dessen `typeNotation` aufgelöst, `builtinTypeOf` korrekt
* `AsnTypeResolverTest`: Typfeld bleibt `RESOLVED` auf sich selbst, `builtinTypeOf` liefert `null`
* `AsnTypeResolverTest`: unbekannte Klasse und unbekanntes Feld liefern ebenfalls `null`, kein Fehler
* `AsnTypeResolverTest`: verkettetes Wertfeld, dessen eigener Feldtyp ein weiterer Alias oder `objectClassFieldType` ist
* `AsnSemanticErrors.asn`: Wertzuweisung mit falschem Werttyp gegen ein Wertfeld in `ObjectClassField-Errors` ergänzen
* Prüft, dass `annotator.value.type-mismatch` jetzt auch über ein Wertfeld ausgelöst wird
* `AsnAnnotatorCatalogIT`: neuen Fall in die bestehende `objectClassFieldCases`-Matrix aufnehmen

## 4. Objekt-Typfeld-Position (z. B. `ARGUMENT`/`&Argument`)

* `ObjectProvider.addTypes` bietet bisher nur Basistypen und Typzuweisungen an, keine Klassen
* Dort zusätzlich `BuiltinTypeProvider.addClassAssignments(position, result)` aufrufen
* Damit wird eine Klasse auch vorgeschlagen, wenn einem Typfeld eines Objekts `Klasse.&Feld` zugewiesen wird
* `ObjectClassFieldProvider`/`TableConstraintProvider` greifen dort bereits rein strukturell, keine Änderung nötig
* Korrektur während der Umsetzung: In der `WITH SYNTAX`-Notation riss die flache `objectItem`-Schleife
  `Klasse.&Feld` bisher auseinander, das "&" startete fälschlich eine neue Feldzuweisung
* `AsnGrammar.bnf`: `objectItem` um `(&objectClassFieldTypeGuard objectClassFieldType)` vor `objectFieldSetting` erweitert
* Referenzen, Annotator und Highlighting arbeiten weiterhin generisch auf `objectClassFieldType`, keine Änderung nötig
* `AsnCompleteSyntax.asn`: je ein Objekt in Raw- und `WITH SYNTAX`-Notation, dessen Typfeld mit `Klasse.&Feld` belegt wird
* Neuer Completion-Test: Klassen werden an dieser Position vorgeschlagen, in raw- und WITH-SYNTAX-Notation

## 5. Dokumentation

* `CHANGELOG.md`: Eintrag unter `[UNRELEASED]` für die erweiterte Wertprüfung
* Keine Änderung an `README.md`, `plugin.xml` oder MkDocs nötig, da keine neue Syntax entsteht

## 6. Nicht enthalten

* Tiefe Werttyp-Prüfung eines Objekts gegen ein über Table Constraint eingeschränktes Typfeld
* Bleibt weiterhin außen vor, wie bereits in der vorherigen Planung festgelegt

## 7. Build und Git

* Gradle `build` über genau einen Agenten ausführen; `verifyPlugin` nie; Fehler beheben bis grün
* Pro Datei genau ein Schreibvorgang
* Plan nach `.claude/plans/ObjectClassFieldValueCheck.md` kopieren
* Dateien einzeln mit `git add <Pfad>` stagen, vorher `git status`; kein Commit, kein Push
