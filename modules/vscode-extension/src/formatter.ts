import * as vscode from "vscode";
import { spawn, type ChildProcessWithoutNullStreams } from "child_process";
import type { Readable } from "node:stream";
import { cliDaemonFormatterArgs, FormatterOptions } from "./cliArgs";
import { findJavaProblem } from "./javaRuntime";

const MAX_DAEMON_PAYLOAD_BYTES = 64 * 1024 * 1024 + 1024;

const sessions = new Map<string, FormatterDaemonSession>();

/** Stops all pooled formatter JVMs (extension deactivate / settings change). */
export function disposeFormatterDaemons(): void {
  for (const s of sessions.values()) {
    s.dispose();
  }
  sessions.clear();
}

/** Stable cache key for a daemon JVM (java binary + JAR + formatter flags). */
export function daemonSessionKey(javaBin: string, jar: string, opts: FormatterOptions): string {
  return `${javaBin}\n${jar}\n${cliDaemonFormatterArgs(jar, opts).join("\n")}`;
}

/** Resolves to `null` when `token` was cancelled before a result: nobody is waiting, so there is nothing to report. */
export async function formatJavaSource(
  javaBin: string,
  jar: string,
  opts: FormatterOptions,
  source: string,
  token: vscode.CancellationToken,
): Promise<string | null> {
  // Only before starting a JVM: a live daemon already proves the runtime.
  const running = sessions.get(daemonSessionKey(javaBin, jar, opts));
  if (!running || running.dead) {
    const problem = await findJavaProblem(javaBin);
    if (token.isCancellationRequested) {
      return null;
    }
    if (problem) {
      throw new Error(problem);
    }
  }
  const session = getOrCreateSession(javaBin, jar, opts);
  try {
    return await session.runFormat(source, token);
  } catch (e) {
    // Cancelling kills the process, so this failure is our own doing.
    if (token.isCancellationRequested) {
      return null;
    }
    throw e;
  }
}

function getOrCreateSession(javaBin: string, jar: string, opts: FormatterOptions): FormatterDaemonSession {
  const key = daemonSessionKey(javaBin, jar, opts);
  let s = sessions.get(key);
  if (s && !s.dead) {
    return s;
  }
  if (s) {
    sessions.delete(key);
  }
  s = new FormatterDaemonSession(javaBin, jar, opts, key);
  sessions.set(key, s);
  s.raw.on("exit", () => {
    if (sessions.get(key) === s) {
      sessions.delete(key);
    }
  });
  return s;
}

class FormatterDaemonSession {
  readonly raw: ChildProcessWithoutNullStreams;
  private readonly key: string;
  private readonly stderrTail: string[] = [];
  /** Serializes framed requests on this process's stdin/stdout. */
  private queueTail: Promise<void> = Promise.resolve();
  /** Settles once the process has gone and its stderr is complete, with how it ended. */
  private readonly ended: Promise<string>;
  private cancelled = false;

  constructor(
    private readonly javaBin: string,
    private readonly jar: string,
    private readonly opts: FormatterOptions,
    key: string,
  ) {
    this.key = key;
    this.raw = spawn(javaBin, cliDaemonFormatterArgs(jar, opts), {
      stdio: ["pipe", "pipe", "pipe"],
    });
    this.raw.stderr.setEncoding("utf8");
    this.raw.stderr.on("data", (chunk: string) => {
      if (this.stderrTail.length < 48) {
        this.stderrTail.push(chunk);
      }
    });
    this.ended = new Promise((resolve) => {
      this.raw.once("close", (code, signal) => resolve(signal ?? `exit code ${code}`));
    });
    // A failed start or a broken pipe is reported by the request; unhandled, it would be thrown at the host.
    this.raw.on("error", (error) => this.stderrTail.push(error.message));
    this.raw.stdin.on("error", () => {});
  }

  get dead(): boolean {
    return this.raw.exitCode !== null || this.raw.signalCode !== null;
  }

  runFormat(source: string, token: vscode.CancellationToken): Promise<string> {
    const prev = this.queueTail;
    let release!: () => void;
    this.queueTail = new Promise<void>((r) => {
      release = r;
    });
    return prev
      .then(() =>
        // Cancelling an earlier request killed this process; a request queued behind it gets a new one.
        this.cancelled
          ? getOrCreateSession(this.javaBin, this.jar, this.opts).runFormat(source, token)
          : this.runSingleFramedRequest(source, token),
      )
      .finally(release);
  }

  private async runSingleFramedRequest(source: string, token: vscode.CancellationToken): Promise<string> {
    const sub = token.onCancellationRequested(() => {
      this.cancelled = true;
      this.dispose();
      sessions.delete(this.key);
    });
    try {
      if (this.dead) {
        throw await this.stopped();
      }
      this.stderrTail.length = 0;
      // A broken pipe only says that the process has gone; stopped() says why.
      const gone = async (): Promise<never> => {
        throw await this.stopped();
      };
      await writeDaemonRequest(this.raw.stdin, source).catch(gone);
      const header = await readFull(this.raw.stdout, 8).catch(gone);
      const status = header.readUInt32BE(0);
      const payloadLen = header.readUInt32BE(4);
      if (payloadLen > MAX_DAEMON_PAYLOAD_BYTES) {
        throw new Error(`formatter response too large (${payloadLen} bytes)`);
      }
      const payload = await readFull(this.raw.stdout, payloadLen).catch(gone);
      const text = payload.toString("utf8");
      if (status === 0) {
        return text;
      }
      const extra = this.stderrTail.join("").trim();
      const hint = extra.length > 0 ? `${text}\n${extra}` : text;
      throw new Error(hint || `formatter failed (status ${status})`);
    } finally {
      sub.dispose();
    }
  }

  private async stopped(): Promise<Error> {
    this.dispose();
    this.raw.stdout.resume();
    const how = await this.ended;
    return new Error(`the formatter stopped (${how}): ${this.stderrTail.join("").trim()}`);
  }

  dispose(): void {
    this.raw.kill("SIGTERM");
  }
}

async function writeDaemonRequest(stdin: NodeJS.WritableStream, source: string): Promise<void> {
  const body = Buffer.from(source, "utf8");
  const header = Buffer.allocUnsafe(4);
  header.writeUInt32BE(body.length, 0);
  const frame = Buffer.concat([header, body]);

  await new Promise<void>((resolve, reject) => {
    stdin.write(frame, (error) => (error ? reject(error) : resolve()));
  });
}

async function readFull(stream: Readable, size: number): Promise<Buffer> {
  const chunks: Buffer[] = [];
  let remaining = size;
  while (remaining > 0) {
    // Asking for more than is buffered returns null without draining, so a large result would never arrive.
    const piece = stream.read(Math.min(remaining, stream.readableLength || remaining));
    if (piece !== null) {
      chunks.push(piece);
      remaining -= piece.length;
      continue;
    }
    // A stream that has already ended emits nothing more to wait for.
    if (stream.readableEnded || stream.destroyed) {
      throw new Error("Unexpected end of stream while reading formatter response");
    }
    await new Promise<void>((resolve, reject) => {
      const onReadable = () => {
        cleanup();
        resolve();
      };
      const onEnd = () => {
        cleanup();
        reject(new Error("Unexpected end of stream while reading formatter response"));
      };
      const onError = (err: Error) => {
        cleanup();
        reject(err);
      };
      function cleanup() {
        stream.off("readable", onReadable);
        stream.off("end", onEnd);
        stream.off("error", onError);
      }
      stream.once("readable", onReadable);
      stream.once("end", onEnd);
      stream.once("error", onError);
    });
  }
  return Buffer.concat(chunks, size);
}
