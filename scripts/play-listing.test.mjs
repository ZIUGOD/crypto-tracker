import assert from "node:assert/strict";
import { generateKeyPairSync } from "node:crypto";
import { readFileSync } from "node:fs";
import test from "node:test";
import { accessToken, LIMITS, parseListing, pngInfo, publish } from "./play-listing.mjs";

const real = readFileSync(new URL("../PLAY_LISTING.md", import.meta.url), "utf8");

const sample = (full = "Full text.", short = "Short text") => `# Title

## English (default language)

**App name:** Crypto Tracker

**Short description (10):**
${short}

**Full description:**
${full}

Contact: a@b.c

## Português (Brasil)

**Nome do app:** Crypto Tracker

**Descrição curta (10):**
Curta

**Descrição completa:**
Completa.
`;

test("the real PLAY_LISTING.md gives every language inside the Play limits", () => {
  const listings = parseListing(real);
  assert.deepEqual(listings.map((l) => l.language), ["en-US", "pt-BR", "es-ES", "es-419"]);
  for (const l of listings) {
    assert.ok([...l.title].length <= LIMITS.title);
    assert.ok([...l.shortDescription].length <= LIMITS.shortDescription);
    assert.ok([...l.fullDescription].length <= LIMITS.fullDescription);
    assert.match(l.fullDescription, /ziugod\.github\.io\/crypto-tracker/);
  }
});

test("fields are read from the right place, also with Windows line endings", () => {
  const [en, pt] = parseListing(sample().replace(/\n/g, "\r\n"));
  assert.equal(en.title, "Crypto Tracker");
  assert.equal(en.shortDescription, "Short text");
  assert.equal(en.fullDescription, "Full text.\n\nContact: a@b.c");
  assert.equal(pt.shortDescription, "Curta");
  assert.equal(pt.fullDescription, "Completa.");
});

test("a listing over a limit fails instead of being cut", () => {
  assert.throws(() => parseListing(sample("x".repeat(4001))), /fullDescription.*4000/);
  assert.throws(() => parseListing(sample("ok", "x".repeat(81))), /shortDescription.*80/);
});

test("a missing field or an empty file fails loudly", () => {
  assert.throws(() => parseListing(sample().replace("**Full description:**", "")), /fullDescription.*missing/);
  assert.throws(() => parseListing("# nothing here"), /no listing sections/);
});

test("characters are counted like Play does, not as UTF-16 units", () => {
  assert.doesNotThrow(() => parseListing(sample("₿".repeat(3980))));
  assert.doesNotThrow(() => parseListing(sample("😀".repeat(3980))));
});

test("one edit is opened, every language is updated, then it is committed once", async () => {
  const calls = [];
  const fetchImpl = async (url, init) => {
    calls.push(`${init.method} ${url.split("/edits")[1]}`);
    return { ok: true, status: 200, json: async () => ({ id: "E1" }) };
  };

  await publish(parseListing(sample()), { packageName: "com.example", token: "T", fetchImpl });

  assert.deepEqual(calls, ["POST ", "PUT /E1/listings/en-US", "PUT /E1/listings/pt-BR", "POST /E1:commit"]);
});

test("a failed call stops before the commit, so nothing is half published", async () => {
  const calls = [];
  const fetchImpl = async (url, init) => {
    calls.push(init.method + " " + url.split("/edits")[1]);
    return calls.length === 2 ? { ok: false, status: 403, json: async () => ({ error: { message: "No permission" } }) } : { ok: true, status: 200, json: async () => ({ id: "E1" }) };
  };

  await assert.rejects(publish(parseListing(sample()), { packageName: "p", token: "T", fetchImpl }), /HTTP 403: No permission/);
  assert.ok(!calls.some((c) => c.includes(":commit")));
});

test("the access token request is a signed RS256 JWT for the Play scope", async () => {
  const { privateKey } = generateKeyPairSync("rsa", { modulusLength: 2048, privateKeyEncoding: { type: "pkcs8", format: "pem" }, publicKeyEncoding: { type: "spki", format: "pem" } });
  let body;
  const fetchImpl = async (_url, init) => {
    body = init.body;
    return { ok: true, status: 200, json: async () => ({ access_token: "TOKEN" }) };
  };

  const token = await accessToken({ client_email: "sa@x.iam", private_key: privateKey }, fetchImpl);

  assert.equal(token, "TOKEN");
  const assertion = body.get("assertion").split(".");
  assert.equal(assertion.length, 3);
  assert.equal(JSON.parse(Buffer.from(assertion[0], "base64url")).alg, "RS256");
  const claims = JSON.parse(Buffer.from(assertion[1], "base64url"));
  assert.equal(claims.iss, "sa@x.iam");
  assert.equal(claims.scope, "https://www.googleapis.com/auth/androidpublisher");
});

test("replaces only the pictures that changed, in order, before the commit", async () => {
  const { createHash } = await import("node:crypto");
  const same = Buffer.from("same"), one = Buffer.from("one"), two = Buffer.from("two");
  const calls = [];
  const fetchImpl = async (url, { method, body }) => {
    calls.push([method, url.split("/edits")[1] ?? "", body]);
    const images = url.includes("/icon") ? [{ sha1: createHash("sha1").update(same).digest("hex") }] : [];
    return { ok: true, status: 200, json: async () => (method === "GET" ? { images } : { id: "7" }) };
  };
  await publish([], {
    packageName: "app", token: "t", fetchImpl,
    pictures: [{ language: "en-US", type: "icon", images: [same] }, { language: "en-US", type: "phoneScreenshots", images: [one, two] }],
  });
  assert.deepEqual(calls.map(([method, url]) => `${method} ${url}`), [
    "POST ", "GET /7/listings/en-US/icon", "GET /7/listings/en-US/phoneScreenshots", "DELETE /7/listings/en-US/phoneScreenshots",
    "POST /7/listings/en-US/phoneScreenshots?uploadType=media", "POST /7/listings/en-US/phoneScreenshots?uploadType=media", "POST /7:commit",
  ]);
  assert.deepEqual([calls[4][2], calls[5][2]], [one, two]);
});

test("reads the size of a PNG and refuses anything else", () => {
  const png = Buffer.alloc(26);
  png.writeUInt32BE(0x89504e47, 0); png.writeUInt32BE(1024, 16); png.writeUInt32BE(500, 20); png[25] = 2;
  assert.deepEqual(pngInfo(png), { width: 1024, height: 500, hasAlpha: false });
  assert.throws(() => pngInfo(Buffer.from("jpeg")));
});
