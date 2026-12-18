import axios from "axios";
import * as logger from "firebase-functions/logger";

/**
 * The free feed: news headlines (Google News RSS, no key). A query failing only leaves its own
 * headlines out.
 */

const BROWSER = {"User-Agent": "Mozilla/5.0 (compatible; BhangarKhata/1.0)"};

export interface Headline {
  title: string;
  source: string;
  url: string;
  day: string;
}

/** What the yard's owners would read about: scrap, steel, the mills, the district, the rules. */
const NEWS_QUERIES: {q: string; lang: "en" | "hi"}[] = [
  {q: "scrap price India", lang: "en"},
  {q: "steel price India", lang: "en"},
  {q: "Jalna steel", lang: "en"},
  {q: "Latur", lang: "en"},
  {q: "scrap GST OR \"metal scrap\" GST", lang: "en"},
  {q: "vehicle scrapping Maharashtra", lang: "en"},
  {q: "copper price", lang: "en"},
  {q: "लातूर", lang: "hi"},
  {q: "स्क्रैप भाव", lang: "hi"},
];

function unescapeXml(s: string): string {
  return s.replace(/<!\[CDATA\[|\]\]>/g, "")
      .replace(/&amp;/g, "&").replace(/&lt;/g, "<").replace(/&gt;/g, ">")
      .replace(/&quot;/g, "\"").replace(/&#39;/g, "'").trim();
}

/** Headlines from the last week, newest first, one per title. */
export async function headlines(): Promise<Headline[]> {
  const all = await Promise.all(NEWS_QUERIES.map(async ({q, lang}) => {
    try {
      const ceid = lang === "hi" ? "IN:hi" : "IN:en";
      const r = await axios.get("https://news.google.com/rss/search", {
        params: {q: `${q} when:7d`, hl: lang === "hi" ? "hi" : "en-IN", gl: "IN", ceid},
        headers: BROWSER,
        timeout: 15000,
        responseType: "text",
      });
      const xml = String(r.data);
      return [...xml.matchAll(/<item>([\s\S]*?)<\/item>/g)].slice(0, 12).map((m) => {
        const item = m[1];
        const tag = (name: string) => unescapeXml(item.match(new RegExp(`<${name}[^>]*>([\\s\\S]*?)</${name}>`))?.[1] || "");
        const date = new Date(tag("pubDate"));
        return {
          title: tag("title"),
          source: tag("source"),
          url: tag("link"),
          day: isNaN(date.getTime()) ? "" : date.toISOString().slice(0, 10),
        };
      });
    } catch (e: any) {
      logger.warn("news feed failed", {q, message: e?.message});
      return [];
    }
  }));
  const seen = new Set<string>();
  return all.flat()
      .filter((h) => h.title && h.url && !seen.has(h.title.toLowerCase()) && seen.add(h.title.toLowerCase()))
      .sort((a, b) => b.day.localeCompare(a.day))
      .slice(0, 80);
}
