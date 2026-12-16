# Farbeinstellungen: Gruppen für Highlightings, Operator zusammenführen, Text korrigieren

## Entscheidungen

* Betroffen ist nur die Seite Color Scheme > ASN.1 (`AsnColorSettingsPage`); Code Style Tabs bleiben unverändert
* Gruppen entstehen über `//` im Anzeigenamen des `AttributesDescriptor`, Quelle: Dokumentation "Syntax Highlighter and Color Settings Page"
* Der Eintrag "Keyword" bleibt allein auf oberster Ebene
* Gruppe "Comments": Line comment, Block comment
* Gruppe "Literals": Number, String, Valid string escape
* Gruppe "Operators and punctuation": Operator, Braces brackets and parentheses, Comma
* Gruppe "Names": Module name, Object identifier arc name, Value assignment name, Type assignment name
* Gruppe "Names" außerdem: Component (field) name, Class type field name, Named value (constant) name
* Gruppe "Errors and hints": Bad character, Unresolved reference, Unused declaration
* "Assignment operator" und "Constraint operator" werden ein Eintrag "Operator"; `::=` und Constraint-Operatoren nutzen eine Farbe
* Der Schlüssel `ASN1_ASSIGNMENT` entfällt; eine dafür gespeicherte Nutzerfarbe geht verloren, die Vorgabe `OPERATION_SIGN` bleibt
* Text "Class type field name (&Name) and reference" wird "Class type field name and reference", Klammer entfällt

## Schritt 1: Web-Recherche

* Dokumentation prüfen: Verhalten von `//` in `AttributesDescriptor`, Tiefe der Gruppen, Sortierung innerhalb der Gruppe
* Prüfen, ob die Seite wegen `com.intellij.colorSettings` ab 2026.3 in `plugin.xml` geändert werden muss
* Ergebnis in den Schritten 2 und 3 berücksichtigen, bei Abweichung den Plan anpassen

## Schritt 2: Highlighter und Seite

* `AsnSyntaxHighlighter.kt`: `ASSIGNMENT` und `ASSIGNMENT_KEYS` entfernen, `ASSIGN` nutzt `OPERATOR`
* `AsnSyntaxHighlighter.kt`: KDoc von `OPERATOR` auf `::=` und Constraint-Operatoren erweitern
* `AsnColorSettingsPage.kt`: Deskriptor "assignment" entfernen, Beschreibungen mit Gruppenpfad aus dem Bundle
* `AsnColorSettingsPage.kt`: Reihenfolge der Deskriptoren nach Gruppen ordnen
* `AsnBundle.properties`: Schlüssel `color-settings.*` mit Präfix der Gruppe und `//` versehen
* `AsnBundle.properties`: `color-settings.assignment` entfernen, `color-settings.operator` heißt "Operator"
* `AsnBundle.properties`: Text von `color-settings.type-field-name` ohne `(&Name)`
* Vorschautext der Seite prüfen, `::=` bleibt als normaler Operator ohne eigenes Tag

## Schritt 3: Tests

* `AsnSyntaxHighlighterTest`: `::=` liefert `OPERATOR`, Vorgabe von `OPERATOR` bleibt `OPERATION_SIGN`
* `AsnColorSettingsPageTest`: Liste der Deskriptoren ohne `ASSIGNMENT`, jeder Schlüssel des Highlighters kommt vor
* `AsnColorSettingsPageTest`: Neue Methode prüft, dass jeder Anzeigename genau einen Gruppenpfad mit `//` hat, außer "Keyword"
* `AsnColorSettingsPageTest`: Neue Methode prüft, dass kein Anzeigename `&` enthält
* `AsnBundleTest`: Erwartung für `color-settings.unused-declaration` auf den neuen Pfad umstellen
* Alle neuen Methoden mit KDoc zum Use Case

## Schritt 4: Dokumentation und Git

* `docs/docs/class-assignment.md`: Namen der Farben mit Gruppe angeben
* Weitere Docs, `README.md` und `plugin.xml` auf Erwähnungen der Farben prüfen und anpassen
* `CHANGELOG.md`: Eintrag unter `[UNRELEASED]` zu Gruppen, einem Operator und dem Text
* Plan nach `.claude/plans/ColorSettings-Groups.md` kopieren
* Alle geänderten Dateien einzeln mit `git add` stagen, kein Commit
* Build mit Gradle-Target `build` über einen Agenten ausführen, `verifyPlugin` nie

## Verifikation

* Build und alle Tests grün
* Color Scheme > ASN.1 zeigt fünf Gruppen und "Keyword" als Liste
* `::=` und `..` haben dieselbe Farbe "Operator"
* "Class type field name and reference" erscheint ohne Klammer
