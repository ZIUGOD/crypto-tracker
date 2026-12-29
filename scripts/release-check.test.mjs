import assert from "node:assert/strict";
import { test } from "node:test";
import { MAX_NOTES_LENGTH, debugSwitchProblems, isNewer, notesProblem, privateFiles, versionName, versionProblem } from "./release-check.mjs";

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
