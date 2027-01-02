"use strict";

// Puts the CLI JAR that Gradle built for this version into the extension, so the VSIX carries it.
const fs = require("node:fs");
const path = require("node:path");

const repository = path.resolve(__dirname, "../../..");
// The release workflow overrides the version through this variable, as Gradle itself reads it.
const version =
  process.env.ORG_GRADLE_PROJECT_version ||
  /^version=(.+)$/m.exec(fs.readFileSync(path.join(repository, "gradle.properties"), "utf8"))[1].trim();
const source = path.join(repository, "modules/cli/build/libs", `prince-of-space-cli-${version}.jar`);
const target = path.resolve(__dirname, "../cli/prince-of-space-cli.jar");

if (!fs.existsSync(source)) {
  console.error(`Missing ${source}. Run ./gradlew :cli:shadowJar from the repository root first.`);
  process.exit(1);
}
fs.mkdirSync(path.dirname(target), { recursive: true });
fs.copyFileSync(source, target);
console.log(`Bundled ${path.basename(source)}`);
