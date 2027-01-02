---
description: Compare two formattings of the same Java code side by side, including other Java formatters.
---

# Interactive Comparator

The interactive comparator lets you pick any two outputs and see a side-by-side diff of the same source formatted both ways. An output is one of six Prince of Space configurations or another Java formatter. The source is every [showroom scenario](showroom-scenarios.md) for the chosen Java version, each shown under its own heading.

**<a href="compare.html">Open the comparator →</a>**

Choose a Java language level (8, 17, 21, or 25), select two outputs from the dropdowns, and the diff updates instantly. Each heading counts the lines that differ, and each such line is marked `-` (removed), `+` (added) or `~` (changed). You can show only the scenarios that differ, or jump to one: pick it under **Jump to**, then press **Go** or Enter. Every output is part of the page, so it needs no server.

The comparator is also embedded below:

<div style="border: 1px solid var(--md-default-fg-color--lightest); border-radius: 4px; overflow: hidden;">
  <iframe src="compare.html" style="width: 100%; height: 800px; border: none;" title="Prince of Space interactive comparator"></iframe>
</div>
