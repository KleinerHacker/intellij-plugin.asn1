# Neue Lib `resources` und einheitliche JAR-Namen

## 0. Plan ablegen

- Plan nach `.claude/plans/ResourcesModule.md` kopieren und mit `git add` aufnehmen

## 1. Gradle-Modul anlegen

- `include(":resources")` in `settings.gradle.kts` ergänzen
- `resources/build.gradle.kts` mit Convention `asn1.platform-module`, Dokka und Kover anlegen
- Maven-Artefakt `asn-1-resources` entsteht über die bestehende Convention
- Root `build.gradle.kts`: `dokka(...)` und `kover(...)` für `:resources` ergänzen, Kopfkommentar anpassen
- `language/build.gradle.kts`: `implementation(project(":resources"))`
- `plugin/build.gradle.kts`: `:resources` zusätzlich in `languageLibrary` aufnehmen
- `resources` hängt weder von `language` noch von `plugin` ab

## 2. JAR-Namen vereinheitlichen

- Schema aller JARs: `asn-1-<Modul>-<Version>.jar`, auch für `*-base.jar`
- `asn1.platform-module.gradle.kts`: `base.archivesName` und `composedJar.archiveBaseName` auf `asn-1-<Modul>` setzen
- `plugin/build.gradle.kts`: dieselben beiden Einstellungen für das Plugin-JAR
- `plugin/build.gradle.kts`: `intellijPlatform.projectName = "asn-1-plugin"` für ZIP und Installationsordner
- Maven-Artefakt-IDs bleiben unverändert
- `buildSrc.jar` bleibt unverändert

## Grundsatz für Schritte 3 bis 5

- Jede Verschiebung und Umbenennung ausschließlich per `git mv`
- Verschobene Dateien nur an betroffenen Stellen ändern, niemals neu schreiben
- Neu angelegt werden nur `resources/build.gradle.kts` und `AsnBundleTest.kt`

## 3. Icons zusammenlegen

- Alle SVGs per `git mv` nach `resources/src/main/resources/icons`
- `AsnPluginIcons.kt` per `git mv` nach `resources` als `AsnIcons.kt`
- Darin Objekt umbenennen und `FILE` ergänzen
- Altes `AsnIcons.kt` aus `language` per `git rm` entfernen
- Verwender in `AsnStructureKinds.kt` und Tests auf `AsnIcons` umstellen
- `META-INF/pluginIcon.svg` bleibt in `plugin`

## 4. Texte zusammenlegen

- `PluginBundle.kt` per `git mv` nach `resources` als `AsnBundle.kt`
- `PluginBundle.properties` per `git mv` als `messages/AsnBundle.properties`
- Schlüssel `structure.option.*` aus `AsnIdeBundle.properties` anhängen
- `AsnIdeBundle.kt` und `AsnIdeBundle.properties` per `git rm` entfernen
- Verwender in `language` und `plugin` per Suchen/Ersetzen auf `AsnBundle` umstellen

## 5. Tests

- `AsnPluginIconsTest` per `git mv` nach `resources` als `AsnIconsTest`
- Darin den Test für `FILE` ergänzen
- Altes `AsnIconsTest` aus `language` per `git rm` entfernen
- Neuer `AsnBundleTest`: Sprach- und Structure-View-Schlüssel werden aufgelöst
- Jede Testmethode mit KDoc zum Anwendungsfall

## 6. Regeln und Doku

- `.claude/rules/architecture.md`: vierte Lib `resources` samt Inhalt und Abhängigkeitsregel beschreiben
- Root-Package von `resources` in den Regeln festlegen: `org.pcsoft.intellij.plugin.asn1`
- `.claude/rules/architecture.md`: JAR-Namensschema `asn-1-<Modul>` festschreiben
- `.claude/skills/icons/SKILL.md`: Pfade und `*Icons`-Klasse auf `resources` ändern
- `README.md`: Abschnitt „Project Structure“ um `resources` ergänzen
- `release.yml`: Kommentar zu den publizierten Modulen anpassen
- Kein Eintrag in `CHANGELOG.md`, keine Änderung an MkDocs

## 7. Prüfen

- Gradle `build` über einen Agent ausführen, kein `verifyPlugin`
- Dateiliste des ZIP `asn-1-plugin-<Version>.zip` prüfen: Ordner `asn-1-plugin`, alle eigenen JARs `asn-1-*`
- `resources`-JAR liegt in `lib`, nicht in `lib/modules`
- POM von `asn-1-language` prüfen: Abhängigkeit auf `asn-1-resources` vorhanden
- `git status` prüfen und alle Änderungen per Pfad stagen
