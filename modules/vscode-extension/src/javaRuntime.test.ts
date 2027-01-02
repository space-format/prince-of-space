import assert from "node:assert/strict";
import { chmodSync, mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { describe, it } from "node:test";
import { findJavaProblem, parseJavaMajor } from "./javaRuntime";

describe("parseJavaMajor", () => {
  it("reads old and new version strings", () => {
    assert.equal(parseJavaMajor('java version "1.8.0_402"'), 8);
    assert.equal(parseJavaMajor('openjdk version "17" 2021-09-14'), 17);
    assert.equal(parseJavaMajor('Picked up JAVA_TOOL_OPTIONS: -Xss2m\nopenjdk version "25.0.5.1" 2026-11-17'), 25);
    assert.equal(parseJavaMajor("command not found"), null);
  });
});

describe("findJavaProblem", () => {
  it("names the Java need when the command does not exist", async () => {
    const message = await findJavaProblem("/nonexistent/java");
    assert.match(message ?? "", /no Java runtime 17 or newer found/);
  });

  it("turns away a runtime older than 17", { skip: process.platform === "win32" }, async () => {
    const dir = mkdtempSync(join(tmpdir(), "old-java-"));
    try {
      const java = join(dir, "java");
      writeFileSync(java, "#!/bin/sh\necho 'openjdk version \"11.0.2\"' >&2\n");
      chmodSync(java, 0o755);
      assert.match((await findJavaProblem(java)) ?? "", /no Java runtime 17 or newer found: .* is Java 11\./);
    } finally {
      rmSync(dir, { recursive: true });
    }
  });
});
