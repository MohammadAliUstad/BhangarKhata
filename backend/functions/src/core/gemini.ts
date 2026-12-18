import axios from "axios";
import * as logger from "firebase-functions/logger";

export const GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta";
/** Same model Mynt uses: cheap and fast, and a slip is a small, focused job. */
export const GEMINI_MODEL = "gemini-3.1-flash-lite";

/** Logs token counts (never what was said), so the logs show what each slip costs. */
function countUsage(data: any, step: string): void {
  const usage = data?.usageMetadata;
  if (!usage) return;
  logger.info("Gemini usage", {
    step,
    model: data.modelVersion,
    input: Number(usage.promptTokenCount) || 0,
    output: Number(usage.candidatesTokenCount) || 0,
    thinking: Number(usage.thoughtsTokenCount) || 0,
  });
}

/**
 * Asks Gemini for JSON that fits [schema] and parses it. Thinking is kept to the minimum
 * (Gemini 3 can't turn it off): the worker at the kata is waiting for the slip.
 */
export async function generateJson(
    apiKey: string,
    instructions: string,
    text: string,
    schema: object,
    step: string,
    /** "minimal" for quick single jobs; "low" when one call must sort out several things said at once. */
    thinkingLevel: "minimal" | "low" = "minimal",
    /** A photo to read along with the text (a rate card, a parchi). */
    image?: {mimeType: string; base64: string},
    model: string = GEMINI_MODEL,
    maxOutputTokens = 8192,
): Promise<any> {
  const parts: object[] = [];
  if (image) parts.push({inline_data: {mime_type: image.mimeType, data: image.base64}});
  parts.push({text});
  const response = await axios.post(
      `${GEMINI_BASE}/models/${model}:generateContent`,
      {
        systemInstruction: {parts: [{text: instructions}]},
        contents: [{role: "user", parts}],
        generationConfig: {
          temperature: 0,
          responseMimeType: "application/json",
          responseSchema: schema,
          thinkingConfig: {thinkingLevel},
          // A runaway answer (a link repeated forever) stops here instead of costing a fortune.
          maxOutputTokens,
        },
      },
      {
        headers: {"x-goog-api-key": apiKey, "Content-Type": "application/json"},
        timeout: 60000,
      }
  );
  countUsage(response.data, step);
  const out = response.data?.candidates?.[0]?.content?.parts || [];
  const rawText: string = out.map((p: any) => p.text || "").join("");
  return JSON.parse(rawText.replace(/```json|```/g, "").trim());
}

/** The model that searches the web: the lite model sometimes answers without searching at all. */
export const SEARCH_MODEL = "gemini-3.5-flash";

export interface WebSource {
  title: string;
  url: string;
}

/**
 * Has Gemini search Google and answer in plain text, with the pages it used. The page links come
 * back as short-lived Google redirects, so each is followed once to the real address.
 * An answer with no pages behind it is thrown away: it would be the model's memory, not the web.
 */
export async function searchWeb(apiKey: string, prompt: string, step: string, maxOutputTokens = 4000):
    Promise<{text: string; sources: WebSource[]}> {
  const response = await axios.post(
      `${GEMINI_BASE}/models/${SEARCH_MODEL}:generateContent`,
      {
        contents: [{role: "user", parts: [{text: prompt}]}],
        tools: [{google_search: {}}],
        generationConfig: {temperature: 0, maxOutputTokens, thinkingConfig: {thinkingLevel: "low"}},
      },
      {headers: {"x-goog-api-key": apiKey, "Content-Type": "application/json"}, timeout: 120000},
  );
  countUsage(response.data, step);
  const candidate = response.data?.candidates?.[0];
  const text: string = (candidate?.content?.parts || []).map((p: any) => p.text || "").join("");
  const chunks: any[] = candidate?.groundingMetadata?.groundingChunks || [];
  const sources = await Promise.all(chunks.slice(0, 20).map(async (c) => ({
    title: String(c?.web?.title || ""),
    url: await realAddress(String(c?.web?.uri || "")),
  })));
  logger.info("web search", {step, queries: candidate?.groundingMetadata?.webSearchQueries, sources: sources.length});
  return {text: sources.length ? text : "", sources: sources.filter((s) => s.url)};
}

/** Where a grounding redirect really points; "" when it can't be followed. */
async function realAddress(uri: string): Promise<string> {
  if (!uri.startsWith("https://")) return "";
  if (!uri.includes("grounding-api-redirect")) return uri;
  try {
    const r = await axios.get(uri, {maxRedirects: 0, timeout: 8000, validateStatus: (s) => s >= 300 && s < 400});
    const location = String(r.headers?.location || "");
    return location.startsWith("http") ? location : "";
  } catch {
    return "";
  }
}
