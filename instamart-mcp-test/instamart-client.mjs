
import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StreamableHTTPClientTransport } from "@modelcontextprotocol/sdk/client/streamableHttp.js";

const client = new Client({
  name: "costera-instamart-test",
  version: "1.0.0"
});

const transport = new StreamableHTTPClientTransport(
  new URL("https://mcp.swiggy.com/im")
);

try {
  await client.connect(transport);

  const result = await client.listTools();

  console.log("Available Instamart tools:");
  console.log(result.tools.map(tool => tool.name));

} catch (error) {
  console.error("Connection result:", error.message);
  console.log(
    "If authentication is required, we'll set up Swiggy OAuth next."
  );
} finally {
  await client.close();
}
