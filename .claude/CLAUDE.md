# Global Rules

ASN.1 Syntax Parser Plugin for IntelliJ

## Concurrency

* Concurrent or long-running processes (e.g. `build`, `test`, `verifyPlugin`, `koverXmlReport`)
  MUST ALWAYS be executed through an agent (Task tool)
  * NOT through a background command of the shell
  * The agent returns the result; only the result is reported
  * The agent MUST ALWAYS be instructed to run the process itself, NOT to spawn further sub agents for it

## Limiting search

* NEVER decompile or reflect depending third party class
  * If this is required, ask the user first
* NEVER read, extract or unzip the content of a JAR (including a `-sources.jar`) to look up a third party API
  * This applies regardless of intent (e.g. "just reading the source", "not decompiling") - it is FORBIDDEN
* For third party / platform API (e.g. IntelliJ Platform SDK) research: ALWAYS use web search / web fetch instead
  * NEVER search the local Gradle/Maven cache or any local JAR for this purpose

## Console / CLI Output

* On Console or in CLI: MUST ALWAYS in GERMANY
* Plans printed on Console MUST ALWAYS in GERMANY

## File Output

* Into files: MUST ALWAYS in ENGLISH