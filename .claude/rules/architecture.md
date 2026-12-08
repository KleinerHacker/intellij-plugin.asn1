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
* The `*Icons` class collecting all icons of a module MUST ALWAYS reside on the package root level of that
  module, NOT in a specialised package
* For any deviation the user MUST be asked
