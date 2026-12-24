import assert from "node:assert/strict";
import { test } from "node:test";
import { matchCoins } from "./coin-ids.mjs";

const paprika = (id, symbol, name, price) => ({ id, symbol, name, quotes: { USD: { price } } });
const gecko = (id, symbol, name, price) => ({ id, symbol, name, current_price: price });

test("pairs by symbol, name and price", () => {
  const pairs = matchCoins(
    [paprika("xrp-xrp", "XRP", "XRP", 2), paprika("hbar-hedera-hashgraph", "HBAR", "Hedera Hashgraph", 0.2)],
    [gecko("ripple", "xrp", "XRP", 2.01), gecko("hedera-hashgraph", "hbar", "Hedera", 0.2)],
  );
  assert.deepEqual(pairs, [["hbar-hedera-hashgraph", "hedera-hashgraph"], ["xrp-xrp", "ripple"]]);
});

test("another coin with the same symbol is never taken", () => {
  const canton = [gecko("canton-network", "cc", "Canton", 0.1)];
  assert.deepEqual(matchCoins([paprika("cc-cloudchat", "CC", "CloudChat", 5)], canton), []);
  const both = [paprika("cc-cloudchat", "CC", "CloudChat", 0.1), paprika("cc-canton", "CC", "Canton Network", 0.1)];
  assert.deepEqual(matchCoins(both, canton), [["cc-canton", "canton-network"]]);
});

test("the price alone does not pair stablecoins, nor two equal claims", () => {
  assert.deepEqual(matchCoins([paprika("usdx-one", "USDX", "One", 1)], [gecko("usdx", "usdx", "Other", 1)]), []);
  const claims = [paprika("a-1", "A", "Abc One", 3), paprika("a-2", "A", "Abc Two", 3)];
  assert.deepEqual(matchCoins(claims, [gecko("abc", "a", "Abc", 3)]), []);
});
