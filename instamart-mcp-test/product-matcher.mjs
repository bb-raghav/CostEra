
const normalize = (value) =>
  String(value ?? "")
    .toLowerCase()
    .replace(/[^a-z0-9. ]/g, " ")
    .replace(/\s+/g, " ")
    .trim();

function parseRequestedQuantity(query) {
  const match = normalize(query).match(
    /(\d+(?:\.\d+)?)\s*(kg|g|ml|l|ltr|litre|litres)\b/
  );

  if (!match) return null;

  let quantity = Number(match[1]);
  const unit = match[2];

  if (unit === "kg" || unit === "l" ||
      unit === "ltr" || unit === "litre" ||
      unit === "litres") {
    quantity *= 1000;
  }

  return {
    quantity,
    unit: ["kg", "g"].includes(unit) ? "g" : "ml"
  };
}

export function matchProducts(offers, query) {
  const search = normalize(query);
  if (!search) return [];

  const requestedPack = parseRequestedQuantity(search);

  // Remove quantity words before matching product names.
  const productWords = search
    .replace(
      /\d+(?:\.\d+)?\s*(kg|g|ml|l|ltr|litre|litres)\b/g,
      ""
    )
    .split(" ")
    .filter(Boolean);

  return offers
    .map((offer) => {
      const name = normalize(offer.name);
      const brand = normalize(offer.brand);
      const words = new Set(`${brand} ${name}`.split(" "));

      const matches = productWords.filter(word =>
        words.has(word)
      );

      const matchScore = productWords.length
        ? matches.length / productWords.length
        : 0;

      const packMatches = !requestedPack || (
        offer.quantity === requestedPack.quantity &&
        offer.unit === requestedPack.unit
      );

      return {
        ...offer,
        matchScore,
        packMatches
      };
    })
    .filter(offer =>
      offer.matchScore >= 0.75 &&
      offer.packMatches &&
      offer.inStock === true
    )
    .sort((a, b) =>
      b.matchScore - a.matchScore || a.price - b.price
    );
}
