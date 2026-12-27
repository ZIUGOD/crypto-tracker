import assert from "node:assert/strict";
import test from "node:test";
import { centerOf, findText, testSummary, textsOf } from "./qa.mjs";

test("texts come with their bounds, also from descriptions, and empty nodes are skipped", () => {
  const xml = '<node text="A &amp; B&#8230;" content-desc="" bounds="[0,10][20,30]" /><node text="" content-desc="Star" bounds="[1,1][3,3]" /><node text="" content-desc="" bounds="[0,0][9,9]" />';
  assert.deepEqual(textsOf(xml), [{ text: "A & B…", bounds: [0, 10, 20, 30] }, { text: "Star", bounds: [1, 1, 3, 3] }]);
  assert.deepEqual(centerOf([0, 10, 20, 30]), [10, 20]);
});

test("an exact text wins over a longer one before it", () => {
  const nodes = [{ text: "Bitcoin Cash" }, { text: "Bitcoin" }];
  assert.equal(findText(nodes, "Bitcoin").text, "Bitcoin");
  assert.equal(findText(nodes, "Cash").text, "Bitcoin Cash");
});

test("failed tests are named with their message", () => {
  const report = '<testcase name="ok" classname="a.b.C" time="0"/>\n<testcase name="bad" classname="a.b.C" time="0">\n  <failure message="expected:&lt;1&gt;" type="x">trace</failure></testcase>';
  assert.deepEqual(testSummary([report]), { total: 2, failures: ["C.bad: expected:<1>"] });
});
