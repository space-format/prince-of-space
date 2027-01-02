import assert from "node:assert/strict";
import { chmodSync, mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { after, before, describe, it } from "node:test";
import { disposeFormatterDaemons, formatJavaSource } from "./formatter";

/**
 * Stands in for `java`: answers `-version`, then speaks the daemon's framing by echoing each source. The source
 * "hang" is never answered, and a JAR named `old.jar` rejects the daemon option and exits, as old CLIs do.
 */
const FAKE_JAVA = `#!${process.execPath}
if (process.argv[2] === "-version") {
  console.error('openjdk version "21"');
  process.exit(0);
}
if (process.argv[3].endsWith("old.jar")) {
  console.error("Unknown option: '--stdio-daemon'");
  process.exit(2);
}
let buffered = Buffer.alloc(0);
process.stdin.on("data", (chunk) => {
  buffered = Buffer.concat([buffered, chunk]);
  while (buffered.length >= 4 && buffered.length >= 4 + buffered.readUInt32BE(0)) {
    const body = buffered.subarray(4, 4 + buffered.readUInt32BE(0));
    buffered = buffered.subarray(4 + body.length);
    if (body.toString() === "hang") continue;
    const header = Buffer.alloc(8);
    header.writeUInt32BE(body.length, 4);
    process.stdout.write(Buffer.concat([header, body]));
  }
});
`;

const OPTIONS = {
  javaVersion: 17,
  indentStyle: "SPACES",
  indentSize: 4,
  lineLength: 120,
  wrapStyle: "BALANCED",
  closingParenOnNewLine: true,
  trailingCommas: false,
};

function token() {
  const listeners: (() => void)[] = [];
  return {
    isCancellationRequested: false,
    onCancellationRequested(listener: () => void) {
      listeners.push(listener);
      return { dispose: () => void listeners.splice(listeners.indexOf(listener), 1) };
    },
    cancel() {
      this.isCancellationRequested = true;
      [...listeners].forEach((listener) => listener());
    },
  };
}

describe("formatJavaSource", { skip: process.platform === "win32", timeout: 20_000 }, () => {
  let dir = "";
  let java = "";
  before(() => {
    dir = mkdtempSync(join(tmpdir(), "fake-java-"));
    java = join(dir, "java");
    writeFileSync(java, FAKE_JAVA);
    chmodSync(java, 0o755);
  });
  after(() => {
    disposeFormatterDaemons();
    rmSync(dir, { recursive: true });
  });

  const format = (source: string, jar = "cli.jar", cancellation = token()) =>
    formatJavaSource(java, jar, OPTIONS, source, cancellation as never);

  it("returns a result larger than a pipe buffer", { timeout: 5_000 }, async () => {
    const source = "x".repeat(1_000_000);
    assert.equal(await format(source), source);
  });

  it("says why the formatter process ended", { timeout: 5_000 }, async () => {
    await assert.rejects(format("class A {}", "old.jar"), /formatter stopped .*Unknown option: '--stdio-daemon'/s);
  });

  it("says nothing about Java for a format cancelled while checking it", { timeout: 5_000 }, async () => {
    const cancellation = token();
    const result = formatJavaSource(join(dir, "missing"), "cli.jar", OPTIONS, "class A {}", cancellation as never);
    cancellation.cancel();
    assert.equal(await result, null);
  });

  it("ends a cancelled format quietly and completes the one queued behind it", { timeout: 5_000 }, async () => {
    // A live process first, so that the second format queues behind the first instead of racing it.
    await format("class A {}");
    const first = token();
    const cancelled = format("hang", "cli.jar", first);
    const queued = format("class B {}");
    setTimeout(() => first.cancel(), 500);
    assert.equal(await cancelled, null);
    assert.equal(await queued, "class B {}");
  });
});
