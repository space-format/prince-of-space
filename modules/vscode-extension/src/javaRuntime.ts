import { execFile } from "child_process";

/** Oldest Java that runs the bundled CLI JAR (`options.release` in the Gradle build). */
export const MIN_JAVA_RUNTIME = 17;

/** Feature release from `java -version` output (`"1.8.0_402"` is 8), or `null` if there is none. */
export function parseJavaMajor(versionOutput: string): number | null {
  const match = /version "(\d+)(?:\.(\d+))?/.exec(versionOutput);
  if (!match) {
    return null;
  }
  return Number(match[1] === "1" ? match[2] : match[1]);
}

/** A message for the user when `javaBin` cannot run the formatter, otherwise `null`. */
export function findJavaProblem(javaBin: string): Promise<string | null> {
  const problem = (why: string) =>
    `no Java runtime ${MIN_JAVA_RUNTIME} or newer found: ${why}. ` +
    "Install one, or set princeOfSpace.javaExecutable to its java command.";
  return new Promise((resolve) => {
    execFile(javaBin, ["-version"], { timeout: 30_000 }, (error, stdout, stderr) => {
      const major = error ? null : parseJavaMajor(stderr + stdout);
      if (major === null) {
        resolve(problem(`could not run "${javaBin} -version"`));
      } else {
        resolve(major < MIN_JAVA_RUNTIME ? problem(`"${javaBin}" is Java ${major}`) : null);
      }
    });
  });
}
