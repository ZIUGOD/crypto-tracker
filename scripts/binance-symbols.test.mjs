import assert from "node:assert/strict";
import { test } from "node:test";
import { matchSymbols } from "./binance-symbols.mjs";

const gecko = (id, symbol, price) => ({ id, symbol, current_price: price });

test("pairs by symbol and price", () => {
  const prices = new Map([["BTC", 100_500], ["ETH", 4000]]);
  assert.deepEqual(matchSymbols([gecko("ethereum", "eth", 4001), gecko("bitcoin", "btc", 100_000)], prices), [
    ["bitcoin", "BTC"],
    ["ethereum", "ETH"],
  ]);
});

test("another coin with the same symbol is never taken", () => {
  assert.deepEqual(matchSymbols([gecko("other", "abc", 5)], new Map([["ABC", 4]])), []);
  assert.deepEqual(matchSymbols([gecko("one", "abc", 4), gecko("two", "abc", 4)], new Map([["ABC", 4]])), []);
});

test("the price of a stablecoin proves nothing", () => {
  assert.deepEqual(matchSymbols([gecko("usd-coin", "usdc", 1)], new Map([["USDC", 1]])), []);
});
