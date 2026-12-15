---
name: architecture
---

# Architecture

* There are four libraries with the following structure and meaning:
    * `plugin` - The base plugin JAR for ASN.1; contains ONLY IDE specific extensions apart from the language itself (e.g. settings, build / run configurations, tool windows); depends on `language` and `resources`
    * `language` - The language plugin JAR for ASN.1; contains ONLY the language itself (lexer, parser, PSI, syntax highlighting and language related editor features); depends on `resources`; MUST NEVER depend on `plugin`
    * `resources` - The icons and localized texts shared by `plugin` and `language`, with their single `*Icons` and `*Bundle` class; MUST NEVER depend on `plugin` or `language`
    * `buildSrc` - Additional things for Gradle functionality
* Everything which is not directly related to the editor MUST be kept out of `language`
    * The only exception are settings pages
    * E.g. the structure view and the breadcrumbs belong to `plugin`
* Every JAR MUST be named `asn-1-<module>-<version>.jar`
* The distribution ZIP MUST be named `asn-1-plugin-<version>.zip`, the folder inside it `asn-1-plugin`

## Structure

* The root package is ALWAYS `org.pcsoft.intellij.plugin.asn1`
    * For `plugin` ALWAYS the root
    * For `resources` ALWAYS the root
    * For `language` root + `language`
* Below that there are specialised packages for:
    * `language` - Language units such as parsers, editor features, ...
    * `services` - Injectable services (IntelliJ Platform)
    * `types` - General types
    * `settings` - Settings features, settings pages, ...
    * `build` - Everything around building ASN.1, e.g. run config, building, ...
    * `structure` - The structure view and the breadcrumbs (module `plugin`)
        * NOT to be confused with `language.feature.structure` (see below)
    * `action` - IDE actions and paste providers outside of the editor, e.g. `AsnFilePasteProvider` (module `plugin`)
* The language units of `language` are split further; the editor features reside below `language.feature`
  (`org.pcsoft.intellij.plugin.asn1.language.feature`):
    * `feature` (the package itself) - Small, topic-less editor features that fit no sub package (e.g. `AsnCommenter`)
    * `feature.completion` - Code completion (e.g. `AsnCompletionContributor`)
    * `feature.documentation` - Quick documentation (e.g. `AsnDocumentationProvider`)
    * `feature.editor` - Look and feel of the editor itself (e.g. `AsnColorSettingsPage`); also the gutter icon of
      object identifiers with its editor dialog (`AsnOidLineMarkerProvider`, `AsnObjectIdentifierDialog`), which the
      `plugin` module reuses for the new file dialog
    * `feature.inspection` - Inspections, intentions and quick fixes (e.g. `AsnModuleFileNameInspection`,
      `AsnRemoveUnusedDeclarationFix`)
    * `feature.reference` - References and their contributor (e.g. `AsnReferenceContributor`, `AsnDefinedValueReference`)
    * `feature.structure` - Handling of the text structure while typing and reading, i.e. everything that works on
      brackets, quotes, regions and the code formatter (e.g. `AsnBraceMatcher`, `AsnQuoteHandler`, `AsnFoldingBuilder`,
      `AsnFormattingModelBuilder`)
    * Every new editor feature MUST be assigned to one of these packages by its topic; a new sub package needs the
      user's approval and MUST be added to this list
    * The test packages mirror these packages (see skill `testing`)
* The `*Icons` class collecting all icons of a module MUST ALWAYS reside on the package root level of that
  module, NOT in a specialised package
* For any deviation the user MUST be asked
