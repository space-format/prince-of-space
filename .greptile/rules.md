# Review guidance for Prince of Space

These repository-wide rules mirror the `**` path instructions in `.coderabbit.config.ts`. Path-specific guidance lives in `rules` in `.greptile/config.json`, scoped to the same paths.

## All files (`**`)

Be direct, respectful, and specific. Explain the concrete failure and cite the relevant rule or code. Avoid praise, style debates, and speculative refactoring.

Prioritize concrete correctness, compatibility, security and performance bugs.
For formatter output, docs/canonical-formatting-rules.md is normative and wins
when other prose disagrees. Consult current, non-superseded decisions in
docs/technical-decision-register.md and the contributing and architecture docs.
Do not substitute another formatter's style for this project's contract.
Report cross-file omissions when behavior, tests, showroom results and docs
no longer agree. Do not claim checks ran without actual check results.
Avoid repeating an existing finding or deterministic CI diagnostic unless
additional reasoning identifies a different defect or necessary correction.
