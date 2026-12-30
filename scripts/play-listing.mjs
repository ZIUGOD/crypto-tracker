#!/usr/bin/env node
// Publishes the store listing text of PLAY_LISTING.md (name, short and full description, per language)
// and the pictures of distribution/store (icon, feature graphic, phone screenshots) to the Google Play Console through the Android Publisher API.
//
//   node scripts/play-listing.mjs --dry-run     reads and checks the file; no network, no credentials
//   node scripts/play-listing.mjs               publishes (needs PLAY_PACKAGE and PLAY_SERVICE_ACCOUNT_JSON)
//
// The service account needs the "Manage store presence" permission in the Play Console.
import { createHash, createSign } from "node:crypto";
import { existsSync, readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

export const LIMITS = { title: 30, shortDescription: 80, fullDescription: 4000 };

/** Heading of each section in PLAY_LISTING.md -> Play language codes that get its text. */
const LANGUAGES = [
  { match: /english/i, languages: ["en-US"] },
  { match: /portugu/i, languages: ["pt-BR"] },
  { match: /español/i, languages: ["es-ES", "es-419"] },
];

/** Reads PLAY_LISTING.md into one listing per language. Throws if anything is missing or too long. */
export function parseListing(markdown) {
  const text = markdown.replace(/\r\n/g, "\n");
  const sections = text.split(/^## /m).slice(1);
  const listings = [];
  for (const section of sections) {
    const heading = section.split("\n", 1)[0];
    const entry = LANGUAGES.find((l) => l.match.test(heading));
    if (!entry) continue;

    const title = /\*\*(?:App name|Nome do app|Nombre de la app):\*\*[ \t]*(.+)/.exec(section)?.[1]?.trim();
    const shortDescription = /\*\*(?:Short description|Descrição curta|Descripción breve)[^*\n]*\*\*[ \t]*\n(.+)/.exec(section)?.[1]?.trim();
    const full = /\*\*(?:Full description|Descrição completa|Descripción completa):\*\*[ \t]*\n([\s\S]*)$/.exec(section)?.[1]?.trim();
    const listing = { title, shortDescription, fullDescription: full };
    const name = entry.languages.join(", ");

    for (const [field, max] of Object.entries(LIMITS)) {
      const value = listing[field];
      if (!value) throw new Error(`${name}: "${field}" is missing in PLAY_LISTING.md`);
      if ([...value].length > max) {
        throw new Error(`${name}: "${field}" has ${[...value].length} characters; the limit is ${max}`);
      }
    }
    listings.push(...entry.languages.map((language) => ({ language, ...listing })));
  }
  if (listings.length === 0) throw new Error("PLAY_LISTING.md has no listing sections");
  return listings;
}

/** Folder of the pictures of each language; one without a folder keeps what the store has. */
const PICTURE_FOLDERS = { "en-US": "en-US", "pt-BR": "pt-BR", "es-ES": "es-ES", "es-419": "es-ES" };

/** Width and height of a PNG, and whether it has transparency, which Google refuses in all but the icon. */
export function pngInfo(bytes) {
  if (bytes.length < 26 || bytes.readUInt32BE(0) !== 0x89504e47) throw new Error("not a PNG");
  return { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20), hasAlpha: bytes[25] === 4 || bytes[25] === 6 };
}

/** The pictures of each language, in the order the store shows them. Throws if one breaks the rules of Google Play. */
export function readPictures(folder, languages) {
  const pictures = [];
  const add = (language, type, files) => {
    if (files.length === 0) return;
    const images = files.map((file) => {
      const bytes = readFileSync(file);
      const { width, height, hasAlpha } = pngInfo(bytes);
      const problem =
        type === "icon" ? (width !== 512 || height !== 512 ? "must be 512 x 512" : bytes.length > 1024 * 1024 ? "is over 1 MB" : null)
        : hasAlpha ? "must have no transparency"
        : type === "featureGraphic" ? (width !== 1024 || height !== 500 ? "must be 1024 x 500" : null)
        : Math.min(width, height) < 320 || Math.max(width, height) > 3840 || Math.max(width, height) > 2 * Math.min(width, height) ? "has a size Google Play refuses"
        : bytes.length > 8 * 1024 * 1024 ? "is over 8 MB" : null;
      if (problem) throw new Error(`${file} ${problem}`);
      return bytes;
    });
    if (type === "phoneScreenshots" && (images.length < 2 || images.length > 8)) throw new Error(`${language}: ${images.length} screenshots; Google Play takes 2 to 8`);
    pictures.push({ language, type, images });
  };
  for (const language of languages) {
    const icon = join(folder, "icon-512.png");
    const own = PICTURE_FOLDERS[language] && join(folder, PICTURE_FOLDERS[language]);
    if (existsSync(icon)) add(language, "icon", [icon]);
    if (!own || !existsSync(own)) continue;
    const names = readdirSync(own).sort();
    add(language, "featureGraphic", names.filter((name) => name === "feature.png").map((name) => join(own, name)));
    add(language, "phoneScreenshots", names.filter((name) => /^phone-\d\.png$/.test(name)).map((name) => join(own, name)));
  }
  return pictures;
}

const base64url = (input) => Buffer.from(input).toString("base64url");

/** OAuth access token for the service account (JWT bearer flow). */
export async function accessToken(serviceAccount, fetchImpl = fetch) {
  const now = Math.floor(Date.now() / 1000);
  const header = base64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = base64url(
    JSON.stringify({
      iss: serviceAccount.client_email,
      scope: "https://www.googleapis.com/auth/androidpublisher",
      aud: "https://oauth2.googleapis.com/token",
      iat: now,
      exp: now + 3600,
    }),
  );
  const signature = createSign("RSA-SHA256").update(`${header}.${claims}`).sign(serviceAccount.private_key, "base64url");
  const response = await fetchImpl("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: `${header}.${claims}.${signature}`,
    }),
  });
  if (!response.ok) throw new Error(`Could not get an access token: HTTP ${response.status}`);
  return (await response.json()).access_token;
}

/** One edit that updates every language and is committed once, so the listing never ends up half changed. */
export async function publish(listings, { packageName, token, fetchImpl = fetch, pictures = [] }) {
  const api = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${packageName}/edits`;
  const call = async (url, method, body, type = "application/json") => {
    const response = await fetchImpl(url, {
      method,
      headers: { Authorization: `Bearer ${token}`, "Content-Type": type },
      body: body === undefined || type !== "application/json" ? body : JSON.stringify(body),
    });
    if (!response.ok) {
      // Google explains the refusal in the body (missing permission, pending review...).
      const reason = await response.json().then((answer) => answer?.error?.message, () => undefined);
      throw new Error(`${method} ${url.replace(api, "…")} failed: HTTP ${response.status}${reason ? `: ${reason}` : ""}`);
    }
    // Deleting answers with nothing.
    return response.status === 204 ? {} : response.json().catch(() => ({}));
  };

  const edit = await call(api, "POST", {});
  for (const listing of listings) {
    await call(`${api}/${edit.id}/listings/${listing.language}`, "PUT", listing);
  }
  for (const { language, type, images } of pictures) {
    const url = `${api}/${edit.id}/listings/${language}/${type}`;
    const wanted = images.map((bytes) => createHash("sha1").update(bytes).digest("hex"));
    const current = ((await call(url, "GET")).images ?? []).map((image) => image.sha1);
    if (wanted.join() === current.join()) continue;
    await call(url, "DELETE");
    // One at a time: the store shows them in the order they arrive.
    for (const bytes of images) await call(`${url.replace("/androidpublisher/", "/upload/androidpublisher/")}?uploadType=media`, "POST", bytes, "image/png");
  }
  await call(`${api}/${edit.id}:commit`, "POST");
}

async function main() {
  const dryRun = process.argv.includes("--dry-run");
  const file = fileURLToPath(new URL("../PLAY_LISTING.md", import.meta.url));
  const listings = parseListing(readFileSync(file, "utf8"));
  for (const l of listings) {
    console.log(`${l.language}: title ${[...l.title].length}/${LIMITS.title}, short ${[...l.shortDescription].length}/${LIMITS.shortDescription}, full ${[...l.fullDescription].length}/${LIMITS.fullDescription}`);
  }
  const pictures = readPictures(fileURLToPath(new URL("../distribution/store", import.meta.url)), listings.map((l) => l.language));
  for (const { language, type, images } of pictures) console.log(`${language}: ${images.length} ${type}`);
  if (dryRun) return console.log("Dry run: nothing was sent.");

  const packageName = process.env.PLAY_PACKAGE;
  const credentials = process.env.PLAY_SERVICE_ACCOUNT_JSON;
  if (!packageName || !credentials) throw new Error("PLAY_PACKAGE and PLAY_SERVICE_ACCOUNT_JSON are required");
  const token = await accessToken(JSON.parse(credentials));
  await publish(listings, { packageName, token, pictures });
  console.log(`Published ${listings.length} listings and their pictures to ${packageName}.`);
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  main().catch((error) => {
    console.error(error.message);
    process.exit(1);
  });
}
