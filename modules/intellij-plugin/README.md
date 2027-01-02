# IntelliJ Platform plugin

Gradle project `:intellij-plugin` packages a plugin that depends on `:core`.

## Development

```bash
./gradlew :intellij-plugin:runIde
```

Uses the IntelliJ Platform Gradle plugin (Community baseline in `build.gradle.kts`). **Settings → Tools → Prince of Space** exposes every `FormatterConfig` knob (indent, line length, wrap style, trailing commas, etc.), **format on save** (on by default), and either **project language level** or a **fixed Java release** for JavaParser. **Code → Reformat with Prince of Space…** (and the editor context menu) uses the same settings.

Manual formatting runs in a cancellable background task and leaves newer editor changes alone. If a formatter is already running in the same project, the status bar asks you to retry. Other projects can still format independently.

Format on save includes successful results in the same save. Each file, including each file in Save All, gets up to one second of formatting wait. When that runs out or the project formatter is busy, the plugin logs the skip and lets IntelliJ save the original text. IntelliJ retains control over cancellation of the save itself.

**Settings storage:** options are persisted in `.idea/prince-of-space.xml` (project component storage), so they can be committed with `.idea/` when your team shares IDE metadata. Older plugin versions used workspace-scoped storage only; migrate by re-saving settings in the project if needed.

## Distribution

```bash
./gradlew :intellij-plugin:buildPlugin
```

The ZIP is under `modules/intellij-plugin/build/distributions/`.
