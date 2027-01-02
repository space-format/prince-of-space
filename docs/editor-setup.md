---
description: Format Java on save with Prince of Space in Neovim, Vim, Helix, Emacs and Sublime Text, using the released command-line tool.
---

# Format on save in your editor

If you use IntelliJ IDEA or VS Code, or want to format from your build, see [Get started](get-started.md).

Neovim, Vim, Helix, Emacs and Sublime Text can format Java on save with the released Prince of Space command-line tool (CLI). You need Java 17 or newer on your `PATH`.

The setup has three parts: [download the CLI](#1-download-the-cli), [add a launch script](#2-add-a-launch-script) and [configure your editor](#3-configure-your-editor).

Each format starts a new Java process, which took 0.3 to 0.8 seconds on the machine tested.

The editor settings were tried on Linux.

## 1. Download the CLI

The CLI is a single JAR file, published on [Maven Central](https://central.sonatype.com/artifact/io.github.space-format.prince-of-space/prince-of-space-cli) and attached to each [GitHub release](https://github.com/space-format/prince-of-space/releases). The two downloads are the same file. The commands below fetch 2.4.2, the version this page was tried with.

=== "macOS and Linux"

    From Maven Central:

    ```bash
    mkdir -p ~/.local/share/prince-of-space
    curl -fL -o ~/.local/share/prince-of-space/prince-of-space-cli.jar \
      https://repo1.maven.org/maven2/io/github/space-format/prince-of-space/prince-of-space-cli/2.4.2/prince-of-space-cli-2.4.2.jar
    ```

    Or from GitHub Releases:

    ```bash
    mkdir -p ~/.local/share/prince-of-space
    curl -fL -o ~/.local/share/prince-of-space/prince-of-space-cli.jar \
      https://github.com/space-format/prince-of-space/releases/download/v2.4.2/prince-of-space-cli-2.4.2.jar
    ```

=== "Windows (PowerShell)"

    From Maven Central:

    ```powershell
    New-Item -ItemType Directory -Force "$env:LOCALAPPDATA\prince-of-space"
    curl.exe -fL -o "$env:LOCALAPPDATA\prince-of-space\prince-of-space-cli.jar" `
      https://repo1.maven.org/maven2/io/github/space-format/prince-of-space/prince-of-space-cli/2.4.2/prince-of-space-cli-2.4.2.jar
    ```

    Or from GitHub Releases:

    ```powershell
    New-Item -ItemType Directory -Force "$env:LOCALAPPDATA\prince-of-space"
    curl.exe -fL -o "$env:LOCALAPPDATA\prince-of-space\prince-of-space-cli.jar" `
      https://github.com/space-format/prince-of-space/releases/download/v2.4.2/prince-of-space-cli-2.4.2.jar
    ```

## 2. Add a launch script

The script gives your editor one command to run, `prince-of-space`, and one place to keep your formatting options.

=== "macOS and Linux"

    Create the folder for the script:

    ```bash
    mkdir -p ~/.local/bin
    ```

    Save this as `~/.local/bin/prince-of-space`:

    ```sh
    #!/bin/sh
    exec java -jar "$HOME/.local/share/prince-of-space/prince-of-space-cli.jar" "$@"
    ```

    Then make it executable:

    ```bash
    chmod +x ~/.local/bin/prince-of-space
    ```

    `~/.local/bin` must be on your `PATH`, and it is not there by default on macOS. To add it, put this line in `~/.zshrc`, or your shell's startup file, and open a new terminal:

    ```bash
    export PATH="$HOME/.local/bin:$PATH"
    ```

    `~/.local/bin` must also be on the `PATH` your editor sees. An editor started from the desktop may not see it, in which case give the script's full path in the editor settings.

=== "Windows"

    Save this as `prince-of-space.cmd` in a folder on your `PATH`:

    ```bat
    @echo off
    java -jar "%LOCALAPPDATA%\prince-of-space\prince-of-space-cli.jar" %*
    ```

    If your editor does not run the script by the name `prince-of-space`, give it `prince-of-space.cmd` or the script's full path.

Check it from a terminal:

```bash
prince-of-space --help
```

The script runs whichever `java` is on the `PATH`. An editor started from the desktop may find an older one than your terminal does. Formatting then fails and leaves your code as it was, which looks like a file that does not parse. In that case, replace `java` in the script with the full path of a Java 17 or newer `java`, in quotes. In a terminal where the check works, `command -v java` (macOS and Linux) or `where.exe java` (Windows) shows it.

### Options and Java level

Add any of these flags to the launch script, just before `"$@"` (macOS and Linux) or `%*` (Windows). Every editor that runs the script then uses them. Give each flag in one place only: the CLI refuses a flag given twice.

| Option | Flag | Values | Default |
|--------|------|--------|---------|
| Wrap style | `--wrap-style` | `WIDE`, `BALANCED`, `NARROW` | `BALANCED` |
| Indent style | `--indent-style` | `SPACES`, `TABS` | `SPACES` |
| Indent size | `--indent-size` | number of spaces or tabs per level | `4` |
| Line length | `--line-length` | number of characters | `120` |
| Closing `)` on its own line | `--closing-paren-on-new-line=` | `true`, `false` | `true` |
| Trailing commas | `--trailing-commas` | | off |
| Java language level | `--java-version` | `8`, `11`, `17`, `21`, `25`, and so on | `17` |

With `TABS`, the indent size counts tabs, so add `--indent-size 1` to get one tab per level. The default of `4` gives four.

Write `WIDE`, `SPACES` and the other named values in capitals. Give the closing parenthesis flag its value: in 2.4.2, `--closing-paren-on-new-line` on its own turns the option off, and `--no-closing-paren-on-new-line` leaves it on.

Set `--java-version` when your code uses syntax newer than Java 17. For example, on macOS and Linux:

```sh
#!/bin/sh
exec java -jar "$HOME/.local/share/prince-of-space/prince-of-space-cli.jar" \
  --java-version 21 --line-length 100 --wrap-style WIDE "$@"
```

What each option does to your code is covered in [Formatting Rules](formatting-rules.md).

### Files that do not parse

When the CLI cannot parse a file, it writes the reason to standard error, writes nothing to standard output and exits with a non-zero code. With the settings below, your code is left as you typed it and is saved unformatted. The same happens when the Java level is too low for the syntax in the file.

## 3. Configure your editor

Each setting runs `prince-of-space --stdin`, which reads the file from the editor and writes the formatted code back.

### Neovim

Neovim can also [keep the formatter running as a language server](language-server.md#neovim), which needs a CLI release newer than 2.4.2 and no plugin. Choose that if you save often or your files are large, because Java then does not start on each save. Choose the setup below if you already use conform.nvim or share the launch script with other editors. Use only one of them.

Install [conform.nvim](https://github.com/stevearc/conform.nvim), then add this to your configuration:

```lua
require('conform').setup({
  formatters = { ['prince-of-space'] = { command = 'prince-of-space', args = { '--stdin' } } },
  formatters_by_ft = { java = { 'prince-of-space' } },
  format_on_save = { timeout_ms = 5000 },
})
```

If you already call `setup`, add these entries to that call. The longer timeout leaves room for Java to start.

If your project already formats with [Spotless](https://github.com/diffplug/spotless), conform.nvim also lists `spotless_gradle` and `spotless_maven`, which run your build's own Spotless settings instead of the launch script.

### Vim

Install [ALE](https://github.com/dense-analysis/ale), then add this to your `vimrc`:

```vim
filetype on
function! PrinceOfSpace(buffer) abort
  return {'command': 'prince-of-space --stdin'}
endfunction
execute ale#fix#registry#Add('prince-of-space', 'PrinceOfSpace', ['java'], 'Prince of Space')
let g:ale_fixers = {'java': ['prince-of-space']}
autocmd FileType java let b:ale_fix_on_save = 1
```

`:w` formats the file. `:wq`, `:x` and `ZZ` save it without formatting, because ALE does not fix a file as Vim quits (see `:help g:ale_fix_on_save`). Save with `:w`, wait for the formatted text to appear, then quit.

ALE must be loaded before these lines run. With a plugin manager, put them after it loads the plugins; with Vim's built-in packages, add `packloadall` above them. If you already set `g:ale_fixers`, add the `java` entry to it.

!!! warning "Do not use `formatprg` for this"

    Vim's own `formatprg` setting replaces the text with whatever the command prints, even when the command fails. On a file that does not parse, your code is replaced by the error message. ALE keeps your code.

### Helix

Add this to `languages.toml`, which is in `~/.config/helix/` on macOS and Linux and in `%AppData%\helix\` on Windows:

```toml
[[language]]
name = "java"
formatter = { command = "prince-of-space", args = ["--stdin"] }
auto-format = true
```

### Emacs

Install [Apheleia](https://github.com/radian-software/apheleia), then add this to your init file:

```elisp
(require 'apheleia)
(push '(prince-of-space . ("prince-of-space" "--stdin")) apheleia-formatters)
(setf (alist-get 'java-mode apheleia-mode-alist) 'prince-of-space)
(setf (alist-get 'java-ts-mode apheleia-mode-alist) 'prince-of-space)
(add-hook 'java-mode-hook #'apheleia-mode)
(add-hook 'java-ts-mode-hook #'apheleia-mode)
```

The two hooks turn on format on save in Java buffers only. To turn it on for every language Apheleia knows, use `(apheleia-global-mode +1)` in their place.

Apheleia formats after the save and then saves the file again, so the change appears a moment later. Wait for it before you quit Emacs: quitting sooner leaves the file unformatted.

### Sublime Text

Install the [Formatter](https://packagecontrol.io/packages/Formatter) package with Package Control. Open **Preferences > Package Settings > Formatter > Settings** and add this to your user settings:

```json
{
    "formatters": {
        "princeofspace": {
            "name": "PrinceOfSpace",
            "type": "beautifier",
            "enable": true,
            "format_on_save": true,
            "syntaxes": ["java"],
            "executable_path": ["${HOME}/.local/bin/prince-of-space"],
            "args": ["{{e}}", "--stdin"]
        }
    }
}
```

`executable_path` is the full path of your launch script. Restart Sublime Text after adding the entry.
