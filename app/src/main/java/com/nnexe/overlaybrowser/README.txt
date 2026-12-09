AIZ3N COMPANION - MODIFIED KOTLIN SOURCE

This archive contains the complete 10-file Kotlin source set supplied in the conversation.

Kotlin changes in this pass:
- MainActivity: removed the unnecessary all-files/storage permission gate; SAF remains the file-loading path; applied a dark AIZ3N purple theme to existing views; renamed primary actions and endpoint save label.
- ConsolePanel: updated the console palette and LOAD/RUN command controls to AIZ3N styling.
- FloatingWindow: changed the floating header's waiting state to AIZ3N CORE branding and purple accent.
- OverlayService: namespaced service actions and initial-command extra for AIZ3N.

Other Kotlin files are included unchanged to provide a complete replacement set.

IMPORTANT:
- This is a Kotlin-only pass. The XML layouts, drawable resources, manifest, Gradle files and app icons were not supplied, so their structure was not redesigned here.
- The current layout still depends on the existing resource IDs and XML files in your project.
- IntelliSense is not implemented in this archive. The next step requires adding the editor UI and TypeScript Language Service assets/dependencies, rather than pretending autocomplete works before those components exist.
- Keep a backup of your current project before replacing files, then build and test the overlay, SAF picker, TCP connection and notification behavior.
