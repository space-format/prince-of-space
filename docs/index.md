---
description: Start here for the Prince of Space Java formatter documentation, with guides for users and contributors.
---

# Documentation

<img src="images/prince-of-space.png" alt="The Prince of Space, a masked hero in a white helmet with a star, a scarf and a cape" width="200">

## For users

| Document | Contents |
|----------|----------|
| [Get started](get-started.md) | Install the formatter and run it for the first time |
| [Editor Setup](editor-setup.md) | Format on save in Neovim, Vim, Helix, Emacs and Sublime Text with the released CLI |
| [Canonical Formatting Rules](canonical-formatting-rules.md) | The exact rules the formatter follows, for bug reports and changes to the formatter |
| [Formatting Rules](formatting-rules.md) | All formatting rules, the 7 configuration options, and examples of how each option affects output |
| [Output Showcase](output-showcase.md) | Side-by-side comparison of `balanced`, `wide`, and `narrow` wrap styles, and closing-paren placement |
| [Interactive Comparator](comparator.md) | Pick a Java version and two configs to compare formatted output side-by-side |
| [Language Server](language-server.md) | Format on save in an editor without starting Java each time: start options, settings, and Neovim setup |
| [Older Releases](older-releases.md) | Setup for older Spotless plugins, programmatic `FormatterConfig` use, Maven coordinates before 2.4.2, and the previous VS Code extension ID |

## For contributors

| Document | Contents |
|----------|----------|
| [Architecture](architecture.md) | How the code is organised, how to write it and how it is tested |
| [Contributing Guide](contributing.md) | Commit conventions, build requirements, and PR checks |
| [Decision Register](technical-decision-register.md) | Design decisions and the reasons for them |
| [Showroom Scenarios](showroom-scenarios.md) | How the showroom scenario folders, expected files and Java levels fit together |
| [Evaluation](evaluation.md) | Testing against the Guava and Spring codebases: how to run it and the latest results |
| [Benchmarks](benchmarks.md) | How formatting speed is measured, and where to find the latest results |
| [Changelog](changelog.md) | Release history |

## Background

Informal product positioning, ecosystem comparisons, parser-choice rationale, and a research bibliography are archived as **TDR-016** in the [decision register](technical-decision-register.md).
