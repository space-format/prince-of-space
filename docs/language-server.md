---
description: Run Prince of Space as a language server that formats Java on save in Neovim and other editors, with every option and how to start it.
---

# Language Server

The CLI JAR can run as a [language server](https://microsoft.github.io/language-server-protocol/) that formats Java and does nothing else. An editor starts it once and asks it to format on each save, so a save does not wait for Java to start. It works beside another Java language server, which keeps doing completion, errors and navigation.

The mode needs Java 17 or newer and a CLI release newer than 2.4.2. Download `prince-of-space-cli-<version>.jar` from [GitHub Releases](https://github.com/space-format/prince-of-space/releases).

## Starting the server

An editor runs this command and talks to the server over standard input and output:

```bash
java -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx512m -jar prince-of-space-cli.jar --language-server
```

The three Java options are a recommendation. With them the server starts faster and uses about 170 MB of memory, roughly half of what it uses without them. Leave out `-XX:TieredStopAtLevel=1` if you often save large files: Java then compiles the formatter further, which takes more memory and makes repeated formatting of large files faster.

The server formats a sample as soon as it starts, so that the first save is fast too. It ends when the editor asks it to, closes the connection, or dies.

## Settings

All seven [formatting options](formatting-rules.md) can be set. An option you leave out keeps its default.

| Option | Values |
|--------|--------|
| `wrapStyle` | `"wide"`, `"balanced"` or `"narrow"` |
| `indentStyle` | `"spaces"` or `"tabs"` |
| `indentSize` | A whole number above 0 |
| `lineLength` | A whole number above 0 |
| `closingParenOnNewLine` | `true` or `false` |
| `trailingCommas` | `true` or `false` |
| `javaLanguageLevel` | A Java release such as `21`, or `{"level": 17, "preview": true}` to accept the preview features of a release |

The server takes the options from two places:

- `initializationOptions`, which the editor sends at start.
- `workspace/didChangeConfiguration`, which most editors send after start and when settings change. These replace the options sent at start, unless they are empty.

Both can hold the options directly or under a `"prince-of-space"` key. An editor that sends one settings object to all its language servers must use the key. Without it, the server takes the other servers' settings for its own options, names them as unknown and formats nothing.

The server ignores the tab size and the spaces-or-tabs choice that editors add to each format request.

The CLI's own options, such as `--line-length 100`, work after `--language-server` as defaults that the editor's settings override.

If a setting is unknown or has a wrong value, the server names it in a message. It formats nothing until the setting is fixed, so that no file is reformatted in a style you did not choose.

## What it formats

- The server formats the whole document, with the same result as the CLI. It does not format a selection or while you type, and it reports no diagnostics.
- A file that does not parse stays as it is. The server answers with one line that has the line and column where the parser stopped, for example `Cannot format: line 2, column 9: Parse error. Found ";"`.

## Neovim

Neovim can also [run the CLI on each save with conform.nvim](editor-setup.md#neovim). Use one of the two:

- The settings below need no plugin and do not start Java on each save. Choose them if you save often or your files are large.
- The conform.nvim setup works with CLI 2.4.2 and keeps the formatting options in a launch script that your other editors can share. Choose it if you already use conform.nvim.

These settings need Neovim 0.11 or newer. Put them in `init.lua` and change the path of the JAR and the options in `settings`:

```lua
vim.lsp.config('prince-of-space', {
  cmd = {
    'java', '-XX:TieredStopAtLevel=1', '-XX:+UseSerialGC', '-Xmx512m',
    '-jar', vim.fn.expand('~/.local/share/prince-of-space/prince-of-space-cli.jar'), '--language-server',
  },
  filetypes = { 'java' },
  root_markers = { '.git' },
  settings = { lineLength = 100 },
})
vim.lsp.enable('prince-of-space')

vim.api.nvim_create_autocmd('BufWritePre', {
  pattern = '*.java',
  callback = function(args)
    local client
    vim.wait(2000, function() -- the server may still be starting
      client = vim.lsp.get_clients({ bufnr = args.buf, name = 'prince-of-space' })[1]
      return client ~= nil
    end)
    if not client then
      vim.notify('Prince of Space is not running; saved without formatting', vim.log.levels.ERROR)
      return
    end
    local params = vim.lsp.util.make_formatting_params()
    local response, problem = client:request_sync('textDocument/formatting', params, 5000, args.buf)
    if response and response.result then
      vim.lsp.util.apply_text_edits(response.result, args.buf, client.offset_encoding)
    else
      vim.notify(response and response.err.message or problem, vim.log.levels.ERROR)
    end
  end,
})
```

If the server is not running, for example because the path of the JAR is wrong, each save waits 2 seconds and then saves the file as typed. Formatting may take up to 5 seconds: a very large file, such as one of 2 MB, can take longer and is then saved as typed with the message `timeout`.

The shorter `vim.lsp.buf.format()` formats as well, but when it waits for the result it does not show why a file could not be formatted.
