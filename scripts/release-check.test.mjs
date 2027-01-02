import assert from "node:assert/strict";
import { test } from "node:test";
import { deflateRawSync } from "node:zlib";
import { MAX_NOTES_LENGTH, adProblems, debugSwitchProblems, entriesOf, isNewer, notesProblem, permissionProblems, policyProblems, privateFiles, shippedBytes, textOf, versionName, versionProblem } from "./release-check.mjs";

const gradle = (version) => `versionName = providers.gradleProperty("VERSION_NAME").orElse("${version}").get()`;

test("release notes must exist and fit", () => {
  assert.equal(notesProblem("n", "ok"), null);
  assert.equal(notesProblem("n", "é".repeat(MAX_NOTES_LENGTH)), null);
  assert.match(notesProblem("n", "a".repeat(MAX_NOTES_LENGTH + 1)), /501/);
  assert.match(notesProblem("n", " \n"), /empty/);
});

test("a debug switch left on is a problem", () => {
  assert.deepEqual(debugSwitchProblems("const val DEBUG_A = false\nconst val OTHER = true"), []);
  assert.deepEqual(debugSwitchProblems("const val DEBUG_A = true"), ["DEBUG_A is on"]);
});

test("keys and internal documents are refused, public files are not", () => {
  assert.equal(privateFiles(["keystore.properties", "keys/upload.jks", "HANDOFF_TEMP.md", "app/google-services.json"]).length, 4);
  assert.deepEqual(privateFiles(["README.md", "PLAY_LISTING.md", "RELEASE_CRITERIA.md", "gradle.properties"]), []);
});

/** Only the list at the end of a zip file, which is all that is read. */
function zipOf(files) {
  const entries = Object.entries(files).map(([name, size]) => {
    const entry = Buffer.alloc(46 + name.length);
    entry.writeUInt32LE(0x02014b50, 0);
    entry.writeUInt32LE(size, 20);
    entry.writeUInt16LE(name.length, 28);
    entry.write(name, 46);
    return entry;
  });
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0);
  end.writeUInt16LE(entries.length, 10);
  return Buffer.concat([...entries, end]);
}

test("the size of a bundle leaves out what stays with Google Play", () => {
  const map = "BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map";
  assert.equal(shippedBytes(zipOf({ "base/dex/classes.dex": 300, [map]: 9000, "base/resources.pb": 20 })), 320);
  assert.throws(() => shippedBytes(Buffer.from("nothing")), /zip/);
});

test("versions are compared by number", () => {
  assert.ok(isNewer("1.10", "1.9"));
  assert.ok(!isNewer("1.8", "1.8"));
  assert.ok(!isNewer("1.8", "1.8.1"));
});

test("the version must be newer than the last tag", () => {
  assert.equal(versionProblem(gradle("1.8"), ["v1.6", "v1.7", "internal-milestone"]), null);
  assert.equal(versionProblem(gradle("1.0"), []), null);
  assert.match(versionProblem(gradle("1.7"), ["v1.7", "v1.6"]), /v1\.7/);
  assert.match(versionProblem("nothing", []), /not found/);
});

test("only production has a version of numbers alone", () => {
  assert.equal(versionName(gradle("1.15"), "main"), "1.15");
  assert.equal(versionName(gradle("1.15"), "dev"), "1.15-dev");
  assert.equal(versionName(gradle("1.15"), "dev", "A=1\r\nTEST_FIX=2\r\n"), "1.15-dev.2");
  assert.equal(versionName(gradle("1.15"), "dev", "TEST_FIX=0\n"), "1.15-dev");
  assert.equal(versionName(gradle("1.15"), "main", "TEST_FIX=2\n"), "1.15");
  assert.throws(() => versionName("nothing", "dev"), /not found/);
});

test("the tag of a test does not stop its production version", () => {
  assert.equal(versionProblem(gradle("1.15"), ["v1.12", "v1.15-dev", "v1.15-dev.2"]), null);
});

const REAL = "ca-app-pub-9399548772812079/1";
const SAMPLE = "ca-app-pub-3940256099942544/1";

test("only production has real ads", () => {
  assert.deepEqual(adProblems([SAMPLE], false), []);
  assert.deepEqual(adProblems([REAL], true), []);
  assert.match(adProblems([SAMPLE, REAL], false)[0], /invalid traffic/);
  assert.match(adProblems([REAL, SAMPLE], true)[0], /sample ads/);
  assert.equal(adProblems(["nothing"], true).length, 1);
  assert.equal(adProblems(["nothing"], false).length, 1);
});

test("the text inside a bundle is read, packed or not", () => {
  for (const [method, data] of [[0, Buffer.from(REAL)], [8, deflateRawSync(REAL)]]) {
    const local = Buffer.alloc(31); // A header and a name of one letter.
    local.writeUInt16LE(1, 26);
    const entry = Buffer.alloc(47);
    entry.writeUInt32LE(0x02014b50, 0);
    entry.writeUInt16LE(method, 10);
    entry.writeUInt32LE(data.length, 20);
    entry.writeUInt16LE(1, 28);
    entry.write("a", 46);
    const end = Buffer.alloc(22);
    end.writeUInt32LE(0x06054b50, 0);
    end.writeUInt16LE(1, 10);
    end.writeUInt32LE(local.length + data.length, 16);
    const bundle = Buffer.concat([local, data, entry, end]);
    assert.equal(textOf(bundle, entriesOf(bundle)[0]), REAL);
  }
});

test("a permission nobody looked at stops the release", () => {
  const manifest = "x\u0012android.permission.INTERNET\u0001android.permission.READ_CONTACTS\u0002";
  assert.match(permissionProblems(manifest)[0], /READ_CONTACTS/);
  assert.equal(permissionProblems(manifest).length, 1);
});

test("the sources keep to the rules of Google", () => {
  const config = { "AppConfig.kt": "const val BANNER_GAP_DP = 12" };
  assert.deepEqual(policyProblems(config, "**App name:** Crypto Tracker: Bitcoin Price"), []);
  assert.match(policyProblems({ "AppConfig.kt": "const val BANNER_GAP_DP = 4" }, "")[0], /4 dp/);
  assert.match(policyProblems({}, "")[0], /0 dp/);
  assert.match(policyProblems({ ...config, "Home.kt": "InterstitialAd.load()" }, "")[0], /Home\.kt asks for an ad/);
  assert.match(policyProblems({ ...config, "Pro.kt": '"bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq"' }, "")[0], /outside Google Play/);
  assert.match(policyProblems(config, "**Nome do app:** O melhor Bitcoin")[0], /does not allow/);
  assert.match(policyProblems(config, "**App name:** Bitcoin 🚀")[0], /does not allow/);
});
