// The phone screenshots and the feature graphic of the store page, in the three languages, from the app on the emulator.
//   node scripts/store-pictures.mjs capture LANGUAGE   takes the screens (en-US, pt-BR or es-ES) to app/build/store;
//                                                      needs a debug build made with -PWALLET_IMPORT=false and the widget of the app on the first home screen
//   node scripts/store-pictures.mjs compose [LANGUAGE...]   puts them in frames with their titles, in distribution/store
// Nothing is published: scripts/play-listing.mjs does that, from main. The data of the app on the emulator comes back at the end.
import { spawnSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { pathToFileURL } from "node:url";
import { APP, BROWSER, adb, centerOf, nodeOf, screen, shell, wait } from "./qa.mjs";

const RAW = "app/build/store";
const OUT = "distribution/store";

/** In the order of the store. [raw] is a screen of the app; the first picture is put together from the notification and the widget. */
const LANGUAGES = {
  "en-US": {
    tag: "en", currency: "USD", now: "now",
    feature: "The price of Bitcoin,<br>always in sight.",
    titles: ["The price of Bitcoin,<br>always in sight", "A whole app<br>for your Bitcoin", "Blocks, fees and the<br>next halving, live", "See what your<br>bitcoin is worth", "Want the other<br>coins? They are here", "Bitcoin only or all:<br>one tap to change", "New to Bitcoin?<br>Start here"],
  },
  "pt-BR": {
    tag: "pt-BR", currency: "BRL", now: "agora",
    feature: "O preço do Bitcoin,<br>sempre à vista.",
    titles: ["O preço do Bitcoin,<br>sempre à vista", "Um app inteiro<br>para o seu Bitcoin", "Blocos, taxas e o próximo<br>halving, ao vivo", "Veja quanto vale<br>o seu bitcoin", "Quer as outras<br>moedas? Estão aqui", "Só Bitcoin ou todas:<br>você muda num toque", "Nunca teve Bitcoin?<br>Comece aqui"],
  },
  "es-ES": {
    tag: "es", currency: "EUR", now: "ahora",
    feature: "El precio de Bitcoin,<br>siempre a la vista.",
    titles: ["El precio de Bitcoin,<br>siempre a la vista", "Una app entera<br>para tu Bitcoin", "Bloques, comisiones y el<br>próximo halving, en vivo", "Mira cuánto vale<br>tu bitcoin", "¿Quieres las otras<br>monedas? Aquí están", "Solo Bitcoin o todas:<br>cambia con un toque", "¿Nunca tuviste<br>Bitcoin? Empieza aquí"],
  },
};
const SCREENS = [null, "home", "network", "portfolio", "coins", "settings", "start"];

const inApp = (command) => shell(`run-as ${APP} sh -c '${command}'`);

function savePrefs(name, entries) {
  const xml = `<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n${entries.join("\n")}\n</map>\n`;
  shell(`echo ${Buffer.from(xml).toString("base64")} | base64 -d | run-as ${APP} sh -c 'cat > shared_prefs/${name}.xml'`);
}
const text = (name, value) => `<string name="${name}">${value.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/"/g, "&quot;")}</string>`;
const flag = (name, value) => `<boolean name="${name}" value="${value}" />`;

async function open() {
  shell(`monkey -p ${APP} -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1`);
  await wait(9000);
}

async function tap(target) {
  const node = nodeOf(screen(), target);
  if (!node) throw new Error(`Not on screen: ${target}`);
  shell(`input tap ${centerOf(node.bounds).join(" ")}`);
  await wait(2000);
}

/** The palette of Android in the colors of the icon. Set twice, as the same value again after a restart changes nothing. */
async function usePalette() {
  for (const color of ["5B8C5A", "F54B2A"]) {
    const palette = { system_palette: color, accent_color: color, color_source: "preset", theme_style: "TONAL_SPOT" };
    const value = Object.fromEntries(Object.entries(palette).map(([key, v]) => ["android.theme.customization." + key, v]));
    shell(`settings put secure theme_customization_overlay_packages '${JSON.stringify(value)}'`);
    await wait(2500);
  }
}

/** The providers limit how often they are asked: an incomplete screen must not become a picture. */
async function until(isReady, what) {
  for (let i = 0; i < 25; i++) {
    if (isReady(screen())) return;
    await wait(3000);
  }
  throw new Error(`${what} did not arrive; try again in a few minutes`);
}

const demo = (command) => shell(`am broadcast -a com.android.systemui.demo -e command ${command} >/dev/null`);

/** The [left, top, right, bottom] of the first node whose line of the dump matches [pattern]. */
function boundsOf(pattern) {
  const xml = adb("exec-out", "uiautomator dump /sdcard/u.xml >/dev/null 2>&1; cat /sdcard/u.xml").toString();
  const node = [...xml.matchAll(/<node [^>]*>/g)].map(([n]) => n).find((n) => pattern.test(n));
  if (!node) throw new Error(`Not on screen: ${pattern}`);
  return node.match(/bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/).slice(1).map(Number);
}

async function capture(language) {
  const { tag, currency } = LANGUAGES[language];
  const folder = join(RAW, language);
  mkdirSync(folder, { recursive: true });
  const shot = (name) => writeFileSync(join(folder, `${name}.png`), adb("exec-out", "screencap", "-p"));
  const theme = (onlyBitcoin) => savePrefs("theme_prefs", [
    text("theme_mode", "DARK"), flag("dynamic_color", true), flag("seasonal_effects", false),
    flag("bitcoin_network_open", true), flag("only_bitcoin", onlyBitcoin),
  ]);

  shell(`am force-stop ${APP}`);
  inApp("[ -d files/prefs_backup ] || cp -r shared_prefs files/prefs_backup");
  try {
    theme(true);
    savePrefs("language_prefs", [text("language_tag", tag)]);
    savePrefs("currency_prefs", [text("currency_code", currency)]);
    savePrefs("onboarding_prefs", [flag("welcome_seen", true)]);
    savePrefs("ad_free_prefs", [`<long name="until" value="${Number(shell("date +%s")) * 1000 + 86_000_000}" />`]);
    savePrefs("portfolio_prefs", ['<int name="holdings_format" value="1" />',
      text("holdings", JSON.stringify([{ coinId: "bitcoin", symbol: "BTC", name: "Bitcoin", amount: 0.05, currency }]))]);
    shell("cmd uimode night yes; settings put global sysui_demo_allowed 1");
    await usePalette();
    demo("enter");
    demo("clock -e hhmm 0930");
    demo("battery -e level 100 -e plugged false");
    demo("network -e wifi show -e level 4 -e fully true -e mobile hide");

    await open();
    await until((nodes) => nodeOf(nodes, "@coin_chart_title") && !nodeOf(nodes, "@coin_chart_loading"), "The chart");
    shot("home");
    for (let i = 0; i < 8 && !nodeOf(screen(), "@network_see_all"); i++) shell("input swipe 540 1600 540 1000 500");
    shell("input swipe 540 1500 540 1000 500"); // Out from under the floating bar.
    await wait(800);
    await tap("@network_see_all");
    await wait(3000);
    shot("network");
    shell("input keyevent BACK");
    await wait(1000);
    await tap("@nav_portfolio");
    shot("portfolio");
    await tap("@nav_settings");
    shot("settings");
    await tap("@start_here_title");
    shot("start");

    shell("input keyevent HOME");
    await wait(2500);
    shot("widget");
    const widget = boundsOf(/content-desc="Favorite coins"/);
    shell("cmd statusbar expand-notifications");
    await wait(2500);
    shot("notification");
    const notification = boundsOf(/id\/expandableNotificationRow"/);
    writeFileSync(join(folder, "bounds.json"), JSON.stringify({ widget, notification }));
    shell("cmd statusbar collapse");

    shell(`am force-stop ${APP}`);
    theme(false);
    await open();
    await until((nodes) => nodes.some((n) => n.text.includes("Solana")), "The list of coins");
    shot("coins");
  } finally {
    demo("exit");
    shell(`cmd uimode night no; am force-stop ${APP}`);
    inApp("[ -d files/prefs_backup ] && rm -r shared_prefs && mv files/prefs_backup shared_prefs");
  }
  console.log(`${language}: ${folder}`);
}

const url = (...path) => pathToFileURL(resolve(...path)).href;
const STYLE = () => `<style>
@font-face { font-family: Roboto; src: url("${url(RAW, "Roboto-Regular.ttf")}"); font-weight: 100 900; }
body { margin: 0; overflow: hidden; position: relative; font-family: Roboto; color: #fff3ee; background: radial-gradient(circle at 15% 0, #5c2115 0, #1b1210 62%); }
h1 { position: absolute; top: 112px; width: 100%; margin: 0; text-align: center; font-size: 78px; line-height: 88px; font-weight: 700; }
.phone { position: absolute; left: 140px; top: 420px; width: 776px; height: 1700px; border: 12px solid #0b0706; border-radius: 76px; overflow: hidden; box-shadow: 0 0 90px #0009; }
.phone img { width: 776px; display: block; }
.card { position: absolute; left: 60px; width: 960px; overflow: hidden; border-radius: 72px; box-shadow: 0 30px 90px #000b; }
.card img { position: absolute; }
.time { position: absolute; display: flex; align-items: center; }
</style>`;

/** The part of a screen inside [left, top, right, bottom], [top] pixels from the top of the picture and as wide as the card. */
function card(file, [left, t, right, bottom], top, inside = () => "") {
  const scale = 960 / (right - left);
  return `<div class="card" style="top:${top}px;height:${(bottom - t) * scale}px"><img src="${file}" style="width:${1080 * scale}px;left:${-left * scale}px;top:${-t * scale}px">${inside(scale)}</div>`;
}

function render(html, file, width, height) {
  const page = resolve(RAW, "page.html");
  writeFileSync(page, `<!DOCTYPE html><meta charset="utf-8">${STYLE()}<body style="width:${width}px;height:${height}px">${html}`);
  spawnSync(BROWSER, ["--headless", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1", `--screenshot=${resolve(file)}`, `--window-size=${width},${height}`, url(page)], { stdio: "ignore" });
}

function compose(language) {
  const { titles, feature, now } = LANGUAGES[language];
  const raw = (name) => url(RAW, language, `${name}.png`);
  const { widget, notification } = JSON.parse(readFileSync(join(RAW, language, "bounds.json"), "utf8"));
  SCREENS.forEach((name, index) => {
    // The shade is in the language of the emulator, English: its "now" is written again in that of the picture.
    // What hides the old one is an empty part of the same line.
    const time = (scale) => `<div class="time" style="background:url(${raw("notification")}) ${-620 * scale}px ${-(notification[1] + 46) * scale}px / ${1080 * scale}px;left:${(490 - notification[0]) * scale}px;top:${46 * scale}px;width:${90 * scale}px;height:${44 * scale}px;font-size:${34 * scale}px">${now}</div>`;
    const body = name ? `<div class="phone"><img src="${raw(name)}"></div>`
      : card(raw("notification"), notification, 480, time) + card(raw("widget"), widget, 1180);
    render(`<h1>${titles[index]}</h1>${body}`, join(OUT, language, `phone-${index + 1}.png`), 1080, 1920);
  });
  // The drawing of the icon without its square.
  const logo = readFileSync(join(OUT, "icon.svg"), "utf8").replace(/<rect[^>]*\/>/, "").replace("<svg ", '<svg width="420" height="420" ');
  render(`<div style="position:absolute;left:-16px;top:40px;width:420px;height:420px">${logo}</div>
    <div style="position:absolute;left:350px;top:132px;font-size:80px;font-weight:700">Crypto Tracker</div>
    <div style="position:absolute;left:350px;top:238px;font-size:40px;line-height:50px;color:#ffc9ad">${feature}</div>`, join(OUT, language, "feature.png"), 1024, 500);
  console.log(`${language}: ${SCREENS.length} screenshots and the feature graphic`);
}

const [, , command, ...languages] = process.argv;
if (languages.some((l) => !LANGUAGES[l]) || !["capture", "compose"].includes(command)) {
  console.log(`capture or compose, with ${Object.keys(LANGUAGES).join(", ")}`);
  process.exitCode = 1;
} else if (command === "capture") {
  for (const language of languages) await capture(language);
} else {
  if (!existsSync(join(RAW, "Roboto-Regular.ttf"))) writeFileSync(join(RAW, "Roboto-Regular.ttf"), adb("exec-out", "cat /system/fonts/Roboto-Regular.ttf"));
  (languages.length ? languages : Object.keys(LANGUAGES)).forEach(compose);
}
