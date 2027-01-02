# Prince of Space

A Java formatter for VS Code and editors built on it. The formatter is included in the extension: install it, open a
`.java` file and run **Format Document**.

## Requirements

**A Java runtime, version 17 or newer.** The extension runs `java` from your `PATH`. If your Java is somewhere else, set
`princeOfSpace.javaExecutable` to it, for example `/usr/lib/jvm/java-21/bin/java` or
`C:\Program Files\Java\jdk-21\bin\java.exe`. Without a suitable runtime, formatting leaves the file as it is and shows an
error saying so.

No JDK, build tool or separate download is needed. The workspace must be trusted: the extension does not run in
Restricted Mode.

## Use

- **Format Document** (`Shift+Alt+F`, on Linux `Ctrl+Shift+I`).
- **Prince of Space: Format Document** in the Command Palette, whichever formatter is your default.
- To format on save, add to your settings:

  ```json
  "[java]": {
    "editor.defaultFormatter": "space-format.prince-of-space",
    "editor.formatOnSave": true
  }
  ```

  Setting the default formatter matters when another Java extension also formats.

A file that does not parse is left unchanged, and an error says why.

## Settings

| Setting | Default | Meaning |
|---------|---------|---------|
| `princeOfSpace.javaExecutable` | `java` | Java command, version 17 or newer, that runs the formatter. |
| `princeOfSpace.javaVersion` | `17` | Java language level of your source, for example `8`, `11`, `17`, `21` or `25`. It is not the version of the runtime. |
| `princeOfSpace.indentStyle` | `SPACES` | Indent with `SPACES` or `TABS`. |
| `princeOfSpace.indentSize` | `4` | Spaces, or tabs, per indent level. With `TABS` you usually want `1`. |
| `princeOfSpace.lineLength` | `120` | Target line length. Code with no safe place to break can exceed it. |
| `princeOfSpace.wrapStyle` | `BALANCED` | How a list that does not fit wraps: `WIDE` fills each line, `BALANCED` and `NARROW` put one element on each line. |
| `princeOfSpace.closingParenOnNewLine` | `true` | Put the closing `)` of a wrapped list on its own line. |
| `princeOfSpace.trailingCommas` | `false` | Add trailing commas to multi-line enums and array literals. |
| `princeOfSpace.cliJar` | _(empty)_ | Override: another `prince-of-space-cli` JAR to use instead of the included one. A relative path is resolved against the first workspace folder. |

### Using another formatter version

The extension includes the formatter of its own release. To use a different one, download its
`prince-of-space-cli-<version>.jar` from the
[GitHub releases](https://github.com/space-format/prince-of-space/releases) and set `princeOfSpace.cliJar` to its path.
The oldest JAR that works is 1.5.0.
Clear the setting to go back to the included formatter.

See the [formatting rules](https://github.com/space-format/prince-of-space/blob/main/docs/formatting-rules.md) for
examples of each option.

## Upgrading from the previous extension ID

Earlier versions needed `princeOfSpace.cliJar`: clear it, or you keep formatting with that older JAR.

The extension ID is `space-format.prince-of-space`. If you installed the earlier `agustafson.prince-of-space` VSIX,
uninstall it first: keeping both causes duplicate formatter registrations and a command-registration failure. If your
settings set `editor.defaultFormatter` to `agustafson.prince-of-space`, change it to `space-format.prince-of-space`.
