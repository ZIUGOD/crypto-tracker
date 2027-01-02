// Checks the parts of RELEASE_CRITERIA.md that a script can check. Any problem fails the release workflow.
//   node scripts/release-check.mjs                     the repository
//   node scripts/release-check.mjs --bundle <file> <branch>  a built bundle: its size, its ads and its permissions
//   node scripts/release-check.mjs --version-name <branch> prints the version name of what that branch releases
//   node scripts/release-check.mjs --same-app-as <ref> the app code equals the one on another branch
import { execFileSync } from "node:child_process";
import { existsSync, readFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { inflateRawSync } from "node:zlib";

export const MAX_NOTES_LENGTH = 500; // Google Play's own limit
export const MAX_BUNDLE_MB = 5; // Without BUNDLE-METADATA; 1.19 had 3.9 MB
const NOTES = ["distribution/whatsnew/whatsnew-en-US", "distribution/whatsnew/whatsnew-pt-BR"];
const APP_CONFIG = "app/src/main/java/com/example/crypto_tracker/config/AppConfig.kt";
const APP_PATHS = ["app", "gradle", "build.gradle.kts", "settings.gradle.kts", "gradle.properties"];
const PRIVATE_FILES = /(^|\/)(keystore\.properties|local\.properties|google-services\.json|HANDOFF[^/]*\.md|PLAY_RELEASE\.md|PROXIMOS_PASSOS[^/]*)$|\.(jks|keystore|p12|pem)$/i;

// Google's rules (RELEASE_CRITERIA.md, "Never punished by Google").
const REAL_ADS = "ca-app-pub-9399548772812079";
const SAMPLE_ADS = "ca-app-pub-3940256099942544";
export const MIN_BANNER_GAP_DP = 12;
const SOURCES = "app/src/main/java/com/example/crypto_tracker/";
/** The only places that may ask for an ad: one banner per screen, and the video the user asks for. */
const AD_FILES = ["ads/AdFreeOffer.kt", "ui/components/BannerAdView.kt"].map((file) => SOURCES + file);
/** Everything the bundle may name. A new one needs a look at the Data safety form, the declarations and the privacy policy first. */
const ALLOWED_PERMISSIONS = new Set([
  // Ours
  "android.permission.INTERNET",
  "android.permission.ACCESS_NETWORK_STATE",
  "android.permission.POST_NOTIFICATIONS",
  "android.permission.WAKE_LOCK",
  "android.permission.RECEIVE_BOOT_COMPLETED",
  "android.permission.FOREGROUND_SERVICE",
  "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
  "android.permission.VIBRATE",
  // The ads library
  "com.google.android.gms.permission.AD_ID",
  "android.permission.ACCESS_ADSERVICES_AD_ID",
  "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
  "android.permission.ACCESS_ADSERVICES_TOPICS",
  // The sign-in libraries
  "android.permission.USE_BIOMETRIC",
  "android.permission.USE_FINGERPRINT",
  "com.google.android.gms.auth.api.signin.permission.REVOCATION_NOTIFICATION",
  // Asked of whoever calls the background jobs, not of the user
  "android.permission.BIND_JOB_SERVICE",
  "android.permission.DUMP",
]);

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

/** [real] is production. The testers are few, so their real ads would be invalid traffic; sample ads in production earn nothing. */
export function adProblems(texts, real) {
  const has = (id) => texts.some((text) => text.includes(id));
  const [wanted, unwanted] = real ? [REAL_ADS, SAMPLE_ADS] : [SAMPLE_ADS, REAL_ADS];
  return [
    has(unwanted) && (real ? "production has Google's sample ads" : "a test version has real ads: AdMob counts testers as invalid traffic"),
    !has(wanted) && `the bundle has no ${real ? "real" : "sample"} ad unit`,
  ].filter(Boolean);
}

export function permissionProblems(manifest, allowed = ALLOWED_PERMISSIONS) {
  const named = new Set(manifest.match(/[a-z][\w.]*\.permission\.[A-Z][A-Z_]+/g) ?? []);
  return [...named].filter((name) => !allowed.has(name)).map((name) => `${name} is new: check the Play declarations and the privacy policy, then allow it in scripts/release-check.mjs`);
}

/** [files] maps the path of each source to its text. */
export function policyProblems(files, listing) {
  const problems = [];
  const gap = Number(Object.values(files).join("\n").match(/const val BANNER_GAP_DP = (\d+)/)?.[1] ?? 0);
  if (gap < MIN_BANNER_GAP_DP) problems.push(`the banner is ${gap} dp from what can be tapped (at least ${MIN_BANNER_GAP_DP})`);
  for (const [path, text] of Object.entries(files)) {
    if (!AD_FILES.includes(path) && /\b(AdRequest|RewardedAd|InterstitialAd|RewardedInterstitialAd|AppOpenAd|NativeAd)\b/.test(text)) problems.push(`${path} asks for an ad: only ${AD_FILES.join(" and ")} may`);
    if (paymentIn(text)) problems.push(`${path} has a way to pay outside Google Play: ${paymentIn(text)}`);
  }
  if (paymentIn(listing)) problems.push(`PLAY_LISTING.md has a way to pay outside Google Play: ${paymentIn(listing)}`);
  for (const [, name] of listing.matchAll(/^\*\*(?:App name|Nome do app|Nombre de la app):\*\*\s*(.+)$/gm)) {
    if (/#\s?1|\b(best|free|top|sale|melhor|gr[aá]tis|promo\w*|mejor)\b|\p{Extended_Pictographic}/iu.test(name)) problems.push(`the store name "${name.trim()}" has a word or sign Google Play does not allow`);
  }
  return problems;
}

const paymentIn = (text) => text.match(/\bbc1[a-z0-9]{20,}|\bbitcoin:[a-zA-Z0-9]{20,}|\blightning:\w{10,}|\blnurl\w{10,}|paypal\.me|buymeacoffee|ko-fi\.com|patreon\.com/i)?.[0];

const git = (...args) => execFileSync("git", args, { encoding: "utf8" }).split("\n").filter(Boolean);

function repositoryProblems() {
  return [
    ...NOTES.map((file) => (existsSync(file) ? notesProblem(file, readFileSync(file, "utf8")) : `${file} is missing`)),
    ...debugSwitchProblems(readFileSync(APP_CONFIG, "utf8")),
    ...privateFiles(git("ls-files")),
    versionProblem(readFileSync("app/build.gradle.kts", "utf8"), git("tag")),
    ...policyProblems(
      Object.fromEntries(git("ls-files", "app/src/main").filter((file) => /\.(kt|xml)$/.test(file) && existsSync(file)).map((file) => [file, readFileSync(file, "utf8")])),
      readFileSync("PLAY_LISTING.md", "utf8"),
    ),
  ].filter(Boolean);
}

/**
 * Compressed bytes of what can reach a phone. BUNDLE-METADATA stays with Google Play, and the map of the names R8 changed,
 * which is most of it, grows with the libraries' code even when the app does not.
 */
export function shippedBytes(bundle) {
  return entriesOf(bundle).filter(({ name }) => !name.startsWith("BUNDLE-METADATA/")).reduce((total, { size }) => total + size, 0);
}

export function entriesOf(bundle) {
  const end = bundle.lastIndexOf(Buffer.from("PK\x05\x06", "latin1"));
  if (end < 0) throw new Error("the bundle is not a zip file");
  let at = bundle.readUInt32LE(end + 16);
  const entries = [];
  for (let left = bundle.readUInt16LE(end + 10); left > 0; left--) {
    if (bundle.readUInt32LE(at) !== 0x02014b50) throw new Error("the bundle has an unreadable file list");
    const nameLength = bundle.readUInt16LE(at + 28);
    const name = bundle.toString("utf8", at + 46, at + 46 + nameLength);
    entries.push({ name, size: bundle.readUInt32LE(at + 20), method: bundle.readUInt16LE(at + 10), at: bundle.readUInt32LE(at + 42) });
    at += 46 + nameLength + bundle.readUInt16LE(at + 30) + bundle.readUInt16LE(at + 32);
  }
  return entries;
}

/** What is inside one entry, as text in which plain names can be searched for. */
export function textOf(bundle, { size, method, at }) {
  const start = at + 30 + bundle.readUInt16LE(at + 26) + bundle.readUInt16LE(at + 28);
  const data = bundle.subarray(start, start + size);
  return (method === 0 ? data : inflateRawSync(data)).toString("latin1");
}

function bundleProblems(file, branch) {
  if (!branch) return ["--bundle needs the branch too, to know which ads are right"];
  const bundle = readFileSync(file);
  const entries = entriesOf(bundle);
  const read = (pattern) => entries.filter(({ name }) => pattern.test(name)).map((entry) => textOf(bundle, entry));
  const manifests = read(/^base\/manifest\/AndroidManifest\.xml$/);
  return [
    ...sizeProblems(bundle),
    ...adProblems(read(/^base\/dex\/.*\.dex$/), branch === "main"),
    ...adProblems(manifests, branch === "main"),
    ...permissionProblems(manifests.join("\n")),
  ];
}

function sizeProblems(bundle) {
  const size = shippedBytes(bundle) / 1024 / 1024;
  console.log(`Bundle: ${size.toFixed(1)} MB (limit ${MAX_BUNDLE_MB} MB)`);
  return size > MAX_BUNDLE_MB ? [`the bundle has ${size.toFixed(1)} MB (limit ${MAX_BUNDLE_MB} MB)`] : [];
}

function differentAppProblems(ref) {
  const files = git("diff", "--name-only", ref, "HEAD", "--", ...APP_PATHS);
  return files.length ? [`the app differs from ${ref}, so testers did not have this version: ${files.slice(0, 5).join(", ")}`] : [];
}

function main([option, value, branch]) {
  if (option === "--version-name") {
    return console.log(versionName(readFileSync("app/build.gradle.kts", "utf8"), value, readFileSync("gradle.properties", "utf8")));
  }
  const problems =
    option === "--bundle" ? bundleProblems(value, branch) : option === "--same-app-as" ? differentAppProblems(value) : repositoryProblems();
  for (const problem of problems) console.error(`::error title=Release criteria::${problem}`);
  if (problems.length) process.exit(1);
  console.log("Release criteria: passed");
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? "").href) main(process.argv.slice(2));
