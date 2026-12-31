import express from 'express';
import fetch from 'node-fetch';
import * as cheerio from 'cheerio';
import jsonwebtoken from 'jsonwebtoken';

const app = express();
app.use(express.json());

const PORT = process.env.PORT || 3000;
const VIXSRC_BASE = "https://vixsrc.to";

// Helper headers
const COMMON_HEADERS = {
  "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
  "Accept": "application/json, text/plain, */*",
  "X-Requested-With": "XMLHttpRequest",
  "Referer": `${VIXSRC_BASE}/`
};

/**
 * Extract stream from VixSrc (Direct stream resolver via TMDB ID)
 * GET /api/vixsrc/movie/:tmdbId
 * GET /api/vixsrc/tv/:tmdbId/:season/:episode
 */
async function resolveVixSrc(tmdbId, season = null, episode = null, lang = "en") {
  const apiPath = season && episode
    ? `/api/tv/${tmdbId}/${season}/${episode}?lang=${lang}`
    : `/api/movie/${tmdbId}?lang=${lang}`;

  const apiUrl = `${VIXSRC_BASE}${apiPath}`;
  const resp = await fetch(apiUrl, { headers: COMMON_HEADERS });
  if (!resp.ok) {
    throw new Error(`VixSrc API error: ${resp.status} ${resp.statusText}`);
  }

  const data = await resp.json();
  const embedPath = data.src;
  if (!embedPath) throw new Error("No embed path returned from VixSrc API");

  const embedUrl = embedPath.startsWith("http") ? embedPath : `${VIXSRC_BASE}${embedPath}`;
  const embedResp = await fetch(embedUrl, { headers: COMMON_HEADERS });
  const html = await embedResp.text();

  const videoIdMatch = html.match(/id:\s*'([0-9a-zA-Z_-]+)'/);
  const tokenMatch = html.match(/token['"]?\s*:\s*['\"]([^'\"]+)['\"]/);
  const expiresMatch = html.match(/expires['"]?\s*:\s*['\"]([^'\"]+)['\"]/);

  if (!videoIdMatch || !tokenMatch || !expiresMatch) {
    throw new Error("Failed to parse video tokens from embed page");
  }

  const videoId = videoIdMatch[1];
  const token = tokenMatch[1];
  const expires = expiresMatch[1];
  const canFHD = html.includes("window.canPlayFHD = true");

  let playlistUrl = `${VIXSRC_BASE}/playlist/${videoId}?token=${token}&expires=${expires}&b=1&lang=${lang}`;
  if (canFHD) playlistUrl += "&h=1";

  return {
    provider: "VixSrc",
    streamUrl: playlistUrl,
    type: "hls",
    headers: {
      "Referer": embedUrl,
      "User-Agent": COMMON_HEADERS["User-Agent"]
    }
  };
}

// API Routes
app.get('/api/stream/movie/:tmdbId', async (req, res) => {
  try {
    const { tmdbId } = req.params;
    const lang = req.query.lang || 'en';
    const result = await resolveVixSrc(tmdbId, null, null, lang);
    res.json({ success: true, data: result });
  } catch (err) {
    res.status(500).json({ success: false, error: err.message });
  }
});

app.get('/api/stream/tv/:tmdbId/:season/:episode', async (req, res) => {
  try {
    const { tmdbId, season, episode } = req.params;
    const lang = req.query.lang || 'en';
    const result = await resolveVixSrc(tmdbId, season, episode, lang);
    res.json({ success: true, data: result });
  } catch (err) {
    res.status(500).json({ success: false, error: err.message });
  }
});

app.get('/health', (req, res) => res.json({ status: 'ok' }));

app.listen(PORT, () => {
  console.log(`StreamFlix backend server running on port ${PORT}`);
});
