// Checks the parts of RELEASE_CRITERIA.md that a script can check. Any problem fails the release workflow.
//   node scripts/release-check.mjs                     the repository
//   node scripts/release-check.mjs --bundle <file>     the size of a built bundle
//   node scripts/release-check.mjs --version-name <branch> prints the version name of what that branch releases
//   node scripts/release-check.mjs --same-app-as <ref> the app code equals the one on another branch
import { execFileSync } from "node:child_process";
import { existsSync, readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";

export const MAX_NOTES_LENGTH = 500; // Google Play's own limit
export const MAX_BUNDLE_MB = 5; // Without BUNDLE-METADATA; 1.19 had 3.9 MB
const NOTES = ["distribution/whatsnew/whatsnew-en-US", "distribution/whatsnew/whatsnew-pt-BR"];
const APP_CONFIG = "app/src/main/java/com/example/crypto_tracker/config/AppConfig.kt";
const APP_PATHS = ["app", "gradle", "build.gradle.kts", "settings.gradle.kts", "gradle.properties"];
const PRIVATE_FILES = /(^|\/)(keystore\.properties|local\.properties|google-services\.json|HANDOFF[^/]*\.md|PLAY_RELEASE\.md|PROXIMOS_PASSOS[^/]*)$|\.(jks|keystore|p12|pem)$/i;

export function notesProblem(name, text) {
  const length = [...text.trim()].length;
  if (length === 0) return `${name} is empty`;
  return length > MAX_NOTES_LENGTH ? `${name} has ${length} characters (limit ${MAX_NOTES_LENGTH})` : null;
}

/** Every constant called DEBUG_... must be off in what is released. */
export function debugSwitchProblems(source) {
  return [...source.matchAll(/const val (DEBUG_\w+)\s*(?::\s*Boolean\s*)?=\s*(\w+)/g)]
    .filter(([, , value]) => value !== "false")
    .map(([, name]) => `${name} is on`);
}

export function privateFiles(files) {
  return files.filter((file) => PRIVATE_FILES.test(file)).map((file) => `${file} must not be in the repository`);
}

/** Compares "1.10" and "1.9" by their numbers. */
export function isNewer(version, other) {
  const [a, b] = [version, other].map((text) => text.split(".").map(Number));
  for (let i = 0; i < Math.max(a.length, b.length); i++) {
    if ((a[i] ?? 0) !== (b[i] ?? 0)) return (a[i] ?? 0) > (b[i] ?? 0);
  }
  return false;
}

const defaultVersion = (gradle) => gradle.match(/VERSION_NAME"\)\.orElse\("([\d.]+)"\)/)?.[1];

/** What the app calls itself: only the numbers for production, "1.15-dev" for every other branch, and "1.15-dev.1" once corrected. */
export function versionName(gradle, branch, properties = "") {
  const version = defaultVersion(gradle);
  if (!version) throw new Error("versionName was not found in app/build.gradle.kts");
  const fix = Number(properties.match(/^TEST_FIX=(\d+)\s*$/m)?.[1] ?? 0);
  return branch === "main" ? version : `${version}-dev${fix ? `.${fix}` : ""}`;
}

export function versionProblem(gradle, tags) {
  const version = defaultVersion(gradle);
  if (!version) return "versionName was not found in app/build.gradle.kts";
  const newest = tags
    .map((tag) => tag.match(/^v(\d+(?:\.\d+)*)$/)?.[1])
    .filter(Boolean)
    .reduce((best, next) => (best === null || isNewer(next, best) ? next : best), null);
  return newest !== null && !isNewer(version, newest) ? `versionName ${version} is not newer than the tag v${newest}` : null;
}

const git = (...args) => execFileSync("git", args, { encoding: "utf8" }).split("\n").filter(Boolean);

function repositoryProblems() {
  return [
    ...NOTES.map((file) => (existsSync(file) ? notesProblem(file, readFileSync(file, "utf8")) : `${file} is missing`)),
    ...debugSwitchProblems(readFileSync(APP_CONFIG, "utf8")),
    ...privateFiles(git("ls-files")),
    versionProblem(readFileSync("app/build.gradle.kts", "utf8"), git("tag")),
  ].filter(Boolean);
}

/**
 * Compressed bytes of what can reach a phone. BUNDLE-METADATA stays with Google Play, and the map of the names R8 changed,
 * which is most of it, grows with the libraries' code even when the app does not.
 */
export function shippedBytes(bundle) {
  const end = bundle.lastIndexOf(Buffer.from("PK\x05\x06", "latin1"));
  if (end < 0) throw new Error("the bundle is not a zip file");
  let at = bundle.readUInt32LE(end + 16);
  let total = 0;
  for (let left = bundle.readUInt16LE(end + 10); left > 0; left--) {
    if (bundle.readUInt32LE(at) !== 0x02014b50) throw new Error("the bundle has an unreadable file list");
    const nameLength = bundle.readUInt16LE(at + 28);
    const name = bundle.toString("utf8", at + 46, at + 46 + nameLength);
    if (!name.startsWith("BUNDLE-METADATA/")) total += bundle.readUInt32LE(at + 20);
    at += 46 + nameLength + bundle.readUInt16LE(at + 30) + bundle.readUInt16LE(at + 32);
  }
  return total;
}

function bundleProblems(file) {
  const size = shippedBytes(readFileSync(file)) / 1024 / 1024;
  console.log(`Bundle: ${size.toFixed(1)} MB (limit ${MAX_BUNDLE_MB} MB)`);
  return size > MAX_BUNDLE_MB ? [`the bundle has ${size.toFixed(1)} MB (limit ${MAX_BUNDLE_MB} MB)`] : [];
}

function differentAppProblems(ref) {
  const files = git("diff", "--name-only", ref, "HEAD", "--", ...APP_PATHS);
  return files.length ? [`the app differs from ${ref}, so testers did not have this version: ${files.slice(0, 5).join(", ")}`] : [];
}

function main([option, value]) {
  if (option === "--version-name") {
    return console.log(versionName(readFileSync("app/build.gradle.kts", "utf8"), value, readFileSync("gradle.properties", "utf8")));
  }
  const problems =
    option === "--bundle" ? bundleProblems(value) : option === "--same-app-as" ? differentAppProblems(value) : repositoryProblems();
  for (const problem of problems) console.error(`::error title=Release criteria::${problem}`);
  if (problems.length) process.exit(1);
  console.log("Release criteria: passed");
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? "").href) main(process.argv.slice(2));
