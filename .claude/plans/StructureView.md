# Plan: Structure View für ASN.1

## 1. Verdrahtung wie in `inno-setup`

- `asn-1.language.xml` per `git mv` nach `language/src/main/resources/META-INF/asn-1-language.xml` verschieben
- `plugin/.../META-INF/plugin.xml`: `<content>` entfernen, Deskriptor per `xi:include` einbinden
- `language/src/test/resources/META-INF/plugin.xml`: Include-Pfad anpassen
- Kommentare im Deskriptor, in `language/build.gradle.kts` und `plugin/build.gradle.kts` anpassen
- Falls zum Kompilieren nötig: `bundledModule("intellij.platform.structureView")` in `plugin/build.gradle.kts` ergänzen
- Distribution prüfen: `asn-1.language.jar` liegt in `lib/`, nicht in `lib/modules/`

## 2. Knotenmodell (`plugin`, Package `org.pcsoft.intellij.plugin.asn1.structure`)

- `AsnStructureNodeBuilder`: PSI zu Knoten mit Name, Typ, Constraints, Attributen, Wert, Kindern
- Oberste Ebene: alle Module, darunter deren Value Assignments
- `SEQUENCE`/`SET`/`CHOICE`: alle deklarierten Komponenten, Werte über Komponentennamen zuordnen
- `SEQUENCE OF`/`SET OF`: erstes Kind ist der Elementtyp, z. B. `port : INTEGER`
- Nur bei „Werte anzeigen“: je Wert hinter `::=` ein Knoten `[0] : INTEGER`
- Verschachtelungen für Typknoten und Elementknoten rekursiv aufbauen
- Zusammengesetzte Knoten zeigen nur nicht aufklappbare Werte, z. B. Wertreferenzen
- Constraints und Werte einzeilig, nach 40 Zeichen mit `…` kürzen
- Unvollständigen Text ohne Exception behandeln
- Vorhandene Helfer nutzen: `AsnComponentTypeSupport`, `AsnCollectionTypeSupport`, `AsnConstraintSupport`, `AsnBuiltinType.phraseOf`

## 3. Kompakte Listen (Flat View)

- Gesamte Listenkette in einer Zeile, z. B. `matrix : SEQUENCE OF row SET OF INTEGER`
- Gilt auch bei nur einer Listenebene, Elementtyp-Knoten entfallen
- Jeder Constraint steht direkt hinter seiner Ebene und wird nach 20 Zeichen gekürzt
- `OPTIONAL`/`DEFAULT` der Komponente steht am Zeilenende
- Komponenten eines strukturierten innersten Elementtyps hängen direkt unter der Zeile
- Elementknoten `[0]` bleiben verschachtelt, ihr Typtext wird ebenfalls kompakt

## 4. Structure View

- `AsnStructureViewFactory`, `AsnStructureViewModel`, `AsnStructureViewElement` anlegen, Datei-Wurzelknoten ausblenden
- `lang.psiStructureViewFactory` in `plugin.xml` registrieren
- Beschriftung `name : Typ (Constraint) OPTIONAL = Wert` aus einzeln formatierten `PresentationData.addText`-Teilen
- Name und Typ normal und immer sichtbar, auch innerhalb kompakter Listen
- Constraints gedämpft violett, `OPTIONAL`/`DEFAULT` grau kursiv, Werte grau
- Navigation: Deklaration bzw. Elementtyp, bei Elementknoten der Wert
- Autoscroll für Module, Value Assignments und Komponenten unterstützen
- Sortierung `Sorter.ALPHA_SORTER` anbieten, Elementtyp zuerst, Indizes numerisch korrekt

## 5. Anzeigeoptionen

- `AsnStructureViewOptions`: vier Schalter als Filter ohne eigene Knotenfilterung
- „Attribute anzeigen“ standardmäßig an (`isReverted = true`)
- „Constraints anzeigen“, „Werte anzeigen“ und „Verschachtelte Listen kompakt“ standardmäßig aus
- Zustand über `StructureViewFactoryEx.isActionActive` lesen
- „Werte anzeigen“ und „Kompakt“ steuern zusätzlich die Kindknoten in `getChildren`
- Texte in neues Bundle `messages/AsnIdeBundle.properties` mit `AsnIdeBundle`
- Datei-Popup (Ctrl+F12) übernimmt die Einstellungen des Tool Windows, ohne eigene Checkboxen

## 6. Fehler und Warnungen

- Name unterschlängeln: Fehler rot, Warnungen gelb, ohne eigenen Schalter
- Probleme über `DocumentMarkupModel` und `HighlightInfo.fromRangeHighlighter` lesen
- Annotationen dieser APIs vorab prüfen; bei intern oder deprecated bei dir nachfragen
- Knotenbereich umfasst Deklaration und zugewiesenen Wert
- Elternknoten erben die höchste Schwere, auch von ausgeblendeten Knoten
- Baum nach Abschluss der Analyse über `DaemonCodeAnalyzer.DAEMON_EVENT_TOPIC` aktualisieren

## 7. Icons

- SVGs 16x16 unter `plugin/src/main/resources/icons/` nach Skill `icons`
- Stil: abgerundete Navy-Kachel, Violett-Blau-Verlaufsrand, weißes oder magentafarbenes Zeichen
- Zeichen: Modul, einfacher Wert, einfache Komponente
- Zeichen: `SEQUENCE`, `SET`, `CHOICE`, `SEQUENCE OF`, `SET OF`
- Sammelklasse `AsnPluginIcons` im Root-Package des Moduls `plugin`
- Icons gerendert auf hellem und dunklem Hintergrund per Sichtprüfung kontrollieren

## 8. Tests (`plugin/src/test`)

- Knotenmodell: Module, einfache Werte, `SEQUENCE`, `SET`, `CHOICE`, Listen, Verschachtelung
- Listen mit Werteoption an und aus: ohne Wert, leer, mehrere Elemente, benannt
- Kompakte Listen: ein und mehrere Ebenen, Constraints, `OPTIONAL`, strukturierter Elementtyp
- Textteile und Formatierung je Anzeigeoption, Standardzustand, Sortierschlüssel
- Markierungen: Fehler, Warnung, Vererbung an Elternknoten, fehlerfreie Datei
- Factory-Registrierung und Baumaufbau über Test-Fixture
- Robustheit: jedes Präfix eines Beispiels, leere Datei, Kommentar, offene Klammer
- Icons laden, Bundle-Texte vorhanden
- Jede Testmethode mit KDoc dokumentieren

## 9. Dokumentation

- `README.md`: Features und Implementation Status ergänzen
- `plugin.xml`: Feature-Beschreibung ergänzen
- `docs/docs/structure-view.md` anlegen, in `mkdocs.yml` verlinken
- `CHANGELOG.md`: Eintrag unter `[Unreleased]`
- `.claude/rules/architecture.md`: Package `structure` aufnehmen

## 10. Abschluss

- Plan nach `.claude/plans/StructureView.md` kopieren
- Gradle `build` über einen Agent ausführen, `verifyPlugin` nicht ausführen
- Neue und geänderte Dateien einzeln per `git add` stagen, nicht committen
- Manuell durch dich: „Run Plugin“, Schalter, Farben, Markierungen, Icons und Datei-Popup prüfen
