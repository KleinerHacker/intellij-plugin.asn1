# Formatter

## Entscheidungen

* Einstellung liegt unter Settings > Editor > Code Style > ASN.1 (CustomCodeStyleSettings)
* Alles kommt in das Modul `language` (Editor-Funktion); im Modul `plugin` ändert sich nichts
* Texte kommen in `AsnBundle.properties` im Modul `resources`, dort bereits der einzige Ort für lokalisierte Texte
* Formatter (`AsnFormattingModelBuilder`) liegt im Package `language.feature.structure` (vom User entschieden)
* Code-Style-Settings und Provider liegen im Package `language.settings` (laut architecture.md vorhandene Paketart, Settings-Seiten sind in `language` erlaubt)
* Annotator liegt in `language.parser`, Quickfix in `language.feature.quickfix`
* Testressourcen und Tests liegen im Modul `language`
* Die frühere Dreier-Auswahl (einzeilig / wenn passend / umgebrochen) entfällt, ersetzt durch fünf Optionen
* X.680 schreibt kein Layout vor (Klausel 5.6, 11.1.3 bis 11.1.6); die Standardwerte sind eine eigene Konvention des Plugins
* Formatter ändert nur Whitespace, nie Tokens; Kommentare bleiben erhalten
* Kein automatischer String-Umbruch: Strings bleiben unverändert (Umbruch im `cstring` ändert laut X.680 11.14.1 den Wert)
* Stattdessen: mehrzeilige Strings erhalten eine Warnung und einen Quickfix auf die einzeilige Form
* Ziel-Format (Beispiel des Users, Optionen 1a, 2c, 4a):
  * `Complete-Module { iso(1) identified-organization(3) dod 6 }`
  * `DEFINITIONS`
  * `    XER INSTRUCTIONS` / `    AUTOMATIC TAGS` / `    EXTENSIBILITY IMPLIED` (je eine Zeile, eingerückt)
  * `::= BEGIN`

## Optionen Modul-Header

* Option 1 (OID):
  * a) OID in einer Zeile (Standard)
  * b) OID umgebrochen: `{` am Zeilenende, jede Komponente eingerückt in eigener Zeile, `}` in eigener Zeile
* Option 2 (DEFINITIONS-Elemente):
  * a) immer in einer Zeile, `::=` folgt in derselben Zeile
  * b) in einer Zeile, wenn nur ein Element gesetzt ist, z. B. nur `AUTOMATIC TAGS` (Standard); `::=` folgt in derselben Zeile
  * c) immer umbrechen, Einrückung berücksichtigen (wie im Beispiel); `::=` in eigener Zeile
  * bei b) mit mehreren Elementen gilt das Verhalten von c)
* Option 3 (Einrückung):
  * allgemeiner Indent für ASN.1, Standard wie Java (4 Leerzeichen, Fortsetzung 8, keine Tabs)
* Option 4 (BEGIN):
  * a) in gleicher Zeile wie `::=` (Standard)
  * b) in neuer Zeile nach `::=`
* Option 5 (Leerzeichen um `::=`), Boolean:
  * true: ` ::= ` mit Leerzeichen davor und danach (Standard)
  * false: `::=` ohne Leerzeichen
  * gilt für jedes `::=`, auch in Zuweisungen im Modul-Inhalt
  * am Zeilenanfang oder -ende entfällt das Leerzeichen ohnehin
* Standardkombination: 1a, 2b, 3 Java-Standard, 4a, 5 true

## Festes Verhalten Modul-Inhalt (nicht einstellbar)

* Alle Member zwischen `BEGIN` und `END` werden um genau 1 Indent eingerückt
* Die Größe des Indents kommt aus Option 3
* `END` steht ohne Einrückung

## 1. Code-Style-Settings

* Enums `AsnOidWrap`, `AsnDefinitionsWrap`, `AsnBeginWrap` mit je einer Konstante pro Option anlegen
* `AsnCodeStyleSettings` (CustomCodeStyleSettings) mit drei Auswahl-Feldern und Boolean `SPACE_AROUND_ASSIGN` samt Standardwerten anlegen
* Feldtypen und Speicherung der Auswahl-Optionen vor der Umsetzung per Web-Recherche der Plattform-API klären
* `AsnLanguageCodeStyleSettingsProvider` mit `customizeSettings` für die Standard-Tabs der IDE anlegen
* Tab „Tabs and Indents“: Indent-Optionen (Indent, Fortsetzung, Tabs), Standard wie Java (4 / 8 / keine Tabs)
* Tab „Wrapping and Braces“: Dropdowns für Option 1 (OID), Option 2 (DEFINITIONS) und Option 4 (BEGIN)
* Tab „Spacing“: Checkbox für Option 5 (Leerzeichen um `::=`)
* Pro Tab Vorschau-Code mit Beispielmodul (Header, Member, `::=`)
* `AsnCodeStyleSettingsProvider` für die Seite unter Code Style anlegen
* Texte der Optionen und Gruppen über `AsnBundle` (I18N) in `AsnBundle.properties`, Registrierung in `asn-1-language.xml`

## 2. Formatter

* `AsnFormattingModelBuilder` mit `createModel(FormattingContext)` anlegen, registriert über `lang.formatter`
* Blockbaum über `ASTBlock` aufbauen, robust gegen Error-Elemente und fehlende Kinder
* Option 1: OID einzeilig mit Leerzeichen oder je Komponente in eigener eingerückter Zeile
* Option 2: Umbruch vor jedem Element nach `DEFINITIONS` abhängig von Anzahl und Modus, Einrückung über Indent
* Option 2: `::=` bei a) und b) in der Zeile der Elemente, bei c) in eigener Zeile
* Option 4: `BEGIN` hinter `::=` oder in neuer Zeile
* Option 5: `SpacingBuilder` setzt vor und nach `ASSIGN` ein oder kein Leerzeichen
* Modul-Inhalt: jedes Member in `MODULE_BODY` mit `Indent.getNormalIndent()`, `END` mit `Indent.getNoneIndent()`
* Strings (`STRING_START` bis `STRING_END`) als unveränderlicher Block, Inhalt nie anfassen
* Kommentare im Header: Zeilenkommentar erzwingt Umbruch

## 3. Warnung und Quickfix für mehrzeilige Strings

* Neuer `AsnMultiLineStringAnnotator` in `language.parser`, registriert in `asn-1-language.xml` neben den anderen Annotatoren
* Warnung auf `stringValue`, wenn ein `STRING_TEXT` einen Zeilenumbruch enthält und `STRING_END` vorhanden ist
* Nur Character Strings (`"..."`), Bit- und Octet-Strings bleiben unberührt
* Neuer Quickfix `AsnJoinMultiLineStringFix` in `language.feature.quickfix`, Muster wie `AsnRemoveUnusedDeclarationFix`
* Quickfix entfernt Zeilenumbruch samt angrenzenden Leerzeichen und Tabs, Regel wie in `AsnValueEvaluator.text`
* Der Wert des Strings bleibt dadurch exakt gleich
* Warn- und Fix-Text über `AsnBundle` (I18N) in `AsnBundle.properties`
* Unvollständige Strings ohne `STRING_END` ohne Warnung und ohne Exception

## 4. Tests

* Testressource `language/src/test/resources/formatting/AsnUnformatted.asn`: bewusst falsch formatiertes, gültiges ASN.1
* Testressource `language/src/test/resources/formatting/AsnFormatted.asn`: erwartetes Ergebnis der Formatierung mit Standardeinstellungen
* Unformatted enthält: Header in einer Zeile mit falschen Leerzeichen, `::=` ohne Leerzeichen, nicht eingerückte Member
* Unformatted enthält außerdem: Kommentare, einen mehrzeiligen String, falsche Einrückung, mehrere Leerzeichen und Leerzeilen
* `AsnFormatterFileTest` formatiert Unformatted und vergleicht mit Formatted, prüft zusätzlich Idempotenz von Formatted
* Beide Dateien bleiben frei von Parser-Fehlern
* `AsnFormatterTest` pro Option und Standardkombination mit `CodeStyleManager.reformat` und `checkResult`
* Option 5: `::=` mit und ohne Leerzeichen im Header und in Zuweisungen
* Modul-Inhalt: Member eingerückt, `END` am Zeilenanfang, Indent-Größe aus Option 3
* Idempotenz: zweimal formatieren ergibt gleiches Ergebnis
* Strings: mehrzeiliger und einzeiliger String bleiben beim Formatieren byte-gleich
* `AsnMultiLineStringAnnotatorTest`: Warnung bei Umbruch, keine Warnung bei einzeiligem, Bit- und Octet-String
* `AsnJoinMultiLineStringFixTest`: Ergebnis einzeilig, Wert über `AsnValueEvaluator` vorher und nachher gleich
* Quickfix mit Doppel-Anführungszeichen-Paar und Tabs vor und nach dem Umbruch
* Unvollständige Header, Module und Strings (jedes Präfix, leere Datei, nur Kommentar) ohne Exception
* Header mit Kommentaren zwischen den Teilen
* Alle Testmethoden mit KDoc zum Use Case

## 5. Dokumentation und Git

* `architecture.md`: `feature.structure` um Formatter ergänzen
* README: Abschnitte Formatting und String-Warnung in Implementation Status, Datum aktualisieren
* `plugin.xml` Description: Formatter, String-Warnung und Quickfix unter Language
* MkDocs: Seite `formatting.md`, `nav` in `mkdocs.yml`, `index.md`, `module-definition.md`
* CHANGELOG.md: Einträge unter `[Unreleased]`
* `AsnCompleteSyntax.asn` bleibt unverändert, da kein mehrzeiliger String ohne Warnung zulässig sein soll
* Alle neuen und geänderten Dateien einzeln mit `git add` stagen
* Build mit Gradle-Target `build` über Agent ausführen

## Umfang

* Umgesetzt wird alles bis hierhin in einem ersten Schritt
* Weitere Formatierungsoptionen folgen danach in eigenen Schritten

## Später (nicht Teil dieses Schritts)

* Einrückung innerhalb der Member (SEQUENCE, CHOICE, Werte, Constraints)
* Behandlung von `IMPORTS` / `EXPORTS` im Modul-Inhalt
* Weitere Formatter-Punkte
