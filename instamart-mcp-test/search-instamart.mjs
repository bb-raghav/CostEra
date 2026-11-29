
import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StdioClientTransport } from "@modelcontextprotocol/sdk/client/stdio.js";
import { normalizeInstamartProducts } from "./instamart-adapter.mjs";
import { matchProducts } from "./product-matcher.mjs";
import { createInterface } from "node:readline/promises";

const query = process.argv.slice(2).join(" ").trim();

if (!query) {
  console.error('Usage: node search-instamart.mjs "milk"');
  process.exit(1);
}

const terminal = createInterface({
  input: process.stdin,
  output: process.stdout
});

let client;

try {
  const addressId = (
    await terminal.question(
      "Paste your selected Swiggy address ID: "
    )
  ).trim();

  if (!addressId) {
    throw new Error("A saved delivery address ID is required.");
  }

  const transport = new StdioClientTransport({
    command: process.platform === "win32" ? "cmd.exe" : "npx",
    args: process.platform === "win32"
      ? ["/c", "npx", "-y", "mcp-remote", "https://mcp.swiggy.com/im"]
      : ["-y", "mcp-remote", "https://mcp.swiggy.com/im"]
  });

  client = new Client({
    name: "costera-product-search",
    version: "1.0.0"
  });

  console.log(`Searching Instamart for: ${query}`);

  await client.connect(transport);

  const result = await client.callTool({
    name: "search_products",
    arguments: {
      addressId,
      query,
      offset: 0
    }
  });

  if (result.isError) {
    throw new Error(
      result.content
        ?.filter(item => item.type === "text")
        .map(item => item.text)
        .join("\n") || "Instamart search failed"
    );
  }

  const textResult = result.content?.find(
    item => item.type === "text"
  )?.text;

  const response = result.structuredContent ??
    (textResult ? JSON.parse(textResult) : null);

  if (!response) {
    throw new Error("No readable product data returned.");
  }

  // Normalize all product variants from Instamart.
  const offers = normalizeInstamartProducts(response);

  // Match the listings against the user's search query.
  const matchedOffers = matchProducts(offers, query);

  console.log(`Total variants retrieved: ${offers.length}`);
  console.log(`Matching variants: ${matchedOffers.length}`);

  console.table(
    matchedOffers.slice(0, 20).map(offer => ({
      name: offer.name,
      pack: offer.quantityDescription,
      price: offer.price,
      available: offer.inStock,
      matchScore: offer.matchScore.toFixed(2)
    }))
  );

  if (matchedOffers.length === 0) {
    console.log(
      "No sufficiently close keyword matches found."
    );
  }

} catch (error) {
  console.error("Search error:", error.message);
} finally {
  await client?.close();
  terminal.close();
}
