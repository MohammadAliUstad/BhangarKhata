import axios from "axios";
import FormData from "form-data";
import * as logger from "firebase-functions/logger";
import {pcmToWav} from "./wav";

const SONIOX_BASE = "https://api.soniox.com/v1";
/** stt-async-v4 (what Mynt uses) was removed; v5 goes on 15 Dec 2026. v6 is current. */
const SONIOX_MODEL = "stt-async-v6";

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

/**
 * Transcribes 16 kHz mono 16-bit PCM with Soniox's async API: upload, start, poll, read, then
 * delete the file and the transcription so no audio is kept. Same flow as Mynt's transcribeVoice.
 *
 * [terms] are words Soniox should expect (grade names, party names): it biases recognition
 * toward them, which is what makes "katran" and "jada" come out right.
 */
export async function transcribePcm(apiKey: string, pcm: Buffer, terms: string[]): Promise<string> {
  const authHeaders = {Authorization: `Bearer ${apiKey}`};
  let fileId: string | undefined;
  let transcriptionId: string | undefined;

  try {
    const form = new FormData();
    form.append("file", pcmToWav(pcm), {filename: "slip.wav", contentType: "audio/wav"});
    const uploadRes = await axios.post(`${SONIOX_BASE}/files`, form, {
      headers: {...form.getHeaders(), ...authHeaders},
      timeout: 20000,
    });
    fileId = uploadRes.data.id;

    const createRes = await axios.post(
        `${SONIOX_BASE}/transcriptions`,
        {
          model: SONIOX_MODEL,
          file_id: fileId,
          language_hints: ["hi", "ur", "en"],
          context: {
            general: [
              {key: "domain", value: "iron scrap yard (bhangar) purchase and sale slips"},
              {key: "place", value: "Latur, Maharashtra"},
            ],
            text: "A yard worker reads out a slip: party name, scrap grades, weights in kilo, " +
              "rates in rupees per kilo, and money paid. Numbers are often spoken in Hindi or Urdu.",
            // Soniox caps context at about 10,000 characters; keep the list well under that.
            terms: terms.slice(0, 400),
          },
        },
        {headers: authHeaders, timeout: 15000}
    );
    transcriptionId = createRes.data.id;

    let status: string = createRes.data.status;
    for (let i = 0; i < 45 && status !== "completed"; i++) {
      if (status === "error" || status === "failed") break;
      await sleep(1000);
      const statusRes = await axios.get(`${SONIOX_BASE}/transcriptions/${transcriptionId}`, {
        headers: authHeaders,
        timeout: 15000,
      });
      status = statusRes.data.status;
      if (status === "error" || status === "failed") {
        throw new Error(`Soniox failed: ${statusRes.data.error_type || ""} ${statusRes.data.error_message || ""}`);
      }
    }
    if (status !== "completed") throw new Error(`Soniox did not finish (status ${status}).`);

    const transcriptRes = await axios.get(`${SONIOX_BASE}/transcriptions/${transcriptionId}/transcript`, {
      headers: authHeaders,
      timeout: 15000,
    });
    const data = transcriptRes.data;
    const text: string = data.text || (data.tokens ? data.tokens.map((t: any) => t.text).join("") : "");
    return text.trim();
  } catch (error: any) {
    logger.error("Soniox failed", {
      status: error?.response?.status,
      data: error?.response?.data,
      url: error?.config?.url,
      message: error?.message,
    });
    throw error;
  } finally {
    if (transcriptionId) {
      axios.delete(`${SONIOX_BASE}/transcriptions/${transcriptionId}`, {headers: authHeaders}).catch(() => {});
    }
    if (fileId) {
      axios.delete(`${SONIOX_BASE}/files/${fileId}`, {headers: authHeaders}).catch(() => {});
    }
  }
}
