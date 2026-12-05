# Hervorhebung unbenutzter Deklarationen mit Entfernen-QuickFix

## Aufgabe 1: Annotator-Prüfungen (`AsnAnnotator.kt`)

* Neue private Methode `enclosingValueAssignment(element)`: nächster Vorfahre vom Typ `VALUE_ASSIGNMENT`, sonst `null`.
* Neue Methode `checkUnusedValueAssignments(moduleBody, holder)`: Scope = das ganze `moduleBody`.
* Neue Methode `checkUnusedNamedBits(namedBitList, holder)`: Scope = umschließender `VALUE_ASSIGNMENT`.
* Neue Methode `checkUnusedEnumerationItems(enumerationItemList, holder)`: Scope = umschließender `VALUE_ASSIGNMENT`.
* Neue Methode `checkUnusedComponentTypes(componentTypeList, holder)`: Scope = umschließender `VALUE_ASSIGNMENT`.
* Nutzung je Scope per `PsiTreeUtil.collectElements` auf passendem Referenz-Elementtyp, `resolve()` gegen Deklaration geprüft.
* Aufrufe zusätzlich in den Dispatch-Zweigen `MODULE_BODY`, `NAMED_BIT_LIST`, `ENUMERATION_ITEM_LIST`, `COMPONENT_TYPE_LIST`.
* Annotation mit `HighlightSeverity.WEAK_WARNING`, Bereich = Namens-`IDENTIFIER`, Attribut `UNUSED_DECLARATION`.
* QuickFix per `.withFix(AsnRemoveUnusedDeclarationFix(deklaration))` an die Annotation anhängen.

## Aufgabe 2: QuickFix (`AsnRemoveUnusedDeclarationFix.kt`, neu, Paket `feature.quickfix`)

* Klasse implementiert `IntentionAction`, Konstruktor nimmt die Deklaration (`PsiElement`) entgegen.
* `invoke`: Nachbarelement per `PsiTreeUtil.skipWhitespacesAndCommentsForward`/`-Backward` ermitteln.
* Nachfolgendes Komma vorhanden: Löschbereich von Deklarationsanfang bis Kommaende.
* Sonst vorangehendes Komma vorhanden: Löschbereich von Kommaanfang bis Deklarationsende.
* Sonst (einziges Element bzw. `ValueAssignment` ohne Komma): nur die Deklaration selbst löschen.
* Löschen per `Document.deleteString`, danach `PsiDocumentManager.commitDocument`.
* `startInWriteAction()` liefert `true`, Text/Family-Name über `PluginBundle`.

## Aufgabe 3: Highlighting (`AsnSyntaxHighlighter.kt`, `AsnColorSettingsPage.kt`, `colorSchemes/*.xml`)

* Neuer Schlüssel `UNUSED_DECLARATION` in `AsnSyntaxHighlighter.kt`, analog zu `UNRESOLVED_REFERENCE` ohne Fallback.
* Gebündelte Default-Farbe in `colorSchemes/ASN1.xml` (grau, `STRIKEOUT`) und `ASN1Darcula.xml` (helleres Grau).
* Neuer `AttributesDescriptor` in `AsnColorSettingsPage.kt`, direkt nach dem Eintrag für `unresolved-reference`.
* Neues Demo-Tag `<unused>` im `DEMO_TEXT`, passender Eintrag in der `TAGS`-Map.

## Aufgabe 4: Bundle (`PluginBundle.properties`)

* Schlüssel `annotator.value-assignment.unused`, `annotator.named-bit.unused`, `annotator.enumeration-item.unused`, `annotator.component-type.unused`, je mit `{0}`-Platzhalter für den Namen.
* Schlüssel `quickfix.declaration.remove-unused` für den QuickFix-Text.
* Schlüssel `color-settings.unused-declaration` für den Farbeinstellungen-Eintrag.

## Aufgabe 5: Tests

* `AsnAnnotatorTest.kt`: neuer Helfer `weakWarnings(text)` analog zu `errors()`, gefiltert auf `WEAK_WARNING`.
* Je Deklarationsart: benutzt → keine Meldung, unbenutzt → Meldung mit erwartetem Text.
* Fall `ValueAssignment`: Nutzung über `DEFINED_VALUE` irgendwo im Modul, auch als OID-Arc.
* Fall `ComponentType`: Nutzung sowohl über `NAMED_VALUE_REF` als auch über `CHOICE_VALUE_REF`.
* Erweiterung von `testIncompleteTextDoesNotFail` um unvollständige Eingaben mit den vier Konstrukten.
* Neue Testklasse `AsnRemoveUnusedDeclarationFixTest.kt`, Muster `getAllQuickFixes`/`launchAction`.
* Fälle: erstes/mittleres/letztes Element einer Liste, einziges Element, `ValueAssignment` ohne Komma.
* Jede Testmethode mit KDoc im Format "Use case:"/"Expected:".

## Aufgabe 6: Dokumentation

* Skill `readme` laden, Implementation-Status-Tabelle je betroffenem Abschnitt um eine Zeile ergänzen.
* `plugin.xml`-Feature-Liste um unbenutzte Deklarationen und den Entfernen-QuickFix ergänzen.
* Skill `mkdocs` laden, `docs/docs/module-definition.md` und `docs/docs/builtin-types.md` je um einen Hinweis ergänzen.
* `CHANGELOG.md` unter `[Unreleased]` → `### Added` ergänzen (Eintrag auf Englisch).

## Aufgabe 7: Build und Verifikation

* Diese Plan-Datei zusätzlich nach `.claude/plans/` im Projekt kopieren und per `git add` stagen.
* Build über einen Agent mit dem Gradle-Ziel `build` ausführen, nicht im Shell-Hintergrund.
* `verifyPlugin` wird NICHT ausgeführt.
* Alle neuen/geänderten Dateien einzeln per `git add <Datei>` stagen.

## Abgrenzung

* Referenzen auf benutzerdefinierte Typen (`TYPE_ASSIGNMENT`) existieren im Plugin nicht, daher keine Prüfung auf unbenutzte Typen.
* `BIT STRING`/`ENUMERATED` werden nur erkannt, wenn sie der direkte Typ einer `ValueAssignment` sind (bestehende Einschränkung der Resolver).
* Keine projektweite Suche (`ReferencesSearch`); der Scope ist je Deklarationsart lokal begrenzt, wie bei den bestehenden Referenzklassen.
* Keine Safe-Delete- oder Rename-Refactoring-Integration, nur die neue QuickFix-Aktion.
