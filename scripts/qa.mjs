// Repeated checks in one command, with short output. It only ever talks to the emulator, never to a real phone.
//   node scripts/qa.mjs build [task...] [-PNAME=VALUE...]   Gradle tasks (default: tests, lint, release APK and bundle), then a summary
//   node scripts/qa.mjs start [ARGS] | stop   the emulator; start passes on ARGS and waits until it is ready
//   node scripts/qa.mjs install [APK]     the release APK, or another one, over the installed one, then opens the app
//                                         (a release APK is signed again with the debug key, so it goes over a debug one)
//   node scripts/qa.mjs open              the app from a cold start
//   node scripts/qa.mjs dump              every text on screen with its bounds
//   node scripts/qa.mjs tap TEXT...       taps each text in turn; @name is a string of the app, in whatever language it is
//   node scripts/qa.mjs hold TEXT|X,Y DX NAME   long press, slide by DX pixels, screenshot, release
//   node scripts/qa.mjs swipe up | down   scrolls the list
//   node scripts/qa.mjs shot NAME         a screenshot in app/build/qa
//   node scripts/qa.mjs sheet NAME A B...   the screenshots A, B... side by side in one picture
//   node scripts/qa.mjs tabs NAME         a screenshot of each tab, in any language
//   node scripts/qa.mjs tour NAME LANGUAGE THEME   Home, an open coin and every tab in one picture (tour a Español oled)
//   node scripts/qa.mjs cost LABEL        processor use and frames drawn with the app left alone for 15 s
//   node scripts/qa.mjs narrow | normal   320 dp with 130% text, or back
//   node scripts/qa.mjs measure LABEL      start-up, scrolling and memory, to compare two versions
//   node scripts/qa.mjs ui                the screen tests of app/src/androidTest; the data of the app stays, unlike with Gradle's own task
//   node scripts/qa.mjs crashes           crashes since the last install
import { execFileSync, spawn, spawnSync } from "node:child_process";
import { existsSync, mkdirSync, openSync, readdirSync, readFileSync, statSync, writeFileSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";
import { pathToFileURL } from "node:url";

const SDK = process.env.ANDROID_HOME ?? join(process.env.LOCALAPPDATA ?? "", "Android/Sdk");
const DEVICE = "emulator-5554";
const AVD = "Pixel_4";
export const BROWSER = "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe";
export const APP = "com.cryptotrackerapp";
const OUT = "app/build/qa";
const APK = "app/build/outputs/apk/release/app-release.apk";
const BUNDLE = "app/build/outputs/bundle/release/app-release.aab";
const TESTS = "app/build/test-results/testDebugUnitTest";
const LINT = "app/build/reports/lint-results-debug.xml";
const DEFAULT_TASKS = ["testDebugUnitTest", "lintDebug", "assembleRelease", "bundleRelease"];

export const adb = (...args) => execFileSync(join(SDK, "platform-tools/adb"), ["-s", DEVICE, ...args], { maxBuffer: 1e8 });
export const shell = (command) => adb("shell", command).toString().trim();
export const wait = (ms) => new Promise((done) => setTimeout(done, ms));

const decode = (text) =>
  text.replace(/&#(\d+);/g, (_, code) => String.fromCodePoint(code))
    .replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, "&");

/** Every text or description in a uiautomator dump, with its [left, top, right, bottom]. */
export function textsOf(xml) {
  return [...xml.matchAll(/<node [^>]*>/g)].map(([node]) => {
    const value = (name) => decode(node.match(new RegExp(` ${name}="([^"]*)"`))?.[1] ?? "");
    return { text: value("text") || value("content-desc"), bounds: (value("bounds").match(/\d+/g) ?? []).map(Number) };
  }).filter((node) => node.text);
}

/** An exact match wins over one that only contains [text]. */
export const findText = (nodes, text) => nodes.find((n) => n.text === text) ?? nodes.find((n) => n.text.includes(text));

/** The texts of the string [name] in every language, from the contents of the strings.xml files. */
export const translationsOf = (files, name) =>
  files.map((xml) => xml.match(new RegExp(`<string name="${name}"[^>]*>([^<]*)<`))?.[1]).filter(Boolean)
    .map((text) => decode(text).replace(/\\(['"])/g, "$1"));

/** Where to tap for [target]: a text, or @name of a string of the app. */
export function nodeOf(nodes, target) {
  if (!target.startsWith("@")) return findText(nodes, target);
  const files = ["values", "values-pt-rBR", "values-es"].map((d) => readFileSync(`app/src/main/res/${d}/strings.xml`, "utf8"));
  const texts = translationsOf(files, target.slice(1));
  return nodes.find((n) => texts.includes(n.text));
}

/** Android refuses an update signed with another key, and uninstalling would lose the data of the emulator. */
function debugSigned(apk) {
  const tools = join(SDK, "build-tools");
  const signer = join(tools, readdirSync(tools).sort().pop(), "lib/apksigner.jar");
  const out = join(OUT, "debug-signed.apk");
  execFileSync("java", ["-jar", signer, "sign", "--ks", join(homedir(), ".android/debug.keystore"), "--ks-pass", "pass:android", "--out", out, apk]);
  return out;
}

export const centerOf = ([left, top, right, bottom]) => [(left + right) >> 1, (top + bottom) >> 1];

/** Totals and the first line of each failure, from the XML reports of JUnit. */
export function testSummary(reports) {
  const all = reports.join("\n");
  const failures = [...all.matchAll(/<testcase name="([^"]*)" classname="([^"]*)"[^>]*>\s*<failure message="([^"]*)"/g)]
    .map(([, name, type, message]) => `${type.split(".").pop()}.${name}: ${decode(message).split("\n")[0]}`);
  return { total: (all.match(/<testcase /g) ?? []).length, failures };
}

export const screen = () => textsOf(adb("exec-out", "uiautomator dump /sdcard/u.xml >/dev/null 2>&1; cat /sdcard/u.xml").toString());

function shot(name) {
  mkdirSync(OUT, { recursive: true });
  const file = join(OUT, `${name}.png`);
  writeFileSync(file, adb("exec-out", "screencap", "-p"));
  console.log(file);
}

async function open() {
  shell(`am force-stop ${APP}; monkey -p ${APP} -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1`);
  await wait(7000);
}

const commands = {
  build(tasks) {
    mkdirSync(OUT, { recursive: true });
    const log = join(OUT, "gradle.log");
    const output = openSync(log, "w");
    const properties = tasks.filter((t) => t.startsWith("-P"));
    const named = tasks.filter((t) => !t.startsWith("-P"));
    const wanted = named.length ? named : DEFAULT_TASKS;
    const started = Date.now();
    const gradle = process.platform === "win32" ? ".\\gradlew.bat" : "./gradlew";
    const { status } = spawnSync([gradle, ...wanted.map((t) => `:app:${t}`), ...properties, "--parallel --continue --console=plain -q"].join(" "),
      { stdio: ["ignore", output, output], shell: true });
    console.log(`Gradle: exit ${status}, ${Math.round((Date.now() - started) / 1000)} s, log in ${log}`);
    if (status !== 0) console.log(readFileSync(log, "utf8").split("\n").filter((l) => /^e: |FAILED|went wrong|error:/.test(l)).slice(0, 15).join("\n"));
    // Gradle keeps reports that are still right, but after a failure an old one would pass for the result of this build.
    const isOfThisBuild = (file) => existsSync(file) && (status === 0 || statSync(file).mtimeMs >= started);
    if (wanted.includes("testDebugUnitTest") && existsSync(TESTS)) {
      const reports = readdirSync(TESTS).filter((f) => f.endsWith(".xml") && isOfThisBuild(join(TESTS, f))).map((f) => readFileSync(join(TESTS, f), "utf8"));
      const { total, failures } = testSummary(reports);
      console.log(`Tests: ${total}, ${failures.length} failed${failures.map((f) => `\n  ${f}`).join("")}`);
    }
    if (wanted.includes("lintDebug") && isOfThisBuild(LINT)) console.log(`Lint errors: ${(readFileSync(LINT, "utf8").match(/severity="(Error|Fatal)"/g) ?? []).length}`);
    for (const [task, file] of [["assembleRelease", APK], ["bundleRelease", BUNDLE]]) if (wanted.includes(task) && isOfThisBuild(file)) console.log(`${file}: ${(statSync(file).size / 1024 / 1024).toFixed(1)} MB`);
    process.exitCode = status ?? 1;
  },
  async start(extra) {
    spawn(join(SDK, "emulator/emulator"), ["-avd", AVD, "-no-snapshot", "-no-boot-anim", "-no-audio", ...extra], { detached: true, stdio: "ignore" }).unref();
    for (let i = 0; i < 40; i++) {
      await wait(3000);
      try {
        if (shell("getprop sys.boot_completed") === "1") return console.log("ready");
      } catch { /* Not connected yet. */ }
    }
    throw new Error("The emulator did not start in 2 minutes");
  },
  stop: () => console.log(adb("emu", "kill").toString().trim()),
  async install([apk = APK]) {
    shell("logcat -c");
    console.log(adb("install", "-r", apk.includes("release") ? debugSigned(apk) : apk).toString().trim().split("\n").pop());
    await open();
  },
  open,
  dump: () => screen().forEach(({ text, bounds }) => console.log(bounds.join(","), text.slice(0, 110))),
  async tap(texts) {
    for (const text of texts) {
      const node = nodeOf(screen(), text);
      if (!node) throw new Error(`Not on screen: ${text}`);
      shell(`input tap ${centerOf(node.bounds).join(" ")}`);
      await wait(1500);
    }
  },
  /** Holds a finger on [text] or at x,y, moves it sideways and takes a screenshot before letting go. */
  async hold([target, dx = "0", name = "hold"]) {
    const [x, y] = /^\d+,\d+$/.test(target) ? target.split(",").map(Number) : centerOf(findText(screen(), target).bounds);
    shell(`input motionevent DOWN ${x} ${y}`);
    await wait(900);
    if (Number(dx)) shell(`input motionevent MOVE ${x + Number(dx)} ${y}`);
    await wait(400);
    shot(name);
    shell(`input motionevent UP ${x + Number(dx)} ${y}`);
  },
  swipe([direction = "up"]) {
    shell(`input swipe 540 ${direction === "up" ? "1700 540 700" : "700 540 1700"} 300`);
  },
  shot: ([name]) => shot(name),
  async tabs([name]) {
    for (const [index, tab] of ["home", "portfolio", "news", "settings"].entries()) {
      const node = nodeOf(screen(), `@nav_${tab}`); // The open tab is not in the list: it is already on screen.
      if (node) shell(`input tap ${centerOf(node.bounds).join(" ")}`);
      await wait(2500);
      shot(`${name}-${index + 1}`);
    }
  },
  /** Several screenshots side by side in one picture, drawn by the browser that comes with Windows. */
  sheet([name, ...shots]) {
    const page = join(process.cwd(), OUT, `${name}.html`);
    const images = shots.map((shot) => `<img src="${shot}.png" width="360">`).join("");
    writeFileSync(page, `<body style="margin:0;display:flex;gap:8px;background:#888">${images}`);
    const file = join(process.cwd(), OUT, `${name}.png`);
    spawnSync(BROWSER, ["--headless", "--disable-gpu", "--hide-scrollbars", `--screenshot=${file}`, `--window-size=${shots.length * 368 - 8},760`, pathToFileURL(page).href], { stdio: "ignore" });
    console.log(join(OUT, `${name}.png`));
  },
  /** Leaves the app in [language] and [theme]. */
  async tour([name, language, theme]) {
    await open();
    await commands.tap(["@nav_settings"]);
    const reach = async (target) => { // Large text pushes the options below the screen.
      for (let i = 0; i < 8 && !nodeOf(screen(), target); i++) {
        shell("input swipe 540 1700 540 1200 600");
        await wait(800);
      }
      await commands.tap([target]);
    };
    await reach(`@theme_${theme}`);
    await reach("@language_title");
    await commands.tap([language]);
    await wait(2500);
    shot(`${name}-settings`);
    for (let i = 0; i < 6; i++) commands.swipe([]);
    await wait(1200);
    shot(`${name}-about`);
    for (const tab of ["news", "portfolio", "home"]) {
      await commands.tap([`@nav_${tab}`]);
      await wait(2500);
      shot(`${name}-${tab}`);
    }
    await commands.tap(["Ethereum"]);
    await wait(2500);
    shot(`${name}-coin`);
    commands.sheet([name, ...["home", "coin", "portfolio", "news", "settings", "about"].map((s) => `${name}-${s}`)]);
  },
  async cost([label = "app"]) {
    const pid = shell(`pidof ${APP}`);
    const ticks = () => shell(`cat /proc/${pid}/stat`).split(") ")[1].split(" ").slice(11, 13).reduce((sum, t) => sum + Number(t), 0);
    shell(`dumpsys gfxinfo ${APP} reset >/dev/null`);
    const [before, started] = [ticks(), Date.now()];
    await wait(15_000);
    const share = (ticks() - before) * 1000 / (Date.now() - started); // 100 ticks a second.
    console.log(`${label}: ${share.toFixed(0)}% of one core, ${shell(`dumpsys gfxinfo ${APP}`).match(/Total frames rendered: \d+/)?.[0]}`);
  },
  narrow: () => shell("wm density 540; settings put system font_scale 1.3"),
  normal: () => shell("wm density reset; settings put system font_scale 1.0"),
  /** Start-up, scrolling and memory of the installed version, with the app already past its first screens. */
  async measure([label = "app"]) {
    const starts = [];
    for (let i = 0; i < 5; i++) {
      shell(`am force-stop ${APP}`);
      await wait(1000);
      starts.push(Number(shell(`am start -W -n ${APP}/com.example.crypto_tracker.MainActivity`).match(/TotalTime: (\d+)/)?.[1]));
    }
    await wait(5000);
    shell(`dumpsys gfxinfo ${APP} reset >/dev/null`);
    for (let i = 0; i < 6; i++) {
      shell(`input swipe 540 1700 540 ${i % 2 ? 2100 : 500} 250`);
      shell("input swipe 540 1700 540 500 250");
      await wait(400);
    }
    const frames = shell(`dumpsys gfxinfo ${APP}`);
    const memory = shell(`dumpsys meminfo ${APP}`).match(/TOTAL PSS:\s+(\d+)/)?.[1];
    const median = starts.sort((a, b) => a - b)[2];
    console.log(`${label}: start ${median} ms (${starts.join(", ")}), ${frames.match(/Janky frames: .*/)?.[0]}, ${frames.match(/90th percentile: \w+/)?.[0]}, ${Math.round(memory / 1024)} MB`);
  },
  /** Gradle's task would run on every connected phone and remove the app at the end. */
  ui() {
    // Android refuses a version code lower than the installed one.
    const installed = shell(`dumpsys package ${APP}`).match(/versionCode=(\d+)/)?.[1];
    commands.build(["assembleDebug", "assembleDebugAndroidTest", ...(installed ? [`-PVERSION_CODE=${installed}`] : [])]);
    if (process.exitCode) return;
    adb("install", "-r", "-t", "app/build/outputs/apk/debug/app-debug.apk");
    adb("install", "-r", "-t", "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk");
    // Checked by Android ahead of time, or a slow emulator takes so long to start them that it gives up.
    for (const name of [APP, `${APP}.test`]) shell(`cmd package compile -m verify -f ${name}`);
    const report = shell(`am instrument -w ${APP}.test/androidx.test.runner.AndroidJUnitRunner`);
    shell(`pm uninstall ${APP}.test`);
    console.log(report);
    if (!/^OK \(/m.test(report)) process.exitCode = 1;
  },
  crashes: () => console.log(shell("logcat -d -b crash") || "none"),
};

if (import.meta.url === pathToFileURL(process.argv[1] ?? "").href) {
  const [, , name, ...args] = process.argv;
  if (!Object.hasOwn(commands, name ?? "")) {
    console.log(`Commands: ${Object.keys(commands).join(", ")}`);
    process.exitCode = 1;
  } else {
    await commands[name](args);
  }
}
