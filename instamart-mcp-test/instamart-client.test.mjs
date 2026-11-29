import test from "node:test";
import assert from "node:assert/strict";
import { searchInstamart } from "./instamart-client.mjs";

test("requires a search query before creating an MCP connection", async () => {
  await assert.rejects(searchInstamart({ query: "  " }), /query is required/);
});

test("requires explicit selected delivery location", async () => {
  await assert.rejects(searchInstamart({ query: "milk" }), /addressId or explicit delivery coordinates/);
});

test("rejects invalid coordinates", async () => {
  await assert.rejects(searchInstamart({ query: "milk", latitude: 95, longitude: 10 }), /outside valid/);
});

test("requires an OAuth provider before connecting", async () => {
  await assert.rejects(searchInstamart({ query: "milk", addressId: "selected-address" }), /OAuth 2.1 PKCE/);
});
