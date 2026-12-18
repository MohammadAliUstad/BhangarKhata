import {onRequest} from "firebase-functions/v2/https";
import * as logger from "firebase-functions/logger";
import {transcribePcm} from "./audio/soniox";
import {generateJson} from "./core/gemini";

/**
 * POST /assistant: the yard's assistant, built like Mynt's June.
 *
 * The person taps the mic and says anything that happened: purchases, counter sales, money paid
 * or received, expenses, a truck loaded, a mill's weighing, today's rates. Soniox hears it and
 * Gemini turns it into a list of actions. The app shows them as cards to check and saves them all
 * with one tap. When something essential is missing (an amount, which truck), it asks one short
 * question instead; the app sends the answer back with the conversation so far.
 *
 * Small talk and questions about balances get a short reply instead.
 */

interface CategoryHint {id: string; names: string[]}
interface PartyHint {name: string; type: string; balance: number}
interface TruckHint {id: string; mill: string; vehicleNo: string; day: string; yardKg: number; status: string}
interface Turn {role: "user" | "assistant"; text: string}

interface AssistantRequest {
  audioBase64?: string;
  text?: string;
  today: string;
  language?: string;
  categories: CategoryHint[];
  rates?: Record<string, {buy: number; sell: number}>;
  parties?: PartyHint[];
  openTrucks?: TruckHint[];
  todayTotals?: Record<string, number>;
  conversation?: Turn[];
}

const MAX_AUDIO_BYTES = 90 * 16000 * 2;
const MAX_ACTIONS = 12;
/** After this many questions in one request the assistant logs what it has instead of asking again. */
const MAX_QUESTIONS = 2;

const ACTION_TYPES = ["PURCHASE", "COUNTER_SALE", "PAYMENT", "EXPENSE", "TRUCK_LOAD", "MILL_WEIGHING", "RATE_UPDATE"];
const MODES = ["CASH", "UPI", "BANK", "CHEQUE", "CREDIT"];
const EXPENSE_KINDS = ["LABOUR", "DIESEL", "TRANSPORT", "FOOD", "RENT", "ELECTRICITY", "OTHER"];

export const INSTRUCTIONS = `You are the assistant of an iron scrap yard (bhangar) in Latur, Maharashtra. The owner or a worker taps the mic and says what happened, often several things at once. You turn it into actions for the yard's books.

The speaker talks in Hindi, Urdu, English or a mix; Urdu may come in Urdu script (جاڑا, کترن, تانبا), with Urdu digits (۱۲۵). Speech recognition makes mistakes: grade and party names may be misspelt, split or joined; numbers may come as words ("sava sau" = 125, "dedh" = 1.5, "dhai" = 2.5, "paune" or "paavne" before a number = a quarter less, "hazaar" = 1000, "lakh" = 100000).

=== KIND ===
- "LOG": there is something to record. Fill "actions".
- "QUESTION": something ESSENTIAL is missing and can't be guessed. Ask ONE short question in "question.text", with 2-4 short tap answers in "question.options" when the answer is a choice. actions = [].
  Give "options" only when the answer is a choice (paid or received, which truck, which party); never offer guessed numbers as options.
  Ask only for: a payment or expense with no amount; a grade with no weight; which truck, when a mill weighing or a mill payment could be for more than one open truck; whether money was paid or received, when it truly can't be told.
  NEVER ask about a missing party (walk-in is fine), a missing rate (today's rate is used), the payment mode (cash is the default) or the date (today is the default).
- "CHAT": greetings, small talk, unclear noise, or a question about the books ("Ramesh la kiti dene ahe?", "aaj kiti maal aala?"). Answer from the context (party balances, today's totals) in at most 2 short sentences in "reply". If it's noise, say you didn't catch it and give one example like "Ramesh, jada 120 kilo 28 rupaye". actions = [].

=== ACTIONS (one per thing that happened) ===
Go through what was said in order. For each separate thing, start an action with "said" (its exact words), then fill that action's fields ONLY from those words. Every number said must end up in exactly one field of exactly one action.
- PURCHASE: we bought scrap from a seller. party = seller (leave out for a walk-in). lines: one per grade.
- COUNTER_SALE: we sold scrap at the yard to a customer. Same fields as PURCHASE.
  For both: categoryId must be one of the given ids, matched on any of its names, including close misspellings. grossKg in kg ("quintal" = 100 kg, "ton" = 1000 kg). deductionKg = any "kami", "minus", "kat", "less", "ghat" weight, else 0. ratePerKg only if spoken: a number near today's rate for that grade is the rate, a larger number is usually the weight; one number alone is the weight.
  paidNow: money handed over now for this slip, only if said. paymentMode: CREDIT only when NOTHING was paid now ("sagla udhaar", "pura baaki"); when some money was paid and the rest is "baaki udhaar", give paidNow and the mode it was paid in (CASH etc.), since the rest stays on the party's account anyway. CREDIT words: "udhaar", "baaki", "nantar", "rahile"; UPI for "phone pe", "gpay", "online"; else only if said.
- PAYMENT: money paid to or received from a party, not for a new slip in the same breath. direction PAID (we gave: "diye", "de diye", "bheje", "دیے") or RECEIVED (we got: "aaye", "mile", "jama hue", "ملے"). amount in rupees. If a mill paid for a truck, set truckId from the open trucks.
- EXPENSE: yard spending with no party balance: labour/hamali/majuri (LABOUR), diesel (DIESEL), tempo/bhada/transport (TRANSPORT), chaha/nashta/jevan (FOOD), rent (RENT), light bill (ELECTRICITY), else OTHER. amount in rupees.
- TRUCK_LOAD: a truck left our yard for a mill. party = mill. vehicleNo, driver if said. "load" is REQUIRED: each grade loaded with our kata weight as grossKg ("jada 7 ton" -> {categoryId: jada, grossKg: 7000}); never put the load in "note". freight (bhada) in rupees if said.
- MILL_WEIGHING: the mill reported its weight for one of the open trucks. truckId from the open trucks (match on mill, vehicle number or day). millGrossKg, millDeductionKg, ratePerKg; gstPercent and tdsPercent only if said.
- RATE_UPDATE: today's buy or sell rate changed. rates: categoryId with buy and/or sell in rupees per kg. "ghetla"/"kharedi"/"buy" is buy, "vikla"/"vikri"/"sell" is sell; a bare rate for a grade is the buy rate.

Each action may have "day" (YYYY-MM-DD) when another day was said ("kal" = yesterday, "parva" = the day before); leave it out for today. "note" keeps anything else worth keeping (piece count, condition, who brought it), only if said.
Put a party's name exactly as in the known parties list when it's clearly the same person.
Never invent grades, weights or amounts that weren't said. Never repeat the same thing as two actions.

=== CONVERSATION ===
When earlier turns are given, the user is answering your question. Read the whole conversation and return the complete actions for the original request with the answer filled in.

=== LANGUAGE ===
Write "question.text", "question.options" and "reply" in the language and script the user spoke: Hindi in Devanagari, Urdu in Urdu script, English in English, Hinglish in Latin letters. Be brief and friendly, like a helpful munim.`;

export function schemaFor(categoryIds: string[], truckIds: string[]): object {
  const line = {
    type: "OBJECT",
    properties: {
      categoryId: {type: "STRING", enum: categoryIds},
      grossKg: {type: "NUMBER"},
      deductionKg: {type: "NUMBER"},
      ratePerKg: {type: "NUMBER"},
    },
    required: ["categoryId", "grossKg"],
  };
  const truckId = truckIds.length > 0 ? {type: "STRING", enum: truckIds} : {type: "STRING"};
  return {
    type: "OBJECT",
    properties: {
      kind: {type: "STRING", enum: ["LOG", "QUESTION", "CHAT"]},
      actions: {
        type: "ARRAY",
        items: {
          type: "OBJECT",
          properties: {
            said: {type: "STRING", description: "The user's own words for THIS one thing only, copied exactly."},
            type: {type: "STRING", enum: ACTION_TYPES},
            day: {type: "STRING", description: "YYYY-MM-DD, only when not today."},
            party: {type: "STRING", description: "Seller, customer, payee or mill. Not for EXPENSE or RATE_UPDATE."},
            lines: {
              type: "ARRAY", items: line,
              description: "PURCHASE and COUNTER_SALE: one per grade with its weight in kg.",
            },
            paidNow: {type: "NUMBER", description: "PURCHASE/COUNTER_SALE: rupees handed over now, if said."},
            amount: {type: "NUMBER", description: "PAYMENT and EXPENSE: the rupees. Required for those two."},
            paymentMode: {type: "STRING", enum: MODES},
            direction: {type: "STRING", enum: ["PAID", "RECEIVED"], description: "PAYMENT only."},
            expenseKind: {type: "STRING", enum: EXPENSE_KINDS, description: "EXPENSE only."},
            truckId,
            vehicleNo: {type: "STRING", description: "TRUCK_LOAD: the vehicle number."},
            load: {
              type: "ARRAY", items: line,
              description: "TRUCK_LOAD only, required: each grade loaded and our kata weight in kg (7 ton = 7000).",
            },
            driver: {type: "STRING"},
            freight: {type: "NUMBER", description: "TRUCK_LOAD: bhada in rupees."},
            millGrossKg: {type: "NUMBER", description: "MILL_WEIGHING only."},
            millDeductionKg: {type: "NUMBER", description: "MILL_WEIGHING only."},
            ratePerKg: {type: "NUMBER", description: "MILL_WEIGHING only: the mill's rate."},
            gstPercent: {type: "NUMBER"},
            tdsPercent: {type: "NUMBER"},
            rates: {
              type: "ARRAY",
              description: "RATE_UPDATE only.",
              items: {
                type: "OBJECT",
                properties: {
                  categoryId: {type: "STRING", enum: categoryIds},
                  buy: {type: "NUMBER"},
                  sell: {type: "NUMBER"},
                },
                required: ["categoryId"],
              },
            },
            note: {type: "STRING", description: "Only extra details said about THIS thing; never another thing's words."},
          },
          required: ["said", "type"],
          propertyOrdering: [
            "said", "type", "day", "party", "lines", "paidNow", "amount", "paymentMode", "direction", "expenseKind",
            "truckId", "vehicleNo", "load", "driver", "freight", "millGrossKg", "millDeductionKg", "ratePerKg",
            "gstPercent", "tdsPercent", "rates", "note",
          ],
        },
      },
      question: {
        type: "OBJECT",
        properties: {
          text: {type: "STRING"},
          options: {type: "ARRAY", items: {type: "STRING"}},
        },
        required: ["text"],
      },
      reply: {type: "STRING"},
    },
    required: ["kind", "actions"],
    propertyOrdering: ["kind", "actions", "question", "reply"],
  };
}

const str = (v: unknown, max = 200): string => (typeof v === "string" ? v.trim().slice(0, max) : "");
const num = (v: unknown): number | undefined => {
  const n = Number(v);
  return Number.isFinite(n) && n > 0 ? n : undefined;
};
const isDay = (v: unknown): v is string => typeof v === "string" && /^\d{4}-\d{2}-\d{2}$/.test(v);

/** UPI when the words say so but the model left the mode out ("phone pe var", "gpay"). */
function spokenMode(words: string): string | undefined {
  return /phone ?pe|phonepe|g ?pay|google ?pay|paytm|online|upi|फोन ?पे|ऑनलाइन/i.test(words) ? "UPI" : undefined;
}

/** Keeps only what the app can save: known grades, positive weights and amounts, real trucks. */
function sanitize(raw: any, categoryIds: Set<string>, truckIds: Set<string>): any[] {
  const actions = Array.isArray(raw?.actions) ? raw.actions : [];
  const cleanLines = (lines: unknown) => (Array.isArray(lines) ? lines : [])
      .filter((l: any) => categoryIds.has(l?.categoryId) && num(l?.grossKg))
      .map((l: any) => ({
        categoryId: l.categoryId,
        grossKg: num(l.grossKg)!,
        deductionKg: num(l.deductionKg) ?? 0,
        ratePerKg: num(l.ratePerKg),
      }));
  return actions
      .filter((a: any) => ACTION_TYPES.includes(a?.type))
      .map((a: any) => ({
        type: a.type,
        day: isDay(a.day) ? a.day : undefined,
        party: str(a.party, 80) || undefined,
        // A truck's load comes in its own field; everything after this reads it as lines.
        lines: cleanLines(a.type === "TRUCK_LOAD" && Array.isArray(a.load) && a.load.length > 0 ? a.load : a.lines),
        paidNow: a.paidNow === 0 ? 0 : num(a.paidNow),
        amount: num(a.amount),
        paymentMode: MODES.includes(a.paymentMode) ? a.paymentMode : spokenMode(`${str(a.said, 400)} ${str(a.note, 200)}`),
        direction: a.direction === "PAID" || a.direction === "RECEIVED" ? a.direction : undefined,
        expenseKind: EXPENSE_KINDS.includes(a.expenseKind) ? a.expenseKind : undefined,
        truckId: truckIds.has(a.truckId) ? a.truckId : undefined,
        vehicleNo: str(a.vehicleNo, 20) || undefined,
        driver: str(a.driver, 60) || undefined,
        freight: num(a.freight),
        millGrossKg: num(a.millGrossKg),
        millDeductionKg: num(a.millDeductionKg),
        ratePerKg: num(a.ratePerKg),
        gstPercent: typeof a.gstPercent === "number" && a.gstPercent >= 0 && a.gstPercent <= 28 ? a.gstPercent : undefined,
        tdsPercent: typeof a.tdsPercent === "number" && a.tdsPercent >= 0 && a.tdsPercent <= 10 ? a.tdsPercent : undefined,
        rates: (Array.isArray(a.rates) ? a.rates : [])
            .filter((r: any) => categoryIds.has(r?.categoryId) && (num(r?.buy) || num(r?.sell)))
            .map((r: any) => ({categoryId: r.categoryId, buy: num(r.buy), sell: num(r.sell)})),
        note: str(a.note, 200) || undefined,
      }))
      .filter((a: any) => {
        switch (a.type) {
          case "PURCHASE": case "COUNTER_SALE": case "TRUCK_LOAD": return a.lines.length > 0;
          case "PAYMENT": case "EXPENSE": return a.amount !== undefined;
          case "MILL_WEIGHING": return a.millGrossKg !== undefined;
          case "RATE_UPDATE": return a.rates.length > 0;
          default: return false;
        }
      })
      .slice(0, MAX_ACTIONS);
}

function validRequest(body: unknown): body is AssistantRequest {
  if (!body || typeof body !== "object") return false;
  const b = body as Record<string, unknown>;
  const hasAudio = typeof b.audioBase64 === "string" && b.audioBase64.length > 0;
  const hasText = typeof b.text === "string" && b.text.trim().length > 0 && b.text.length <= 2000;
  return (hasAudio || hasText) &&
    isDay(b.today) &&
    Array.isArray(b.categories) && b.categories.length > 0 && b.categories.length <= 200;
}

export const assistant = onRequest(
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
      const parties = (Array.isArray(input.parties) ? input.parties : []).slice(0, 300);
      const trucks = (Array.isArray(input.openTrucks) ? input.openTrucks : []).slice(0, 30);

      // 1. Words.
      let transcript = str(input.text, 2000);
      if (input.audioBase64) {
        const pcm = Buffer.from(input.audioBase64, "base64");
        if (pcm.length > MAX_AUDIO_BYTES) {
          res.status(413).json({error: "recording too long"});
          return;
        }
        const terms = [
          ...input.categories.flatMap((c) => c.names),
          ...parties.map((p) => str(p.name, 80)),
          ...trucks.map((t) => str(t.mill, 80)),
          "kilo", "quintal", "rupaye", "udhaar", "nagad", "jama", "hamali", "diesel", "bhada", "gaadi",
        ].filter((t, i, all) => t && all.indexOf(t) === i);
        try {
          transcript = await transcribePcm(sonioxKey, pcm, terms);
        } catch {
          res.status(502).json({error: "transcription failed"});
          return;
        }
      }
      if (!transcript) {
        res.json({status: "NOTHING", transcript: "", actions: []});
        return;
      }

      // 2. Actions.
      const conversation = (Array.isArray(input.conversation) ? input.conversation : [])
          .slice(-8)
          .map((t) => ({role: t?.role === "assistant" ? "assistant" : "user", text: str(t?.text, 600)}))
          .filter((t) => t.text);
      const asked = conversation.filter((t) => t.role === "assistant").length;
      const context = {
        today: input.today,
        categories: input.categories.map((c) => ({id: c.id, names: (c.names || []).slice(0, 20)})),
        todayRatesPerKg: input.rates ?? {},
        knownParties: parties.map((p) => ({name: p.name, type: p.type, balance: p.balance})),
        balanceMeaning: "balance > 0: the yard owes this party; balance < 0: the party owes the yard (rupees)",
        openTrucks: trucks,
        todayTotals: input.todayTotals ?? {},
      };
      const talk = conversation.length > 0 ?
        conversation.map((t, i) =>
          i === 0 ? `Request: "${t.text}"` :
            t.role === "assistant" ? `You asked: "${t.text}"` : `User answered: "${t.text}"`,
        ).join("\n") + `\nUser answered: "${transcript}"` :
        `User said: "${transcript}"`;
      const noMoreQuestions = asked >= MAX_QUESTIONS ?
        "\n\nYou have asked enough questions: do NOT ask again. Log what you can." : "";

      const categoryIds = input.categories.map((c) => c.id);
      const truckIds = trucks.map((t) => t.id);
      try {
        const raw = await generateJson(
            geminiKey,
            INSTRUCTIONS,
            `<context>\n${JSON.stringify(context)}\n</context>\n\n${talk}${noMoreQuestions}`,
            schemaFor(categoryIds, truckIds),
            "assistant",

        );
        const actions = sanitize(raw, new Set(categoryIds), new Set(truckIds));
        const questionText = str(raw?.question?.text, 300);
        if (raw?.kind === "QUESTION" && questionText && asked < MAX_QUESTIONS) {
          const options = (Array.isArray(raw.question.options) ? raw.question.options : [])
              .map((o: unknown) => str(o, 60)).filter(Boolean).slice(0, 4);
          res.json({status: "QUESTION", transcript, actions: [], question: {text: questionText, options}});
          return;
        }
        if (actions.length > 0) {
          res.json({status: "DONE", transcript, actions});
          return;
        }
        const reply = str(raw?.reply, 400);
        res.json({status: reply ? "CHAT" : "NOTHING", transcript, actions: [], reply: reply || undefined});
      } catch (error: any) {
        logger.error("Assistant failed", {status: error?.response?.status, message: error?.message});
        res.status(502).json({error: "parse failed", transcript});
      }
    },
);
