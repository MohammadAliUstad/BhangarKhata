import * as logger from "firebase-functions/logger";
import {generateJson, searchWeb, WebSource} from "../core/gemini";
import {Headline} from "./feeds";

/**
 * What only a web search can find: scrap auctions near Latur, this week's mill and market scrap
 * rates, and business leads. Gemini searches, then a second, cheaper pass
 * sorts what it found into fields. Every item must point at one of the pages the search really
 * used; anything that doesn't is dropped, so nothing here is the model's guess.
 */

/** The yard's catchment: Marathwada, Solapur, and across the border to Bidar and Kalaburagi. */
const REGION = "Latur, Dharashiv (Osmanabad), Beed, Nanded, Parbhani, Hingoli, Jalna, Chhatrapati Sambhajinagar (Aurangabad), " +
  "Solapur, Ahilyanagar, and Bidar or Kalaburagi in Karnataka";

export interface Localised {
  en: string;
  hi: string;
  ur: string;
}

/** Who to call about an auction or a lead; only what a page the search used actually gave. */
export interface Contact {
  name: string;
  phone: string;
  email: string;
}

/**
 * Roughly how much scrap: [tons] as the page gave it, or worked out from what it gave (20 buses,
 * a 5,000 sq ft shed), in which case [estimated] is true. 0 when there's nothing to go on.
 */
export interface Size {
  tons: number;
  estimated: boolean;
  basis: string;
}

export interface Auction {
  title: string;
  seller: string;
  place: string;
  /** YYYY-MM-DD, or "" when the listing didn't say. */
  closes: string;
  emd: string;
  material: string;
  what: Localised;
  /** The lot as the notice gives it ("25 MT", "14 old buses"). */
  quantity: string;
  /** Reserve, upset or starting price as written. */
  price: string;
  auctionId: string;
  /** When and where the lot can be seen. */
  inspection: string;
  size: Size;
  contact: Contact;
  url: string;
  source: string;
}

export interface ScrapRate {
  market: string;
  grade: string;
  perTon: number;
  day: string;
  url: string;
  source: string;
}

export interface Lead {
  title: string;
  place: string;
  kind: string;
  why: Localised;
  /** Scrap or material named, as written ("200 t of old rails"). */
  quantity: string;
  /** A price, budget or deal value named, as written. */
  value: string;
  size: Size;
  contact: Contact;
  url: string;
  source: string;
}

export interface NewsItem {
  title: string;
  summary: Localised;
  url: string;
  source: string;
  day: string;
}

const localisedSchema = {
  type: "OBJECT",
  properties: {en: {type: "STRING"}, hi: {type: "STRING"}, ur: {type: "STRING"}},
  required: ["en", "hi", "ur"],
};

const LANGUAGES = "\"en\" in simple Indian English, \"hi\" in Hindi (Devanagari), \"ur\" in Urdu (Urdu script). " +
  "Plain words a scrap trader uses; keep names, numbers and places as they are.";

function sourcesList(sources: WebSource[]): string {
  return sources.map((s, i) => `[${i}] ${s.title} — ${s.url}`).join("\n");
}

function pick(sources: WebSource[], index: unknown): WebSource | null {
  const i = Number(index);
  return Number.isInteger(i) && i >= 0 && i < sources.length ? sources[i] : null;
}

function isDay(s: unknown): s is string {
  return typeof s === "string" && /^\d{4}-\d{2}-\d{2}$/.test(s);
}

function daysBetween(a: string, b: string): number {
  return Math.round((Date.parse(b) - Date.parse(a)) / 86_400_000);
}

function clean(s: unknown, max = 200): string {
  return String(s ?? "").replace(/\s+/g, " ").trim().slice(0, max);
}

function localised(raw: any, max = 240): Localised {
  return {en: clean(raw?.en, max), hi: clean(raw?.hi, max), ur: clean(raw?.ur, max)};
}

/** Every number written in [s], commas dropped: "₹1,25,000 for 25.5 MT" gives 125000 and 25.5. */
function numbersIn(s: string): string[] {
  return (s.match(/\d[\d,]*(?:\.\d+)?/g) || []).map((n) => n.replace(/,/g, "").replace(/^0+(?=\d)/, ""));
}

/**
 * Keeps [value] only if every number in it is also in what the search found, so the sorting pass
 * can't add a price or a quantity of its own.
 */
function grounded(value: unknown, found: string, max = 80): string {
  const v = clean(value, max);
  if (!v) return "";
  const have = new Set(numbersIn(found));
  return numbersIn(v).every((n) => have.has(n)) ? v : "";
}

/**
 * An Indian phone number that the search really found, written the usual way; "" otherwise.
 * Mobiles are 10 digits from 6 to 9; landlines are an STD code and number, 10 to 11 digits with the 0.
 */
function groundedPhone(value: unknown, found: string): string {
  let digits = String(value ?? "").replace(/\D/g, "");
  if (digits.startsWith("91") && digits.length === 12) digits = digits.slice(2);
  const mobile = /^[6-9]\d{9}$/.test(digits);
  const landline = /^0\d{9,10}$/.test(digits);
  if (!mobile && !landline) return "";
  const inText = (found.match(/\+?\d[\d\s\-()]{6,}\d/g) || []).map((t) => t.replace(/\D/g, ""));
  const tail = digits.replace(/^0/, "");
  if (!inText.some((t) => t.endsWith(tail) || t.includes(tail))) return "";
  return mobile ? `+91 ${digits.slice(0, 5)} ${digits.slice(5)}` : digits;
}

/** A money figure the search found ("₹4.5 lakh", "Rs 50,000", "25% concession"); "Refer document" and the like give "". */
function groundedMoney(value: unknown, found: string): string {
  const v = grounded(value, found);
  return /\d/.test(v) && /₹|\brs\.?|\binr\b|lakh|lac\b|crore|cr\b|%|\/-/i.test(v) ? v : "";
}

/** A lot size with a number in it ("25 MT", "14 buses"); a bare description repeats the material, so it gives "". */
function groundedCount(value: unknown, found: string): string {
  const v = grounded(value, found);
  return /\d/.test(v) ? v : "";
}

function groundedEmail(value: unknown, found: string): string {
  const e = clean(value, 80).toLowerCase();
  return /^[^\s@]+@[^\s@]+\.[a-z]{2,}$/.test(e) && found.toLowerCase().includes(e) ? e : "";
}

/** A name or office the search really mentions: most of its words must be in the findings. */
function groundedName(value: unknown, found: string): string {
  const v = clean(value, 80);
  const words = v.toLowerCase().split(/[^\p{L}\p{N}]+/u).filter((w) => w.length > 2);
  if (!words.length) return "";
  const text = found.toLowerCase();
  return words.filter((w) => text.includes(w)).length / words.length >= 0.7 ? v : "";
}

function contactOf(raw: any, found: string): Contact {
  return {name: groundedName(raw?.contactName, found), phone: groundedPhone(raw?.phone, found), email: groundedEmail(raw?.email, found)};
}

/** Tonnes stated on the page are checked against it; an estimate is kept but marked as one. */
function sizeOf(raw: any, found: string): Size {
  const tons = Math.round(Number(raw?.tons) * 10) / 10;
  if (!Number.isFinite(tons) || tons <= 0 || tons > 100000) return {tons: 0, estimated: false, basis: ""};
  const estimated = raw?.estimated !== false;
  // A guess under a tonne (one cut rail, a single scooter) says nothing useful.
  if (estimated && tons < 1) return {tons: 0, estimated: false, basis: ""};
  if (!estimated && !numbersIn(found).includes(String(tons))) {
    return {tons, estimated: true, basis: clean(raw?.basis, 120)};
  }
  return {tons, estimated, basis: clean(raw?.basis, 120)};
}

const contactFields = {
  contactName: {type: "STRING"}, phone: {type: "STRING"}, email: {type: "STRING"},
};
const sizeSchema = {
  type: "OBJECT",
  properties: {tons: {type: "NUMBER"}, estimated: {type: "BOOLEAN"}, basis: {type: "STRING"}},
  required: ["tons", "estimated", "basis"],
};

const CONTACT_RULES = "\"contactName\", \"phone\" and \"email\" only exactly as the findings give them for that item " +
  "(an office, officer or company number from the notice or the company's own listing); \"\" when not given. Never make " +
  "one up and never use a private person's own number. ";

const SIZE_RULES = "\"size\" is roughly how many tonnes of scrap: if the findings give a weight, \"tons\" is that and " +
  "\"estimated\" false. If they give only counts or sizes (14 buses, 3 boilers, a 2,000 sq m shed, 5 km of rail), work out " +
  "a rough figure a scrap trader would use (bus ≈ 8 t, truck ≈ 6 t, car ≈ 1 t, two-wheeler ≈ 0.1 t, rail ≈ 52 kg/m per " +
  "rail), set \"estimated\" true and say how in \"basis\" in a few words. tons 0 and basis \"\" when there's nothing to go on. ";

/** Search, then sort the findings into [schema]; null when the search found no pages. */
async function research(apiKey: string, step: string, prompt: string, sortInstructions: string, schema: object, searchTokens = 4000):
    Promise<{raw: any; sources: WebSource[]; text: string} | null> {
  const found = await searchWeb(apiKey, prompt, step, searchTokens);
  if (!found.text || !found.sources.length) return null;
  const raw = await generateJson(
      apiKey,
      sortInstructions,
      `What the search found:\n${found.text}\n\nThe pages it used (index, title, address):\n${sourcesList(found.sources)}`,
      schema,
      `${step}-sort`,
      "low",
  );
  return {raw, sources: found.sources, text: found.text};
}

export async function auctions(apiKey: string, today: string): Promise<Auction[]> {
  const result = await research(
      apiKey,
      "auctions",
      `Today is ${today}. Search the web for scrap e-auctions and scrap sale tenders open now or closing soon in or near ${REGION}. ` +
      "Look at MSTC, GeM forward auctions, IREPS (Central and South Central Railway), BSNL, MSRTC, MSEDCL and Mahagenco, NTPC Solapur, " +
      "municipal corporations, sugar factories, cooperative banks selling seized vehicles, and the army. Iron and steel scrap, " +
      "vehicles for scrapping, machinery, cable and non-ferrous scrap all count. For each, give everything the notice says: " +
      "title, seller, place, closing date, auction or tender number, what material and how much (weight, or the count of " +
      "vehicles or items), reserve or starting price, EMD, inspection dates and place, and the contact officer's name, phone " +
      "and email. Only lots you found on a page in the search results. At most 12.",
      "Sort the scrap auctions found into the fields. \"sourceIndex\" is the page the lot was found on, from the list; " +
      "every lot must have one. \"closes\" is the closing date as YYYY-MM-DD, or \"\" if not given. \"emd\" as written " +
      "(\"\" if not given). \"material\" in a few words. \"quantity\" is the lot as written (\"25 MT\", \"14 buses\"), " +
      "\"price\" the reserve, upset or starting price as written, \"auctionId\" the auction or tender number, \"inspection\" " +
      "when and where it can be seen; each \"\" if not given. " + CONTACT_RULES + SIZE_RULES +
      "\"what\" is one or two short lines saying what is being sold, where, and anything a buyer must know (GST, lifting " +
      `time, registration on the portal), in three languages: ${LANGUAGES} Leave out anything that is not a scrap or used-goods sale.`,
      {
        type: "OBJECT",
        properties: {
          items: {
            type: "ARRAY",
            items: {
              type: "OBJECT",
              properties: {
                title: {type: "STRING"}, seller: {type: "STRING"}, place: {type: "STRING"}, closes: {type: "STRING"},
                emd: {type: "STRING"}, material: {type: "STRING"}, what: localisedSchema, sourceIndex: {type: "INTEGER"},
                quantity: {type: "STRING"}, price: {type: "STRING"}, auctionId: {type: "STRING"}, inspection: {type: "STRING"},
                size: sizeSchema, ...contactFields,
              },
              required: [
                "title", "seller", "place", "closes", "emd", "material", "what", "sourceIndex",
                "quantity", "price", "auctionId", "inspection", "size", "contactName", "phone", "email",
              ],
            },
          },
        },
        required: ["items"],
      },
      8000,
  );
  if (!result) return [];
  const found = result.text;
  const seen = new Set<string>();
  return (result.raw?.items || []).flatMap((it: any): Auction[] => {
    const source = pick(result.sources, it?.sourceIndex);
    const title = clean(it?.title, 160);
    if (!source || !title || seen.has(title.toLowerCase())) return [];
    const closes = isDay(it?.closes) ? it.closes : "";
    // Closed already, or a date so far off it's surely misread.
    if (closes && (closes < today || daysBetween(today, closes) > 120)) return [];
    seen.add(title.toLowerCase());
    return [{
      title, seller: clean(it?.seller, 80), place: clean(it?.place, 80), closes, emd: groundedMoney(it?.emd, found),
      material: clean(it?.material, 80), what: localised(it?.what, 360),
      quantity: groundedCount(it?.quantity, found), price: groundedMoney(it?.price, found), auctionId: grounded(it?.auctionId, found, 60),
      inspection: grounded(it?.inspection, found, 120), size: sizeOf(it?.size, found), contact: contactOf(it, found),
      url: source.url, source: source.title,
    }];
  }).sort((a: Auction, b: Auction) => (a.closes || "9999").localeCompare(b.closes || "9999")).slice(0, 12);
}

export async function scrapRates(apiKey: string, today: string): Promise<ScrapRate[]> {
  const result = await research(
      apiKey,
      "rates",
      `Today is ${today}. Search the web for this week's iron and steel scrap prices in India, per tonne: ` +
      "Jalna (melting, HMS, TMT/structure scrap, punching), Mumbai, Raipur, Alang ship-breaking HMS 80:20, Mandi Gobindgarh HMS, " +
      "and the BigMint ferrous scrap index if reported. Also Jalna TMT bar price. Give market, grade, price per tonne in rupees, " +
      "the date it is for, and the site. Only prices dated within the last 10 days.",
      "Sort the scrap prices found into the fields. \"perTon\" is rupees per tonne as a number (33,500 or 33.5k → 33500; a " +
      "per-kg price × 1000). \"day\" is the date the price is for, YYYY-MM-DD, or \"\" if not given. \"sourceIndex\" is the " +
      "page it came from; every price must have one. \"market\" is the place (Jalna, Mumbai, Alang, Mandi Gobindgarh, Raipur, " +
      "India for an index). \"grade\" as the page names it.",
      {
        type: "OBJECT",
        properties: {
          items: {
            type: "ARRAY",
            items: {
              type: "OBJECT",
              properties: {
                market: {type: "STRING"}, grade: {type: "STRING"}, perTon: {type: "NUMBER"}, day: {type: "STRING"},
                sourceIndex: {type: "INTEGER"},
              },
              required: ["market", "grade", "perTon", "day", "sourceIndex"],
            },
          },
        },
        required: ["items"],
      },
  );
  if (!result) return [];
  return (result.raw?.items || []).flatMap((it: any): ScrapRate[] => {
    const source = pick(result.sources, it?.sourceIndex);
    const perTon = Math.round(Number(it?.perTon));
    // Iron scrap and bars sit between ₹15,000 and ₹90,000 a tonne; outside that it's a misread.
    if (!source || !Number.isFinite(perTon) || perTon < 15000 || perTon > 90000) return [];
    const day = isDay(it?.day) && it.day <= today ? it.day : "";
    if (day && daysBetween(day, today) > 14) return [];
    return [{market: clean(it?.market, 40), grade: clean(it?.grade, 60), perTon, day, url: source.url, source: source.title}];
  }).slice(0, 16);
}

export async function leads(apiKey: string, today: string): Promise<Lead[]> {
  const result = await research(
      apiKey,
      "leads",
      `Today is ${today}. An iron scrap yard in Latur, Maharashtra wants new business: places to buy scrap from and to sell to. ` +
      `Search recent news and notices (last 60 days) in or near ${REGION} for: vehicle scrapping facilities (RVSF) opening or ` +
      "buying; factories closing, shifting or expanding (they sell old machinery and offcuts); demolitions; the Marathwada Rail " +
      "Coach Factory in Latur and its vendors; sugar factories and cotton mills selling old machinery; new steel mills or " +
      "foundries that buy scrap; road, rail and dam projects that leave scrap; and any change to GST, TCS or rules on scrap. " +
      "For each: what it is, where, how it could bring the yard business, how much scrap or material is involved if said " +
      "(tonnes, number of vehicles or machines, size of the site), any price, budget or deal value named, and who to contact: " +
      "the company or office and its public phone number and email, from the news, the notice, the company's own website or " +
      "its business listing. At most 8.",
      "Sort the leads found into the fields. \"kind\" is one of VEHICLE_SCRAPPING, FACTORY, BUYER, PROJECT, POLICY, OTHER. " +
      "\"why\" is two or three short lines on how this could bring the yard business: who to call, what to offer and when, " +
      `in three languages: ${LANGUAGES} "quantity" is the scrap or material named, as written, and "value" any price, budget ` +
      "or deal value named, as written; each \"\" if not given. " + CONTACT_RULES + SIZE_RULES +
      "\"sourceIndex\" is the page it came from; every lead must have one.",
      {
        type: "OBJECT",
        properties: {
          items: {
            type: "ARRAY",
            items: {
              type: "OBJECT",
              properties: {
                title: {type: "STRING"}, place: {type: "STRING"}, kind: {type: "STRING"}, why: localisedSchema,
                sourceIndex: {type: "INTEGER"}, quantity: {type: "STRING"}, value: {type: "STRING"}, size: sizeSchema,
                ...contactFields,
              },
              required: [
                "title", "place", "kind", "why", "sourceIndex", "quantity", "value", "size", "contactName", "phone", "email",
              ],
            },
          },
        },
        required: ["items"],
      },
      8000,
  );
  if (!result) return [];
  const found = result.text;
  const kinds = ["VEHICLE_SCRAPPING", "FACTORY", "BUYER", "PROJECT", "POLICY", "OTHER"];
  return (result.raw?.items || []).flatMap((it: any): Lead[] => {
    const source = pick(result.sources, it?.sourceIndex);
    const title = clean(it?.title, 160);
    if (!source || !title) return [];
    return [{
      title, place: clean(it?.place, 80), kind: kinds.includes(it?.kind) ? it.kind : "OTHER",
      why: localised(it?.why, 420), quantity: grounded(it?.quantity, found), value: groundedMoney(it?.value, found),
      size: sizeOf(it?.size, found), contact: contactOf(it, found), url: source.url, source: source.title,
    }];
  }).slice(0, 8);
}

/** Picks the headlines that matter to the yard and says in a line what each means for it. */
export async function news(apiKey: string, today: string, all: Headline[]): Promise<NewsItem[]> {
  if (!all.length) return [];
  try {
    const raw = await generateJson(
        apiKey,
        "You pick news for the owners of an iron scrap yard in Latur, Maharashtra. They buy iron, steel, copper, brass and " +
        "aluminium scrap from local people and sell iron by the truck to steel mills in Jalna. From the headlines, pick at most " +
        "8 that matter to them: scrap and steel prices, mills and demand, Latur and Marathwada business and industry, scrap " +
        "rules, GST and TCS, vehicle scrapping, copper and aluminium. Skip crime, politics, sport and anything far off. " +
        `For each give its "index" and a one-line "summary" of what it means for the yard, in three languages: ${LANGUAGES}`,
        `Today is ${today}.\n\n` + all.map((h, i) => `[${i}] ${h.title} (${h.source}, ${h.day})`).join("\n"),
        {
          type: "OBJECT",
          properties: {
            items: {
              type: "ARRAY",
              items: {
                type: "OBJECT",
                properties: {index: {type: "INTEGER"}, summary: localisedSchema},
                required: ["index", "summary"],
              },
            },
          },
          required: ["items"],
        },
        "news",
        "low",
    );
    const used = new Set<number>();
    return (raw?.items || []).flatMap((it: any): NewsItem[] => {
      const i = Number(it?.index);
      if (!Number.isInteger(i) || i < 0 || i >= all.length || used.has(i)) return [];
      used.add(i);
      const h = all[i];
      return [{title: h.title, summary: localised(it?.summary), url: h.url, source: h.source, day: h.day}];
    }).slice(0, 8);
  } catch (e: any) {
    logger.warn("news pick failed", {message: e?.message});
    return [];
  }
}
