import {onRequest} from "firebase-functions/v2/https";
import {onSchedule} from "firebase-functions/v2/scheduler";
import * as logger from "firebase-functions/logger";
import {getApps, initializeApp} from "firebase-admin/app";
import {getFirestore} from "firebase-admin/firestore";
import {headlines} from "./feeds";
import {auctions, leads, news, scrapRates} from "./research";

/**
 * The yard's market page, gathered once a day at 6 AM (and on demand, at most every few hours):
 * scrap rates in Jalna and the big markets, scrap auctions nearby,
 * business leads and the news that matters. Kept in Firestore
 * at market/latest (plus one copy per day), and served to the app by GET /market.
 */

if (!getApps().length) initializeApp();

const db = () => getFirestore();
/** An on-demand refresh won't run again sooner than this. */
const MIN_REFRESH_MS = 3 * 60 * 60 * 1000;
/** Two refreshes can't run at once; a stuck lock frees itself after this. */
const LOCK_MS = 10 * 60 * 1000;

function todayInIndia(): string {
  return new Date(Date.now() + 5.5 * 60 * 60 * 1000).toISOString().slice(0, 10);
}

/** Each part on its own: one failing leaves only its section empty. */
async function settle<T>(name: string, work: Promise<T>, empty: T): Promise<T> {
  try {
    return await work;
  } catch (e: any) {
    logger.error(`market ${name} failed`, {status: e?.response?.status, message: e?.message});
    return empty;
  }
}

async function gather(apiKey: string): Promise<object> {
  const today = todayInIndia();
  const [h, a, r, l] = await Promise.all([
    settle("headlines", headlines(), []),
    settle("auctions", auctions(apiKey, today), []),
    settle("rates", scrapRates(apiKey, today), []),
    settle("leads", leads(apiKey, today), []),
  ]);
  const n = await settle("news", news(apiKey, today, h), []);
  return {
    day: today,
    updatedAt: Date.now(),
    scrapRates: r,
    auctions: a,
    leads: l,
    news: n,
  };
}

/** Gathers and stores the market page, unless another refresh is already at it. */
async function refresh(apiKey: string): Promise<object | null> {
  const lock = db().doc("market/lock");
  const got = await db().runTransaction(async (tx) => {
    const at = Number((await tx.get(lock)).get("at") || 0);
    if (Date.now() - at < LOCK_MS) return false;
    tx.set(lock, {at: Date.now()});
    return true;
  });
  if (!got) return null;
  try {
    const page = await gather(apiKey);
    const day = (page as any).day;
    await Promise.all([db().doc("market/latest").set(page), db().doc(`marketDays/${day}`).set(page)]);
    logger.info("market gathered", {
      day,
      auctions: (page as any).auctions.length,
      rates: (page as any).scrapRates.length,
      leads: (page as any).leads.length,
      news: (page as any).news.length,
    });
    return page;
  } finally {
    await lock.set({at: 0});
  }
}

export const marketDaily = onSchedule(
    {
      schedule: "0 6 * * *",
      timeZone: "Asia/Kolkata",
      region: "asia-south1",
      secrets: ["GEMINI_API_KEY"],
      timeoutSeconds: 540,
      memory: "512MiB",
    },
    async () => {
      const key = process.env.GEMINI_API_KEY;
      if (!key) throw new Error("GEMINI_API_KEY not set");
      await refresh(key);
    },
);

/**
 * GET /market gives the latest market page. With ?refresh=1 it gathers a fresh one first, if the
 * stored one is more than a few hours old.
 */
export const market = onRequest(
    {
      region: "asia-south1",
      secrets: ["GEMINI_API_KEY", "APP_KEY"],
      timeoutSeconds: 300,
      memory: "512MiB",
      maxInstances: 3,
    },
    async (req, res) => {
      if (req.method !== "GET") {
        res.status(405).json({error: "GET only"});
        return;
      }
      if (!process.env.APP_KEY || req.get("x-app-key") !== process.env.APP_KEY) {
        res.status(401).json({error: "bad app key"});
        return;
      }
      try {
        const latest = (await db().doc("market/latest").get()).data();
        const stale = !latest || Date.now() - Number(latest.updatedAt || 0) > MIN_REFRESH_MS;
        if (req.query.refresh === "1" && stale && process.env.GEMINI_API_KEY) {
          const fresh = await refresh(process.env.GEMINI_API_KEY);
          if (fresh) {
            res.json(fresh);
            return;
          }
        }
        if (!latest) {
          res.status(404).json({error: "not gathered yet"});
          return;
        }
        res.json(latest);
      } catch (e: any) {
        logger.error("market failed", {message: e?.message});
        res.status(502).json({error: "market unavailable"});
      }
    },
);
