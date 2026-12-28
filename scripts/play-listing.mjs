#!/usr/bin/env node
// Publishes the store listing text of PLAY_LISTING.md (name, short and full description, per language)
// to the Google Play Console through the Android Publisher API.
//
//   node scripts/play-listing.mjs --dry-run     reads and checks the file; no network, no credentials
//   node scripts/play-listing.mjs               publishes (needs PLAY_PACKAGE and PLAY_SERVICE_ACCOUNT_JSON)
//
// The service account needs the "Manage store presence" permission in the Play Console.
import { createSign } from "node:crypto";
import { readFileSync } from "node:fs";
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
export async function publish(listings, { packageName, token, fetchImpl = fetch }) {
  const api = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${packageName}/edits`;
  const call = async (url, method, body) => {
    const response = await fetchImpl(url, {
      method,
      headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
    if (!response.ok) {
      // Google explains the refusal in the body (missing permission, pending review...).
      const reason = await response.json().then((answer) => answer?.error?.message, () => undefined);
      throw new Error(`${method} ${url.replace(api, "…")} failed: HTTP ${response.status}${reason ? `: ${reason}` : ""}`);
    }
    return response.json();
  };

  const edit = await call(api, "POST", {});
  for (const listing of listings) {
    await call(`${api}/${edit.id}/listings/${listing.language}`, "PUT", listing);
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
  if (dryRun) return console.log("Dry run: nothing was sent.");

  const packageName = process.env.PLAY_PACKAGE;
  const credentials = process.env.PLAY_SERVICE_ACCOUNT_JSON;
  if (!packageName || !credentials) throw new Error("PLAY_PACKAGE and PLAY_SERVICE_ACCOUNT_JSON are required");
  const token = await accessToken(JSON.parse(credentials));
  await publish(listings, { packageName, token });
  console.log(`Published ${listings.length} listings to ${packageName}.`);
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  main().catch((error) => {
    console.error(error.message);
    process.exit(1);
  });
}
