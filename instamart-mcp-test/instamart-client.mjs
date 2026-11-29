import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StreamableHTTPClientTransport } from "@modelcontextprotocol/sdk/client/streamableHttp.js";
import { normalizeInstamartProducts } from "./instamart-adapter.mjs";

const ENDPOINT = "https://mcp.swiggy.com/im";

/**
 * Searches the authenticated Instamart MCP session and normalizes its live
 * search result. The caller owns OAuth token persistence and refresh through
 * an MCP SDK OAuthClientProvider. Location must be supplied by the user or
 * selected from their authenticated Swiggy addresses.
 */
export async function searchInstamart({ query, authProvider, addressId, latitude, longitude }) {
  const normalizedQuery = String(query ?? "").trim();
  if (!normalizedQuery) throw new TypeError("A product search query is required.");

  const hasAddress = typeof addressId === "string" && addressId.trim().length > 0;
  const hasCoordinates = Number.isFinite(latitude) && Number.isFinite(longitude);
  if (!hasAddress && !hasCoordinates) {
    throw new TypeError("Provide a selected addressId or explicit delivery coordinates.");
  }
  if (hasCoordinates && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) {
    throw new RangeError("Delivery coordinates are outside valid latitude/longitude ranges.");
  }
  if (!authProvider) {
    throw new TypeError("An OAuth 2.1 PKCE MCP auth provider is required.");
  }

  const transport = new StreamableHTTPClientTransport(new URL(ENDPOINT), { authProvider });
  const client = new Client({ name: "costera-instamart", version: "1.0.0" });

  try {
    await client.connect(transport);
    const { tools } = await client.listTools();
    if (!tools.some((tool) => tool.name === "search_products")) {
      throw new Error("The authenticated Instamart session does not expose product search.");
    }

    const args = { query: normalizedQuery };
    if (hasAddress) args.addressId = addressId.trim();
    else {
      args.latitude = latitude;
      args.longitude = longitude;
    }

    const result = await client.callTool({ name: "search_products", arguments: args });
    if (result.isError) throw new Error("Instamart product search returned an MCP error.");
    return normalizeInstamartProducts(result);
  } finally {
    await client.close();
  }
}
