import {onRequest} from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";
import {transcribePcm} from "./audio/soniox";
import {generateJson} from "./core/gemini";

export {assistant} from "./assistant";
export {rateCard} from "./rateCard";
export {market, marketDaily} from "./market";

/**
 * Bhangar Khata AI server.
 *
 * POST /voiceEntry takes either the recorded audio (16 kHz mono PCM, base64) or text the phone
 * already recognised, plus the app's grade list, party names and today's rates. Audio goes to
 * Soniox for the words; Gemini then turns the words into slip lines. The answer is the transcript
 * and the parsed slip.
 *
 * Secrets (Secret Manager, never in the app):
 *   SONIOX_API_KEY, GEMINI_API_KEY, and APP_KEY (any long random string, also in local.properties ai.appKey).
 */

interface CategoryHint {
  id: string;
  names: string[];
}

interface VoiceEntryRequest {
  audioBase64?: string;
  transcript?: string;
  mode: "BUY" | "SELL";
  categories: CategoryHint[];
  parties: string[];
  rates: Record<string, number>;
}

/** About 90 seconds of 16 kHz 16-bit mono audio. */
const MAX_AUDIO_BYTES = 90 * 16000 * 2;

const INSTRUCTIONS = `You read spoken entries at an iron scrap yard (bhangar) in Latur, Maharashtra, and turn them into a slip.

The speaker talks in Hindi, Urdu, English or a mix, often with numbers in any of those languages. Urdu may come in Urdu script (جاڑا, کترن, تانبا) with Urdu digits (۱۲۵). Speech recognition makes mistakes: grade names and party names may be misspelt, split or joined, and numbers may come as words ("sava sau" = 125, "dedh" = 1.5, "dhai" = 2.5, "paune" or "paavne" before a number means a quarter less).

What to extract:
- partyName: the seller (BUY) or buyer (SELL), if one is named. Prefer the exact spelling from the known parties list when it is clearly the same person. Leave it out if nobody is named.
- lines: one per grade mentioned. categoryId must be one of the given category ids; match on any of its names, including close misspellings. grossKg is the weight in kg ("quintal" = 100 kg, "ton" = 1000 kg). deductionKg is any "kami", "minus", "kat", "less", "ghat" weight for that line, else 0. ratePerKg is the rupees per kg, only if spoken.
- Telling rate from weight: a number near today's rate for that grade is the rate; a larger number is usually the weight. If only one number is given for a grade, it is the weight.
- paidAmount: rupees handed over now ("diye", "de diye", "دیے", "paid", "jama", "advance"), only if said.
- paymentMode: CASH, UPI (also "phone pe", "gpay", "online"), BANK, CHEQUE, or CREDIT ("udhaar", "baaki", "nantar"), only if said.
- notes: anything else worth keeping (vehicle number, piece count, condition), only if said.

Never invent grades, weights or amounts that were not said. If nothing usable was said, return an empty lines list.`;

function schemaFor(categoryIds: string[]): object {
  return {
    type: "OBJECT",
    properties: {
      partyName: {type: "STRING"},
      lines: {
        type: "ARRAY",
        items: {
          type: "OBJECT",
          properties: {
            categoryId: {type: "STRING", enum: categoryIds},
            grossKg: {type: "NUMBER"},
            deductionKg: {type: "NUMBER"},
            ratePerKg: {type: "NUMBER"},
          },
          required: ["categoryId", "grossKg", "deductionKg"],
        },
      },
      paidAmount: {type: "NUMBER"},
      paymentMode: {type: "STRING", enum: ["CASH", "UPI", "BANK", "CHEQUE", "CREDIT"]},
      notes: {type: "STRING"},
    },
    required: ["lines"],
  };
}

function validRequest(body: unknown): body is VoiceEntryRequest {
  if (!body || typeof body !== "object") return false;
  const b = body as Record<string, unknown>;
  const hasAudio = typeof b.audioBase64 === "string" && b.audioBase64.length > 0;
  const hasText = typeof b.transcript === "string" && b.transcript.trim().length > 0 && b.transcript.length <= 2000;
  return (
    (hasAudio || hasText) &&
    (b.mode === "BUY" || b.mode === "SELL") &&
    Array.isArray(b.categories) &&
    b.categories.length > 0 &&
    b.categories.length <= 200 &&
    Array.isArray(b.parties)
  );
}

export const voiceEntry = onRequest(
    {
      region: "asia-south1",
      secrets: ["SONIOX_API_KEY", "GEMINI_API_KEY", "APP_KEY"],
      timeoutSeconds: 90,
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
      const input = req.body;
      const sonioxKey = process.env.SONIOX_API_KEY;
      const geminiKey = process.env.GEMINI_API_KEY;
      if (!sonioxKey || !geminiKey) {
        res.status(500).json({error: "server keys not set"});
        return;
      }

      // 1. Words: Soniox for recorded audio, or the text the phone already heard.
      let transcript = input.transcript?.trim() ?? "";
      if (input.audioBase64) {
        const pcm = Buffer.from(input.audioBase64, "base64");
        if (pcm.length > MAX_AUDIO_BYTES) {
          res.status(413).json({error: "recording too long"});
          return;
        }
        const terms = [
          ...input.categories.flatMap((c) => c.names),
          ...input.parties,
          "kilo", "quintal", "rupaye", "udhaar", "nagad", "jama",
        ].filter((t, i, all) => t && all.indexOf(t) === i);
        try {
          transcript = await transcribePcm(sonioxKey, pcm, terms);
        } catch {
          res.status(502).json({error: "transcription failed"});
          return;
        }
      }
      if (!transcript) {
        res.json({transcript: "", lines: [], engine: "ai"});
        return;
      }

      // 2. Slip: Gemini reads the words against the yard's grades, parties and rates.
      const context = {
        mode: input.mode === "BUY" ? "BUY (we are buying scrap from a seller)" : "SELL (counter sale to a customer)",
        categories: input.categories.map((c) => ({id: c.id, names: c.names.slice(0, 20)})),
        todayRatesPerKg: input.rates,
        knownParties: input.parties.slice(0, 300),
      };
      try {
        const parsed = await generateJson(
            geminiKey,
            INSTRUCTIONS,
            `<context>\n${JSON.stringify(context)}\n</context>\n\n<transcript>\n${transcript}\n</transcript>`,
            schemaFor(input.categories.map((c) => c.id)),
            "voiceEntry",
        );
        res.json({...parsed, transcript, engine: "ai"});
      } catch (error: any) {
        logger.error("Gemini failed", {status: error?.response?.status, message: error?.message});
        // The words are still useful: the phone can read them with its own parser.
        res.status(502).json({error: "parse failed", transcript});
      }
    },
);
