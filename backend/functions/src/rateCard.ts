import {onRequest} from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";
import {generateJson} from "./core/gemini";

/**
 * POST /rateCard reads a rate message a mill or broker sent (pasted WhatsApp text, or a photo of
 * the card) and returns its rates per kg, matched to the yard's own grades where it can.
 *
 * Request: {text?, imageBase64?, imageMime?, today, categories: [{id, names}]}
 * Response: {source, day, items: [{label, categoryId|null, ratePerKg, unit, rate, note}]}
 */

interface CategoryHint {
  id: string;
  names: string[];
}

interface RateCardRequest {
  text?: string;
  imageBase64?: string;
  imageMime?: string;
  today: string;
  categories: CategoryHint[];
}

/** About 6 MB of photo once decoded. The app sends a downscaled JPEG, far smaller. */
const MAX_IMAGE_CHARS = 8_000_000;
const MAX_ITEMS = 40;
const IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"];

export const RATE_CARD_INSTRUCTIONS = `You read scrap and steel rate cards sent to an iron scrap yard in Latur, Maharashtra. They come from steel mills, re-rolling mills, furnaces and brokers, usually as WhatsApp text or a photo of a printed or handwritten card. They may be in English, Hindi, Urdu or a mix.

Find every rate on the card and return it:
- "label": the grade exactly as the card names it (e.g. "HMS 1&2", "Melting", "Turning", "CRC bundle", "Sponge", "Pig iron").
- "categoryId": the yard grade this is, from the list given, or "" when none clearly matches. Match on meaning, not spelling: melting/HMS scrap is usually the yard's heavy grade (jada), light sheet scrap is patra, turnings/borings are their own grades. When unsure, leave it "".
- "rate": the number exactly as written.
- "unit": what the rate is per: "KG", "QUINTAL" (100 kg) or "TON" (1000 kg, also written MT or PMT). Steel mill rates are almost always per ton, e.g. 33500 or 33,500 or "33.5k". Yard rates like 31 or 34.5 are per kg.
- "note": anything that changes the rate (GST extra, ex-works, delivered, payment terms), else "".

"source" is the mill or broker who sent it, or "" if the card doesn't say. "day" is the card's date as YYYY-MM-DD if it shows one (the year is the current one unless written), else "".

Never invent a rate. If the text or photo has no rates at all, return no items.`;

export function rateCardSchema(): object {
  return {
    type: "OBJECT",
    properties: {
      source: {type: "STRING"},
      day: {type: "STRING"},
      items: {
        type: "ARRAY",
        items: {
          type: "OBJECT",
          properties: {
            label: {type: "STRING"},
            categoryId: {type: "STRING"},
            rate: {type: "NUMBER"},
            unit: {type: "STRING", enum: ["KG", "QUINTAL", "TON"]},
            note: {type: "STRING"},
          },
          required: ["label", "categoryId", "rate", "unit", "note"],
          propertyOrdering: ["label", "categoryId", "rate", "unit", "note"],
        },
      },
    },
    required: ["source", "day", "items"],
    propertyOrdering: ["source", "day", "items"],
  };
}

function validRequest(b: any): b is RateCardRequest {
  if (!b || typeof b !== "object") return false;
  const hasText = typeof b.text === "string" && b.text.trim().length > 0 && b.text.length <= 6000;
  const hasImage = typeof b.imageBase64 === "string" && b.imageBase64.length > 0 &&
    b.imageBase64.length <= MAX_IMAGE_CHARS && IMAGE_TYPES.includes(b.imageMime);
  return (hasText || hasImage) &&
    typeof b.today === "string" && /^\d{4}-\d{2}-\d{2}$/.test(b.today) &&
    Array.isArray(b.categories) && b.categories.length <= 200;
}

const PER_KG: Record<string, number> = {KG: 1, QUINTAL: 100, TON: 1000};

/** Rates per kg, rounded to the paisa; unknown grades become null; nonsense is dropped. */
export function sanitizeRateCard(raw: any, categories: CategoryHint[], today: string) {
  const ids = new Set(categories.map((c) => c.id));
  const items = (Array.isArray(raw?.items) ? raw.items : [])
      .map((it: any) => {
        const rate = Number(it?.rate);
        const unit = PER_KG[it?.unit] ? it.unit : "KG";
        const ratePerKg = Math.round((rate / PER_KG[unit]) * 100) / 100;
        return {
          label: String(it?.label ?? "").trim().slice(0, 80),
          categoryId: ids.has(it?.categoryId) ? it.categoryId : null,
          rate,
          unit,
          ratePerKg,
          note: String(it?.note ?? "").trim().slice(0, 160),
        };
      })
      // A kg of iron scrap is worth a few rupees to a few hundred (copper); outside that it's a misread.
      .filter((it: any) => it.label && Number.isFinite(it.ratePerKg) && it.ratePerKg > 1 && it.ratePerKg < 2000)
      .slice(0, MAX_ITEMS);
  const day = typeof raw?.day === "string" && /^\d{4}-\d{2}-\d{2}$/.test(raw.day) && raw.day <= today ? raw.day : today;
  return {source: String(raw?.source ?? "").trim().slice(0, 80), day, items};
}

export const rateCard = onRequest(
    {
      region: "asia-south1",
      secrets: ["GEMINI_API_KEY", "APP_KEY"],
      timeoutSeconds: 60,
      memory: "512MiB",
      maxInstances: 5,
    },
    async (req, res) => {
      if (req.method !== "POST") {
        res.status(405).json({error: "POST only"});
        return;
      }
      if (!process.env.APP_KEY || req.get("x-app-key") !== process.env.APP_KEY) {
        res.status(401).json({error: "bad app key"});
        return;
      }
      if (!validRequest(req.body)) {
        res.status(400).json({error: "bad request"});
        return;
      }
      const geminiKey = process.env.GEMINI_API_KEY;
      if (!geminiKey) {
        res.status(500).json({error: "server keys not set"});
        return;
      }
      const input = req.body;
      const grades = input.categories.map((c) => `${c.id}: ${c.names.slice(0, 6).join(" / ")}`).join("\n");
      const text = `Today: ${input.today}\n\nThe yard's grades (id: names):\n${grades}\n\n` +
        (input.text?.trim() ? `The rate message:\n${input.text.trim()}` : "The rate card is in the photo.");
      try {
        const raw = await generateJson(
            geminiKey, RATE_CARD_INSTRUCTIONS, text, rateCardSchema(), "rateCard", "low",
            input.imageBase64 ? {mimeType: input.imageMime!, base64: input.imageBase64} : undefined,
        );
        res.json(sanitizeRateCard(raw, input.categories, input.today));
      } catch (e: any) {
        logger.error("rateCard failed", {status: e?.response?.status, message: e?.message});
        res.status(502).json({error: "could not read the card"});
      }
    },
);
